package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScareTest {
    private val definition = ALL_CASES.first()

    private fun case(cluesFound: Int = 1, walked: Double = 500.0, scared: Boolean = false) = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = emptyList(),
        cluesFound = cluesFound,
        phase = CasePhase.INVESTIGATING,
        walkedMeters = walked,
        scared = scared,
    )

    @Test
    fun itsTheRarestThingInTheGame() {
        // Several times further apart than anything else that turns up while walking.
        val others = listOf(MEAN_SIGN_METERS, MEAN_BAIT_METERS, MAX_SEARCH_METERS, COLD_SIGHTING_METERS)
        others.forEach { assertTrue(MEAN_SCARE_METERS >= it * 4, "a scare every $MEAN_SCARE_METERS m against $it m") }
    }

    @Test
    fun onlyOncePerCase() {
        assertTrue(scareComes(case(), 50.0, roll = 0.0))
        assertFalse(scareComes(case(scared = true), 50.0, roll = 0.0))
    }

    @Test
    fun neverBeforeAClueOrEarlyOn() {
        assertFalse(scareComes(case(cluesFound = 0), 50.0, roll = 0.0))
        assertFalse(scareComes(case(walked = SCARE_EARLIEST_METERS - 1), 50.0, roll = 0.0))
    }

    @Test
    fun standingStillNeverBringsIt() {
        assertFalse(scareComes(case(), 0.0, roll = 0.0))
    }

    @Test
    fun aShortWalkRarelyBringsIt() {
        // Ten metres: well under a one-in-a-hundred chance.
        assertFalse(scareComes(case(), 10.0, roll = 0.01))
    }
}
