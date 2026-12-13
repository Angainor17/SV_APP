package su.sv.books.catalog.presentation.root.mapper

import android.net.Uri
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import su.sv.books.catalog.domain.model.Book
import su.sv.models.ui.book.UIBookState

class UiBookMapperTest {

    private val mapper = UiBookMapper()

    private fun book(
        id: String = "book-1",
        fileUri: Uri? = null,
        downloadedAt: Long? = null,
    ) = Book(
        id = id,
        title = "Title $id",
        author = "Author",
        description = "Description",
        image = "https://example.com/cover.jpg",
        link = "https://example.com/book.pdf",
        fileNameWithExt = "book.pdf",
        category = "Category",
        fileUri = fileUri,
        downloadedAt = downloadedAt,
    )

    @Test
    fun `book without file uri is available for download`() {
        val ui = mapper.fromDomainToUi(listOf(book())).single()

        assertEquals(UIBookState.AVAILABLE_TO_DOWNLOAD, ui.downloadState)
        assertNull(ui.fileUri)
    }

    @Test
    fun `book with file uri is marked as downloaded`() {
        val uri = mockk<Uri>()
        val ui = mapper.fromDomainToUi(listOf(book(fileUri = uri, downloadedAt = 42L))).single()

        assertEquals(UIBookState.DOWNLOADED, ui.downloadState)
        assertSame(uri, ui.fileUri)
        assertEquals(42L, ui.downloadedAt)
    }

    @Test
    fun `domain fields are copied to ui model`() {
        val ui = mapper.fromDomainToUi(listOf(book(id = "abc"))).single()

        assertEquals("abc", ui.id)
        assertEquals("Title abc", ui.title)
        assertEquals("Author", ui.author)
        assertEquals("Description", ui.description)
        assertEquals("https://example.com/cover.jpg", ui.image)
        assertEquals("https://example.com/book.pdf", ui.downloadUrl)
        assertEquals("book.pdf", ui.fileNameWithExt)
        assertEquals("Category", ui.category)
    }

    @Test
    fun `list mapping keeps order and size`() {
        val ui = mapper.fromDomainToUi(listOf(book("a"), book("b"), book("c")))

        assertEquals(listOf("a", "b", "c"), ui.map { it.id })
    }
}
