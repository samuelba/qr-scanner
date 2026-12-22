package dev.samuelba.apps.core.domain.render

import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.ModuleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeLayoutTest {

    @Test
    fun `linear codes merge bars into runs`() {
        val matrix = CodeMatrix.of(8, 1) { x, _ -> x in 1..3 || x == 6 }
        val rects = CodeLayout.rects(matrix, CodeFormat.CODE_128, ModuleShape.SQUARE)
        assertEquals(listOf(1f to 3f, 6f to 1f), rects.map { it.x to it.width })
        assertTrue(rects.all { it.height == 1f && it.isDark })
    }

    @Test
    fun `square matrix covers exactly the dark modules`() {
        val matrix = CodeMatrix.of(3, 3) { x, y -> (x + y) % 2 == 0 }
        val rects = CodeLayout.rects(matrix, CodeFormat.DATA_MATRIX, ModuleShape.SQUARE)
        assertEquals(5f, rects.sumOf { (it.width * it.height).toDouble() }.toFloat())
    }

    @Test
    fun `rounded qr draws three finder eyes and dots for the rest`() {
        val size = 21
        val matrix = CodeMatrix.of(size, size) { x, y -> x == 10 && y == 10 }
        val rects = CodeLayout.rects(matrix, CodeFormat.QR_CODE, ModuleShape.ROUNDED)
        assertEquals(9 + 1, rects.size)
        assertEquals(3, rects.count { !it.isDark })
        val dot = rects.last()
        assertTrue(dot.cornerRadius > 0f && dot.x > 10f && dot.x < 10.5f)
    }

    @Test
    fun `rounded shape is ignored for non qr formats`() {
        val matrix = CodeMatrix.of(2, 2) { _, _ -> true }
        val rects = CodeLayout.rects(matrix, CodeFormat.AZTEC, ModuleShape.ROUNDED)
        assertTrue(rects.all { it.cornerRadius == 0f })
    }
}
