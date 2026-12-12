package su.sv.quiz.data.api.model

import com.google.gson.annotations.SerializedName

/**
 * Ошибка MediaWiki API.
 *
 * Например, `missingtitle` — страница не найдена (при `action=parse`
 * по несуществующему заголовку).
 */
data class ApiError(
    @SerializedName("code") val code: String? = null,
    @SerializedName("info") val info: String? = null,
)
