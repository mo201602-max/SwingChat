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
}
