package jp.swingchat

import kotlin.math.*

internal enum class Stroke(val label: String, val gyroSign: Int) {
    RIGHT("右振りのみ →", -1), LEFT("左振りのみ ←", 1), BOTH("往復 ↔", 0)
}

/** Integrate device Z angular rate (rad/s), resetting travel at confirmed extrema. */
internal class HorizontalSweep {
    private var last = -1L
    private var rate = 0.0
    private var direction = 0
    private var travel = 0.0
    private var extreme = 0.0
    private var extremeTime = 0L
    private var start = -1L
    private var quiet = -1L
    private val durations = ArrayDeque<Double>()
    private var half = 0.0
    private val widths = ArrayDeque<Double>()
    val steps get() = widths.size
    val passStart get() = start

    // Peak speed of sinusoidal motion is pi/2 times mean stroke speed.
    fun suggestedColumns(fps: Double, coverage: Int, single: Boolean): Int {
        val width = coverage.coerceIn(30,100)/100.0 * (if (single) .42 else 1.0)
        return (fps * half * width * 2 / PI * .92).toInt().coerceIn(4,64)
    }

    private var span = 0.0

    private fun reset() {
        durations.clear()
        widths.clear()
        span = 0.0
        direction = 0
        start = -1L
        quiet = -1L
        travel = 0.0
        extreme = 0.0
    }

    fun sample(nanos: Long, z: Float) {
        if (nanos <= last || !z.isFinite()) return
        val dt = (nanos-last)*1e-9
        val previous = rate
        rate = z.toDouble()
        val gap = last < 0 || dt > .15
        last = nanos
        if (gap) {
            reset()
            return
        }
        if (abs(rate)<.18) {
            if (quiet<0) quiet=nanos
            if (nanos-quiet>450_000_000L) {
                reset()
                return
            }
        } else quiet=-1L
        if (direction==0) {
            if (abs(rate)<.45) return
            direction=if (rate>0) 1 else -1
            extremeTime=nanos
        }
        travel += direction*(previous+rate)*dt*.5
        if (travel>=extreme) {
            extreme=travel
            extremeTime=nanos
        }
        // Reject brief sign chatter. Preserve travel since the actual turn.
        val retreat=extreme-travel
        if (direction*rate>-.25 || retreat<(.045*span).coerceIn(.035,.09)) return
        val duration=(extremeTime-start)*1e-9
        if (start>=0 && duration in .12..2.8 && extreme in .18..5.0) {
            if (durations.size == 3) durations.removeFirst()
            durations.addLast(duration)
            half = durations.sorted()[durations.size/2]
            if (steps==6) widths.removeFirst()
            widths.addLast(extreme)
            val sorted=widths.sorted()
            span=(sorted[(steps-1)/2]+sorted[steps/2])*.5
        }
        start=extremeTime
        direction = -direction
        travel=retreat
        extreme=retreat
        extremeTime=nanos
    }

    fun column(nanos: Long, count: Int, coverage: Int=100, single: Boolean=false, advanceMs: Int=0, stroke: Stroke=Stroke.BOTH): Int {
        if (stroke != Stroke.BOTH && direction != stroke.gyroSign) return -1
        if (steps<6 || nanos-last>150_000_000L || nanos-start>2_800_000_000L) return -1
        // Positive Z moves the top of the phone left as seen from the screen.
        // Predict only the rendering position. Keep turn detection and learning on sensor time.
        val lead = min(advanceMs.coerceIn(0,150)*.001, half*.25)
        val phase = ((nanos-start)*1e-9 + lead)/half
        if (phase > 1.0 || (single && phase !in 0.25..0.75)) return -1
        val timing = .5 - .5*cos(PI*phase)
        val predicted = extreme + max(0.0, direction*rate)*lead
        val progress = .4*(predicted/span) + .6*timing
        val position = direction*(1.0-2.0*progress)
        val radius=coverage.coerceIn(30,100)/100.0 * (if (single) .42 else 1.0)
        if (abs(position)>radius) return -1
        return ((position/radius+1)*count*.5).toInt().coerceIn(0,count-1)
    }
}
