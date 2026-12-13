package su.sv.commonarchitecture.mock

import okhttp3.Interceptor
import okhttp3.Response
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OkHttp Interceptor для перехвата сетевых запросов и возврата мок-данных.
 *
 * Когда MockConfig.IS_MOCK_ENABLED = true:
 * - Перехватывает запросы к API
 * - Возвращает мок-ответы из MockDataProvider
 * - Сетевые запросы не выполняются
 *
 * Когда MockConfig.IS_MOCK_ENABLED = false:
 * - Пропускает запросы к реальному серверу
 *
 * @since 2026-06-24
 */
@Singleton
class MockInterceptor @Inject constructor(
    private val mockDataProvider: MockDataProvider
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        // В release-сборке моки принудительно отключены
        if (!MockConfig.isMockAllowed() || !MockConfig.IS_MOCK_ENABLED) {
            return chain.proceed(chain.request())
        }

        val request = chain.request()
        val url = request.url.toString()

        if (MockConfig.MOCK_DELAY_MS > 0) {
            Thread.sleep(MockConfig.MOCK_DELAY_MS)
        }

        if (MockConfig.FAIL_REQUESTS) {
            Timber.i("MockInterceptor: Simulating network failure for $url")
            throw IOException("Mock network failure")
        }

        Timber.d("MockInterceptor: Intercepting request to $url")

        return when {
            // Qa API (svremya.su/reports/*, svremya.su/qa) — проверяется раньше общего Wiki-правила,
            // так как оба API живут на одном хосте
            url.contains("/reports/typo") || url.contains("/reports/question") || url.contains("/qa?") -> {
                Timber.i("MockInterceptor: Serving Qa mock for $url")
                mockDataProvider.getQaMock(request)
            }

            // Quiz API (svremya.su, apprefix=Quiz / page=Quiz) — проверяется раньше общего Wiki-правила,
            // так как квиз-страницы живут на том же хосте
            url.contains("apprefix=Quiz") || url.contains("page=Quiz") -> {
                Timber.i("MockInterceptor: Serving Quiz mock for $url")
                mockDataProvider.getQuizMock(request)
            }

            // Wiki API (svremya.su)
            url.contains("svremya.su") -> {
                Timber.i("MockInterceptor: Serving Wiki mock for $url")
                mockDataProvider.getWikiMock(request)
            }

            // Books API (svremya.org)
            url.contains("svremya.org") -> {
                Timber.i("MockInterceptor: Serving Books mock for $url")
                mockDataProvider.getBooksMock(request)
            }

            // VK API (api.vk.com)
            url.contains("api.vk.com") -> {
                Timber.i("MockInterceptor: Serving VK mock for $url")
                mockDataProvider.getVkMock(request)
            }

            // Неизвестный URL — пропускаем запрос
            else -> {
                Timber.w("MockInterceptor: Unknown URL, passing through: $url")
                chain.proceed(request)
            }
        }
    }
}
