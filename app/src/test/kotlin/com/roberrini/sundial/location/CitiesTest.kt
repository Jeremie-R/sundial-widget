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
    fun `one word gives three letters`() {
        assertEquals("PAR", Cities.byId("paris")!!.code)
        assertEquals("TOK", Cities.byId("tokyo")!!.code)
        // "DC" is too short to count as a word of its own.
        assertEquals("WAS", Cities.byId("washington")!!.code)
    }

    @Test
    fun `several words give their initials`() {
        assertEquals("NY", Cities.byId("newyork")!!.code)
        assertEquals("LA", Cities.byId("losangeles")!!.code)
        assertEquals("HK", Cities.byId("hongkong")!!.code)
        // Accents folded, joining words skipped.
        assertEquals("SP", Cities.byId("saopaulo")!!.code)
        assertEquals("RJ", Cities.byId("rio")!!.code)
    }

    @Test
    fun `every city gets a code of its own length`() {
        for (city in Cities.all) {
            assertTrue("${city.name} -> '${city.code}'", city.code.length in 2..3)
        }
    }
}
