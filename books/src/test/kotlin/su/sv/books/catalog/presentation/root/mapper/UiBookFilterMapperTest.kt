package su.sv.books.catalog.presentation.root.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import su.sv.books.catalog.domain.model.BookFilter
import su.sv.books.catalog.domain.model.BookFilterWithCount

class UiBookFilterMapperTest {

    private val mapper = UiBookFilterMapper()

    private val all = BookFilterWithCount(BookFilter.All, "Все книги", 10)
    private val downloaded = BookFilterWithCount(BookFilter.Downloaded, "Скачанное", 4)
    private val category = BookFilterWithCount(BookFilter.Category("history"), "История", 3)
    private val author = BookFilterWithCount(BookFilter.Author("lenin"), "В. И. Ленин", 7)

    @Test
    fun `selected filter is marked as selected`() {
        val ui = mapper.mapToUi(
            filters = listOf(all, category),
            selectedFilters = setOf(BookFilter.Category("history")),
        )

        assertFalse(ui[0].isSelected)
        assertTrue(ui[1].isSelected)
    }

    @Test
    fun `all filters are available when no availability restriction is passed`() {
        val ui = mapper.mapToUi(
            filters = listOf(all, downloaded, category, author),
            selectedFilters = emptySet(),
        )

        assertTrue(ui.all { it.isAvailable })
    }

    @Test
    fun `only explicitly available filters stay available`() {
        val ui = mapper.mapToUi(
            filters = listOf(all, downloaded, category, author),
            selectedFilters = emptySet(),
            availableFilterTypes = setOf(BookFilter.Author("lenin")),
        )

        assertTrue("All is always available", ui[0].isAvailable)
        assertTrue("Downloaded is always available", ui[1].isAvailable)
        assertFalse(ui[2].isAvailable)
        assertTrue(ui[3].isAvailable)
    }

    @Test
    fun `display name and count are copied`() {
        val ui = mapper.mapToUi(listOf(category), selectedFilters = emptySet()).single()

        assertEquals("История", ui.displayName)
        assertEquals(3, ui.count)
        assertEquals(BookFilter.Category("history"), ui.filter)
    }
}
