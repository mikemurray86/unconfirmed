package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MailbagTest {
    /** A player who has confirmed every creature in the paper. */
    private val everything = ALL_CASES.mapIndexed { i, case -> testReport(case, 90, number = i) }
    private val hour = 60 * 60 * 1000L

    private val letters: List<Letter> =
        (1L..1_000L).mapNotNull { newLetter(everything, emptyList(), SeededRandom(it)) }.distinct()

    private fun out(letter: Letter, clues: Int = 0) = ActiveCase(
        caseId = letter.caseId,
        state = "MT",
        slot = 0,
        bearings = emptyList(),
        cluesFound = clues,
        phase = CasePhase.INVESTIGATING,
        clueTypes = listOf(letter.clueType),
        falseReports = true,
    )

    @Test
    fun theMailbagOpensWithTheFirstConfirmedCryptid() {
        val case = ALL_CASES.first()
        val sighted = listOf(testReport(case, 60, number = 1))
        assertFalse(mailbagOpen(sighted))
        assertNull(newLetter(sighted, emptyList(), SeededRandom(1)))
        val confirmed = sighted + testReport(case, 90, number = 2)
        assertTrue(mailbagOpen(confirmed))
        val letter = assertNotNull(newLetter(confirmed, emptyList(), SeededRandom(1)))
        assertEquals(case.answerId, letter.claimId)
        // The only creature they've confirmed already has a letter about it.
        assertNull(newLetter(confirmed, listOf(letter), SeededRandom(2)))
    }

    @Test
    fun seeingThroughAFalseReportBringsNoLetters() {
        val bear = FALSE_REPORT_CASES.first()
        assertFalse(mailbagOpen(listOf(testReport(bear, 100, number = 1))))
    }

    @Test
    fun aLetterIsAPlayableCaseWithOneClue() {
        for (letter in letters) {
            val case = assertNotNull(caseById(letter.caseId), letter.caseId)
            assertTrue(case.isLetter)
            val clue = out(letter).clues(case).single()
            assertEquals(letter.clueType, clue.type)
            assertNotNull(case.traitOf(clue))
            assertFalse("%" in case.lead, case.lead)
            assertNotNull(suspectOn(case, letter.claimId), "${letter.caseId} claims a creature not in its field guide")
        }
    }

    @Test
    fun aLetterIsAlwaysAboutAConfirmedCryptid() {
        val confirmed = confirmedCreatures(everything)
        assertTrue(letters.all { it.claimId in confirmed })
        assertTrue(letters.none { suspectOn(caseById(it.caseId)!!, it.claimId)!!.ordinary })
    }

    @Test
    fun aMistakenReaderSawAnOrdinaryAnimalTheClueGivesAway() {
        val mistaken = letters.filter { it.claimId != caseById(it.caseId)!!.answerId }
        assertTrue(mistaken.size > letters.size / 10, "only ${mistaken.size} of ${letters.size} letters were mistaken")
        for (letter in mistaken) {
            val case = caseById(letter.caseId)!!
            assertTrue(case.isFalseReport, letter.caseId)
            val claimed = suspectOn(case, letter.claimId)!!
            assertTrue(claimed.traits[letter.clueType] != case.answer.traits[letter.clueType], letter.caseId)
        }
    }

    @Test
    fun aLetterCaseAlwaysListsTheAnimals() {
        // Every letter's field guide has them, so seeing them there never says it's a false report.
        val truthful = letters.filter { !caseById(it.caseId)!!.isFalseReport }
        for (letter in truthful) {
            val case = caseById(letter.caseId)!!
            val animals = ordinaryAnimalsIn(case.state)
            assertTrue(fieldGuideFor(case, out(letter).falseReports).containsAll(animals), letter.caseId)
        }
        // None of the animals live in Hawaii, so no letter from there is ever mistaken.
        val without = truthful.map { caseById(it.caseId)!!.state }.filter { ordinaryAnimalsIn(it).isEmpty() }
        assertEquals(setOf("HI"), without.toSet())
    }

    @Test
    fun everyTraitHasLetterWords() {
        val missing = (ALL_CASES + FALSE_REPORT_CASES).flatMap { it.answer.traits.entries }
            .map { it.key to it.value }.distinct().filter { it !in LETTER_CLUES }
        assertEquals(emptyList(), missing)
    }

    private fun wordsOf(caseId: String) = letterWords(caseId, caseById(caseId)!!.scene)

    @Test
    fun aFullMailbagNeverRepeatsALine() {
        for (seed in 1L..200L) {
            val random = SeededRandom(seed)
            val bag = Mailbag().delivered(0) { newLetter(everything, it, random) }
                .delivered(100 * LETTER_HOURS * hour) { newLetter(everything, it, random) }
            val words = bag.letters.map { wordsOf(it.caseId) }
            for ((i, one) in words.withIndex()) {
                assertTrue(words.drop(i + 1).all { one.linesShared(it) == 0 }, "seed $seed repeats a line")
            }
        }
    }

    @Test
    fun aReaderNeverHasBothAWifeAndAHusband() {
        val texts = Scene.entries.flatMap { scene ->
            (1..5_000).map { letterWords("letter:test:$scene:$it", scene).text("Bigfoot") }
        }
        val (wives, others) = texts.partition { "my wife" in it.lowercase() }
        assertEquals(emptyList(), wives.filter { "my husband" in it.lowercase() })
        assertTrue(wives.isNotEmpty())
        assertTrue(others.any { "my husband" in it.lowercase() })
    }

    @Test
    fun lettersAboutTheSameCryptidAreWordedDifferently() {
        // A player with one confirmed cryptid, answering every letter as it comes.
        var journal = listOf(testReport(ALL_CASES.first(), 90, number = 1))
        val random = SeededRandom(1)
        val leads = List(20) { i ->
            val case = caseById(newLetter(journal, emptyList(), random)!!.caseId)!!
            journal = journal + testReport(case, 90, number = i + 2)
            case.lead
        }
        assertEquals(leads.size, leads.distinct().size)
    }

    @Test
    fun aLetterFromBeforeWordingsStillOpens() {
        val case = ALL_CASES.first()
        val old = assertNotNull(caseById("letter:${case.answerId}:${case.id}"))
        assertTrue(old.isLetter)
        assertEquals(case.answerId, old.answerId)
    }

    @Test
    fun aLetterStartsHalfwayToTheCreature() {
        val letter = letters.first()
        val case = caseById(letter.caseId)!!
        assertEquals(LETTER_HEAT, heatOf(out(letter), case))
        assertEquals(LETTER_HEAT + HEAT_PER_CLUE, heatOf(out(letter, clues = 1), case))
        assertTrue(canBeSighted(out(letter, clues = 1)))
        assertEquals(1, EncounterSetup.forSighting(false, cluesFound = 1).shots)
    }

    /** Writes a letter about a different confirmed creature each time. */
    private fun write(seed: Long): (List<Letter>) -> Letter? = { bag -> newLetter(everything, bag, SeededRandom(seed)) }

    @Test
    fun lettersComeOnATimer() {
        val first = Mailbag().delivered(0, write(1))
        assertEquals(1, first.letters.size)
        assertEquals(first, first.delivered(LETTER_HOURS * hour - 1, write(2)))
        val second = first.delivered(LETTER_HOURS * hour + 5, write(3))
        assertEquals(2, second.letters.size)
        assertEquals(LETTER_HOURS * hour, second.lastAtMillis)
        // Away for a day: the ones that came in the meantime are waiting.
        assertEquals(5, second.delivered(4 * LETTER_HOURS * hour, write(4)).letters.size)
    }

    @Test
    fun theMailbagHoldsOnlySoMany() {
        val full = Mailbag().delivered(0, write(1)).delivered(100 * LETTER_HOURS * hour, write(2))
        assertEquals(MAX_LETTERS, full.letters.size)
        assertEquals(MAX_LETTERS, full.letters.map { it.claimId }.distinct().size)
        // The clock waits while it's full, so emptying it doesn't bring one straight away.
        val emptied = full.without(full.letters.first().caseId)
        assertEquals(emptied, emptied.delivered(100 * LETTER_HOURS * hour + 1, write(3)))
        assertEquals(MAX_LETTERS, emptied.delivered(101 * LETTER_HOURS * hour, write(3)).letters.size)
        val first = full.letters.first()
        assertEquals(MAX_LETTERS - 1, full.waiting(listOf(first.caseId)).size)
    }

    @Test
    fun aRegionalCryptidsLettersComeFromAllOverItsRange() {
        val bigfoot = everything.filter { it.creatureId == "bigfoot" }.take(1)
        val from = (1L..300L).map {
            caseById(newLetter(bigfoot, emptyList(), SeededRandom(it))!!.caseId)!!.state
        }.toSet()
        val range = ALL_CASES.filter { it.answerId == "bigfoot" }.map { it.state }.toSet()
        assertTrue(from.size > range.size / 2, "letters came from only ${from.size} of ${range.size} states")
        assertTrue(from.all { it in range })
    }

    @Test
    fun aLetterNeverPushesAStoryBackInThePaper() {
        val cases = casesIn("MT")
        assertEquals(runToday(cases, 1), runToday(cases, 1, solved = listOf(letters.first().caseId)))
    }
}
