package dev.samuelba.apps.feature.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanTrailTest {

    @Test
    fun `trail vanishes at the top and bottom turns`() {
        assertEquals(0f, scanTrailFraction(0f), 1e-4f)
        assertEquals(0f, scanTrailFraction(1f), 1e-4f)
        assertEquals(0f, scanTrailFraction(2f), 1e-4f)
    }

    @Test
    fun `trail is full halfway through each sweep`() {
        assertEquals(1f, scanTrailFraction(0.5f), 1e-4f)
        assertEquals(1f, scanTrailFraction(1.5f), 1e-4f)
    }

    @Test
    fun `trail shrinks into the bottom and grows again on the way up`() {
        val beforeTurn = listOf(0.8f, 0.9f, 0.98f).map(::scanTrailFraction)
        val afterTurn = listOf(1.02f, 1.1f, 1.2f).map(::scanTrailFraction)
        assertTrue(beforeTurn.zipWithNext().all { (a, b) -> b < a })
        assertTrue(afterTurn.zipWithNext().all { (a, b) -> b > a })
    }
}
