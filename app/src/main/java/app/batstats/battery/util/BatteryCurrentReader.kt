package app.batstats.battery.util

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import androidx.core.content.edit
import app.batstats.settings.AppSettings
import app.batstats.settings.CURRENT_MULTIPLIERS
import app.batstats.settings.CurrentUnit
import app.batstats.settings.currentMultiplier
import app.batstats.settings.currentUnit
import io.github.mlmgames.settings.core.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Single source of the battery current, always in microamps whatever unit the device reports. */
class BatteryCurrentReader(
    context: Context,
    settingsRepository: SettingsRepository<AppSettings>,
    scope: CoroutineScope
) {
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val prefs = context.getSharedPreferences("battery_current", Context.MODE_PRIVATE)
    private val detector = CurrentUnitDetector(prefs.getBoolean(KEY_MILLIAMPS, false))

    @Volatile private var unit = CurrentUnit.AUTO
    @Volatile private var multiplier = 1.0

    private val _suggestedMultiplierIndex = MutableStateFlow(
        prefs.getInt(KEY_SUGGESTION, -1).takeIf { it in CURRENT_MULTIPLIERS.indices }
    )

    /** Index into [CURRENT_MULTIPLIERS] that matches the charge counter, or null if unknown. */
    val suggestedMultiplierIndex: StateFlow<Int?> = _suggestedMultiplierIndex.asStateFlow()

    init {
        scope.launch {
            settingsRepository.flow.collect {
                unit = it.currentUnit
                multiplier = it.currentMultiplier
            }
        }
    }

    @Synchronized
    fun readMicroamps(): Long {
        var raw = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // Some devices report average instead of instantaneous
        if (raw == 0L || raw == Long.MIN_VALUE) {
            raw = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        }
        if (raw == Long.MIN_VALUE) return 0L

        detect(raw)

        val microamps = when (unit) {
            CurrentUnit.AUTO -> detector.toMicroamps(raw)
            CurrentUnit.MICROAMPS -> raw
            CurrentUnit.MILLIAMPS -> raw * 1000
        }
        return (microamps * multiplier).toLong()
    }

    private fun detect(raw: Long) {
        val unitBefore = detector.isMilliamps
        val factorBefore = detector.measuredFactor
        detector.onReading(
            raw = raw,
            chargeCounterUah = batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            timeMs = SystemClock.elapsedRealtime()
        )
        if (detector.isMilliamps != unitBefore) {
            prefs.edit { putBoolean(KEY_MILLIAMPS, detector.isMilliamps) }
        }
        val factor = detector.measuredFactor
        if (factor != null && factor != factorBefore) {
            // Within 25 % of an offered multiplier, otherwise there is nothing sensible to suggest
            val index = CURRENT_MULTIPLIERS.indexOfFirst { factor / it in 0.8..1.25 }
            _suggestedMultiplierIndex.value = index.takeIf { it >= 0 }
            prefs.edit { putInt(KEY_SUGGESTION, index) }
        }
    }

    private companion object {
        const val KEY_MILLIAMPS = "reports_milliamps"
        const val KEY_SUGGESTION = "suggested_multiplier_index"
    }
}
