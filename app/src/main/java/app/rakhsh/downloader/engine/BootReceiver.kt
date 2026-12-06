package app.rakhsh.downloader.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.rakhsh.downloader.RakhshApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                val app = context.applicationContext as? RakhshApp ?: return
                app.container.manager.restore()
            }
        }
    }
}
