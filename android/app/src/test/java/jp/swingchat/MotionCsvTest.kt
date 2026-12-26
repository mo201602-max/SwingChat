package jp.swingchat

import org.junit.Assert.*
import org.junit.Test

class MotionCsvTest {
    @Test fun independentClocksAndGaps() {
        val a = MotionRow(500L,false,2f,0f,0f)
        val rows = motionCsv(listOf(a,a.copy(time=100000500),a.copy(time=501,gyro=true),
            a.copy(time=400000500)), "normal").trim().lines().map { it.split(',') }
        assertTrue(rows.all { it.size == 13 })
        assertEquals("1",rows[2][1])
        assertEquals("2.0",rows[2][7])
        assertEquals(.2,rows[3][11].toDouble(),1e-9)
        assertEquals(.01,rows[3][12].toDouble(),1e-9)
        assertEquals("2",rows[4][10])
        assertEquals("0.0",rows[4][11])
    }
}
