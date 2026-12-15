package ir.rakhsh.dl.util

import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Reads a link out of the clipboard.
 *
 * Android 10 and later only let the focused app look at the clipboard, so callers must be
 * in the foreground; every read is guarded and returns null rather than throwing. The
 * clipboard is not a permission the app holds — it is only read when the user opens the
 * form or comes back to the app.
 */
object ClipboardLink {

    fun read(context: Context): String? = runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
        extractFirstUrl(text)
    }.getOrNull()

    /** When the current clip was placed, in millis; null when the system cannot say. */
    fun copiedAt(context: Context): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return runCatching {
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                ?.primaryClipDescription
                ?.timestamp
        }.getOrNull()
    }

    /**
     * Calls [onLink] whenever the clipboard changes while the listener is registered.
     * Returns a function that removes it again; safe to call more than once.
     */
    fun observe(context: Context, onLink: (String) -> Unit): () -> Unit {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return {}
        val main = Handler(Looper.getMainLooper())
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            val link = read(context) ?: return@OnPrimaryClipChangedListener
            main.post { onLink(link) }
        }
        manager.addPrimaryClipChangedListener(listener)
        return {
            runCatching { manager.removePrimaryClipChangedListener(listener) }
            Unit
        }
    }
}
