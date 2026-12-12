package su.sv.quiz.domain.model

/**
 * Снимок персистентного состояния квизов пользователя: незавершённые прохождения
 * и лучшие результаты. Источник — [su.sv.quiz.data.storage.QuizStateStorage].
 *
 * @param progress `quizId → [QuizProgress]` (начатые, но не завершённые)
 * @param results `quizId → [QuizResult]` (лучшие результаты завершённых)
 */
data class QuizState(
    val progress: Map<String, QuizProgress> = emptyMap(),
    val results: Map<String, QuizResult> = emptyMap(),
)
