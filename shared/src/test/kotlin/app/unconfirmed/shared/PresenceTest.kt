package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PresenceTest {
    @Test
    fun presenceOnlyMovesWhileWalking() {
        assertEquals(10.0, feltHeatAfter(10.0, 90.0, 0.0))
    }

    @Test
    fun presenceEasesTowardsHeatWithoutOvershooting() {
        assertEquals(15.0, feltHeatAfter(10.0, 90.0, 10.0))
        assertEquals(5.0, feltHeatAfter(10.0, 0.0, 10.0))
        assertEquals(90.0, feltHeatAfter(80.0, 90.0, 1_000.0))
        assertEquals(20.0, feltHeatAfter(80.0, 20.0, 1_000.0))
    }

    @Test
    fun aGuessIsNeverFeltTheMomentItsMade() {
        // A jump in heat from a guess takes a walk to come through, so it can't be read off the scene.
        val after = feltHeatAfter(30.0, 30.0 + HEAT_PER_RIGHT_GUESS, 5.0)
        assertTrue(after < 30.0 + HEAT_PER_RIGHT_GUESS / 2, "felt $after")
    }

    @Test
    fun eachStageIsSaidOnceAndOnlyTheHighestNewOne() {
        assertNull(newPresenceStage(0, 10.0))
        assertEquals(PresenceStage.QUIET, newPresenceStage(0, PresenceStage.QUIET.heat))
        assertNull(newPresenceStage(1, PresenceStage.QUIET.heat + 5))
        assertEquals(PresenceStage.WATCHED, newPresenceStage(1, MAX_HEAT))
        // Dropping back and rising again doesn't say it twice.
        assertNull(newPresenceStage(3, PresenceStage.STILL.heat))
    }

    @Test
    fun farCallsStartOnceItWarmsUpAndComeSoonerAsItCloses() {
        assertNull(farCallSeconds(FAR_CALL_MIN_HEAT - 1))
        val first = farCallSeconds(FAR_CALL_MIN_HEAT)!!
        val last = farCallSeconds(MAX_HEAT)!!
        assertTrue(last < first, "$last vs $first")
        assertTrue(farCallLevel(MAX_HEAT) > farCallLevel(FAR_CALL_MIN_HEAT))
    }

    @Test
    fun walkingNeverGetsAsTenseAsAnEncounter() {
        assertEquals(0f, walkingTension(0.0))
        assertTrue(walkingTension(MAX_HEAT) <= 0.5f)
    }
}
