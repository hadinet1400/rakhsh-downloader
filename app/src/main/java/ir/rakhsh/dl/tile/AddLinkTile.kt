package ir.rakhsh.dl.tile

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import ir.rakhsh.dl.MainActivity
import ir.rakhsh.dl.R
import ir.rakhsh.dl.RakhshApp
import ir.rakhsh.dl.data.model.DownloadRequest
import ir.rakhsh.dl.util.extractFirstUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * One tap from the notification shade: a link in the clipboard goes straight into the queue.
 *
 * Tiles cannot show a dialog, so a missing link opens the app at the add sheet instead.
 */
class AddLinkTile : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile_label)
            icon = Icon.createWithResource(this@AddLinkTile, R.drawable.ic_stat_rakhsh)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val link = readClipboardLink()

        if (link == null) {
            openApp()
            return
        }

        val container = (application as RakhshApp).container
        scope.launch {
            runCatching { container.manager.enqueue(DownloadRequest(url = link)) }
        }

        qsTile?.apply {
            state = Tile.STATE_ACTIVE
            // Subtitle only exists from Android 10; older versions just keep the label.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = getString(R.string.tile_queued)
            }
            updateTile()
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = android.net.Uri.parse("rakhsh://add")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivityAndCollapse(
            android.app.PendingIntent.getActivity(
                this,
                0,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    private fun readClipboardLink(): String? = runCatching {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        extractFirstUrl(text)
    }.getOrNull()
}
