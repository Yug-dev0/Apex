package dev.apex.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.tracing.trace
import dagger.hilt.android.AndroidEntryPoint
import dev.apex.app.navigation.ApexApp
import dev.apex.app.navigation.DeepLinks
import dev.apex.app.navigation.Navigator
import dev.apex.app.navigation.StartRouter
import dev.apex.app.navigation.routeFor
import dev.apex.background.OpenTargets
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.engine.ApexEngine
import dev.apex.engine.DeviceReset
import dev.apex.feature.onboarding.AppGateResolver
import dev.apex.feature.settings.AppLanguage
import dev.apex.feature.settings.AppLockGate
import dev.apex.feature.settings.AppLockState
import dev.apex.feature.settings.LocalSettings
import dev.apex.feature.settings.darkThemeFor
import dev.apex.feature.settings.di.SettingsEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var engine: ApexEngine

    @Inject lateinit var gate: AppGateResolver

    @Inject lateinit var deviceReset: DeviceReset

    @Inject lateinit var localSettings: LocalSettings

    @Inject lateinit var appLock: AppLockState

    private var resetFailed by mutableStateOf(false)

    private lateinit var navigator: Navigator
    private lateinit var startRouter: StartRouter

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(EngineUiHolder(engine))
        // First frame from the cached gate (never a spinner); the engine's answer corrects it below.
        navigator = Navigator(StartRouter.initialStack(gate.cached()))
        startRouter = StartRouter(navigator)
        if (savedInstanceState == null) {
            handleLink(intent)
            handleOpenTarget(intent)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { gate.updates().collect(startRouter::apply) }
        }
        trace("apex.app.setContent") {
            setContent {
                val state by engine.state.collectAsStateWithLifecycle()
                val nav = remember { navigator }
                val prefs by localSettings.prefs.collectAsStateWithLifecycle(localSettings.current())
                // Tema (Automático/Claro/Oscuro) and the app lock gate (agent 41, feature/settings).
                ApexTheme(darkTheme = darkThemeFor(prefs.theme)) {
                    AppLockGate(localSettings, appLock) {
                        ApexApp(
                            navigator = nav,
                            engineState = state,
                            onExit = ::finish,
                            onResetDevice = ::resetDevice,
                            resetFailed = resetFailed
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
        handleOpenTarget(intent)
    }

    /** In-app language on Android 12 and older (13+ uses the system per-app language). */
    override fun attachBaseContext(newBase: Context) {
        val language = runCatching { SettingsEntryPoint.get(newBase).localSettings().current().language }.getOrDefault("")
        super.attachBaseContext(AppLanguage.wrap(newBase, language))
    }

    /** Notification taps, launcher shortcuts (Buscar, Añadir dispositivo) and the Quick Settings tile's long-press. */
    private fun handleOpenTarget(intent: Intent?) {
        OpenTargets.from(intent)?.let { navigator.navigate(routeFor(it)) }
    }

    /** SEC-11: wipe the unreadable local state, then start over in a fresh process (onboarding: link or recover). */
    private fun resetDevice() {
        engine.resetAfterKeyLoss(wipe = deviceReset::wipe) { result ->
            runOnUiThread {
                if (result.isFailure) {
                    resetFailed = true
                } else {
                    startActivity(Intent.makeRestartActivityTask(ComponentName(this, MainActivity::class.java)))
                    Runtime.getRuntime().exit(0)
                }
            }
        }
    }

    /** Links come from any app or page: a bad one is ignored, never a crash (SEC-05). */
    private fun handleLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        // The manifest's App Link host (release builds check it matches -PapexSiteUrl, SEC-10).
        val route = runCatching { DeepLinks.parse(intent.dataString, BuildConfig.SITE_HOST.ifEmpty { null }) }.getOrNull() ?: return
        navigator.navigate(route)
    }
}
