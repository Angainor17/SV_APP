package su.sv.quiz.data.api.model

import com.google.gson.annotations.SerializedName

/**
 * DTO содержимого страницы квиза (сырой JSON как wikitext).
 *
 * Соответствие полей доменной модели — в
 * [su.sv.quiz.data.api.mapper.toDomain].
 *
 * Поля nullable: данные приходят с сайта, доверяем, но не падаем на
 * некорректной схеме — mapper отбрасывает невалидные элементы.
 */
data class QuizDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("theme") val theme: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("createdAt") val createdAt: String? = null,
    @SerializedName("questions") val questions: List<QuizQuestionDto>? = null,
)

data class QuizQuestionDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("answers") val answers: List<QuizAnswerDto>? = null,
    @SerializedName("explanation") val explanation: String? = null,
)

data class QuizAnswerDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("correct") val correct: Boolean? = null,
)
