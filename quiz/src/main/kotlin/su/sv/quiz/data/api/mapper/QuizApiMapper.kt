package su.sv.quiz.data.api.mapper

import su.sv.quiz.data.api.model.QuizAnswerDto
import su.sv.quiz.data.api.model.QuizDto
import su.sv.quiz.data.api.model.QuizQuestionDto
import su.sv.quiz.domain.model.Quiz
import su.sv.quiz.domain.model.QuizAnswer
import su.sv.quiz.domain.model.QuizQuestion
import su.sv.quiz.domain.model.QuizTheme
import su.sv.quiz.domain.model.QuestionType
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Маппинг DTO (сырой JSON со страницы) → доменные модели.
 *
 * Невалидные элементы (без id/текста/ответов) отбрасываются, чтобы один
 * битый квиз не ронял весь список.
 */

private const val THEME_MARXISM_LENINISM = "marxism-leninism"
private const val THEME_COLOR_RED = "#B71C1C"

/** Цвет по умолчанию для тем, не описанных в [themeColorHex]. */
private const val THEME_COLOR_DEFAULT = "#455A64"

internal fun QuizDto.toDomain(): Quiz? {
    val quizId = id ?: return null
    val quizTitle = title ?: return null
    val questions = questions.orEmpty().mapNotNull { it.toDomain() }
    if (questions.isEmpty()) return null
    return Quiz(
        id = quizId,
        title = quizTitle,
        description = description,
        themeId = theme,
        questions = questions,
        createdAtEpochMillis = parseCreatedAtMillis(createdAt),
        imageUrl = null,
    )
}

internal fun QuizQuestionDto.toDomain(): QuizQuestion? {
    val questionId = id ?: return null
    val questionText = text ?: return null
    val answers = answers.orEmpty().mapNotNull { it.toDomain() }
    if (answers.isEmpty()) return null
    return QuizQuestion(
        id = questionId,
        text = questionText,
        answers = answers,
        explanation = explanation,
        // Сейчас поддерживается только single choice (один правильный ответ).
        type = QuestionType.SINGLE_CHOICE,
        imageUrl = null,
    )
}

internal fun QuizAnswerDto.toDomain(): QuizAnswer? {
    val answerId = id ?: return null
    val answerText = text ?: return null
    return QuizAnswer(
        id = answerId,
        text = answerText,
        isCorrect = correct == true,
    )
}

/**
 * Тема из строки `theme` JSON: известным темам даём человекочитаемое имя
 * и цвет, прочим — имя как есть и нейтральный цвет.
 */
internal fun themeToDomain(themeId: String?): QuizTheme? {
    if (themeId.isNullOrBlank()) return null
    return when (themeId) {
        THEME_MARXISM_LENINISM -> QuizTheme(
            id = THEME_MARXISM_LENINISM,
            name = "Марксизм-ленинизм",
            colorHex = THEME_COLOR_RED,
        )

        else -> QuizTheme(
            id = themeId,
            name = themeId,
            colorHex = THEME_COLOR_DEFAULT,
        )
    }
}

/**
 * Парсинг ISO-8601 UTC (`2026-12-12T00:00:00Z`) в epoch millis.
 *
 * minSdk = 24 без core library desugaring → java.time недоступен;
 * используем SimpleDateFormat (UTC, US-локаль — стабильный формат).
 * При любой ошибке отдаём текущее время, чтобы квиз не терялся.
 */
private fun parseCreatedAtMillis(iso: String?): Long {
    if (iso.isNullOrBlank()) return System.currentTimeMillis()
    return try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(iso)?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        System.currentTimeMillis()
    }
}
