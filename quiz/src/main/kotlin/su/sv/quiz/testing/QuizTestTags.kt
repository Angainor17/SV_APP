package su.sv.quiz.testing

/**
 * Тестовые теги экранов квизов.
 */
object QuizTestTags {
    const val ROOT = "quiz_root"
    const val THEME_LIST = "quiz_theme_list"
    const val DETAIL = "quiz_detail"
    const val RESULT = "quiz_result"
    const val HISTORY = "quiz_history"
    const val SUBMIT = "quiz_submit"

    // Кнопка входа в квизы в тулбаре новостей
    const val QUIZ_ENTRY = "quiz_entry"

    // Карточка квиза в списках (корневой экран, экран темы)
    private const val QUIZ_CARD_PREFIX = "quiz_card_"

    fun quizCard(quizId: String): String = QUIZ_CARD_PREFIX + quizId

    // Вариант ответа на экране прохождения
    private const val ANSWER_PREFIX = "quiz_answer_"

    fun answer(answerId: String): String = ANSWER_PREFIX + answerId

    // Навигация на экране прохождения / результата
    const val NAV_NEXT = "quiz_nav_next"
    const val NAV_RESULT = "quiz_nav_result"
    const val NAV_BACK_TO_LIST = "quiz_nav_back_to_list"
}
