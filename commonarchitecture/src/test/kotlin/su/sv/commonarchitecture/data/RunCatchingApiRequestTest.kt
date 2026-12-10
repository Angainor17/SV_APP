package su.sv.commonarchitecture.data

import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Unit-тесты обёртки над rest-вызовами и определения сетевых ошибок.
 */
class RunCatchingApiRequestTest {

    @Test
    fun `successful block returns Result success`() {
        val result = runCatchingHttpRequest { 42 }

        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `network exceptions are wrapped into NetworkError`() {
        val causes = listOf(
            UnknownHostException("no host"),
            ConnectException("refused"),
            SocketTimeoutException("timeout"),
        )

        causes.forEach { cause ->
            val error = runCatchingHttpRequest<Unit> { throw cause }.exceptionOrNull()

            assertTrue("$cause must become NetworkError", error is NetworkError)
            assertSame(cause, error?.cause)
        }
    }

    @Test
    fun `IOException caused by UnknownHostException is wrapped into NetworkError`() {
        val io = IOException("wrapped", UnknownHostException("no host"))

        val error = runCatchingHttpRequest<Unit> { throw io }.exceptionOrNull()

        assertTrue(error is NetworkError)
    }

    @Test
    fun `non network exceptions are propagated as is`() {
        val boom = IllegalStateException("boom")

        val error = runCatchingHttpRequest<Unit> { throw boom }.exceptionOrNull()

        assertSame(boom, error)
    }

    @Test
    fun `plain IOException is not a network error`() {
        assertFalse(IOException("disk").isNetworkError)
    }

    @Test
    fun `NetworkError itself is a network error`() {
        assertTrue(NetworkError(RuntimeException()).isNetworkError)
    }

    @Test
    fun `HttpException is wrapped into HttpError with its status code`() {
        listOf(401, 404, 500).forEach { code ->
            val cause = httpException(code)

            val error = runCatchingHttpRequest<Unit> { throw cause }.exceptionOrNull()

            assertTrue("$code must become HttpError", error is HttpError)
            assertEquals(code, (error as HttpError).code)
            assertSame(cause, error.cause)
        }
    }

    @Test
    fun `HttpError is not a network error`() {
        // Сервер ответил (пусть ошибочно) — это не NetworkError.
        assertFalse(HttpError(503, RuntimeException()).isNetworkError)
    }

    private fun httpException(code: Int): HttpException =
        HttpException(Response.error<Any>(code, "".toResponseBody()))
}
