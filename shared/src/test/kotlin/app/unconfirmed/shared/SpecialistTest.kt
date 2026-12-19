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
    fun onlyConfirmedCreaturesHaveAScore() {
        // Documented and sighted reports don't unlock it.
        val before = listOf(report(bigfoot, 60), report(bigfoot, 40, named = other.answer), report(bigfoot, 70))
        assertTrue(before.none { it.rank == JournalRank.CONFIRMED })
        assertNull(specialistScore(before, "bigfoot"))
        assertNull(specialistScore(before, other.answerId))
        // Confirming another creature gives that one a score, not this one.
        val otherConfirmed = before + report(other, 90)
        assertNull(specialistScore(otherConfirmed, "bigfoot"))
        assertNull(specialistScore(otherConfirmed + report(bigfoot, 70), "bigfoot"))
        // The report that confirms it starts the count at 0 without being in it.
        assertEquals(0, specialistScore(otherConfirmed, other.answerId))
        val confirmed = otherConfirmed + report(bigfoot, 90)
        assertEquals(0, specialistScore(confirmed, "bigfoot"))
        assertEquals(44, specialistScore(confirmed + report(bigfoot, 80), "bigfoot"))
    }

    @Test
    fun reportsBeforeItsOwnConfirmationDontCount() {
        // A wrong name before bigfoot was confirmed counts against the other creature but not bigfoot.
        val journal = listOf(report(other, 90), report(bigfoot, 50, named = other.answer), report(bigfoot, 90))
        assertEquals(-33, specialistScore(journal, other.answerId))
        assertEquals(0, specialistScore(journal, "bigfoot"))
    }

    @Test
    fun moreGoodReportsRaiseItEvenOnTheSameDay() {
        val journal = mutableListOf(report(bigfoot, 90))
        val scores = (1..5).map {
            journal += report(bigfoot, 80)
            specialistScore(journal, "bigfoot")!!
        }
        assertEquals(scores.sorted().distinct(), scores)
        assertTrue(scores.last() >= 80)
    }

    @Test
    fun aWrongNameCountsAgainstBothCreatures() {
        val journal = listOf(report(other, 90), report(bigfoot, 90), report(bigfoot, 50, named = other.answer))
        assertEquals(-33, specialistScore(journal, "bigfoot"))
        assertEquals(-33, specialistScore(journal, other.answerId))
    }

    @Test
    fun itStaysInRange() {
        val start = report(bigfoot, 90)
        val wrong = List(10) { report(bigfoot, 100, named = other.answer) }
        assertEquals(MIN_SPECIALIST, specialistScore(listOf(start) + wrong, "bigfoot"))
        val right = List(300) { report(bigfoot, 100) }
        assertEquals(MAX_SPECIALIST, specialistScore(listOf(start) + right, "bigfoot"))
        assertEquals(0, specialistScore(listOf(start, report(bigfoot, 0)), "bigfoot"))
    }

    @Test
    fun seeingThroughAFalseReportStartsNothing() {
        val bear = FALSE_REPORT_CASES.first()
        val journal = listOf(report(bear, 100))
        assertTrue(confirmedCreatures(journal).isEmpty())
        assertNull(specialistScore(journal, bear.answerId))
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
