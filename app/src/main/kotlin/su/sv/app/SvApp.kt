package su.sv.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.jakewharton.threetenabp.AndroidThreeTen
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toOkioPath
import ru.ok.tracer.HasTracerConfiguration
import ru.ok.tracer.TracerConfiguration
import ru.ok.tracer.crash.report.CrashFreeConfiguration
import ru.ok.tracer.crash.report.CrashReportConfiguration
import ru.ok.tracer.disk.usage.DiskUsageConfiguration
import ru.ok.tracer.heap.dumps.HeapDumpConfiguration
import ru.rustore.sdk.pushclient.RuStorePushClient
import su.sv.app.push.PushListenerService
import su.sv.app.push.PushLogger
import su.sv.featureflags.FeatureFlags
import timber.log.Timber

@HiltAndroidApp
class SvApp :
    Application(),
    SingletonImageLoader.Factory,
    HasTracerConfiguration {
    override fun onCreate() {
        super.onCreate()

        // Инициализация ThreeTenABP
        AndroidThreeTen.init(this)

        // Инициализация логирования: DebugTree — только в debug-сборках,
        // в release сажаем ReleaseTree, чтобы отладочные логи не попадали в Logcat.
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        } else {
            Timber.plant(ReleaseTree())
        }

        // Инициализация RuStore push-уведомлений
        initPush()

        // Инициализация RuStore Remote Config (фичефлаги)
        initFeatureFlags()
    }

    private fun initFeatureFlags() {
        FeatureFlags.init(
            context = this,
            appId = BuildConfig.RUSTORE_REMOTE_CONFIG_APP_ID,
            appVersion = BuildConfig.VERSION_NAME,
            isDebug = BuildConfig.DEBUG,
        )
    }

    private fun initPush() {
        val projectId = BuildConfig.RUSTORE_PUSH_PROJECT_ID
        if (projectId.isBlank()) return

        PushListenerService.createNotificationChannels(this)
        RuStorePushClient.init(
            application = this,
            projectId = projectId,
            logger = PushLogger("RuStorePush"),
        )
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(context, 0.25) // 25% of available memory
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(50L * 1024 * 1024) // 50 MB for book covers
                    .build()
            }.build()

    override val tracerConfiguration: List<TracerConfiguration>
        get() =
            listOf(
                CrashReportConfiguration.build {
                    // опции сборщика крэшей
                },
                CrashFreeConfiguration.build {
                    // опции подсчета crash free
                    setEnabled(true)
                },
                HeapDumpConfiguration.build {
                    // опции сборщика хипдампов при ООМ
                },
                DiskUsageConfiguration.build {
                /* Опции анализатора дискового пространства
                setProbability - вероятность(1/n) того, что раз в день у этого юзера в фоне будет произведена проверка
                    использования дискового места. По умолчанию 0, что равноценно включению плагина
                setInterestingSize — лимит занимаемого места, при превышении которого сдк будет сигнализировать
                    о проблеме и отправлять отчет в Tracer. Измеряется в байтах. По умолчанию 10Gb
                setExcludePath — пути с заранее известными большими файлами которые должны быть исключены из проверки.
                    Принимает только пути сформированные через GlobalDirs
                 */
                },
            )
}
