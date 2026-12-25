package jp.swingchat

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class HorizontalSweepTest {
    @Test fun learnsAndTracksBothDirections() {
        val m = HorizontalSweep()
        for(i in 0..780) {
            val t = i*10_000_000L
            val phase = i*PI/65
            m.sample(t,(12*cos(phase)).toFloat())
            if(i<390) assertEquals(-1,m.column(t,16))
            if(i>460) {
                val expected = ((1-cos(phase))*8).toInt().coerceAtMost(15)
                assertTrue(abs(expected-m.column(t,16))<=1 && m.column(t,16)>=0)
            }
        }
        assertEquals(.65,m.half,.02)
        assertEquals(12.0,m.amplitude,.5)
        assertEquals(-1,m.column(8_000_000_000L,16))
        for(i in 781..850) m.sample(i*10_000_000L,if(i==785) -38f else 0f)
        assertEquals(-1,m.column(8_500_000_000L,16))
        assertEquals(0,m.steps)
    }

    @Test fun isolatedShocksCannotStartDisplay() {
        val m=HorizontalSweep()
        for(i in 0..600) {
            m.sample(i*10_000_000L,if(i%65==0) 38f else 0f)
            assertEquals(-1,m.column(i*10_000_000L,16))
        }
    }

    @Test fun slowWeakSwingMapsWholeMessageInsideCentralBand() {
        val m = HorizontalSweep()
        val forward = mutableSetOf<Int>()
        val backward = mutableSetOf<Int>()
        for(i in 0..2000) {
            val t = i*10_000_000L
            val phase = i*PI/200
            m.sample(t,(.65*cos(phase)).toFloat())
            if(i<1600) continue
            val column=m.column(t,24,70)
            if(abs(cos(phase))>.8) assertEquals(-1,column)
            if(abs(cos(phase))<.6) assertTrue(column>=0)
            if(column>=0) (if(i<1800) forward else backward).add(column)
        }
        assertEquals((0..23).toList(),forward.toList())
        assertEquals((23 downTo 0).toList(),backward.toList())
        assertEquals(2.0,m.half,.04)
    }

    @Test fun smallNoiseDoesNotStartLearning() {
        val m=HorizontalSweep()
        repeat(2000){ m.sample(it*10_000_000L,(.18*cos(it*PI/100)).toFloat()) }
        assertEquals(0,m.steps)
    }

    @Test fun repeatedFalseCrossingsNearTheMiddleDoNotRestartLearning() {
        val m = HorizontalSweep()
        for (i in 0..720) {
            val offset = i % 60
            val sign = if ((i / 60) % 2 == 0) 1 else -1
            // A shallow opposite lobe, rebound, then the real reversal.
            val x = when (offset) {
                in 18..23 -> -.95
                in 24..29 -> 1.1
                else -> 12*cos(PI*i/60)*sign
            }
            val now = i*10_000_000L
            m.sample(now,(x*sign).toFloat())
            if (i >= 460) {
                assertEquals(6,m.steps)
                assertEquals(.60,m.half,.035)
                assertTrue(m.column(now,16)>=0)
            }
        }
    }
}
