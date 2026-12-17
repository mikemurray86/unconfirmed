package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DebriefTest {
    private fun suspect(id: String, prints: String?, call: String?) = Suspect(
        id,
        id,
        "",
        listOfNotNull(prints?.let { ClueType.FOOTPRINTS to it }, call?.let { ClueType.AUDIO to it }).toMap(),
    )

    private val definition = CaseDefinition(
        id = "test",
        state = "MT",
        scene = Scene.TIMBER,
        headlines = listOf("Test"),
        teasers = listOf("Test"),
        lead = "",
        clues = listOf(Clue("prints", ClueType.FOOTPRINTS, ""), Clue("audio", ClueType.AUDIO, "")),
        suspects = listOf(
            suspect("answer", PRINTS_DEEP, CALL_HOWL),
            suspect("twin", PRINTS_DEEP, CALL_HOWL),
            suspect("quiet", PRINTS_DEEP, CALL_NONE),
            suspect("hooved", PRINTS_HOOVES, CALL_HOWL),
            suspect("unknown", null, null),
        ),
        answerId = "answer",
        solvedNote = "",
    )

    private fun case(found: Int) = ActiveCase(
        caseId = "test",
        state = "MT",
        slot = 0,
        bearings = listOf(0.0, 0.0),
        cluesFound = found,
        phase = CasePhase.DONE,
        clueTypes = listOf(ClueType.FOOTPRINTS, ClueType.AUDIO),
    )

    private fun List<Suspect>.ids() = map { it.id }

    @Test
    fun eachClueRulesOutWhoItDoesNotFit() {
        val debrief = debriefOf(case(2), definition)
        assertEquals(listOf(listOf("hooved"), listOf("quiet")), debrief.findings.map { it.ruledOut.ids() })
        assertEquals(listOf("answer", "twin", "unknown"), debrief.standing.ids())
    }

    @Test
    fun onlyTheCluesFoundCount() {
        val debrief = debriefOf(case(1), definition)
        assertEquals(1, debrief.findings.size)
        assertEquals(listOf("answer", "twin", "quiet", "unknown"), debrief.standing.ids())
    }

    @Test
    fun crossingOutSomeoneTheCluesFitIsPointedOut() {
        val marks = listOf("answer", "hooved").associateWith { SuspectMark.CROSSED_OUT } + ("twin" to SuspectMark.MAYBE)
        val debrief = debriefOf(case(2).copy(suspectMarks = marks), definition)
        assertEquals(listOf("answer"), debrief.crossedOutInError.ids())
    }

    @Test
    fun theAnswerIsAlwaysLeftStanding() {
        (ALL_CASES + FALSE_REPORT_CASES).forEach { real ->
            val all = case(real.clues.size).copy(clueTypes = real.clues.map { it.type })
            val standing = debriefOf(all, real).standing
            assertTrue(real.answer in standing, "${real.id} rules out its own answer")
        }
    }
}
