package su.sv.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.terrakok.modo.Modo
import com.github.terrakok.modo.Modo.rememberRootScreen
import com.github.terrakok.modo.RootScreen
import com.github.terrakok.modo.stack.StackNavModel
import dagger.hilt.android.AndroidEntryPoint
import su.sv.commonarchitecture.presentation.base.BaseActivity
import su.sv.commonui.theme.SVAPPTheme
import su.sv.commonui.ui.OneTimeEffect
import su.sv.main.bottomnav.BottomNavScreen
import su.sv.managers.theme.CustomColorsRepository
import su.sv.managers.theme.ThemeViewModel
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : BaseActivity() {
    @Inject
    lateinit var customColorsRepository: CustomColorsRepository

    private var rootScreen: RootScreen<*>? = null

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Результат не критичен: уведомления просто не будут показываться без разрешения.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val themeConfig by themeViewModel.themeConfig.collectAsStateWithLifecycle()

            // Загрузка кастомных цветов
            val customColors by customColorsRepository
                .getCustomColors(
                    themeConfig.themeMode.name,
                ).collectAsStateWithLifecycle(initialValue = null)

            // Пересоздание Activity при смене темы
            OneTimeEffect(themeViewModel.effect) {
                recreate()
            }

            SVAPPTheme(
                themeMode = themeConfig.themeMode,
                useDynamicColors = themeConfig.useDynamicColors,
                customColors = customColors,
            ) {
                val rootScreen =
                    rememberRootScreen {
                        AppStackScreen(
                            StackNavModel(
                                BottomNavScreen(),
                            ),
                        )
                    }
                this@MainActivity.rootScreen = rootScreen
                rootScreen.Content(modifier = Modifier.fillMaxSize())
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        Modo.save(outState, rootScreen)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            Modo.onRootScreenFinished(rootScreen)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
