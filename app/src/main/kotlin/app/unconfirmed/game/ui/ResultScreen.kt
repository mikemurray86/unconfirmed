package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.Debrief
import app.unconfirmed.shared.FameChange
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.Suspect
import app.unconfirmed.shared.debriefOf
import app.unconfirmed.shared.earnedSketch
import app.unconfirmed.shared.fameChangeFrom
import app.unconfirmed.shared.fameOf
import app.unconfirmed.shared.fameTitle
import app.unconfirmed.shared.journalRank
import app.unconfirmed.shared.levelFor
import app.unconfirmed.shared.progressToNext
import app.unconfirmed.shared.shareText
import app.unconfirmed.shared.specialistScore
import app.unconfirmed.shared.stateName
import app.unconfirmed.shared.suspectOn

@Composable
fun ResultScreen(
    case: ActiveCase,
    definition: CaseDefinition,
    journal: List<JournalEntry>,
    onAnotherCase: () -> Unit,
    onOpenJournal: () -> Unit,
    onSketchShown: () -> Unit,
) {
    val answer = definition.answer
    val correct = case.deductionId == answer.id
    val score = case.photoScore ?: 0
    val rank = journalRank(correct, score)
    val named = suspectOn(definition, case.deductionId)?.name ?: "nothing"
    // A false report named right is debunked: there's no creature to rank.
    val stamp = if (answer.ordinary && correct) "Debunked" else rank.label

    val minutes = case.startedAtMillis?.let { start ->
        case.finishedAtMillis?.let { end -> ((end - start) / 60_000).coerceAtLeast(1) }
    }
    val walk = "You covered ${formatDistance(case.walkedMeters)}" +
        (minutes?.let { " in $it min" } ?: "") + "."
    // The report this case filed, to say what it did for the player's name.
    val entry = journal.lastOrNull { it.caseId == case.caseId && it.finishedAtMillis == case.finishedAtMillis }
    val change = entry?.let { fameChangeFrom(journal, it.id) }
    val debrief = remember(case, definition) { debriefOf(case, definition) }

    // Confirming a creature for the first time earns its sketch, which comes before the results.
    if (entry != null && !case.sketchShown && earnedSketch(journal, entry.id)) {
        SketchReveal(answer.id, answer.name, onSketchShown)
        return
    }

    MessageScreen(
        title = "Journal: ${answer.name} — $stamp",
        body = buildString {
            append(
                when {
                    correct && answer.ordinary -> "No cryptid this time, and you saw that. ${definition.solvedNote}"
                    correct -> "You named it correctly. ${definition.solvedNote}"
                    answer.ordinary ->
                        "You named it $named, but this one was no cryptid. What people saw: " +
                            "${answer.name.lowercase()}. ${definition.solvedNote}"
                    // The clues can leave more than one suspect, so a wrong name isn't always a misreading.
                    debrief.standing.any { it.id == case.deductionId } ->
                        "You named it $named. The clues you found fit that too, but it was the " +
                            "${answer.name}. ${definition.solvedNote}"
                    else ->
                        "You named it $named, and that's not what the evidence showed. It was the " +
                            "${answer.name}. ${definition.solvedNote}"
                },
            )
            append("\n\nBest photo: $score of 100.\n")
            append(walk)
        },
        action = "Choose another case" to onAnotherCase,
        secondary = "Open journal" to onOpenJournal,
        detail = {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                val title = entry?.let { fameTitle(levelFor(fameOf(journal)).number) }
                val text = remember(case, definition) { shareText(definition, case.deductionId, score) }
                ShareableReport(case, definition, stamp, title, text)
                DebriefNotes(debrief, case.clues(definition).size)
                if (entry != null && change != null) {
                    FameLine(change, journal, entry, "${answer.name} in ${stateName(definition.state)}")
                }
                val specialist = if (answer.ordinary) null else specialistScore(journal, answer.id)
                if (specialist != null) {
                    Text(
                        "Your ${answer.name} specialist score: ${signed(specialist)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (specialist < 0) RedPencil else BluePencil,
                    )
                }
            }
        },
    )
}

/** What each clue ruled out and who that left, so the player can see how the case could be reasoned through. */
@Composable
private fun DebriefNotes(debrief: Debrief, cluesTotal: Int) {
    if (debrief.findings.isEmpty()) return
    val missed = cluesTotal - debrief.findings.size
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "What the clues said",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        debrief.findings.forEach { (clue, ruledOut) ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${clue.type.title}: ") }
                    append(if (ruledOut.isEmpty()) "fit everyone." else "ruled out ${listed(ruledOut)}.")
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            buildString {
                append("That left ")
                append(if (debrief.standing.size == 1) "only " else "")
                append("${listed(debrief.standing)}.")
                if (debrief.standing.size > 1) append(" The rest was up to your photo.")
                if (missed > 0) {
                    append(if (missed == 1) " One clue was" else " $missed clues were")
                    append(" still out there when you met it.")
                }
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        if (debrief.crossedOutInError.isNotEmpty()) {
            Text(
                "Your notes had ${listed(debrief.crossedOutInError)} crossed out, but every clue you found fit.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Suspects' names in a sentence: "Bigfoot, Mothman and Dogman". */
private fun listed(suspects: List<Suspect>): String {
    val names = suspects.map { it.name }
    return if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()
}

/**
 * What the case did for the player's name: a line of pencil towards the next level, with what this
 * case added drawn in amber, or what a wrong name took away rubbed back in red.
 */
@Composable
private fun FameLine(change: FameChange, journal: List<JournalEntry>, entry: JournalEntry, story: String) {
    val after = fameOf(journal)
    val before = fameOf(journal - entry)
    val level = levelFor(after)
    val sameLevel = levelFor(before).number == level.number
    val now = progressToNext(after)
    val was = when {
        sameLevel -> progressToNext(before)
        after > before -> 0f
        else -> 1f
    }
    val note = when {
        change.wrong -> "The Ledger will be printing a correction. The wrong name cost you some of your own."
        change.atBest -> "Word of the $story is already out, so this added nothing to your name. A sharper photo would."
        level.number > levelFor(before).number ->
            "Your name is getting around. See what the Ledger makes of your report tomorrow."
        else -> "The Ledger has your report. See what it makes of it in tomorrow's paper."
    }
    val title = fameTitle(level.number)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val color = if (change.wrong) RedPencil else Color.Unspecified
        Text(note, style = MaterialTheme.typography.bodyLarge, color = color)
        Text("The papers call you: $title", style = MaterialTheme.typography.bodyMedium, color = BluePencil)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .semantics { contentDescription = "Your name with the papers, as $title" },
        ) {
            val y = size.height / 2
            val stroke = 5.dp.toPx()
            fun line(from: Float, to: Float, color: Color) {
                if (to <= from) return
                drawLine(color, Offset(size.width * from, y), Offset(size.width * to, y), stroke, StrokeCap.Round)
            }
            line(0f, 1f, Ink.copy(alpha = 0.12f))
            if (now >= was) {
                line(0f, was, BluePencil)
                line(was, now, Amber)
            } else {
                line(0f, now, BluePencil)
                line(now, was, RedPencil.copy(alpha = 0.45f))
            }
        }
    }
}
