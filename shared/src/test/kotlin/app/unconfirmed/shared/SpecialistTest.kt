package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpecialistTest {
    private val montana = casesIn("MT").distinctBy { it.answerId }
    private val bigfoot = montana.first { it.answerId == "bigfoot" }
    private val other = montana.first { it.answerId != "bigfoot" }
    private var count = 0

    private fun report(case: CaseDefinition, score: Int = 80, named: Suspect = case.answer) =
        testReport(case, score, named, ++count)

    @Test
    fun nothingCountsUntilACryptidIsConfirmed() {
        val before = listOf(report(bigfoot, 60), report(bigfoot, 40, named = other.answer), report(bigfoot, 70))
        assertNull(specialistScore(before, "bigfoot"))
        // The report that confirms it starts the count without being in it.
        val confirmed = before + report(other, 90)
        assertNull(specialistScore(confirmed, "bigfoot"))
        assertNull(specialistScore(confirmed, other.answerId))
        assertEquals(44, specialistScore(confirmed + report(bigfoot, 80), "bigfoot"))
    }

    @Test
    fun moreGoodReportsRaiseItEvenOnTheSameDay() {
        val journal = mutableListOf(report(other, 90))
        val scores = (1..5).map {
            journal += report(bigfoot, 80)
            specialistScore(journal, "bigfoot")!!
        }
        assertEquals(scores.sorted().distinct(), scores)
        assertTrue(scores.last() >= 80)
    }

    @Test
    fun aWrongNameCountsAgainstBothCreatures() {
        val journal = listOf(report(other, 90), report(bigfoot, 50, named = other.answer))
        assertEquals(-33, specialistScore(journal, "bigfoot"))
        assertEquals(-33, specialistScore(journal, other.answerId))
    }

    @Test
    fun itStaysInRange() {
        val start = report(other, 90)
        val wrong = List(10) { report(bigfoot, 100, named = other.answer) }
        assertEquals(MIN_SPECIALIST, specialistScore(listOf(start) + wrong, "bigfoot"))
        val right = List(300) { report(bigfoot, 100) }
        assertEquals(MAX_SPECIALIST, specialistScore(listOf(start) + right, "bigfoot"))
        assertEquals(0, specialistScore(listOf(start, report(bigfoot, 0)), "bigfoot"))
    }

    @Test
    fun seeingThroughAFalseReportStartsNothing() {
        val bear = FALSE_REPORT_CASES.first()
        assertTrue(confirmedCreatures(listOf(report(bear, 100))).isEmpty())
    }
}

/** A report on [case] with a photo scoring [score], the [number]th filed. */
internal fun testReport(case: CaseDefinition, score: Int, named: Suspect = case.answer, number: Int) = JournalEntry(
    id = "e$number",
    caseId = case.id,
    caseTitle = case.headline(0),
    creatureId = case.answerId,
    creatureName = case.answer.name,
    namedId = named.id,
    namedName = named.name,
    rank = journalRank(named.id == case.answerId, score),
    photoScore = score,
    state = case.state,
    cluesFound = 1,
    cluesTotal = 1,
    walkedMeters = 0.0,
    startedAtMillis = null,
    finishedAtMillis = number * 1_000L,
)
