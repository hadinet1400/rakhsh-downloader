package ir.rakhsh.dl

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import ir.rakhsh.dl.data.prefs.AppSettings
import ir.rakhsh.dl.data.prefs.ThemeMode
import ir.rakhsh.dl.ui.RakhshNavHost
import ir.rakhsh.dl.ui.theme.RakhshTheme
import ir.rakhsh.dl.util.extractFirstUrl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as RakhshApp).container

    /** Stops the same clipboard link from being offered twice in a row. */
    private var lastOfferedClip: String? = null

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

    /**
     * Android only lets the focused app read the clipboard, so this is the earliest safe point.
     * A link is offered once per copy; dismissing it does not nag on the next focus change.
     */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return

        lifecycleScope.launch {
            if (!container.settings.settings.first().clipboardPrompt) return@launch
            val clip = readClipboardLink() ?: return@launch
            if (clip == lastOfferedClip) return@launch
            lastOfferedClip = clip
            container.shareInbox.value = clip
        }
    }

    private fun readClipboardLink(): String? = runCatching {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        extractFirstUrl(text)
    }.getOrNull()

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
