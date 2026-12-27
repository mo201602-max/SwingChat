package jp.swingchat

import org.junit.Assert.*
import org.junit.Test

class FrameProbeTest {
    private fun sample(rate: Double)=FrameProbe(rate).apply {
        for(i in 0..600) draw(i*1_000_000_000L/60)
    }
    @Test fun matchAndDrift() {
        val exact=sample(60.0)
        assertEquals(600L,exact.draws)
        assertEquals(0L,exact.repeats+exact.skipped)
        assertEquals(10L,sample(59.0).repeats)
        assertEquals(10L,sample(61.0).skipped)
        assertEquals(-1L,sample(59.9).drift)
        assertEquals(9,sample(59.9).phase)
        assertEquals(600L,sample(120.0).skipped)
    }
    @Test fun duplicateTimestampAndMissedDraw() {
        val p=FrameProbe(60.0)
        p.draw(10L)
        p.draw(10L)
        p.draw(33_333_343L)
        assertEquals(1L,p.draws)
        assertEquals(1L,p.skipped)
    }
}
