package su.sv.commonarchitecture.utils

import android.util.Base64
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

/**
 * Unit-тесты деобфускации XOR + Base64.
 * android.util.Base64 подменяется на java.util.Base64 (в JVM-тестах это заглушка из android.jar).
 */
class ApiKeyObfuscatorTest {

    @Before
    fun setUp() {
        mockkStatic(Base64::class)
        every { Base64.decode(any<String>(), any()) } answers {
            java.util.Base64.getDecoder().decode(firstArg<String>())
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(Base64::class)
    }

    private fun encode(plain: String, key: String): String {
        val data = plain.toByteArray(Charsets.UTF_8)
        val k = key.toByteArray(Charsets.UTF_8)
        val xored = ByteArray(data.size) { i -> (data[i].toInt() xor k[i % k.size].toInt()).toByte() }
        return java.util.Base64.getEncoder().encodeToString(xored)
    }

    @Test
    fun `decode restores original ascii value`() {
        val encoded = encode("secret-token-123", "sv_vk")

        assertEquals("secret-token-123", ApiKeyObfuscator.decode(encoded, "sv_vk"))
    }

    @Test
    fun `decode restores value longer than the key by repeating the key`() {
        val plain = "a".repeat(100)

        assertEquals(plain, ApiKeyObfuscator.decode(encode(plain, "k"), "k"))
    }

    @Test
    fun `decode restores utf8 value`() {
        val plain = "ключ-доступа"

        assertEquals(plain, ApiKeyObfuscator.decode(encode(plain, "xor"), "xor"))
    }

    @Test
    fun `decode with wrong key does not return original value`() {
        val encoded = encode("secret", "right")

        assertNotEquals("secret", ApiKeyObfuscator.decode(encoded, "wrong"))
    }
}
