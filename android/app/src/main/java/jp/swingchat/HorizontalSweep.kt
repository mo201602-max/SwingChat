package jp.swingchat

import kotlin.math.*

/** Signed X lobes delimit half swings. All times use elapsed realtime seconds. */
internal class HorizontalSweep {
    private var last = -1.0
    private var filtered = 0.0
    private var direction = 0
    private var crossing = 0.0
    private var candidateSince = -1.0
    private var peak = 0.0
    private var peakAt = 0.0
    private var center = -1.0
    private var phaseOrigin = 0.0
    private var quietSince = -1.0
    private var movingRight = false
    private val periods = ArrayDeque<Double>()
    private val strengths = ArrayDeque<Double>()
    val steps get() = periods.size
    val half get() = periods.average()
    val amplitude get() = strengths.average()

    fun sample(nanos: Long, x: Float) {
        val t = nanos * 1e-9
        if (t <= last || !x.isFinite()) return
        if (t-last > .16 || (center >= 0 && t-center > 2.95)) {
            clear()
            direction = 0
            candidateSince = -1.0
            quietSince = -1.0
            filtered = 0.0
            peak = 0.0
        }
        val dt = t-last
        last = t
        val before = filtered
        val limit = if (steps == 6) amplitude*1.5 else 40.0
        filtered += (x.toDouble().coerceIn(-limit,limit)-before)*(1-exp(-dt/.025))
        val threshold = if (steps == 6) (amplitude*.10).coerceIn(.10,.35) else .14
        if (abs(filtered) < threshold) {
            if (quietSince < 0) quietSince = t
            if (t-quietSince > (if (steps == 6) (half*.30).coerceIn(.22,.75) else .68)) { clear(); direction=0; peak=0.0; candidateSince = -1.0 }
        } else quietSince = -1.0

        if (filtered*before <= 0 && filtered != before)
            crossing = t - dt*abs(filtered/(filtered-before)) - .025
        // A sign change near zero is tentative. Keep the old lobe and its
        // peak until sustained motion on the opposite side confirms it.
        val sign = if (filtered > 0) 1 else -1
        val reference = if (steps == 0) peak else min(peak, amplitude)
        val gate = max(.22, reference * .20)
        if (sign == direction || abs(filtered) < gate) {
            candidateSince = -1.0
        } else if (candidateSince < 0) {
            candidateSince = t
        } else if (t-candidateSince >= .030) {
            // Use the original zero crossing, not the confirmation time.
            if (direction != 0) acceptCenter(crossing)
            direction = sign
            peak = 0.0
            candidateSince = -1.0
        }
        if (direction*filtered > peak) {
            peak = abs(filtered)
            peakAt = t-.025
        }
    }

    private fun clear() {
        periods.clear()
        strengths.clear()
        center = -1.0
    }

    private fun acceptCenter(time: Double) {
        val interval = time-center
        val minimum = if (steps == 6) max(.38, amplitude*.24) else .38
        if (peak < minimum) { clear(); return }
        if (center >= 0 && (interval !in .23..2.5 ||
                (steps >= 2 && abs(interval-half) > half*.35))) clear()
        if (center >= 0) {
            if (steps == 6) { periods.removeFirst(); strengths.removeFirst() }
            periods.addLast(interval)
            strengths.addLast(peak)
            // Blend the observed zero with the preceding extremum and predicted center.
            val observed = time + .2*(peakAt+interval/2-time).coerceIn(-.12,.12)
            phaseOrigin = observed + .3*(phaseOrigin+half-observed).coerceIn(-.1,.1)
        } else phaseOrigin = time
        center = time
        movingRight = direction > 0
    }

    fun column(nanos: Long, count: Int, coverage: Int = 100): Int {
        val now = nanos*1e-9
        if (steps < 6 || now-last > .15 || now-center > half*1.35) return -1
        val position = sin(PI*(now-phaseOrigin)/half) * (if (movingRight) 1 else -1)
        // Use the central fraction of estimated travel, not elapsed time.
        val radius = coverage.coerceIn(30,100)/100.0
        if (abs(position) > radius) return -1
        return ((position/radius+1)*count/2).toInt().coerceIn(0,count-1)
    }
}
