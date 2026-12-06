package ir.rakhsh.dl

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.rakhsh.dl.data.prefs.AppSettings
import ir.rakhsh.dl.data.prefs.ThemeMode
import ir.rakhsh.dl.ui.RakhshNavHost
import ir.rakhsh.dl.ui.theme.RakhshTheme
import ir.rakhsh.dl.util.extractFirstUrl

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as RakhshApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val settings by container.settings.settings
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            val darkTheme = when (settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            RakhshTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor,
                amoled = settings.amoled,
                accent = settings.accent,
            ) {
                RakhshNavHost(container = container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
                extractFirstUrl(shared)?.let { container.shareInbox.value = it }
            }

            Intent.ACTION_VIEW -> {
                val data = intent.dataString ?: return
                if (data.startsWith("rakhsh://add")) {
                    container.shareInbox.value = ""
                } else {
                    extractFirstUrl(data)?.let { container.shareInbox.value = it }
                }
            }
        }
    }
}
