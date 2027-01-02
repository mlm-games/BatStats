package app.batstats.battery.util

import android.os.BatteryManager
import app.batstats.battery.BatteryGraph
import app.batstats.battery.data.db.BatterySample
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt

object TimeEstimator {
    suspend fun capacityGuessMah(): Int {
        val list = BatteryGraph.db.sessionDao().sessionsPaged(1000, 0).first()
        val best = list.mapNotNull { it.estCapacityMah }.maxOrNull()
        return best ?: 4000 // sensible default
    }

    fun etaString(sample: BatterySample?): String? {
        sample ?: return null
        val level = sample.levelPercent ?: return null
        // The sign of the current differs between vendors, so the direction comes from the status
        val currentMa = abs(((sample.currentNowUa ?: return null) / 1000.0).roundToInt())
        if (currentMa == 0) return null
        val cap = capacityFromCounterMah(sample, level) ?: 4000.0
        return if (sample.status == BatteryManager.BATTERY_STATUS_CHARGING) {
            val remMah = cap * (100 - level) / 100.0
            val hours = remMah / currentMa
            "Est. full in ${formatHours(hours)}"
        } else if (sample.plugged == 0) {
            val remMah = cap * (level) / 100.0
            val hours = remMah / currentMa
            "Est. empty in ${formatHours(hours)}"
        } else null
    }

    /** The charge counter holds the remaining charge, so counter / level gives the full capacity. */
    private fun capacityFromCounterMah(sample: BatterySample, level: Int): Double? {
        val counterUah = sample.chargeCounterUah ?: return null
        if (level < 10) return null // too coarse
        return (counterUah / 1000.0 / level * 100).takeIf { it in 1000.0..30_000.0 }
    }

    private fun formatHours(h: Double): String {
        val m = (h * 60).roundToInt().coerceAtLeast(0)
        val hh = m / 60
        val mm = m % 60
        return if (hh > 0) "${hh}h ${mm}m" else "${mm}m"
    }
}