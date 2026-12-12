package su.sv.quiz.data.api.model

import com.google.gson.annotations.SerializedName

/**
 * Ответ `action=query&list=allpages&apprefix=Quiz:`.
 *
 * Возвращает список страниц квизов: `{pageid, title}`.
 */
data class ApiAllPagesResponse(
    @SerializedName("query") val query: ApiAllPagesQuery? = null,
    @SerializedName("error") val error: ApiError? = null,
)

data class ApiAllPagesQuery(
    @SerializedName("allpages") val allpages: List<ApiAllPage>? = null,
)

data class ApiAllPage(
    @SerializedName("pageid") val pageId: Int? = null,
    @SerializedName("title") val title: String? = null,
)
