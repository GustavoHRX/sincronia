package com.sincronia.app

import android.content.Intent
import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.sincronia.app.core.auth.AccountStore
import com.sincronia.app.data.demo.DemoPreferences
import com.sincronia.app.data.sync.SyncScheduler
import com.sincronia.app.navigation.SincroniaNavHost
import com.sincronia.app.ui.theme.SincronIATheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var demoPreferences: DemoPreferences
    @Inject lateinit var accountStore: AccountStore
    @Inject lateinit var settings: com.sincronia.app.data.settings.SettingsRepository

    /** Sprint 9: mode asked by the widget, handled by the NavHost (it also works with the app already open). */
    private val requestedMode = kotlinx.coroutines.flow.MutableStateFlow<com.sincronia.app.data.settings.AppMode?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openRequestedMode(intent)
        setContent {
            SincronIATheme {
                SincroniaNavHost(demoPreferences, accountStore, settings, requestedMode) { requestedMode.value = null }
            }
        }
        lifecycleScope.launch {
            if (demoPreferences.enabled.first() || accountStore.current() != null) {
                SyncScheduler.enqueue(this@MainActivity)
                SyncScheduler.schedulePeriodic(this@MainActivity, settings.current().syncIntervalMinutes.toLong())
                SyncScheduler.scheduleAlarmRefresh(this@MainActivity)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedMode(intent)
    }

    /** Sprint 9: the widget opens the app in Agenda or Hábitos; the mode is the same setting the top bar changes. */
    private fun openRequestedMode(intent: Intent?) {
        val mode = intent?.getStringExtra(EXTRA_OPEN_MODE)?.let { name ->
            com.sincronia.app.data.settings.AppMode.entries.firstOrNull { it.name == name }
        } ?: return
        intent.removeExtra(EXTRA_OPEN_MODE)
        requestedMode.value = mode
    }

    companion object {
        const val EXTRA_OPEN_MODE = "com.sincronia.app.OPEN_MODE"
    }
}
