package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FalseReportsTest {
    @Test
    fun everyFalseReportEndsOnAnOrdinaryAnimal() {
        assertTrue(FALSE_REPORT_CASES.isNotEmpty())
        for (case in FALSE_REPORT_CASES) {
            assertTrue(case.isFalseReport, "${case.id} ends on a cryptid")
            assertEquals(
                ClueType.entries.toSet(),
                case.clues.map {
                    it.type
                }.toSet(),
                "${case.id} has every kind of clue",
            )
            assertEquals(
                ClueType.entries.toSet(),
                case.answer.traits.keys,
                "${case.id}'s animal has a trait for each clue",
            )
        }
    }

    @Test
    fun falseReportsStayOutOfTheOrdinaryPaper() {
        assertTrue(ALL_CASES.none { it.isFalseReport }, "a false report runs with the setting off")
        val ids = ALL_CASES.map { it.id }.toSet()
        assertTrue(FALSE_REPORT_CASES.none { it.id in ids }, "a false report shares an id with a case")
        for (case in FALSE_REPORT_CASES) assertEquals(case, caseById(case.id), "${case.id} can be found again")
    }

    @Test
    fun falseReportHeadlinesAreTheirOwn() {
        val stories = (ALL_CASES + FALSE_REPORT_CASES).distinctBy { it.story }
        val headlines = stories.flatMap { it.headlines }
        assertEquals(headlines.size, headlines.toSet().size, "no headline is shared between stories")
    }

    @Test
    fun theAnimalsOnlyShowInTheGuideWithTheSettingOn() {
        val case = ALL_CASES.first { ordinaryAnimalsIn(it.state).isNotEmpty() }
        assertTrue(fieldGuideFor(case, falseReports = false).none { it.ordinary })
        val on = fieldGuideFor(case, falseReports = true)
        assertTrue(ordinaryAnimalsIn(case.state).all { animal -> on.any { it.id == animal.id } })
        // A false report has its animals in the guide whatever the setting says.
        val hoax = FALSE_REPORT_CASES.first()
        assertTrue(fieldGuideFor(hoax, falseReports = false).any { it.id == hoax.answerId })
    }

    @Test
    fun aFalseReportsGuideNeverGivesItAway() {
        // Every case in a state with the setting on shows the same animals, so seeing them in the
        // guide says nothing about whether this one's a false report.
        for (hoax in FALSE_REPORT_CASES) {
            val real = ALL_CASES.first { it.state == hoax.state }
            assertEquals(
                fieldGuideFor(real, true).filter { it.ordinary }.map { it.id }.toSet(),
                fieldGuideFor(hoax, true).filter { it.ordinary }.map { it.id }.toSet(),
                hoax.id,
            )
        }
    }

    @Test
    fun falseReportsOnlyRunInTheirOwnState() {
        val state = FALSE_REPORT_CASES.first().state
        assertTrue(falseReportsIn(state).all { it.state == state })
        assertTrue(falseReportsIn(null).isEmpty())
        val hoax = falseReportsIn(state).first()
        assertNotNull(suspectOn(hoax, hoax.answerId))
        assertFalse(suspectOn(hoax, "nobody") != null)
    }

    @Test
    fun theWireCarriesFalseReportsOnlyWithTheSettingOn() {
        val state = FALSE_REPORT_CASES.first().state
        val hoaxes = falseReportsIn(state).map { it.id }.toSet()
        val editions = 0L until 40L
        val off = editions.flatMap { wireFrom(state, emptyList(), it, it) }
        assertTrue(off.none { it.isFalseReport }, "a false report came over the wire with the setting off")
        val on = editions.flatMap { wireFrom(state, emptyList(), it, it, falseReports = true) }
        assertTrue(on.any { it.id in hoaxes }, "no false report ever came over the wire")
        assertTrue(on.filter { it.isFalseReport }.all { it.state == state }, "a state sent another's false report")
        val wired = editions.flatMap { wireCases(null, listOf(state), emptyList(), it, it, falseReports = true) }
        assertTrue(wired.any { it.isFalseReport })
    }
}
