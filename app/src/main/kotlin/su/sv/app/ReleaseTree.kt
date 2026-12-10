package su.sv.app

import android.util.Log
import timber.log.Timber

/**
 * Timber-дерево для release-сборок.
 *
 * DebugTree в release не сажается: отладочные логи (VERBOSE/DEBUG/INFO) не должны
 * попадать в Logcat релизного APK — это утечка данных и лишний шум, здесь они
 * отбрасываются. Уровни WARN/ERROR сохранены — это диагностика ошибок, а не
 * отладочные данные. Крэши отдельно ловит Tracer через свой UncaughtExceptionHandler,
 * поэтому дублировать их сюда не нужно.
 */
class ReleaseTree : Timber.Tree() {
    override fun log(
        priority: Int,
        tag: String?,
        message: String,
        t: Throwable?,
    ) {
        if (priority < Log.WARN) return
        Log.println(priority, tag ?: DEFAULT_TAG, message)
    }

    private companion object {
        private const val DEFAULT_TAG = "App"
    }
}
