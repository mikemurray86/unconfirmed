package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WildlifeTest {
    private val states = ALL_CASES.map { it.state }.toSet()

    @Test
    fun somethingGoesByInEveryStateByDayAndNight() {
        for (state in states) {
            // Hawaii's mongoose and nene are both out by day: its nights are quiet.
            val times = if (state ==
                "HI"
            ) {
                listOf(TimeOfDay.DAY, TimeOfDay.DUSK)
            } else {
                listOf(TimeOfDay.DAY, TimeOfDay.NIGHT)
            }
            for (time in times) {
                val anywhere = Scene.entries.flatMap { crittersFor(state, it, time) }
                assertTrue(anywhere.isNotEmpty(), "nothing about in $state at $time")
            }
        }
    }

    @Test
    fun animalsKeepToTheirOwnPlacesAndHours() {
        assertTrue(crittersFor("HI", Scene.TIMBER, TimeOfDay.DAY).all { "HI" in it.states })
        assertTrue(Critter.CARIBOU !in crittersFor("TX", Scene.RIDGE, TimeOfDay.DAY))
        assertTrue(Critter.ARMADILLO !in crittersFor("TX", Scene.PASTURE, TimeOfDay.DAY), "armadillos are out at night")
        assertTrue(Critter.ARMADILLO in crittersFor("TX", Scene.PASTURE, TimeOfDay.DUSK), "and at dusk")
        assertTrue(crittersFor(null, Scene.PASTURE, TimeOfDay.DAY).isEmpty())
        val swimmers = Critter.entries.filter { it.swimmer }
        assertTrue(swimmers.all { it.scenes.all { scene -> scene == Scene.LAKE_SHORE || scene == Scene.RIVER_TOWN } })
    }

    @Test
    fun theWaitIsRandomButNeverTooShort() {
        assertEquals(MIN_WILDLIFE_SECONDS, wildlifeWait(0.0))
        assertTrue(wildlifeWait(0.5) > MIN_WILDLIFE_SECONDS)
        assertTrue(wildlifeWait(1.0).isFinite())
        val mean = (0 until 10_000).map { wildlifeWait((it + 0.5) / 10_000) }.average()
        assertEquals(MEAN_WILDLIFE_SECONDS, mean, 1.0)
    }

    @Test
    fun theCommonerAnimalsTurnUpMoreOften() {
        assertNull(pickCritter(emptyList(), 0.5))
        val choices = listOf(Critter.DEER, Critter.BLACK_BEAR)
        val picks = (0 until 400).map { pickCritter(choices, (it + 0.5) / 400) }
        assertEquals(300, picks.count { it == Critter.DEER })
        assertEquals(100, picks.count { it == Critter.BLACK_BEAR })
    }
}
