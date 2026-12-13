package com.roberrini.sundial.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CitiesTest {

    @Test
    fun `every city names a real time zone`() {
        val known = ZoneId.getAvailableZoneIds()
        val unknown = Cities.all.filterNot { it.zone in known }
        assertTrue("Unknown zones: ${unknown.map { "${it.id}=${it.zone}" }}", unknown.isEmpty())
    }

    @Test
    fun `ids are unique`() {
        assertEquals(Cities.all.size, Cities.all.map { it.id }.toSet().size)
    }

    @Test
    fun `the short code is three letters`() {
        assertEquals("PAR", Cities.byId("paris")!!.code)
        // Accents and spaces are dropped before taking the three.
        assertEquals("SAO", Cities.byId("saopaulo")!!.code)
        assertEquals("NEW", Cities.byId("newyork")!!.code)
    }
}
