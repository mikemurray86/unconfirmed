package app.unconfirmed.shared

import kotlinx.serialization.Serializable

/*
 * Field notes are the player's own working-out on a case: which suspects they've crossed out or
 * have an eye on, and whatever they want to write down. The game never checks them or acts on
 * them while the case is open, so they can't give anything away.
 */

/** What the player has pencilled beside a suspect. */
@Serializable
enum class SuspectMark(val label: String) {
    MAYBE("Maybe"),
    CROSSED_OUT("Crossed out"),
}

/** The most the player can write on one case. */
const val NOTES_LIMIT = 1_000

/** Notes can be changed until the creature is named. */
fun canTakeNotes(case: ActiveCase): Boolean = case.phase == CasePhase.INVESTIGATING || case.phase == CasePhase.NAMING

/** [case] with [mark] beside the suspect [id], in place of any mark there was, or with none for null. */
fun withMark(case: ActiveCase, id: String, mark: SuspectMark?): ActiveCase = when {
    !canTakeNotes(case) -> case
    mark == null -> case.copy(suspectMarks = case.suspectMarks - id)
    else -> case.copy(suspectMarks = case.suspectMarks + (id to mark))
}

/** [case] with [text] as its written notes, cut off at [NOTES_LIMIT]. */
fun withNotes(case: ActiveCase, text: String): ActiveCase =
    if (canTakeNotes(case)) case.copy(notes = text.take(NOTES_LIMIT)) else case
