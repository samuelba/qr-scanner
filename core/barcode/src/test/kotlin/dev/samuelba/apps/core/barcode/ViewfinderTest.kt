package dev.samuelba.apps.core.barcode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewfinderTest {

    @Test
    fun `the viewfinder centre is closest`() {
        assertEquals(0f, distanceToViewfinder(360f, 0.42f * 1280, 720, 1280), 1e-6f)
    }

    @Test
    fun `a code in the viewfinder wins over one at the edge`() {
        val centre = distanceToViewfinder(360f, 540f, 720, 1280)
        val corner = distanceToViewfinder(80f, 1200f, 720, 1280)
        assertTrue(centre < corner)
    }

    @Test
    fun `distance is measured in frame fractions`() {
        val wide = distanceToViewfinder(1280f * 0.75f, 720f * 0.42f, 1280, 720)
        val tall = distanceToViewfinder(720f * 0.75f, 1280f * 0.42f, 720, 1280)
        assertEquals(wide, tall, 1e-6f)
    }
}
