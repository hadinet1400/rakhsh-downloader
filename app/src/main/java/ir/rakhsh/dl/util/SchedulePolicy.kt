package ir.rakhsh.dl.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat

/**
 * Pure rule for the two per-download waits, kept out of the manager so it is easy to test.
 */
object WaitPolicy {

    /** @return true when the download may move right now. */
    fun ready(
        wifiOnly: Boolean,
        chargeOnly: Boolean,
        unmetered: Boolean,
        charging: Boolean,
    ): Boolean = (!wifiOnly || unmetered) && (!chargeOnly || charging)
}

/**
 * Pure time-window logic, kept out of the manager so it can be reasoned about (and tested)
 * without a clock or a phone.
 */
object SchedulePolicy {

    /**
     * @return true when the window is open on [dayOfWeek].
     *
     * A window such as 22:00–06:00 is one night, not two: the hours after midnight belong to
     * the day the window started. So on a night that only runs on Friday, 02:00 Saturday must
     * still be allowed — which is why the day is checked with the "previous day" in mind when
     * the hour is earlier than the end.
     */
    fun isDayAllowed(
        days: Set<Int>,
        startHour: Int,
        endHour: Int,
        dayOfWeek: Int,
        hour: Int,
    ): Boolean {
        if (days.isEmpty() || days.size == 7) return true
        val wraps = startHour != endHour && startHour > endHour
        val effectiveDay = if (wraps && hour < endHour) {
            if (dayOfWeek == 1) 7 else dayOfWeek - 1
        } else {
            dayOfWeek
        }
        return effectiveDay in days
    }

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

/**
 * Calls back as soon as the charger is plugged or unplugged, so a "charging only" download
 * starts (or stops) right away instead of waiting for the next minute's queue sweep.
 */
class PowerMonitor(context: Context, private val onChange: () -> Unit) {

    private val appContext = context.applicationContext
    private var receiver: BroadcastReceiver? = null

    fun start() {
        if (receiver != null) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        val created = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = onChange()
        }
        val registered = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                created,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.isSuccess
        if (registered) receiver = created
    }
}
