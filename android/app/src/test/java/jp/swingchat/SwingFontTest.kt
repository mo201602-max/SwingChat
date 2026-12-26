package jp.swingchat

import org.junit.Assert.*
import org.junit.Test

class SwingFontTest {
    @Test fun alphabetIsDistinctAtBothSizes() {
        for (width in listOf(4,6)) {
            val masks = ('A'..'Z') + ('0'..'9')
            val rendered = masks.map { SwingFont.render(it.toString(),width).contentDeepToString() }
            assertEquals(36,rendered.toSet().size)
        }
    }

    @Test fun allGridsFitAndUnsupportedTextFallsBack() {
        assertFalse(SwingFont.supports("Aあ"))
        assertFalse(SwingFont.supports("Help"))
        for (n in 4..64) {
            val grid = SwingFont.render("HELP", n)
            assertEquals(n,grid.size)
            assertTrue(grid.all { line -> line.size==32 && line.all { it in 0..255 } })
        }
    }

    @Test fun keepCountersAndSpacing() {
        for (cell in listOf(4,6)) {
            val grid=SwingFont.render("AEAE",4*cell)
            for(i in 1..4) assertTrue(grid[i*cell-1].all { it==0 })
            val middle=grid[(cell-1)/2]
            assertEquals(0,middle[12])
            assertEquals(255,middle[19])
            assertTrue(middle.any { it in 1..254 })
        }
    }
}
