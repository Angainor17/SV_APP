package su.sv.commonarchitecture.mock

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Unit-тесты маршрутизации мок-перехватчика (debug-вариант: BuildConfig.DEBUG = true).
 */
class MockInterceptorTest {

    private val provider: MockDataProvider = mockk()
    private val interceptor = MockInterceptor(provider)

    private val chain: Interceptor.Chain = mockk()
    private val realResponse = responseFor("https://example.org/real")
    private val mockResponse = responseFor("https://example.org/mock")

    private fun responseFor(url: String) = Response.Builder()
        .request(Request.Builder().url(url).build())
        .protocol(Protocol.HTTP_1_1)
        .code(200)
        .message("OK")
        .build()

    private fun givenRequest(url: String) {
        val request = Request.Builder().url(url).build()
        every { chain.request() } returns request
        every { chain.proceed(request) } returns realResponse
    }

    @Before
    fun setUp() {
        MockConfig.resetForTests()
    }

    @After
    fun tearDown() {
        MockConfig.resetForTests()
    }

    @Test
    fun `request goes to network when mocks are disabled`() {
        givenRequest("https://svremya.su/api.php")

        val result = interceptor.intercept(chain)

        assertSame(realResponse, result)
        verify(exactly = 0) { provider.getWikiMock(any()) }
    }

    @Test
    fun `wiki url is served by wiki mock`() {
        MockConfig.IS_MOCK_ENABLED = true
        givenRequest("https://svremya.su/api.php?action=query")
        every { provider.getWikiMock(any()) } returns mockResponse

        assertSame(mockResponse, interceptor.intercept(chain))
    }

    @Test
    fun `qa urls are served by qa mock before generic wiki rule`() {
        MockConfig.IS_MOCK_ENABLED = true
        every { provider.getQaMock(any()) } returns mockResponse

        listOf(
            "https://svremya.su/reports/typo",
            "https://svremya.su/reports/question",
            "https://svremya.su/qa?since=0",
        ).forEach { url ->
            givenRequest(url)
            assertSame(url, mockResponse, interceptor.intercept(chain))
        }
        verify(exactly = 0) { provider.getWikiMock(any()) }
    }

    @Test
    fun `books and vk urls are served by their mocks`() {
        MockConfig.IS_MOCK_ENABLED = true
        every { provider.getBooksMock(any()) } returns mockResponse
        every { provider.getVkMock(any()) } returns mockResponse

        givenRequest("https://svremya.org/books.json")
        assertSame(mockResponse, interceptor.intercept(chain))
        verify(exactly = 1) { provider.getBooksMock(any()) }

        givenRequest("https://api.vk.com/method/wall.get")
        assertSame(mockResponse, interceptor.intercept(chain))
        verify(exactly = 1) { provider.getVkMock(any()) }
    }

    @Test
    fun `unknown url passes through even when mocks are enabled`() {
        MockConfig.IS_MOCK_ENABLED = true
        givenRequest("https://example.com/other")

        assertSame(realResponse, interceptor.intercept(chain))
    }

    @Test
    fun `FAIL_REQUESTS makes interceptor throw IOException`() {
        MockConfig.IS_MOCK_ENABLED = true
        MockConfig.FAIL_REQUESTS = true
        givenRequest("https://svremya.su/api.php")

        assertThrows(IOException::class.java) { interceptor.intercept(chain) }
    }
}
