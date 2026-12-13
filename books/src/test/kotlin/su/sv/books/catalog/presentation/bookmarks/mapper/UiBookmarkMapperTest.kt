package su.sv.books.catalog.presentation.bookmarks.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import su.sv.books.catalog.domain.model.BookWithNotes
import su.sv.books.catalog.domain.model.BookmarkNote

class UiBookmarkMapperTest {

    private val mapper = UiBookmarkMapper()

    private fun note(
        text: String = "Обычный текст",
        sentenceBefore: String? = null,
        sentenceAfter: String? = null,
    ) = BookmarkNote(
        id = "note-1",
        bookId = "book-1",
        bookTitle = "Книга",
        bookAuthor = "Автор",
        bookCoverUrl = "cover.jpg",
        bookFileUri = "content://book",
        text = text,
        name = "Заметка",
        page = 7,
        createdAt = 100L,
        startParagraph = 1,
        startElement = 2,
        startChar = 3,
        endParagraph = 4,
        endElement = 5,
        endChar = 6,
        sentenceBefore = sentenceBefore,
        sentenceAfter = sentenceAfter,
    )

    @Test
    fun `note text is cleaned from fbreader markers`() {
        val ui = mapper.mapNote(note(text = "сло\uFFFEво  [1] и  текст"))

        assertEquals("слово и текст", ui.text)
    }

    @Test
    fun `sentence context is cleaned when present`() {
        val ui = mapper.mapNote(
            note(
                sentenceBefore = "до \uFFFEзаметки",
                sentenceAfter = "после [2] заметки",
            ),
        )

        assertEquals("до заметки", ui.sentenceBefore)
        assertEquals("после заметки", ui.sentenceAfter)
    }

    @Test
    fun `null sentence context stays null`() {
        val ui = mapper.mapNote(note())

        assertNull(ui.sentenceBefore)
        assertNull(ui.sentenceAfter)
    }

    @Test
    fun `note fields are copied`() {
        val ui = mapper.mapNote(note())

        assertEquals("note-1", ui.id)
        assertEquals("book-1", ui.bookId)
        assertEquals("Книга", ui.bookTitle)
        assertEquals("Автор", ui.bookAuthor)
        assertEquals("cover.jpg", ui.bookCoverUrl)
        assertEquals("content://book", ui.bookFileUri)
        assertEquals("Заметка", ui.name)
        assertEquals(7, ui.page)
        assertEquals(100L, ui.createdAt)
        assertEquals(1, ui.startParagraph)
        assertEquals(6, ui.endChar)
    }

    @Test
    fun `book with notes is mapped`() {
        val ui = mapper.mapBookWithNotes(
            BookWithNotes(
                bookId = "book-1",
                bookTitle = "Книга",
                bookAuthor = "Автор",
                bookCoverUrl = "cover.jpg",
                notesCount = 5,
                lastNoteDate = 100L,
            ),
        )

        assertEquals("book-1", ui.bookId)
        assertEquals("Книга", ui.bookTitle)
        assertEquals(5, ui.notesCount)
    }
}
