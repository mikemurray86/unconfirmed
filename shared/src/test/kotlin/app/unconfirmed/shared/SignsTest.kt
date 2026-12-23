package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SignsTest {
    private val definition = ALL_CASES.first()

    private fun case() = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = emptyList(),
        cluesFound = 1,
        phase = CasePhase.INVESTIGATING,
        searchedMeters = 20.0,
    )

    @Test
    fun everyKindCanBeRealOrAFalseAlarm() {
        for (kind in SignKind.entries) {
            assertTrue(SignFinding.entries.any { it.real && kind in it.kinds }, "$kind is never real")
            assertTrue(SignFinding.entries.any { !it.real && kind in it.kinds }, "$kind is never a false alarm")
        }
    }

    @Test
    fun signsLookLikeWhatTheyTurnOutToBe() {
        val rolls = (0..20).map { it / 20.0 }
        for (heat in listOf(0.0, 50.0, MAX_HEAT)) {
            for (a in rolls) {
                for (b in rolls) {
                    for (c in rolls) {
                        val sign = signAt(heat, a, b, c, c)
                        assertTrue(sign.kind in sign.finding.kinds, "$sign")
                    }
                }
            }
        }
    }

    @Test
    fun moreSignsAreRealAsTheCaseWarmsUp() {
        assertEquals(0.25, realSignChance(0.0), 1e-9)
        assertTrue(realSignChance(MAX_HEAT) > 0.6)
        assertTrue(realSignChance(MAX_HEAT * 2) <= 0.7 + 1e-9)
        assertFalse(signAt(0.0, 0.5, 0.9, 0.5, 0.5).finding.real)
        assertTrue(signAt(MAX_HEAT, 0.5, 0.1, 0.5, 0.5).finding.real)
    }

    @Test
    fun standingStillTurnsUpNoSigns() {
        assertFalse(signTurnsUp(0.0, 0.0))
        assertTrue(signTurnsUp(10.0, 0.0))
    }

    @Test
    fun aRealSignBringsTheNextClueWithinReach() {
        val real = Sign(SignKind.RUSTLE, SignFinding.TRACKS)
        val followed = followSign(case(), real, allCluesFound = false, heat = 30.0)
        // Whatever the roll, the next clue now turns up within the sign's lead.
        assertTrue(searchFindsClue(followed.searchedMeters, SIGN_LEAD_METERS, roll = 0.999))
        assertFalse(searchFindsClue(followed.searchedMeters, SIGN_LEAD_METERS / 2, roll = 0.999))
    }

    @Test
    fun onceEveryClueIsFoundARealSignBringsTheCreature() {
        val real = Sign(SignKind.EYES, SignFinding.WATCHING)
        val followed = followSign(case(), real, allCluesFound = true, heat = 60.0)
        assertTrue(sightingAppears(60.0, followed.sightingMeters, SIGN_LEAD_METERS, roll = 0.999))
        assertEquals(case().searchedMeters, followed.searchedMeters)
    }

    @Test
    fun aFalseAlarmChangesNothing() {
        val owl = Sign(SignKind.EYES, SignFinding.OWL)
        assertEquals(case(), followSign(case(), owl, allCluesFound = false, heat = 30.0))
    }

    @Test
    fun aShakingBushCanHoldAnyBait() {
        val rolls = (0 until 20).map { it / 20.0 }
        val signs = SignKind.entries.flatMap { kind ->
            val kindRoll = (kind.ordinal + 0.5) / SignKind.entries.size
            rolls.flatMap { finding -> rolls.map { lure -> signAt(0.0, kindRoll, 0.99, finding, lure) } }
        }
        val baits = signs.filter { it.finding == SignFinding.BAIT }
        assertEquals(Lure.entries.toSet(), baits.map { it.lure }.toSet())
        assertTrue(baits.all { it.kind == SignKind.RUSTLE })
        assertTrue(signs.filter { it.finding != SignFinding.BAIT }.all { it.lure == null })
    }

    @Test
    fun lookingInABushTakesItsBaitAndNothingElse() {
        val carrying = case().copy(bait = listOf(Lure.FISH))
        val bush = Sign(SignKind.RUSTLE, SignFinding.BAIT, Lure.LANTERN)
        assertEquals(
            carrying.copy(bait = listOf(Lure.FISH, Lure.LANTERN)),
            followSign(carrying, bush, allCluesFound = false, heat = 30.0),
        )
        assertTrue(Lure.LANTERN.title in bush.text)
    }
}
