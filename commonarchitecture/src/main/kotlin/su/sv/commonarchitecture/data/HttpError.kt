package su.sv.commonarchitecture.data

/**
 * HTTP-ошибка (сервер ответил с кодом 4xx/5xx) для domain слоя.
 *
 * Несёт [code] (HTTP status), по которому UI может различать 401/404/5xx и показать
 * осмысленный текст. В отличие от [NetworkError] — до сервера достучались, но он
 * вернул ошибочный ответ.
 */
class HttpError(
    val code: Int,
    cause: Throwable,
) : Exception(cause)
