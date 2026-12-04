package com.github.axet.bookreader.app

/**
 * Ошибка хранилища книг: чтение/запись recent-JSON, обложек и временных файлов.
 *
 * Отдельный тип нужен, чтобы вызывающий код мог отличить сбой хранилища от ошибок
 * парсинга книги (BookReadingException) и от сетевых ошибок.
 */
open class StorageException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/** Формат книги не поддерживается ни одним из зарегистрированных плагинов. */
class UnsupportedBookFormatException(
    message: String,
    cause: Throwable? = null,
) : StorageException(message, cause)
