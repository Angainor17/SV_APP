package su.sv.app.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.jakewharton.threetenabp.AndroidThreeTen
import org.junit.rules.ExternalResource
import su.sv.commonarchitecture.mock.MockConfig

/**
 * Включает мок-ответы API на время UI-теста и выключает их после.
 *
 * Моки перехватывают запросы к Wiki (svremya.su), Books (svremya.org),
 * VK (api.vk.com) и Qa, поэтому тесты не зависят от сети и данных продакшена.
 * Правило должно идти до compose-правила: Activity стартует сразу при создании
 * правила и делает первые запросы.
 *
 * В release-сборке моки отключены принудительно (`MockConfig.isMockAllowed()`),
 * поэтому правило безопасно и не может «протечь» в прод.
 *
 * @param delayMs искусственная задержка мок-ответов — чтобы поймать состояние загрузки.
 * @param failRequests мок-перехватчик бросает `IOException` — чтобы проверить состояние ошибки.
 */
class MockApiRule(
    private val delayMs: Long = 0L,
    private val failRequests: Boolean = false,
) : ExternalResource() {
    override fun before() {
        // В тестах приложение — HiltTestApplication, поэтому SvApp.onCreate с
        // AndroidThreeTen.init не выполняется. Без данных о часовых поясах
        // threetenabp падает при форматировании дат (например, в новостях).
        AndroidThreeTen.init(InstrumentationRegistry.getInstrumentation().targetContext)

        MockConfig.IS_MOCK_ENABLED = true
        MockConfig.MOCK_DELAY_MS = delayMs
        MockConfig.FAIL_REQUESTS = failRequests
    }

    override fun after() {
        MockConfig.resetForTests()
    }
}
