package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NeighborsTest {
    /** A journal with an entry for every creature reported in [states]. */
    private fun metEverythingIn(vararg states: String): List<JournalEntry> = states.flatMap { state ->
        casesIn(state).distinctBy { it.answerId }.map { case ->
            JournalEntry(
                id = case.id,
                caseId = case.id,
                caseTitle = case.headline(0),
                creatureId = case.answerId,
                creatureName = case.answer.name,
                namedId = case.answerId,
                namedName = case.answer.name,
                rank = JournalRank.SIGHTED,
                photoScore = 0,
                state = state,
                cluesFound = 0,
                cluesTotal = CLUES_PER_CASE,
                walkedMeters = 0.0,
                startedAtMillis = null,
                finishedAtMillis = 0L,
            )
        }
    }

    @Test
    fun everyStateHasNeighborsAndBordersGoBothWays() {
        assertEquals(STATE_NAMES.keys, STATE_NEIGHBORS.keys)
        STATE_NEIGHBORS.forEach { (state, neighbors) ->
            assertTrue(neighbors.isNotEmpty(), "$state has a neighbor")
            neighbors.forEach { assertTrue(state in STATE_NEIGHBORS.getValue(it), "$it borders $state back") }
        }
    }

    @Test
    fun bordersCountOutwardFromHome() {
        val borders = bordersFrom("MT")
        assertEquals(0, borders["MT"])
        STATE_NEIGHBORS.getValue("MT").forEach { assertEquals(1, borders[it]) }
        assertEquals(2, borders["CO"])
        assertTrue(bordersFrom(null).isEmpty())
    }

    @Test
    fun nothingComesOverTheWireWithNoStatesOpen() {
        assertTrue(wireCases("MT", emptyList(), metEverythingIn("MT"), edition = 1L, day = 0L).isEmpty())
        assertTrue(sendingStates("MT", emptyList()).isEmpty())
    }

    @Test
    fun aWireStoryCountsForThePaperThatRanIt() {
        // A Wyoming story taken while standing in Montana is filed as Montana, but goes to the back
        // of Wyoming's paper, not Montana's.
        val paper = wireFrom("WY", emptyList(), edition = 7L, day = 0L)
        val taken = paper.first()
        val journal = metEverythingIn("WY").filter { it.creatureId == taken.answerId }
            .map { it.copy(id = taken.id, caseId = taken.id, state = "MT") }
        val after = wireFrom("WY", journal, edition = 7L, day = 0L)
        assertEquals(paper.size, after.size, "Wyoming's paper stays full")
        val at = after.indexOfFirst { it.answerId == taken.answerId }
        assertTrue(journal.isNotEmpty())
        assertTrue(at == -1 || at == after.lastIndex, "the followed-up creature waits behind the rest")
        assertEquals(casesIn("MT").isNotEmpty(), "MT" in sendingStates(null, listOf("MT", "WY")))
        assertTrue("WY" in sendingStates("MT", listOf("WY", "ID")), "met creatures still get sent")
    }

    @Test
    fun theWireRunsEachOpenStatesPaper() {
        val journal = metEverythingIn("MT")
        val open = listOf("ID", "WY", "ND")
        val wire = wireCases("MT", open, journal, edition = 7L, day = 0L)
        val states = wire.map { it.state }
        val runs = states.filterIndexed { i, state -> i == 0 || states[i - 1] != state }
        assertEquals(states.distinct(), runs, "each state's stories run together")
        assertEquals(open.toSet(), states.toSet(), "every open state sends its paper")
        wire.groupBy { it.state }.forEach { (state, stories) ->
            val creatures = casesIn(state).map { it.answerId }.toSet()
            assertEquals(minOf(PAPER_STORIES, creatures.size), stories.size, "$state runs a full paper")
            assertTrue(stories.all { it.answerId in creatures }, "$state runs its own creatures")
            assertEquals(stories.size, stories.map { it.answerId }.distinct().size, "one story per creature in $state")
        }
        assertTrue(
            wire.any { it.answerId in metCreatures(journal) },
            "creatures met at home still run as a neighbor's own story",
        )
    }

    @Test
    fun theWireSendsCreaturesMetThereBefore() {
        // Everything in Wyoming was followed up on day 0. A later day's paper runs it all again.
        val journal = metEverythingIn("WY")
        val creatures = casesIn("WY").map { it.answerId }.distinct()
        val sent = wireCases("MT", listOf("WY"), journal, edition = 7L, day = 5L)
        assertEquals(minOf(PAPER_STORIES, creatures.size), sent.size)
        assertEquals(runToday(casesIn("WY"), 7L xor "WY".hashCode().toLong()), sent)
    }

    @Test
    fun sendingStatesComeNearestFirst() {
        val open = listOf("CO", "WY", "UT", "ID")
        assertEquals(listOf("ID", "WY", "CO", "UT"), sendingStates("MT", open))
    }

    @Test
    fun theWireRunsAtMostFourPapers() {
        val open = listOf("ID", "WY", "ND", "SD", "CO", "NE")
        val sent = wireCases("MT", open, emptyList(), edition = 7L, day = 0L).map { it.state }.distinct()
        assertEquals(MAX_WIRE_PAPERS, sent.size)
        assertEquals(setOf("ID", "WY", "ND", "SD"), sent.toSet(), "the nearest come first")
    }

    @Test
    fun aPickedStateSendsItsWholePaper() {
        val journal = metEverythingIn("MT", "WY")
        val paper = wireFrom("CO", journal, edition = 4L, day = 1L)
        assertEquals(runToday(casesIn("CO"), 4L xor "CO".hashCode().toLong()), paper)
        assertTrue(paper.all { it.state == "CO" })
        assertEquals(
            minOf(PAPER_STORIES, casesIn("WY").map { it.answerId }.distinct().size),
            wireFrom("WY", journal, edition = 4L, day = 1L).size,
            "Wyoming still sends a full paper after everything there was met",
        )
    }

    @Test
    fun theWireChangesFromDayToDay() {
        val journal = metEverythingIn("MT")
        val open = STATE_NEIGHBORS.getValue("MT")
        val runs = (0L until 20L).map { wireCases("MT", open, journal, it, it).map { it.id }.toSet() }.toSet()
        assertTrue(runs.size > 1, "different editions run different stories")
        val again = wireCases("MT", open, journal, 3L, 3L)
        assertEquals(again, wireCases("MT", open, journal, 3L, 3L), "the same edition is steady")
    }

    @Test
    fun theJournalListsTheOpenStatesCreaturesAsRumors() {
        val journal = metEverythingIn("MT")
        val met = metCreatures(journal)
        val open = listOf("ID", "WY")
        val pages = journalPages(journal, "MT", open)
        val wire = wireCases("MT", open, journal, edition = 1L, day = 0L).filter { it.answerId !in met }
        assertTrue(wire.isNotEmpty())
        assertTrue(wire.all { case -> pages.any { it.creatureId == case.answerId && it.best == null } })
    }
}
