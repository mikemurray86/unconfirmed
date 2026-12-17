package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class FieldNotesTest {
    private val definition = casesIn("MT").first()
    private val case = ActiveCase(
        caseId = definition.id,
        state = "MT",
        slot = 0,
        bearings = listOf(0.0, 0.0, 0.0),
        phase = CasePhase.INVESTIGATING,
        clueTypes = definition.clues.map { it.type }.take(CLUES_PER_CASE),
    )

    @Test
    fun aMarkReplacesTheOneBeforeItAndCanBeRubbedOut() {
        val id = definition.suspects.first().id
        val maybe = withMark(case, id, SuspectMark.MAYBE)
        assertEquals(mapOf(id to SuspectMark.MAYBE), maybe.suspectMarks)
        val crossed = withMark(maybe, id, SuspectMark.CROSSED_OUT)
        assertEquals(mapOf(id to SuspectMark.CROSSED_OUT), crossed.suspectMarks)
        assertTrue(withMark(crossed, id, null).suspectMarks.isEmpty())
    }

    @Test
    fun notesAreCutOffAtTheLimit() {
        assertEquals(NOTES_LIMIT, withNotes(case, "x".repeat(NOTES_LIMIT + 50)).notes.length)
    }

    @Test
    fun notesAreFixedOnceTheCreatureIsNamed() {
        val done = case.copy(phase = CasePhase.DONE)
        assertEquals(done, withNotes(done, "too late"))
        assertEquals(done, withMark(done, definition.answerId, SuspectMark.MAYBE))
    }

    /** Marks never change how soon the creature shows itself, or they'd say whether they're right. */
    @Test
    fun notesNeverChangeTheHeat() {
        val noted = definition.suspects.fold(withNotes(case, "It's the first one.")) { noted, suspect ->
            withMark(noted, suspect.id, SuspectMark.CROSSED_OUT)
        }
        assertEquals(heatOf(case, definition), heatOf(noted, definition))
    }

    @Test
    fun notesAreSavedAndOldSavesHaveNone() {
        val noted = withNotes(withMark(case, definition.answerId, SuspectMark.MAYBE), "Big feet.")
        val saved = Json.encodeToString(ActiveCase.serializer(), noted)
        assertEquals(noted, Json.decodeFromString(ActiveCase.serializer(), saved))
        val old = Json.encodeToString(ActiveCase.serializer(), case)
        assertTrue("suspectMarks" !in old && "notes" !in old)
        assertEquals(case, Json.decodeFromString(ActiveCase.serializer(), old))
    }
}
