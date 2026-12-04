package su.sv.commonarchitecture.mock

import su.sv.commonarchitecture.BuildConfig
import su.sv.commonarchitecture.mock.MockConfig.isMockAllowed

/**
 * Конфигурация мок-режима для сетевых запросов.
 *
 * Измените IS_MOCK_ENABLED на true для работы без интернета.
 * Моки позволяют разрабатывать и тестировать приложение offline.
 *
 * **Защита от утечки в релиз:** моки автоматически отключаются в release-сборках
 * через проверку [isMockAllowed]. Даже если IS_MOCK_ENABLED = true,
 * в release-сборке моки работать не будут.
 *
 * @since 2026-06-24
 */
object MockConfig {
    /**
     * Флаг включения мок-режима.
     * true = используются мок-данные, сетевые запросы не выполняются
     * false = выполняются реальные сетевые запросы
     *
     * **Действует только в debug-сборках.** В release-сборках моки
     * принудительно отключены независимо от значения этого флага.
     *
     * Изменяемый, чтобы instrumented-тесты могли включить моки на время
     * прогона (см. `MockApiRule` в app androidTest) и не зависеть от сети.
     */
    @Volatile
    var IS_MOCK_ENABLED = false

    /**
     * Искусственная задержка мок-ответов в миллисекундах.
     * Позволяет UI-тестам поймать состояние загрузки.
     */
    @Volatile
    var MOCK_DELAY_MS = 0L

    /**
     * Если true, мок-перехватчик бросает [java.io.IOException] вместо ответа.
     * Позволяет UI-тестам детерминированно проверять состояние ошибки.
     */
    @Volatile
    var FAIL_REQUESTS = false

    /** Сбрасывает тестовые настройки моков в значения по умолчанию. */
    fun resetForTests() {
        IS_MOCK_ENABLED = false
        MOCK_DELAY_MS = 0L
        FAIL_REQUESTS = false
    }

    /**
     * Проверяет, разрешены ли моки в текущей сборке.
     *
     * Моки разрешены только в debug-сборках (BuildConfig.DEBUG = true).
     * В release-сборках моки принудительно отключены.
     *
     * @return true если моки разрешены (debug-сборка), false для release
     */
    fun isMockAllowed(): Boolean = BuildConfig.DEBUG
}
