package su.sv.quiz.data.source

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import su.sv.quiz.data.api.QuizApi
import su.sv.quiz.data.api.mapper.themeToDomain
import su.sv.quiz.data.api.mapper.toDomain
import su.sv.quiz.data.api.model.QuizDto
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizTheme
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * API-источник квизов: читает квизы с MediaWiki svremya.su.
 *
 * Квизы лежат как страницы `Quiz:<название>` в главном пространстве имён,
 * содержимое страницы — сырой JSON (см. [QuizDto]).
 *
 * Поток:
 *  1. [listQuizPages] — `allpages` по префиксу `Quiz:` → список заголовков;
 *  2. [getQuizWikitext] — `parse&prop=wikitext` → JSON-строка для каждого;
 *  3. Gson → [QuizDto] → доменная модель [Quiz].
 *
 * Список квизов кэшируется в памяти на время жизни сессии, чтобы не
 * дёргать API на каждый вызов (repository дёргает getThemes/getQuizzes/getQuiz
 * раздельно). TODO: постоянный кэш в Room на 14 дней (см. ТЗ, «Кеширование»).
 */
@Singleton
class ApiQuizDataSource @Inject constructor(
    private val api: QuizApi,
    private val gson: Gson,
) : QuizDataSource {

    @Volatile
    private var cachedQuizzes: List<Quiz>? = null

    override suspend fun getThemes(): List<QuizTheme> {
        val quizzes = ensureQuizzes()
        return quizzes
            .mapNotNull { themeToDomain(it.themeId) }
            .distinctBy { it.id }
    }

    override suspend fun getQuizzes(): List<Quiz> = ensureQuizzes()

    override suspend fun getQuiz(quizId: String): Quiz? =
        ensureQuizzes().firstOrNull { it.id == quizId }

    // ============================================================
    // Сетевая загрузка
    // ============================================================

    private suspend fun ensureQuizzes(): List<Quiz> {
        cachedQuizzes?.let { return it }
        val loaded = loadAllQuizzes()
        cachedQuizzes = loaded
        return loaded
    }

    private suspend fun loadAllQuizzes(): List<Quiz> {
        val titles = fetchQuizTitles()
        if (titles.isEmpty()) {
            Timber.tag("voronin").d("loadAllQuizzes: no quiz pages found")
            return emptyList()
        }

        val quizzes = titles.mapNotNull { title -> fetchQuiz(title) }
        Timber.tag("voronin")
            .d("loadAllQuizzes: pages=${titles.size}, parsed=${quizzes.size}")
        return quizzes
    }

    /** Шаг 1: список заголовков страниц `Quiz:`. */
    private suspend fun fetchQuizTitles(): List<String> {
        val response = api.listQuizPages()
        if (!response.isSuccessful) {
            Timber.tag("voronin")
                .w("fetchQuizTitles: http=${response.code()}")
            return emptyList()
        }
        val body = response.body() ?: return emptyList()
        body.error?.let { err ->
            Timber.tag("voronin").w("fetchQuizTitles: api error ${err.code}: ${err.info}")
            return emptyList()
        }
        return body.query?.allpages.orEmpty().mapNotNull { it.title }
    }

    /** Шаг 2: содержимое одной страницы → доменная модель. */
    private suspend fun fetchQuiz(title: String): Quiz? {
        val response = api.getQuizWikitext(page = title)
        if (!response.isSuccessful) {
            Timber.tag("voronin").w("fetchQuiz: '$title' http=${response.code()}")
            return null
        }
        val body = response.body() ?: return null
        body.error?.let { err ->
            Timber.tag("voronin").w("fetchQuiz: '$title' api error ${err.code}: ${err.info}")
            return null
        }
        val rawJson = body.parse?.wikitext?.content
        if (rawJson.isNullOrBlank()) {
            Timber.tag("voronin").w("fetchQuiz: '$title' empty wikitext")
            return null
        }
        return parseQuiz(title, rawJson)
    }

    private fun parseQuiz(title: String, rawJson: String): Quiz? {
        return try {
            gson.fromJson(rawJson, QuizDto::class.java)?.toDomain()
        } catch (e: JsonSyntaxException) {
            Timber.tag("voronin").e(e, "parseQuiz: '$title' invalid JSON")
            null
        }
    }
}
