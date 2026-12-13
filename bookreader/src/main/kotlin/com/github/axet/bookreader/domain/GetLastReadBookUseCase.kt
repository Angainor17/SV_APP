package com.github.axet.bookreader.domain

import android.content.Context
import androidx.core.net.toUri
import com.github.axet.bookreader.app.Book
import com.github.axet.bookreader.app.Storage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import su.sv.commonarchitecture.di.module.DispatcherProvider
import timber.log.Timber
import javax.inject.Inject

private const val TAG = "GetLastReadBook"

/**
 * Информация о последней прочитанной книге для UI.
 */
data class LastReadBookInfo(
    val title: String,
    val authors: String?,
    val coverUrl: String?,
    val bookFileUri: String,
)

/**
 * UseCase для получения последней прочитанной книги.
 *
 * Получает список книг из хранилища, сортирует по времени последнего чтения
 * и возвращает информацию о книге с самым свежим timestamp.
 *
 * Важно: book.url - это URI файла книги в хранилище
 * book.info - это метаданные из JSON файла {md5}.json (создаётся при первом открытии книги)
 */
class GetLastReadBookUseCase @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatcherProvider: DispatcherProvider,
) {

    /**
     * Получить последнюю прочитанную книгу.
     *
     * @param defaultTitle заголовок-заглушка, если не удалось определить имя книги
     * @return информация о книге или null если нет книг или истории чтения
     */
    suspend operator fun invoke(defaultTitle: String): LastReadBookInfo? {
        return withContext(dispatcherProvider.io) {
            val storage = Storage(context)
            val books = storage.list()

            Timber.tag(TAG).d("invoke: found ${books.size} books in storage")

            if (books.isEmpty()) {
                Timber.tag(TAG).d("invoke: no books in storage")
                return@withContext null
            }

            // Фильтруем книги с историей чтения и берём самую свежую.
            // Логика вынесена в [selectLastReadBook], чтобы тестировать её без Android/Storage.
            val lastBook = selectLastReadBook(books)

            if (lastBook == null) {
                Timber.tag(TAG).d("invoke: no books with reading history")
                return@withContext null
            }

            Timber.tag(TAG)
                .d("invoke: last book = ${lastBook.info?.title}, last=${lastBook.info?.last}")

            // book.url - это URI файла книги (файл существует, т.к. Storage.list() его нашёл)
            val bookFileUri = lastBook.url.toString()

            // Метаданные из info
            val title = lastBook.info?.title
                ?: lastBook.info?.bookFileUri?.let { getFileName(it, defaultTitle) }
                ?: defaultTitle

            LastReadBookInfo(
                title = title,
                authors = lastBook.info?.authors,
                coverUrl = lastBook.info?.coverUrl,
                bookFileUri = bookFileUri,
            )
        }
    }

    /**
     * Получить имя файла из URI.
     */
    private fun getFileName(uriString: String, fallback: String): String {
        return try {
            val uri = uriString.toUri()
            Storage.getName(context, uri)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error getting file name: $uriString")
            fallback
        }
    }
}

/**
 * Выбирает книгу с самым свежим временем чтения (`info.last`).
 *
 * Вынесено из [GetLastReadBookUseCase] в top-level функцию, чтобы покрыть
 * unit-тестами без Android Context/Storage.
 */
internal fun selectLastReadBook(books: List<Book>): Book? =
    books.filter { (it.info?.last ?: 0L) > 0L }
        .maxByOrNull { it.info?.last ?: 0L }