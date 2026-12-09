package su.sv.commonui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit-тесты логики переключения режима темы.
 */
class ThemeModeTest {

    @Test
    fun `explicit modes ignore system setting`() {
        assertTrue(ThemeMode.DARK.isDarkTheme(isSystemDark = false))
        assertTrue(ThemeMode.DARK.isDarkTheme(isSystemDark = true))
        assertFalse(ThemeMode.LIGHT.isDarkTheme(isSystemDark = false))
        assertFalse(ThemeMode.LIGHT.isDarkTheme(isSystemDark = true))
    }

    @Test
    fun `system mode follows system setting`() {
        assertTrue(ThemeMode.SYSTEM.isDarkTheme(isSystemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDarkTheme(isSystemDark = false))
    }

    @Test
    fun `system mode is light by default`() {
        assertFalse(ThemeMode.SYSTEM.isDarkTheme())
    }

    @Test
    fun `next switches to the opposite of the currently displayed theme`() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(ThemeMode.LIGHT, mode.next(currentIsDark = true))
            assertEquals(ThemeMode.DARK, mode.next(currentIsDark = false))
        }
    }

    @Test
    fun `toggling twice from system dark alternates light and dark`() {
        val first = ThemeMode.SYSTEM.next(ThemeMode.SYSTEM.isDarkTheme(isSystemDark = true))
        val second = first.next(first.isDarkTheme(isSystemDark = true))

        assertEquals(ThemeMode.LIGHT, first)
        assertEquals(ThemeMode.DARK, second)
    }

    @Test
    fun `default theme config follows system without dynamic colors`() {
        assertEquals(ThemeMode.SYSTEM, ThemeConfig.Default.themeMode)
        assertFalse(ThemeConfig.Default.useDynamicColors)
    }
}
