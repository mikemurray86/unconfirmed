package app.unconfirmed.shared

/*
 * The debrief goes over the evidence once the creature is named: what each clue ruled out, and who
 * was left. It's only for a finished case, since it gives the reasoning away.
 */

/** A [clue] the player found, and the suspects it [ruledOut]. */
data class ClueFinding(val clue: Clue, val ruledOut: List<Suspect>)

/**
 * The evidence on a finished case. [standing] are the suspects every clue found still fits, the
 * answer always among them. [crossedOutInError] are those of them the player had crossed out in
 * their notes.
 */
data class Debrief(val findings: List<ClueFinding>, val standing: List<Suspect>, val crossedOutInError: List<Suspect>)

/**
 * Goes over the clues found on [case]. A clue rules out a suspect known to show something else. One
 * with nothing known for that kind of clue can't be ruled out by it.
 */
fun debriefOf(case: ActiveCase, definition: CaseDefinition): Debrief {
    val guide = fieldGuideFor(definition, case.falseReports)
    val findings = foundClues(case, definition).map { clue ->
        val shown = definition.traitOf(clue)
        ClueFinding(
            clue,
            guide.filter { suspect ->
                val trait = suspect.traits[clue.type]
                shown != null && trait != null && trait != shown
            },
        )
    }
    val ruledOut = findings.flatMap { it.ruledOut }.map { it.id }.toSet()
    val standing = guide.filter { it.id !in ruledOut }
    return Debrief(findings, standing, standing.filter { case.suspectMarks[it.id] == SuspectMark.CROSSED_OUT })
}
