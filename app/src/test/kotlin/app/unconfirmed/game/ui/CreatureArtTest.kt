package app.unconfirmed.game.ui

import app.unconfirmed.shared.ALL_CASES
import app.unconfirmed.shared.Critter
import app.unconfirmed.shared.FALSE_REPORT_CASES
import kotlin.test.Test
import kotlin.test.assertTrue

class CreatureArtTest {
    /**
     * Every creature a case can end on is drawn and has a way of moving, so none turns up as
     * someone else's art. [creatureArt] looks up both and fails for a creature missing either.
     */
    @Test
    fun everyCreatureHasItsOwnArtAndProfile() {
        val missing = (ALL_CASES + FALSE_REPORT_CASES).map { it.answerId }.distinct().filter { id ->
            runCatching { creatureArt(id) }.isFailure || runCatching { creatureFrames(id) }.getOrNull().isNullOrEmpty()
        }
        assertTrue(missing.isEmpty(), "No art or profile for: $missing. See tools/cryptid_frames.py")
    }

    /** Confirming any creature earns its sketch, so none can be missing one. See tools/cryptid_sketches.py. */
    @Test
    fun everyCryptidHasASketch() {
        val missing = ALL_CASES.map { it.answerId }.distinct().filter { creatureSketch(it) == null }
        assertTrue(missing.isEmpty(), "No sketch for: $missing. See tools/cryptid_sketches.py")
    }

    /** Every animal that can go by in the background is drawn, each its own. */
    @Test
    fun everyAnimalGoingByHasItsOwnFrames() {
        val frames = Critter.entries.associateWith { wildlifeFrames(it) }
        assertTrue(frames.values.none { it.isEmpty() }, "an animal has no frames")
        assertTrue(frames.values.distinct().size == frames.size, "two animals share frames")
    }
}
