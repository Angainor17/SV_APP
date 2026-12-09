package su.sv.commonarchitecture.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit-тесты очистки текста заметки от служебных символов FBReader.
 */
class BookmarkTextUtilsTest {

    @Test
    fun `plain text is returned unchanged`() {
        assertEquals("Обычный текст заметки", cleanBookmarkText("Обычный текст заметки"))
    }

    @Test
    fun `empty string stays empty`() {
        assertEquals("", cleanBookmarkText(""))
    }

    @Test
    fun `fbreader soft hyphen markers are removed`() {
        assertEquals("перенос слова", cleanBookmarkText("пере\uFFFEнос сло\uFFFFва"))
    }

    @Test
    fun `control characters are removed but tab is kept`() {
        val dirty = "a\u0000b\u0001c\u000Bd\u000Ce\u001Ff\tg"
        assertEquals("abcdef\tg", cleanBookmarkText(dirty))
    }

    @Test
    fun `line breaks are replaced with single spaces`() {
        assertEquals("первая вторая третья", cleanBookmarkText("первая\nвторая\r\nтретья"))
        assertEquals("a b", cleanBookmarkText("a\rb"))
    }

    @Test
    fun `image and numeric footnote markers are removed`() {
        assertEquals("Текст сноска", cleanBookmarkText("Текст [image] сноска[12]"))
    }

    @Test
    fun `non numeric brackets are preserved`() {
        assertEquals("см. [прим.] и [1a]", cleanBookmarkText("см. [прим.] и [1a]"))
    }

    @Test
    fun `leading trailing and repeated spaces are collapsed`() {
        assertEquals("a b c", cleanBookmarkText("   a    b  c   "))
    }

    @Test
    fun `text consisting only of markers becomes empty`() {
        assertEquals("", cleanBookmarkText(" [image] [1] \n "))
    }
}
