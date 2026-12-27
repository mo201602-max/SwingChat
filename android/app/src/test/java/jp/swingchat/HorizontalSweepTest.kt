package jp.swingchat

import java.io.File
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class HorizontalSweepTest {
    @Test fun bothDirectionsAndStop() {
        val m=HorizontalSweep()
        val left=mutableSetOf<Int>()
        val right=mutableSetOf<Int>()
        for(i in 0..1000) {
            val t=i*10_000_000L
            m.sample(t,(3*sin(PI*i/100)).toFloat())
            val col=m.column(t,16,70)
            if(i>=800 && col>=0) (if(i<900) left else right).add(col)
        }
        assertEquals((15 downTo 0).toList(),left.toList())
        assertEquals((0..15).toList(),right.toList())
        assertEquals(-1,m.column(10_200_000_000L,16))
        for(i in 1001..1060) m.sample(i*10_000_000L,0f)
        assertEquals(0,m.steps)
    }

    @Test fun oneGlyphStaysNearMidPassDespiteChangingWidth() {
        val m=HorizontalSweep()
        var lit=0
        for(i in 0..1200) {
            val t=i*10_000_000L
            val speed=if(i/100%2==0) 2.5 else 3.5
            m.sample(t,(speed*sin(PI*i/100)).toFloat())
            if(i>=800 && m.column(t,12,70,true)>=0) {
                assertTrue(i%100 in 30..70)
                lit++
            }
        }
        assertTrue(lit>30)
    }

    @Test fun advanceMovesBothPassesEarlierWithoutChangingLearning() {
        val m = HorizontalSweep()
        val centers = Array(2) { IntArray(3) { -1 } }
        for (i in 0 until 10000) {
            val t = i*1_000_000L
            m.sample(t, (3*sin(PI*i/1000)).toFloat())
            if (i < 8000) continue
            val pass = i/1000 - 8
            for ((j, ms) in listOf(0,50,100).withIndex()) {
                val col = m.column(t,100,70,true,ms)
                if (col >= 0 && centers[pass][j]<0 && (if (pass==0) col<50 else col>=50))
                    centers[pass][j] = i%1000
            }
        }
        for (pass in centers) {
            assertTrue(pass[0] in 495..505)
            assertTrue(pass[1] in 445..455)
            assertTrue(pass[2] in 395..405)
        }
        assertEquals(-1, m.column(11_000_000_000L,12,70,true,150))
    }

    @Test fun oneWayKeepsAllSelectedColumnsAndBlanksReturn() {
        val m = HorizontalSweep()
        val left = mutableSetOf<Int>()
        val right = mutableSetOf<Int>()
        for (i in 0 until 12000) {
            val t = i*1_000_000L
            m.sample(t, (3*sin(PI*i/1000)).toFloat())
            if (i < 8000) continue
            val both = m.column(t,24,70,false,75)
            val l = m.column(t,24,70,false,75,Stroke.LEFT)
            val r = m.column(t,24,70,false,75,Stroke.RIGHT)
            val toLeft = i/1000%2 == 0
            assertEquals(both, if (toLeft) l else r)
            assertEquals(-1, if (toLeft) r else l)
            if (l>=0) left.add(l)
            if (r>=0) right.add(r)
        }
        assertEquals(24,left.size)
        assertEquals(24,right.size)
        assertEquals(6,m.steps)
    }

    @Test fun automaticGridTracksFrameRateAndSpeed() {
        for(period in listOf(500,1000)) {
            val m=HorizontalSweep()
            for(i in 0..period*9) m.sample(i*1_000_000L,(4*sin(PI*i/period)).toFloat())
            assertEquals(if(period==500) 12 else 24,m.suggestedColumns(60.0,70,false))
            assertEquals(if(period==500) 24 else 49,m.suggestedColumns(120.0,70,false))
            assertEquals(if(period==500) 5 else 10,m.suggestedColumns(60.0,70,true))
        }
    }

    @Test fun smallReversalsDoNotTrain() {
        val m=HorizontalSweep()
        repeat(1000){ m.sample(it*10_000_000L,if(it%2==0) .6f else -.6f) }
        assertEquals(0,m.steps)
    }

    @Test fun replayRecordings() {
        val root=System.getenv("GITHUB_WORKSPACE") ?: return
        val files=File(root,"recordings").listFiles()!!.filter { it.extension=="csv" }
        assertEquals(4,files.size)
        for(file in files) {
            val m=HorizontalSweep()
            var first = -1L
            var passes=0
            var side=0
            var last=-1L
            file.forEachLine { line ->
                val fields=line.split(',')
                if(fields[2]=="gyro") {
                    val t=fields[1].toLong()
                    if(last>=0 && t-last>150_000_000L) side=0
                    last=t
                    m.sample(t,fields[9].toFloat())
                    if(m.steps<6) side=0
                    val col=m.column(t,16,70)
                    if(col>=0) {
                        if(first<0) first=t
                        val edge=when(col){in 0..2 -> -1; in 13..15 -> 1; else -> 0}
                        if(edge!=0) {
                            if(side == -edge) passes++
                            side=edge
                        }
                    }
                }
            }
            println("REPLAY ${file.name} first=${first/1e9} passes=$passes")
            assertTrue(file.name,first>=0 && passes>=2)
        }
    }
}
