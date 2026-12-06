package app.rakhsh.downloader.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val maxConcurrent: Int = 2,
    val connectionsPerDownload: Int = 8,
    val wifiOnly: Boolean = false,
    val speedLimitKbps: Int = 0,
    val smartSplit: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val amoled: Boolean = false,
    val notifyProgress: Boolean = true,
    val vibrate: Boolean = true,
    val sound: Boolean = true,
    val clipboardPrompt: Boolean = true,
    val notificationAsked: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "rakhsh_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val CONNECTIONS = intPreferencesKey("connections")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val SPEED_LIMIT = intPreferencesKey("speed_limit_kbps")
        val SMART_SPLIT = booleanPreferencesKey("smart_split")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED = booleanPreferencesKey("amoled")
        val NOTIFY = booleanPreferencesKey("notify_progress")
        val VIBRATE = booleanPreferencesKey("vibrate")
        val SOUND = booleanPreferencesKey("sound")
        val CLIPBOARD = booleanPreferencesKey("clipboard_prompt")
        val NOTIF_ASKED = booleanPreferencesKey("notification_asked")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { p ->
        AppSettings(
            maxConcurrent = p[Keys.MAX_CONCURRENT] ?: 2,
            connectionsPerDownload = p[Keys.CONNECTIONS] ?: 8,
            wifiOnly = p[Keys.WIFI_ONLY] ?: false,
            speedLimitKbps = p[Keys.SPEED_LIMIT] ?: 0,
            smartSplit = p[Keys.SMART_SPLIT] ?: true,
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
            amoled = p[Keys.AMOLED] ?: false,
            notifyProgress = p[Keys.NOTIFY] ?: true,
            vibrate = p[Keys.VIBRATE] ?: true,
            sound = p[Keys.SOUND] ?: true,
            clipboardPrompt = p[Keys.CLIPBOARD] ?: true,
            notificationAsked = p[Keys.NOTIF_ASKED] ?: false,
        )
    }

    suspend fun setMaxConcurrent(value: Int) = edit { it[Keys.MAX_CONCURRENT] = value.coerceIn(1, 5) }

    suspend fun setConnections(value: Int) = edit { it[Keys.CONNECTIONS] = value.coerceIn(1, 32) }

    suspend fun setWifiOnly(value: Boolean) = edit { it[Keys.WIFI_ONLY] = value }

    suspend fun setSpeedLimitKbps(value: Int) = edit { it[Keys.SPEED_LIMIT] = value.coerceIn(0, 50_000) }

    suspend fun setSmartSplit(value: Boolean) = edit { it[Keys.SMART_SPLIT] = value }

    suspend fun setThemeMode(value: ThemeMode) = edit { it[Keys.THEME] = value.name }

    suspend fun setDynamicColor(value: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = value }

    suspend fun setAmoled(value: Boolean) = edit { it[Keys.AMOLED] = value }

    suspend fun setNotifyProgress(value: Boolean) = edit { it[Keys.NOTIFY] = value }

    suspend fun setVibrate(value: Boolean) = edit { it[Keys.VIBRATE] = value }

    suspend fun setSound(value: Boolean) = edit { it[Keys.SOUND] = value }

    suspend fun setClipboardPrompt(value: Boolean) = edit { it[Keys.CLIPBOARD] = value }

    suspend fun setNotificationAsked(value: Boolean) = edit { it[Keys.NOTIF_ASKED] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
