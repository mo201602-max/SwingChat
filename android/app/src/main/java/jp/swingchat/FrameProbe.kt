package jp.swingchat

import kotlin.math.roundToLong

/** Sample a virtual free-running counter once per drawn VSYNC. */
internal class FrameProbe(private val rate: Double) {
    private var start = -1L
    private var last = -1L
    var ticks = 0L
        private set
    var draws = 0L
        private set
    var repeats = 0L
        private set
    var skipped = 0L
        private set
    val seconds get() = (last-start)*1e-9
    val drift get() = ticks-draws
    val digit get() = (ticks%10).toInt()
    val phase get() = ((drift%10+10)%10).toInt()

    fun draw(time: Long) {
        if (time<=last) return
        if (start<0) {
            start=time
            last=time
            return
        }
        last=time
        val next=(seconds*rate).roundToLong()
        val delta=next-ticks
        if (delta==0L) repeats++ else skipped+=delta-1
        draws++
        ticks=next
    }
}
