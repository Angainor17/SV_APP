package su.sv.quiz.data.api

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import su.sv.quiz.data.api.model.ApiAllPagesResponse
import su.sv.quiz.data.api.model.ApiQuizParseResponse

/**
 * API интерфейс для получения квизов с MediaWiki-инсталляции svremya.su.
 *
 * Квизы хранятся как страницы в главном пространстве имён под префиксом `Quiz:`.
 * Содержимое страницы — сырой JSON (см. [su.sv.quiz.data.api.model.QuizDto]).
 *
 * Базовый URL: https://svremya.su/
 */
interface QuizApi {

    /**
     * Список всех страниц квизов (префикс `Quiz:` в главном пространстве имён, ns=0).
     *
     * API: `action=query&list=allpages&apnamespace=0&apprefix=Quiz:`
     */
    @GET("api.php")
    suspend fun listQuizPages(
        @Query("action") action: String = "query",
        @Query("list") list: String = "allpages",
        @Query("apnamespace") apnamespace: Int = 0,
        @Query("apprefix") apprefix: String = QUIZ_PREFIX,
        @Query("aplimit") aplimit: Int = MAX_PAGES,
        @Query("format") format: String = "json",
    ): Response<ApiAllPagesResponse>

    /**
     * Сырой wikitext страницы квиза — это и есть JSON квиза.
     *
     * API: `action=parse&page=TITLE&prop=wikitext`
     *
     * @param page заголовок страницы, например `Quiz:Классы и труд`.
     *             Пробелы и не-ASCII Retrofit/OkHttp URL-кодируют корректно.
     */
    @GET("api.php")
    suspend fun getQuizWikitext(
        @Query("action") action: String = "parse",
        @Query("page") page: String,
        @Query("prop") prop: String = "wikitext",
        @Query("format") format: String = "json",
    ): Response<ApiQuizParseResponse>

    companion object {
        const val BASE_URL = "https://svremya.su/"
        const val QUIZ_PREFIX = "Quiz:"
        const val MAX_PAGES = 500
    }
}
