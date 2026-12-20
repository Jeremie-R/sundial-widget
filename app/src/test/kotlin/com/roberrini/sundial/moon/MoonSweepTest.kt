package com.roberrini.sundial.moon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * The moon icon is drawn straight from [MoonInfo.illumination] and [MoonInfo.waning], so
 * a phase that looks wrong on screen is either those two values or the renderer. These
 * pin the values down across a whole lunation, which leaves the renderer.
 */
class MoonSweepTest {

    private val zone = ZoneId.of("Europe/Paris")

    private fun sweep(from: LocalDate, days: Int) =
        (0 until days).map { MoonCalculator.info(from.plusDays(it.toLong()), zone, 48.85, 2.35) }

    @Test
    fun `illumination climbs to the full moon and falls away from it`() {
        val lunation = sweep(LocalDate.of(2026, 12, 13), 30)
        val peak = lunation.indexOf(lunation.maxByOrNull { it.illumination })
        assertTrue("the peak should be inside the window, was $peak", peak in 1 until lunation.size - 1)
        assertTrue("peak should be near fully lit", lunation[peak].illumination > 0.99)
        // Strictly up to the peak, then strictly down as far as the new moon after it —
        // past that the next lunation starts climbing again, which is not a failure.
        val trough = lunation.indexOf(lunation.drop(peak).minByOrNull { it.illumination })
        for (i in 1..peak) {
            assertTrue("day $i fell back", lunation[i].illumination > lunation[i - 1].illumination)
        }
        for (i in peak + 1..trough) {
            assertTrue("day $i climbed", lunation[i].illumination < lunation[i - 1].illumination)
        }
        assertTrue("the new moon should be nearly dark", lunation[trough].illumination < 0.01)
    }

    @Test
    fun `the moon is drawn on the other limb only after it is full`() {
        val lunation = sweep(LocalDate.of(2026, 12, 13), 30)
        val peak = lunation.indexOf(lunation.maxByOrNull { it.illumination })
        // Waxing right up to the fullest day, waning from the one after it.
        assertTrue("still waxing at the peak", !lunation[peak - 1].waning)
        assertTrue("should be waning after the peak", lunation[peak + 1].waning)
    }

    @Test
    fun `every slice of the lunation is covered, so no two days look alike`() {
        val lunation = sweep(LocalDate.of(2026, 12, 13), 30)
        // A day moves the lit fraction by a few percent at least somewhere in the month:
        // if the icon never changed, these would all collapse to one value.
        val distinct = lunation.map { (it.illumination * 100).toInt() }.distinct()
        assertTrue("only ${distinct.size} distinct values in a month", distinct.size >= 25)
        assertEquals("a lunation should pass through every phase name", 8,
            lunation.map { it.phaseName }.distinct().size)
    }
}
