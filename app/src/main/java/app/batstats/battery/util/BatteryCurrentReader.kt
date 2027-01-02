package app.batstats.battery.util

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import androidx.core.content.edit

/** Single source of the battery current, always in microamps whatever unit the device reports. */
class BatteryCurrentReader(context: Context) {
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val prefs = context.getSharedPreferences("battery_current", Context.MODE_PRIVATE)
    private val detector = CurrentUnitDetector(prefs.getBoolean(KEY_MILLIAMPS, false))

    @Synchronized
    fun readMicroamps(): Long {
        var raw = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // Some devices report average instead of instantaneous
        if (raw == 0L || raw == Long.MIN_VALUE) {
            raw = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        }
        if (raw == Long.MIN_VALUE) return 0L

        val before = detector.isMilliamps
        detector.onReading(
            raw = raw,
            chargeCounterUah = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            timeMs = SystemClock.elapsedRealtime()
        )
        if (detector.isMilliamps != before) {
            prefs.edit { putBoolean(KEY_MILLIAMPS, detector.isMilliamps) }
        }
        return detector.toMicroamps(raw)
    }

    private companion object {
        const val KEY_MILLIAMPS = "reports_milliamps"
    }
}
