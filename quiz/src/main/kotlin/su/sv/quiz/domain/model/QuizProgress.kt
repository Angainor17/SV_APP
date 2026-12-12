package su.sv.quiz.domain.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Прогресс прохождения квиза (незавершённый).
 *
 * Используется для метки «В процессе» в списках квизов и для возобновления
 * прохождения с того же вопроса при повторном открытии.
 *
 * @param quizId идентификатор квиза
 * @param answers выбранные ответы: `questionId → answerId`
 * @param currentIndex индекс текущего вопроса (для возобновления позиции)
 * @param totalQuestions всего вопросов в квизе на момент старта
 * @param updatedAtEpochMillis время последнего изменения (epoch millis)
 */
@Parcelize
data class QuizProgress(
    val quizId: String,
    val answers: Map<String, String>,
    val currentIndex: Int,
    val totalQuestions: Int,
    val updatedAtEpochMillis: Long,
) : Parcelable
