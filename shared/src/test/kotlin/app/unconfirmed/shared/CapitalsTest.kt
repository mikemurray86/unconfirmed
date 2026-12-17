package app.unconfirmed.shared

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CapitalsTest {
    private val missoula = GeoPoint(46.87, -113.99)

    @Test
    fun everyStateHasACapitalInsideIt() {
        assertEquals(STATE_NAMES.keys, STATE_CAPITALS.keys)
        for ((code, capital) in STATE_CAPITALS) assertEquals(code, StateBorders.stateAt(capital))
    }

    @Test
    fun aTravelersCaseIsUnderItsOwnStatesSky() {
        assertEquals(STATE_CAPITALS["FL"], skyPoint("FL", "MT", traveler = true, here = missoula))
        // With location off, or outside the United States, the state is still known.
        assertEquals(STATE_CAPITALS["FL"], skyPoint("FL", null, traveler = true, here = null))
    }

    @Test
    fun atHomeTheSkyIsThePlayersOwn() {
        assertEquals(missoula, skyPoint("MT", "MT", traveler = true, here = missoula))
        assertEquals(missoula, skyPoint("FL", "MT", traveler = false, here = missoula))
        assertNull(skyPoint("MT", "MT", traveler = true, here = null))
    }

    @Test
    fun hawaiiIsStillLightAfterDarkInNewYork() {
        // 8 pm in New York and 3 pm in Honolulu, in December.
        val now = Instant.parse("2026-12-18T01:00:00Z").toEpochMilli()
        assertEquals(TimeOfDay.NIGHT, timeOfDay(STATE_CAPITALS.getValue("NY"), now))
        assertEquals(TimeOfDay.DAY, timeOfDay(STATE_CAPITALS.getValue("HI"), now))
    }
}
