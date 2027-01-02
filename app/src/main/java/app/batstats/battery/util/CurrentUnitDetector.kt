package app.batstats.battery.util

import kotlin.math.abs

/**
 * Works out whether a device reports battery current in microamps, as Android specifies, or in
 * milliamps, as some vendors (e.g. OnePlus) do.
 *
 * The reported current is integrated over time and compared with the change of the charge counter,
 * which is in microamp-hours. The two candidate units are a factor of 1000 apart, so sparse
 * sampling or a dual-cell factor of two cannot change the outcome.
 *
 * Once the unit is known, the same comparison over a longer period gives [measuredFactor], the
 * remaining error of the reported current.
 */
class CurrentUnitDetector(initialMilliamps: Boolean = false) {
    var isMilliamps: Boolean = initialMilliamps
        private set

    /**
     * Charge counter change divided by reported charge, or null until enough was measured. The median
     * of several measurements, because the counter can jump, e.g. when charging reaches 100 %.
     */
    var measuredFactor: Double? = null
        private set

    private val recentFactors = ArrayDeque<Double>()
    private var totalUah = 0.0
    private var totalRawHours = 0.0
    private var microampsConfirmed = false
    private var lastTimeMs = 0L
    private var lastRaw = 0L
    private var lastCounterUah: Long? = null

    // Null until the counter has changed once: the window has to start on a counter step, or a
    // coarse counter would credit a whole step to a very short interval.
    private var windowStartUah: Long? = null
    private var rawHours = 0.0

    fun onReading(raw: Long, chargeCounterUah: Long, timeMs: Long) {
        if (!microampsConfirmed && abs(raw) >= MAX_PLAUSIBLE_MA) {
            microampsConfirmed = true
            setUnit(milliamps = false)
        }
        if (chargeCounterUah <= 0) return

        val previousCounter = lastCounterUah
        val elapsedMs = timeMs - lastTimeMs
        val directionChanged = (raw < 0) != (lastRaw < 0)
        if (previousCounter == null || elapsedMs !in 0..MAX_GAP_MS || directionChanged) {
            windowStartUah = null
        } else {
            val start = windowStartUah
            if (start == null) {
                if (chargeCounterUah != previousCounter) {
                    windowStartUah = chargeCounterUah
                    rawHours = 0.0
                }
            } else {
                rawHours += (abs(raw) + abs(lastRaw)) / 2.0 * elapsedMs / MS_PER_HOUR
                val movedUah = abs(chargeCounterUah - start)
                if (movedUah >= MIN_COUNTER_CHANGE_UAH && rawHours > 0.0) {
                    if (!microampsConfirmed) setUnit(milliamps = movedUah / rawHours > UNIT_RATIO_THRESHOLD)
                    addToFactor(movedUah, rawHours)
                    windowStartUah = chargeCounterUah
                    rawHours = 0.0
                }
            }
        }

        lastTimeMs = timeMs
        lastRaw = raw
        lastCounterUah = chargeCounterUah
    }

    private fun setUnit(milliamps: Boolean) {
        if (milliamps == isMilliamps) return
        isMilliamps = milliamps
        measuredFactor = null
        recentFactors.clear()
        totalUah = 0.0
        totalRawHours = 0.0
    }

    private fun addToFactor(movedUah: Long, rawHours: Double) {
        totalUah += movedUah
        totalRawHours += rawHours
        if (totalUah >= MIN_FACTOR_CHANGE_UAH) {
            recentFactors.addLast(totalUah / toMicroamps(1) / totalRawHours)
            if (recentFactors.size > MAX_FACTORS) recentFactors.removeFirst()
            if (recentFactors.size >= MIN_FACTORS) {
                measuredFactor = recentFactors.sorted()[recentFactors.size / 2]
            }
            totalUah = 0.0
            totalRawHours = 0.0
        }
    }

    fun toMicroamps(raw: Long): Long = if (isMilliamps) raw * 1000 else raw

    private companion object {
        /** No phone battery carries 20 A, so a reading this large can only be microamps. */
        const val MAX_PLAUSIBLE_MA = 20_000L
        const val MIN_COUNTER_CHANGE_UAH = 10_000L
        const val MIN_FACTOR_CHANGE_UAH = 500_000.0
        const val MIN_FACTORS = 3
        const val MAX_FACTORS = 5
        const val MAX_GAP_MS = 10 * 60_000L
        const val MS_PER_HOUR = 3_600_000.0

        /** Geometric middle between the expected ratios: about 1 for microamps, 1000 for milliamps. */
        const val UNIT_RATIO_THRESHOLD = 30.0
    }
}
