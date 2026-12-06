package app.rakhsh.downloader.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.rakhsh.downloader.MainActivity
import app.rakhsh.downloader.R
import app.rakhsh.downloader.data.model.LiveProgress
import app.rakhsh.downloader.util.formatBytes
import app.rakhsh.downloader.util.formatSpeed
import java.util.Locale

class Notifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val system = context.getSystemService(NotificationManager::class.java) ?: return

        val progress = NotificationChannel(
            CHANNEL_PROGRESS,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }

        val done = NotificationChannel(
            CHANNEL_DONE,
            context.getString(R.string.notif_done_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_done_channel_desc)
        }

        system.createNotificationChannel(progress)
        system.createNotificationChannel(done)
    }

    fun buildProgress(
        activeCount: Int,
        totalDownloaded: Long,
        totalBytes: Long,
        speedBps: Long,
        title: String?,
        paused: Boolean,
        showProgress: Boolean = true,
    ): Notification {
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val pauseAll = PendingIntent.getService(
            context,
            1,
            Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_PAUSE_ALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val resumeAll = PendingIntent.getService(
            context,
            2,
            Intent(context, DownloadService::class.java).setAction(DownloadService.ACTION_RESUME_ALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val content = buildString {
            if (paused) {
                append(context.getString(R.string.notif_paused))
            } else if (!showProgress) {
                append(context.getString(R.string.status_downloading))
            } else {
                append(formatSpeed(speedBps))
                if (totalBytes > 0) {
                    append(" · ")
                    append(
                        String.format(
                            Locale.US,
                            "%d%%",
                            (totalDownloaded * 100 / totalBytes).coerceIn(0, 100),
                        ),
                    )
                }
            }
            if (activeCount > 1) {
                append(" · ")
                append(context.getString(R.string.notif_summary_title, activeCount))
            }
        }

        return NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_rakhsh)
            .setContentTitle(title ?: context.getString(R.string.app_name))
            .setContentText(content)
            .setContentIntent(openApp)
            .setOngoing(!paused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .apply {
                if (!paused && totalBytes > 0 && showProgress) {
                    setProgress(100, (totalDownloaded * 100 / totalBytes).toInt().coerceIn(0, 100), false)
                }
                if (paused) {
                    addAction(R.drawable.ic_stat_rakhsh, context.getString(R.string.action_resume_all), resumeAll)
                } else {
                    addAction(R.drawable.ic_stat_rakhsh, context.getString(R.string.action_pause_all), pauseAll)
                }
            }
            .build()
    }

    @SuppressLint("MissingPermission")
    fun notifyCompleted(fileName: String, size: Long, sound: Boolean, vibrate: Boolean) {
        if (!canNotify()) return
        val openApp = PendingIntent.getActivity(
            context,
            3,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_rakhsh)
            .setContentTitle(context.getString(R.string.notif_complete_title, fileName))
            .setContentText(formatBytes(size))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setSilent(!sound)
            .setVibrate(if (vibrate) longArrayOf(0, 180) else null)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        runCatching { manager.notify(fileName.hashCode(), notification) }
    }

    @SuppressLint("MissingPermission")
    fun update(notification: Notification) {
        if (!canNotify()) return
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    fun cancel() {
        runCatching { manager.cancel(NOTIFICATION_ID) }
    }

    fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val CHANNEL_PROGRESS = "progress"
        const val CHANNEL_DONE = "completed"
        const val NOTIFICATION_ID = 1001
    }
}
