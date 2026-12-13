package com.github.axet.bookreader.domain

import com.github.axet.bookreader.app.Book
import com.github.axet.bookreader.app.RecentInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit-тесты выбора последней прочитанной книги — чистая логика без Android/Storage.
 */
class GetLastReadBookUseCaseTest {

    private fun book(id: String, last: Long?, title: String? = "Book $id"): Book {
        return Book().apply {
            md5 = id
            info = RecentInfo().apply {
                this.last = last ?: 0L
                this.title = title
            }
        }
    }

    @Test
    fun `empty storage returns null`() {
        assertNull(selectLastReadBook(emptyList()))
    }

    @Test
    fun `books without reading history are ignored`() {
        val books = listOf(book("a", last = null), book("b", last = 0L), book("c", last = -1L))

        assertNull(selectLastReadBook(books))
    }

    @Test
    fun `book with the most recent read time is selected`() {
        val books = listOf(
            book("old", last = 100L),
            book("newest", last = 300L),
            book("middle", last = 200L),
        )

        assertEquals("newest", selectLastReadBook(books)?.md5)
    }

    @Test
    fun `first book wins when read times are equal`() {
        val books = listOf(
            book("first", last = 100L),
            book("second", last = 100L),
        )

        assertEquals("first", selectLastReadBook(books)?.md5)
    }

    @Test
    fun `book without metadata is ignored even if others have history`() {
        val withoutInfo = Book().apply { md5 = "no-info" }
        val books = listOf(withoutInfo, book("read", last = 50L))

        assertEquals("read", selectLastReadBook(books)?.md5)
    }
}
