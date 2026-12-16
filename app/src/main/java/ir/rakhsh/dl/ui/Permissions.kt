package ir.rakhsh.dl.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** Finds the Activity behind a Compose LocalContext, unwrapping ContextWrappers. */
fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** True when the app may post notifications on this Android version. */
fun Context.notificationsAllowed(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

/**
 * True while the system would still show the permission prompt. After a permanent denial
 * (or "don't ask again") this turns false and the only route left is the settings page.
 */
fun Context.canAskNotificationPermission(): Boolean {
    val activity = findActivity() ?: return false
    return ActivityCompat.shouldShowRequestPermissionRationale(
        activity,
        Manifest.permission.POST_NOTIFICATIONS,
    )
}

/**
 * Opens the system page where notifications for this app can be switched on. Uses the
 * per-app notification page where it exists (Android 8+) and app details before that.
 */
fun Context.openNotificationSettings() {
    val details = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    )
    val notificationPage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        details
    }
    val opened = runCatching {
        startActivity(notificationPage.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (!opened) {
        runCatching { startActivity(details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
