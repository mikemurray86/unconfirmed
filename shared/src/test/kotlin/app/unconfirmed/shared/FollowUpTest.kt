package app.unconfirmed.shared

import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FollowUpTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val today = 20_000L
    private val montana = casesIn("MT").distinctBy { it.answerId }
    private var count = 0

    private fun report(
        case: CaseDefinition,
        daysAgo: Long = 1,
        score: Int = 80,
        wrong: Boolean = false,
    ): JournalEntry {
        val named = if (wrong) case.suspects.first { it.id != case.answerId } else case.answer
        count++
        return JournalEntry(
            id = "e$count",
            caseId = case.id,
            caseTitle = case.headline(0),
            creatureId = case.answerId,
            creatureName = case.answer.name,
            namedId = named.id,
            namedName = named.name,
            rank = journalRank(!wrong, score),
            photoScore = score,
            state = case.state,
            cluesFound = CLUES_PER_CASE,
            cluesTotal = CLUES_PER_CASE,
            walkedMeters = 0.0,
            startedAtMillis = null,
            finishedAtMillis = (today - daysAgo) * 24 * 60 * 60 * 1000 + count,
            photos = listOf(photo(score)),
        )
    }

    private fun photo(score: Int) = Photo(
        score = score,
        headingDegrees = 0.0,
        creatureBearing = 0.0,
        distanceMeters = 10.0,
        visibility = 1.0,
        movingRight = true,
        stride = 0.0,
        sceneSeconds = 0.0,
        frameWidthDp = 1f,
        frameHeightDp = 1f,
        takenAtMillis = 0,
    )

    private fun followUp(vararg journal: JournalEntry, level: Int = 0) = followUpOn(journal.toList(), today, level, utc)

    @Test
    fun aReportIsPrintedTheDayAfterItIsFiled() {
        assertNull(followUp())
        assertNull(followUp(report(montana[0], daysAgo = 0)))
        assertEquals(montana[0].id, followUp(report(montana[0]))?.entry?.caseId)
    }

    @Test
    fun aPlayerWhoHasBeenAwayStillSeesTheirLastReport() {
        val latest = report(montana[0], daysAgo = 3)
        assertEquals(latest, followUp(report(montana[1], daysAgo = 4), latest)?.entry)
        assertNotNull(followUp(report(montana[0], daysAgo = FOLLOW_UP_DAYS)))
        assertNull(followUp(report(montana[0], daysAgo = FOLLOW_UP_DAYS + 1)))
    }

    @Test
    fun theBestReportLeadsAndTheRestAreBriefs() {
        val best = report(montana[1], score = 90)
        val page =
            assertNotNull(followUp(report(montana[0], score = 40), best, report(montana[2], score = 95, wrong = true)))
        assertEquals(best, page.entry)
        assertEquals(FollowUpKind.CONFIRMED, page.kind)
        assertEquals(3, page.briefs.size, "the first story, another report and a correction")
        assertEquals(1, page.briefs.count { it.startsWith("Correction") })
    }

    @Test
    fun aWrongNameRunsACorrection() {
        val wrong = report(montana[0], score = 95, wrong = true)
        val page = assertNotNull(followUp(wrong))
        assertEquals(FollowUpKind.CORRECTION, page.kind)
        assertTrue(wrong.namedName!! in page.report && wrong.creatureName in page.report)
    }

    @Test
    fun theStoryGoesByThePhoto() {
        fun kind(score: Int) = followUp(report(montana[0], score = score))?.kind
        assertEquals(FollowUpKind.CONFIRMED, kind(80))
        assertEquals(FollowUpKind.DOCUMENTED, kind(50))
        assertEquals(FollowUpKind.NO_PROOF, kind(10))
        assertNull(followUp(report(montana[0], score = 0))?.photo)
        assertEquals(FollowUpKind.DEBUNKED, followUp(report(FALSE_REPORT_CASES.first()))?.kind)
    }

    @Test
    fun itGoesUnderTheStoriesOnceThePlayerHasFiledToday() {
        assertTrue(followUp(report(montana[0]))!!.leads)
        val page = assertNotNull(followUp(report(montana[0]), report(montana[1], daysAgo = 0)))
        assertFalse(page.leads)
        assertEquals(montana[0].id, page.entry.caseId)
    }

    @Test
    fun thePaperReadsTheSameAllDay() {
        val entry = report(montana[0])
        assertEquals(followUp(entry), followUp(entry))
    }

    @Test
    fun reportsOnCasesThatAreGoneAreLeftOut() {
        assertNull(followUp(report(montana[0]).copy(caseId = "long-gone")))
    }

    /** It's a page of its own: the day's stories are drawn the same whether or not there is one. */
    @Test
    fun itNeverTakesAStorysPlace() {
        val journal = listOf(report(montana[0]))
        assertNotNull(followUpOn(journal, today, 0, utc))
        fun paper(entries: List<JournalEntry>) =
            runToday(casesIn("MT"), paperSeed(today), solved = solvedOn(entries, "MT", today, utc))
        assertEquals(paper(emptyList()), paper(journal))
        assertEquals(minOf(PAPER_STORIES, montana.size), paper(journal).size)
    }
}
