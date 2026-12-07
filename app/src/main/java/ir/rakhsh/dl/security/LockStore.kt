package ir.rakhsh.dl.security

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the lock needs to know, kept small so a snapshot can be read in one go. */
data class LockSettings(
    val lockEnabled: Boolean = false,
    val hasPin: Boolean = false,
    val biometric: Boolean = false,
    val autoLockMs: Long = 0L,
    val hidePreview: Boolean = false,
    /** Keep file names out of notifications while the lock is armed. */
    val hideNames: Boolean = false,
)

/**
 * The PIN and its switches live in plain SharedPreferences instead of DataStore because the
 * activity needs them synchronously before the first frame; a small file is plenty.
 */
class LockStore(context: Context) {

    private val prefs = context.getSharedPreferences("rakhsh_lock", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<LockSettings> = _state.asStateFlow()

    val settings: LockSettings get() = _state.value

    fun hasPin(): Boolean = prefs.getString(KEY_HASH, null) != null

    /** Stores a fresh salt and digest; any old PIN stops working immediately. */
    fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        prefs.edit()
            .putString(KEY_SALT, salt)
            .putString(KEY_HASH, PinHasher.hash(pin, salt))
            .putInt(KEY_ATTEMPTS, 0)
            .putLong(KEY_UNTIL, 0L)
            .apply()
        refresh()
    }

    /** Removes the PIN; the lock cannot stay armed without one. */
    fun clearPin() {
        prefs.edit()
            .remove(KEY_SALT)
            .remove(KEY_HASH)
            .putBoolean(KEY_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC, false)
            .apply()
        refresh()
    }

    fun verify(pin: String): PinCheck {
        val salt = prefs.getString(KEY_SALT, null) ?: return PinCheck.Wrong(0)
        val hash = prefs.getString(KEY_HASH, null) ?: return PinCheck.Wrong(0)

        val until = prefs.getLong(KEY_UNTIL, 0L)
        val now = System.currentTimeMillis()
        if (until > now) return PinCheck.CoolDown((until - now) / 1000 + 1)

        if (PinHasher.verify(pin, salt, hash)) {
            prefs.edit().putInt(KEY_ATTEMPTS, 0).putLong(KEY_UNTIL, 0L).apply()
            return PinCheck.Correct
        }

        val attempts = (prefs.getInt(KEY_ATTEMPTS, 0) + 1).coerceAtMost(MAX_ATTEMPTS)
        if (attempts >= MAX_ATTEMPTS) {
            val waitUntil = now + COOLDOWN_MS
            prefs.edit().putInt(KEY_ATTEMPTS, 0).putLong(KEY_UNTIL, waitUntil).apply()
            return PinCheck.CoolDown(COOLDOWN_MS / 1000)
        }
        prefs.edit().putInt(KEY_ATTEMPTS, attempts).apply()
        return PinCheck.Wrong(MAX_ATTEMPTS - attempts)
    }

    fun setLockEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, value && hasPin()).apply()
        refresh()
    }

    fun setBiometric(value: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, value).apply()
        refresh()
    }

    fun setAutoLockMs(value: Long) {
        prefs.edit().putLong(KEY_AUTO_LOCK, value).apply()
        refresh()
    }

    fun setHidePreview(value: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_PREVIEW, value).apply()
        refresh()
    }

    fun setHideNames(value: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_NAMES, value).apply()
        refresh()
    }

    private fun read(): LockSettings = LockSettings(
        lockEnabled = prefs.getBoolean(KEY_ENABLED, false) && hasPin(),
        hasPin = hasPin(),
        biometric = prefs.getBoolean(KEY_BIOMETRIC, false),
        autoLockMs = prefs.getLong(KEY_AUTO_LOCK, 60_000L),
        hidePreview = prefs.getBoolean(KEY_HIDE_PREVIEW, false),
        hideNames = prefs.getBoolean(KEY_HIDE_NAMES, false),
    )

    private fun refresh() {
        _state.value = read()
    }

    private companion object {
        const val KEY_SALT = "pin_salt"
        const val KEY_HASH = "pin_hash"
        const val KEY_ENABLED = "lock_enabled"
        const val KEY_BIOMETRIC = "biometric"
        const val KEY_AUTO_LOCK = "auto_lock_ms"
        const val KEY_HIDE_PREVIEW = "hide_preview"
        const val KEY_HIDE_NAMES = "hide_names"
        const val KEY_ATTEMPTS = "failed_attempts"
        const val KEY_UNTIL = "locked_until"

        const val MAX_ATTEMPTS = 5
        const val COOLDOWN_MS = 30_000L
    }
}
