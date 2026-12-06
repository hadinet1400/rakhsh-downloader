package ir.rakhsh.dl.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * Pure time-window logic, kept out of the manager so it can be reasoned about (and tested)
 * without a clock or a phone.
 */
object SchedulePolicy {

    /** @return true when [hour] falls inside the window, wrapping across midnight if needed. */
    fun isWithinWindow(startHour: Int, endHour: Int, hour: Int): Boolean {
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        return when {
            start == end -> true
            start < end -> hour in start until end
            // e.g. 22:00 -> 06:00
            else -> hour >= start || hour < end
        }
    }
}

class PowerState(private val context: Context) {

    /** @return true when the phone is plugged in, either charging or full. */
    fun isCharging(): Boolean = runCatching {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return false
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }.getOrDefault(false)
}
