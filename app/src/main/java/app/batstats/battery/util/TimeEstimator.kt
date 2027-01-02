package app.batstats.battery.util

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.BatteryManager
import app.batstats.R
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

    fun etaString(context: Context, sample: BatterySample?): String? {
        sample ?: return null
        val level = sample.levelPercent ?: return null
        // The sign of the current differs between vendors, so the direction comes from the status
        val currentMa = abs(((sample.currentNowUa ?: return null) / 1000.0).roundToInt())
        if (currentMa == 0) return null
        val cap = capacityFromCounterMah(sample, level) ?: 4000.0
        return if (sample.status == BatteryManager.BATTERY_STATUS_CHARGING) {
            val remMah = cap * (100 - level) / 100.0
            val hours = remMah / currentMa
            context.getString(R.string.eta_full, formatHours(context, hours))
        } else if (sample.plugged == 0) {
            val remMah = cap * (level) / 100.0
            val hours = remMah / currentMa
            context.getString(R.string.eta_empty, formatHours(context, hours))
        } else null
    }

    /** The charge counter holds the remaining charge, so counter / level gives the full capacity. */
    private fun capacityFromCounterMah(sample: BatterySample, level: Int): Double? {
        val counterUah = sample.chargeCounterUah ?: return null
        if (level < 10) return null // too coarse
        return (counterUah / 1000.0 / level * 100).takeIf { it in 1000.0..30_000.0 }
    }

    private fun formatHours(context: Context, h: Double): String {
        val m = (h * 60).roundToInt().coerceAtLeast(0)
        val hh = m / 60
        val mm = m % 60
        val format = MeasureFormat.getInstance(
            context.resources.configuration.locales[0],
            MeasureFormat.FormatWidth.NARROW
        )
        val minutes = Measure(mm, MeasureUnit.MINUTE)
        return if (hh > 0) format.formatMeasures(Measure(hh, MeasureUnit.HOUR), minutes)
        else format.formatMeasures(minutes)
    }
}