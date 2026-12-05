package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateBordersTest {
    private fun at(lat: Double, lon: Double) = StateBorders.stateAt(GeoPoint(lat, lon))

    @Test
    fun citiesAreInTheirStates() {
        assertEquals("WA", at(47.608, -122.335)) // Seattle
        assertEquals("CO", at(39.739, -104.990)) // Denver
        assertEquals("TX", at(29.760, -95.370)) // Houston
        assertEquals("NY", at(40.713, -74.006)) // Manhattan
        assertEquals("FL", at(25.762, -80.192)) // Miami
        assertEquals("AK", at(61.218, -149.900)) // Anchorage
        assertEquals("HI", at(21.307, -157.858)) // Honolulu
        assertEquals("RI", at(41.824, -71.413)) // Providence
        assertEquals("DC", at(38.897, -77.036)) // The White House
    }

    @Test
    fun eitherSideOfAStraightBorder() {
        // Kansas City straddles State Line Road, at about 94.608 degrees west.
        assertEquals("KS", at(39.10, -94.65))
        assertEquals("MO", at(39.10, -94.56))
    }

    @Test
    fun justOffTheCoastCountsAsTheNearestState() {
        assertEquals("IL", at(41.90, -87.55)) // In Lake Michigan off Chicago
        assertEquals("CA", at(34.008, -118.500)) // The end of Santa Monica Pier
    }

    @Test
    fun outsideTheUnitedStatesIsNoState() {
        assertNull(at(43.653, -79.383)) // Toronto
        assertNull(at(19.433, -99.133)) // Mexico City
        assertNull(at(51.507, -0.128)) // London
        assertNull(at(30.0, -40.0)) // The middle of the Atlantic
    }

    @Test
    fun theAleutiansPast180DegreesAreAlaska() {
        assertEquals("AK", at(52.84, 173.18)) // Attu
    }

    @Test
    fun everyStateCanBeTappedAtItsMiddleOrClose() {
        val missed = StateMap.outlines.filter { outline ->
            val (x, y) = StateMap.centerOf(outline.code)!!
            StateMap.stateAt(x, y, slop = 0.02f) != outline.code
        }.map { it.code }
        // Bent states like Michigan or Florida can have their middle in a neighbor or a lake, so
        // only a few are allowed to miss, and those have to still be on the map.
        assertTrue(missed.size <= 6, "Missed: $missed")
        assertEquals(STATE_NAMES.keys.sorted(), StateMap.outlines.map { it.code }.sorted())
    }

    @Test
    fun alaskaAndHawaiiSitBelowTheLower48() {
        val texas = StateMap.outlines.first { it.code == "TX" }
        val alaska = StateMap.outlines.first { it.code == "AK" }
        val hawaii = StateMap.outlines.first { it.code == "HI" }
        assertTrue(alaska.right < texas.left, "Alaska should be west of Texas")
        assertTrue(hawaii.top > StateMap.outlines.first { it.code == "CA" }.bottom - 0.05f)
        assertTrue(StateMap.aspect in 0.5f..0.8f, "aspect ${StateMap.aspect}")
    }

    @Test
    fun tappingFarFromAnyStateIsNothing() {
        assertNull(StateMap.stateAt(0.98f, 0.98f * StateMap.aspect, slop = 0.01f))
    }
}
