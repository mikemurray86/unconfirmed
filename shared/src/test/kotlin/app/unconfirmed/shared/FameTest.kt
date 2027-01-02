package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FameTest {
    private var clock = 0L

    /** A report on [case], named right unless [wrong], with a best photo of [score]. */
    private fun report(case: CaseDefinition, score: Int, wrong: Boolean = false, playedIn: String = case.state) =
        JournalEntry(
            id = "e${++clock}",
            caseId = case.id,
            caseTitle = case.headline(0),
            creatureId = case.answerId,
            creatureName = case.answer.name,
            namedId = if (wrong) "someone-else" else case.answerId,
            namedName = if (wrong) "Someone else" else case.answer.name,
            rank = journalRank(!wrong, score),
            photoScore = score,
            state = playedIn,
            cluesFound = 0,
            cluesTotal = CLUES_PER_CASE,
            walkedMeters = 0.0,
            startedAtMillis = null,
            finishedAtMillis = clock,
        )

    private fun caseIn(state: String, index: Int = 0) = casesIn(state).distinctBy { it.answerId }[index]

    /** A case about [creature] in [state]. */
    private fun storyOf(creature: String, state: String) = casesIn(state).first { it.answerId == creature }

    /** A creature reported in both [first] and [second]. */
    private fun sharedCreature(first: String, second: String): String =
        casesIn(first).map { it.answerId }.first { id -> casesIn(second).any { it.answerId == id } }

    @Test
    fun aBetterPhotoEarnsMore() {
        assertEquals(FAME_FOR_NAMING, storyFame(0))
        assertEquals(FAME_FOR_NAMING + FAME_FOR_PHOTO, storyFame(100))
        assertTrue(storyFame(80) > storyFame(40))
    }

    @Test
    fun aStoryOnlyEarnsFromItsBestPhoto() {
        val case = caseIn("MT")
        assertEquals(storyFame(50), fameOf(listOf(report(case, 50))))
        val first = report(case, 50)
        assertEquals(storyFame(50), fameOf(listOf(first, report(case, 30))), "a worse photo adds nothing")
        assertEquals(storyFame(90), fameOf(listOf(first, report(case, 90))), "a better one adds the difference")
    }

    @Test
    fun differentStoriesAddUp() {
        val journal = listOf(report(caseIn("MT", 0), 50), report(caseIn("MT", 1), 100))
        assertEquals(storyFame(50) + storyFame(100), fameOf(journal))
    }

    @Test
    fun aSharedCreatureEarnsHalfInEveryStateAfterTheFirst() {
        val creature = sharedCreature("OR", "WA")
        val journal = listOf(report(storyOf(creature, "OR"), 100), report(storyOf(creature, "WA"), 100))
        assertEquals(storyFame(100) + storyFame(100) / 2, fameOf(journal))
    }

    @Test
    fun aWrongNameCostsFameEveryTime() {
        val right = report(caseIn("MT", 0), 100)
        val wrong = caseIn("MT", 1)
        assertEquals(storyFame(100) - WRONG_NAME_FAME, fameOf(listOf(right, report(wrong, 100, wrong = true))))
        assertEquals(
            storyFame(100) - 2 * WRONG_NAME_FAME,
            fameOf(listOf(right, report(wrong, 100, wrong = true), report(wrong, 100, wrong = true))),
            "every wrong name counts, not just one per story",
        )
        assertEquals(0, fameOf(listOf(report(wrong, 100, wrong = true))), "fame never goes below nothing")
    }

    @Test
    fun aWireStoryCountsForThePaperThatRanIt() {
        val creature = sharedCreature("MT", "WY")
        val home = report(storyOf(creature, "MT"), 100)
        val wire = report(storyOf(creature, "WY"), 100, playedIn = "MT")
        assertEquals(storyFame(100) + storyFame(100) / 2, fameOf(listOf(home, wire)))
    }

    @Test
    fun reportsOnCasesThatNoLongerExistCountWhereTheyWerePlayed() {
        val gone = report(caseIn("MT"), 60).copy(caseId = "retired-case")
        assertEquals("MT", storyState(gone))
        assertEquals(storyFame(60), fameOf(listOf(gone)))
    }

    @Test
    fun theChangeAReportMadeIsReported() {
        val case = caseIn("MT")
        val first = report(case, 40)
        val again = report(case, 20)
        val wrong = report(caseIn("MT", 1), 90, wrong = true)
        val journal = listOf(first, again, wrong)
        assertEquals(FameChange(storyFame(40), wrong = false, atBest = false), fameChangeFrom(listOf(first), first.id))
        assertEquals(FameChange(0, wrong = false, atBest = true), fameChangeFrom(journal.take(2), again.id))
        val lost = assertNotNull(fameChangeFrom(journal, wrong.id))
        assertTrue(lost.wrong && lost.change < 0)
    }

    @Test
    fun levelsClimbWithFameUpToTheTop() {
        assertEquals(0, levelFor(0).number)
        assertEquals(0, levelFor(fameLevel(1).fame - 1).number)
        assertEquals(1, levelFor(fameLevel(1).fame).number)
        val levels = (0..TOP_FAME_LEVEL).map { fameLevel(it) }
        assertTrue(levels.zipWithNext().all { (a, b) -> b.fame > a.fame && b.states > a.states })
        assertEquals(0f, progressToNext(fameLevel(2).fame))
        assertTrue(progressToNext(fameLevel(2).fame + 10) in 0.01f..0.99f)
        // Nothing past the top: any amount more stays there, with the line full.
        assertEquals(TOP_FAME_LEVEL, levelFor(fameLevel(TOP_FAME_LEVEL).fame * 10).number)
        assertEquals(TOP_FAME_LEVEL, fameLevel(TOP_FAME_LEVEL + 3).number)
        assertEquals(1f, progressToNext(fameLevel(TOP_FAME_LEVEL).fame))
    }

    @Test
    fun theTopLevelOpensEveryStateWithNothingToPick() {
        val standing = fameStanding("MT", emptyList(), listOf("WY"), fameOverride = fameMidway(TOP_FAME_LEVEL))
        assertEquals(STATE_NEIGHBORS.keys - "MT", standing.open.toSet())
        assertEquals("WY", standing.open.first(), "their own picks come first")
        assertEquals(0, standing.toPick)
        assertTrue("HI" in standing.open, "even the states with no borders")
    }

    @Test
    fun titlesRiseFromCrankToNationalTreasure() {
        assertEquals("Local crank", fameTitle(0))
        assertEquals("Syndicated", fameTitle(4))
        // Every level past the ones set out keeps the top title.
        assertEquals("National treasure", fameTitle(6))
        assertEquals("National treasure", fameTitle(12))
    }

    @Test
    fun picksOnlyOpenOutwardOneBorderAtATime() {
        // Colorado doesn't border Montana, so it can't open until Wyoming has.
        assertEquals(listOf("WY"), openStates("MT", listOf("CO", "WY"), level = 1))
        assertEquals(listOf("WY", "CO"), openStates("MT", listOf("WY", "CO"), level = 1))
        assertEquals(listOf("ID", "WY"), openStates("MT", listOf("ID", "WY", "SD"), level = 1), "level 1 opens two")
        assertTrue(openStates("MT", listOf("ID"), level = 0).isEmpty())
        assertTrue(openStates(null, listOf("ID"), level = 3).isEmpty())
    }

    @Test
    fun theFrontierBordersHomeAndWhatsOpen() {
        assertEquals(STATE_NEIGHBORS.getValue("MT").sortedBy(::stateName), frontier("MT", emptyList()))
        val past = frontier("MT", listOf("WY"))
        assertTrue("CO" in past && "ID" in past)
        assertFalse("WY" in past || "MT" in past)
    }

    @Test
    fun droppingALevelClosesTheLatestPicksAndRisingOpensThemAgain() {
        val picked = listOf("ID", "WY", "CO", "SD")
        assertEquals(listOf("ID", "WY", "CO", "SD"), openStates("MT", picked, level = 2))
        assertEquals(listOf("CO", "SD"), closedStates("MT", picked, from = 2, to = 1))
        assertEquals(listOf("ID", "WY"), openStates("MT", picked, level = 1))
        assertEquals(picked, openStates("MT", picked, level = 2), "the same states come back, in order")
    }

    @Test
    fun aNewPickOpensStraightAfterTheOpenStates() {
        // Colorado was picked before, then closed; picking Idaho now puts it ahead of Colorado.
        assertEquals(listOf("WY", "ID", "CO"), withPick(listOf("WY", "CO"), listOf("WY"), "ID"))
        assertEquals(listOf("WY", "CO"), withPick(listOf("WY", "CO"), listOf("WY"), "CO"))
    }

    @Test
    fun anOldReportKeepsTheNameItWasFiledUnder() {
        val journal = casesIn("MT").distinctBy { it.answerId }.map { report(it, 100) }
        assertEquals(fameTitle(0), fameTitleAt(journal, journal.first()))
        assertEquals(fameTitle(levelFor(fameOf(journal)).number), fameTitleAt(journal, journal.last()))
        assertTrue(fameTitleAt(journal, journal.first()) != fameTitleAt(journal, journal.last()))
    }

    @Test
    fun theStandingSaysHowManyStatesAreLeftToPick() {
        val montana = casesIn("MT").distinctBy { it.answerId }
        val journal = montana.map { report(it, 100) }
        val standing = fameStanding("MT", journal, emptyList())
        assertTrue(standing.level >= 1, "a fine run of Montana's own reaches the first level")
        assertEquals(fameLevel(standing.level).states.coerceAtMost(standing.frontier.size), standing.toPick)
        val picked = fameStanding("MT", journal, listOf("ID"))
        assertEquals(listOf("ID"), picked.open.take(1))
        assertEquals(standing.toPick - 1, picked.toPick)
    }

    @Test
    fun oneMoreWrongNameWarnsBeforeDroppingALevel() {
        val montana = casesIn("MT").distinctBy { it.answerId }
        var journal = montana.map { report(it, 100) }
        while (fameOf(journal) - levelFor(fameOf(journal)).fame >= WRONG_NAME_FAME) {
            journal = journal + report(montana.first(), 0, wrong = true)
        }
        val standing = fameStanding("MT", journal, emptyList())
        if (standing.level > 0) assertTrue(standing.nearDrop)
        assertFalse(fameStanding("MT", emptyList(), emptyList()).nearDrop, "nothing to drop from")
    }
}
