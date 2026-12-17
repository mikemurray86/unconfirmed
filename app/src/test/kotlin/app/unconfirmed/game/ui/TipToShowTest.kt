package app.unconfirmed.game.ui

import app.unconfirmed.game.Tip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TipToShowTest {
    private fun tip(
        known: Set<Tip> = emptySet(),
        sighting: Boolean = false,
        sign: Boolean = false,
        notice: Boolean = false,
        clue: Boolean = false,
        bait: Boolean = false,
        landmark: Boolean = false,
    ) = tipToShow(known, sighting, sign, notice, clue, bait, landmark, toolbar = true)

    @Test
    fun whatIsOnlyThereAMomentComesFirst() {
        assertEquals(Tip.SIGHTING, tip(sighting = true, sign = true, notice = true, clue = true))
        assertEquals(Tip.SIGN, tip(sign = true, notice = true, landmark = true))
        // A player who knows the creature by now isn't told about anything else while it's there.
        assertNull(tip(known = setOf(Tip.SIGHTING), sighting = true, bait = true))
    }

    @Test
    fun aNoticeHasTheSceneToItself() {
        assertNull(tip(notice = true, clue = true, bait = true, landmark = true))
        assertEquals(Tip.CLUE, tip(clue = true, bait = true, landmark = true))
    }

    @Test
    fun aKnownTipMakesWayForTheNext() {
        assertEquals(Tip.BAIT, tip(bait = true, landmark = true))
        assertEquals(Tip.LANDMARK, tip(known = setOf(Tip.BAIT), landmark = true))
        assertEquals(Tip.TOOLBAR, tip(known = setOf(Tip.BAIT, Tip.LANDMARK), landmark = true))
        assertNull(tip(known = Tip.entries.toSet()))
    }

    @Test
    fun nothingElseIsPointedOutWhileBaitLiesThere() {
        assertNull(tip(known = setOf(Tip.BAIT), bait = true, landmark = true))
    }

    @Test
    fun aSignIsNotExplainedOverAClueOrBait() {
        assertNull(tip(sign = true, clue = true))
        assertNull(tip(sign = true, bait = true))
    }
}
