package su.sv.commonui.managers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.threeten.bp.LocalDateTime

/**
 * Unit-тесты форматирования дат (без зависимости от часового пояса и локали).
 */
class DateFormatterTest {

    private val formatter = DateFormatter()
    private val date = LocalDateTime.of(2024, 10, 20, 7, 5)

    @Test
    fun `null date is formatted as empty string`() {
        assertEquals("", formatter.formatShortTimeOnly(null))
        assertEquals("", formatter.formatShortDateOnly(null))
        assertEquals("", formatter.formatShortDateWithYear(null))
    }

    @Test
    fun `time is formatted as HH mm with leading zero`() {
        assertEquals("07:05", formatter.formatShortTimeOnly(date))
    }

    @Test
    fun `short date contains day and no year and no dots`() {
        val result = formatter.formatShortDateOnly(date)

        assertTrue(result, result.startsWith("20"))
        assertFalse(result, result.contains("2024"))
        assertFalse(result, result.contains("."))
    }

    @Test
    fun `date with year contains year and no dots`() {
        val result = formatter.formatShortDateWithYear(date)

        assertTrue(result, result.startsWith("20"))
        assertTrue(result, result.endsWith("2024"))
        assertFalse(result, result.contains("."))
    }
}
