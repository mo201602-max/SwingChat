package jp.swingchat

import org.junit.Assert.*
import org.junit.Test

class TraceTest {
    @Test fun oppositeDirectionsAndClusteredPeaks() {
        val data = listOf(0,3,0,5,0,0,0,0,-4,0).mapIndexed { i,v ->
            Reading(i*50_000_000L,0f,v.toFloat(),0f)
        }
        assertEquals(listOf(3,8),peaks(data))
        assertEquals(5f, Reading(0,-3f,4f,0f).magnitude,0f)
    }
    @Test fun quietMotionHasNoCandidates() {
        assertTrue(peaks(List(100){ Reading(it*10_000_000L,it%2*.3f,0f,0f) }).isEmpty())
    }
}
