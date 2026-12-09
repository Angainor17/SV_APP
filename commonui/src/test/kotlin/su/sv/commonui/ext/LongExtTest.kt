package su.sv.commonui.ext

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.threeten.bp.LocalDateTime
import java.util.TimeZone

/**
 * Unit-тесты конвертации epoch millis в LocalDateTime.
 *
 * threetenabp без `AndroidThreeTen.init` не знает tz-базы, поэтому используем фиксированные
 * пояса (UTC, GMT+03:00): они разрешаются без tzdb.
 */
class LongExtTest {

    private val originalZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    @Test
    fun `epoch millis are converted to utc local date time`() {
        assertEquals(LocalDateTime.of(2023, 11, 14, 22, 13, 20), 1_700_000_000_000L.toLocalDateTime())
    }

    @Test
    fun `epoch zero is the unix epoch start`() {
        assertEquals(LocalDateTime.of(1970, 1, 1, 0, 0), 0L.toLocalDateTime())
    }

    @Test
    fun `conversion respects the default time zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+03:00"))

        assertEquals(LocalDateTime.of(2023, 11, 15, 1, 13, 20), 1_700_000_000_000L.toLocalDateTime())
    }

    @Test
    fun `milliseconds are preserved`() {
        assertEquals(
            LocalDateTime.of(1970, 1, 1, 0, 0, 1, 500_000_000),
            1_500L.toLocalDateTime(),
        )
    }
}
