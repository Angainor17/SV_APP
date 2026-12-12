package su.sv.quiz.data.api.model

import com.google.gson.annotations.SerializedName

/**
 * Ответ `action=parse&page=Quiz:...&prop=wikitext`.
 *
 * `parse.wikitext["*"]` содержит сырой исходник страницы — для квиза это
 * JSON-строка, которую парсим Gson'ом в [QuizDto].
 */
data class ApiQuizParseResponse(
    @SerializedName("parse") val parse: ApiQuizParseData? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class ApiQuizParseData(
    @SerializedName("pageid") val pageId: Int? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("wikitext") val wikitext: ApiWikitextContent? = null,
)

data class ApiWikitextContent(
    @SerializedName("*") val content: String? = null,
)
