package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FamiliarTest {
    private fun caseOf(definition: CaseDefinition, found: Int) = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = emptyList(),
        cluesFound = found,
        phase = CasePhase.INVESTIGATING,
        clueTypes = definition.clues.map { it.type },
    )

    /** A journal with [reports] perfect reports on [creatureId] after the one that confirmed it. */
    private fun journalFor(creatureId: String, reports: Int): List<JournalEntry> {
        val case = ALL_CASES.first { it.answerId == creatureId }
        return List(reports + 1) { testReport(case, 100, number = it + 1) }
    }

    /** A case, with all its clues found, that a creature with a call could turn up on, and that creature. */
    private val pair: Pair<CaseDefinition, Suspect> = ALL_CASES.firstNotNullOf { definition ->
        definition.suspects.firstOrNull { creature ->
            familiarCallKind(creature) != CALL_NONE &&
                ALL_CASES.any { it.answerId == creature.id } &&
                about(journalFor(creature.id, 10), definition).isNotEmpty()
        }?.let { definition to it }
    }
    private val definition = pair.first
    private val creature = pair.second
    private val expert = journalFor(creature.id, 10)

    private fun about(journal: List<JournalEntry>, definition: CaseDefinition, found: Int = definition.clues.size) =
        familiarsAbout(journal, caseOf(definition, found), definition, FAMILIAR_CALL_SCORE)

    @Test
    fun onlyCreaturesTheCluesRuleOutTurnUp() {
        // An expert in everything, on every case, at every point in it.
        val everything = ALL_CASES.distinctBy { it.answerId }.flatMapIndexed { i, case ->
            List(4) { testReport(case, 100, number = i * 4 + it + 1) }
        }
        ALL_CASES.distinctBy { it.answerId to it.state }.forEach { real ->
            for (found in 0..real.clues.size) {
                val standing = debriefOf(caseOf(real, found), real).standing
                val about = about(everything, real, found)
                assertTrue(about.none { it in standing }, "${real.id} gives something away with $found clues")
                assertFalse(real.answer in about)
                if (found == 0) assertTrue(about.isEmpty())
            }
        }
    }

    @Test
    fun onlyASpecialistsCreaturesTurnUp() {
        assertEquals(listOf(creature.id), about(expert, definition).map { it.id })
        assertTrue(about(emptyList(), definition).isEmpty())
        // Confirmed, but no reports since: a score of 0.
        assertTrue(about(journalFor(creature.id, 0), definition).isEmpty())
        // One perfect report since is a score of 50: enough for its call, but not for the cam.
        val once = journalFor(creature.id, 1)
        assertEquals(FAMILIAR_CALL_SCORE, specialistScore(once, creature.id))
        val case = caseOf(definition, definition.clues.size)
        assertNotNull(familiarCalling(once, case, definition, 10.0, 0.0, 0.0))
        assertNull(familiarOnCam(once, case, definition, 0.0, 0.0) { true })
        assertNotNull(familiarOnCam(expert, case, definition, 0.0, 0.0) { true })
    }

    @Test
    fun eachHappensOnceACase() {
        val case = caseOf(definition, definition.clues.size)
        assertNull(familiarCalling(expert, case.copy(familiarCalled = true), definition, 10.0, 0.0, 0.0))
        assertNull(familiarOnCam(expert, case.copy(familiarCaught = true), definition, 0.0, 0.0) { true })
    }

    @Test
    fun itOnlyCallsAsThePlayerWalks() {
        val case = caseOf(definition, definition.clues.size)
        assertNull(familiarCalling(expert, case, definition, 0.0, 0.0, 0.0))
        assertNull(familiarCalling(expert, case, definition, 10.0, 0.5, 0.0))
    }

    @Test
    fun aCreatureWithNoCallIsNeverHeard() {
        ALL_CASES.distinctBy { it.answerId }.filter { familiarCallKind(it.answer) == CALL_NONE }.forEach { quiet ->
            val journal = journalFor(quiet.answerId, 10)
            ALL_CASES.filter { it.scene == quiet.scene && it.state == quiet.state }.forEach {
                assertNull(familiarCalling(journal, caseOf(it, it.clues.size), it, 10.0, 0.0, 0.0))
            }
        }
    }

    @Test
    fun swimmersStayOffTheCam() {
        val case = caseOf(definition, definition.clues.size)
        assertNull(familiarOnCam(expert, case, definition, 0.0, 0.0) { false })
    }

    @Test
    fun aLettersCaseHasNone() {
        val letter = ALL_CASES.filter { it.answerId == creature.id }.firstNotNullOf {
            letterCase("letter:${creature.id}:${it.id}:0")
        }
        assertTrue(about(expert, letter).isEmpty())
    }

    @Test
    fun theOrdinaryCamNeverPicksAFamiliar() {
        for (i in 0..100) assertTrue(camCatch(0.0, 0.99, i / 100.0) != CamCatch.FAMILIAR)
    }
}
