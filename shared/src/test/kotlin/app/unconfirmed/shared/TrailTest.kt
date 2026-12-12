package app.unconfirmed.shared

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrailTest {
    private fun turn(a: Double, b: Double): Double = abs(a - b).let { minOf(it, 360.0 - it) }

    @Test
    fun theSameSeedGivesTheSameTrail() {
        assertEquals(suggestedBearings(99L, 3), suggestedBearings(99L, 3))
        assertTrue(suggestedBearings(1L, 3) != suggestedBearings(2L, 3))
    }

    @Test
    fun bearingsAreCompassHeadingsThatKeepTurning() {
        for (seed in 0L until 500L) {
            val bearings = suggestedBearings(seed, 5)
            assertEquals(5, bearings.size)
            assertTrue(bearings.all { it >= 0.0 && it < 360.0 }, "$seed: $bearings")
            bearings.zipWithNext().forEach { (a, b) ->
                assertTrue(turn(a, b) >= MIN_TURN_DEGREES - 1e-9, "$seed: $a then $b")
            }
        }
    }

    @Test
    fun bearingsCoverEveryDirection() {
        val points = (0L until 200L).flatMap { suggestedBearings(it, 3) }.map(::compassPoint).toSet()
        assertEquals(setOf("N", "NE", "E", "SE", "S", "SW", "W", "NW"), points)
    }

    @Test
    fun theHintMovesOnWithEachClueAndStopsAtTheEnd() {
        val case = ActiveCase("flat-water", "MT", 0, listOf(10.0, 130.0, 250.0))
        assertEquals(10.0, nextHint(case))
        assertEquals(130.0, nextHint(case.copy(cluesFound = 1)))
        assertNull(nextHint(case.copy(cluesFound = 3)))
    }

    @Test
    fun seededDoublesStayInRange() {
        val random = SeededRandom(7L)
        val values = (0 until 10_000).map { random.nextDouble() }
        assertTrue(values.all { it >= 0.0 && it < 1.0 })
        assertTrue(values.average() in 0.48..0.52)
    }

    @Test
    fun theTrailWandersButKeepsItsGeneralHeading() {
        for (seed in 0L until 200L) {
            val bearing = (seed * 37 % 360).toDouble()
            val prints = windingTrail(seed, 0.0, 0.0, bearing, 120.0)
            val headings = prints.map { turnFrom(bearing, it.bearing) }
            // It swings well off a straight line both ways...
            assertTrue(headings.max() > 15.0 && headings.min() < -15.0, "$seed: ${headings.min()}..${headings.max()}")
            assertTrue(headings.all { abs(it) <= TRAIL_WANDER_DEGREES + 1e-9 }, "$seed")
            // ...but over its whole length it still goes the way it was heading.
            val end = prints.last()
            val overall = Math.toDegrees(kotlin.math.atan2(end.east, end.north))
            assertTrue(abs(turnFrom(bearing, overall)) < 25.0, "$seed: heads $overall for $bearing")
        }
    }

    @Test
    fun theTrailHasGapsButIsMostlyPrints() {
        for (seed in 0L until 200L) {
            val prints = windingTrail(seed, 0.0, 0.0, 0.0, 140.0)
            val steps = (140.0 / (TRAIL_STRIDE / 2)).toInt()
            val share = prints.size.toDouble() / steps
            assertTrue(share in 0.7..0.95, "$seed: ${prints.size} prints of $steps steps")
            assertTrue(prints.zipWithNext().any { (a, b) -> a.left == b.left }, "$seed: never a gap")
        }
    }

    @Test
    fun feetTakeTurns() {
        val prints = windingTrail(5L, 0.0, 0.0, 90.0, 6.0)
        assertTrue(prints.zipWithNext().take(2).all { (a, b) -> a.left != b.left } || prints.size < 3)
        assertEquals(windingTrail(5L, 0.0, 0.0, 90.0, 6.0), prints)
    }

    private fun turnFrom(from: Double, to: Double): Double {
        val d = ((to - from) % 360.0 + 540.0) % 360.0 - 180.0
        return d
    }

    @Test
    fun theTrailAndFarCallsKeepQuietUntilTheirCluesTurnUp() {
        val definition = ALL_CASES.first { case ->
            case.clues.map { it.type }.containsAll(listOf(ClueType.TRAIL_CAM, ClueType.FOOTPRINTS, ClueType.AUDIO)) &&
                case.answer.traits[ClueType.FOOTPRINTS] != null &&
                case.answer.traits[ClueType.AUDIO] != null
        }
        val start = ActiveCase(
            caseId = definition.id,
            state = definition.state,
            slot = 0,
            bearings = listOf(0.0, 90.0, 180.0),
            phase = CasePhase.INVESTIGATING,
            clueTypes = listOf(ClueType.TRAIL_CAM, ClueType.FOOTPRINTS, ClueType.AUDIO),
        )
        assertNull(trailPrints(start, definition), "smudged before any clue")
        assertEquals(CALL_UNCLEAR, farCallKind(start, definition))
        val oneClue = start.copy(cluesFound = 1)
        assertNull(trailPrints(oneClue, definition), "a trail-cam clue says nothing of the prints")
        assertEquals(CALL_UNCLEAR, farCallKind(oneClue, definition))
        val prints = start.copy(cluesFound = 2)
        assertEquals(definition.answer.traits[ClueType.FOOTPRINTS], trailPrints(prints, definition))
        assertEquals(CALL_UNCLEAR, farCallKind(prints, definition), "the call waits for its own clue")
        val all = start.copy(cluesFound = 3)
        assertEquals(definition.answer.traits[ClueType.AUDIO], farCallKind(all, definition))
        val everyCall = (ALL_CASES + FALSE_REPORT_CASES).flatMap {
            it.suspects
        }.mapNotNull { it.traits[ClueType.AUDIO] }
        assertTrue(CALL_UNCLEAR !in everyCall, "an unclear call is no creature's own")
    }
}
