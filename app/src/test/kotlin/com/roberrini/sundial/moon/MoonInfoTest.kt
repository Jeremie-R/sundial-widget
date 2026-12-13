package com.roberrini.sundial.moon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class MoonInfoTest {

    private fun info(full: Instant, new: Instant) = MoonInfo(
        rise = null, set = null, alwaysUp = false, alwaysDown = false,
        illumination = 0.5, phase = 0.25, full = full, new = new,
    )

    private val now: Instant = Instant.parse("2026-12-24T05:00:00Z")

    @Test
    fun `the nearer phase leads`() {
        val full = now.plus(Duration.ofDays(3))
        val new = now.plus(Duration.ofDays(17))
        assertEquals(MoonPhase.FULL to full, info(full, new).nearestPrincipal(now))
        val soonNew = now.plus(Duration.ofHours(6))
        assertEquals(MoonPhase.NEW to soonNew, info(full, soonNew).nearestPrincipal(now))
    }

    @Test
    fun `a full moon a few hours ago still leads over one a fortnight out`() {
        // The point of looking back a day: at five in the morning, the full moon that
        // happened at half past two is the one worth reading about.
        val full = now.minus(Duration.ofHours(2).plusMinutes(29))
        val new = now.plus(Duration.ofDays(14))
        val (phase, at) = info(full, new).nearestPrincipal(now)
        assertEquals(MoonPhase.FULL, phase)
        assertTrue(at.isBefore(now))
    }
}
