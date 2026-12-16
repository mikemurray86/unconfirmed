package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.FameChange
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.earnedSketch
import app.unconfirmed.shared.fameChangeFrom
import app.unconfirmed.shared.fameOf
import app.unconfirmed.shared.fameTitle
import app.unconfirmed.shared.journalRank
import app.unconfirmed.shared.levelFor
import app.unconfirmed.shared.progressToNext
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
        detail = if (entry != null && change != null) {
            { FameLine(change, journal, entry, "${answer.name} in ${stateName(definition.state)}") }
        } else {
            null
        },
    )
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
        change.wrong -> "The Ledger ran a correction. Naming the wrong creature cost you some of your name."
        change.atBest -> "The Ledger already has its story on the $story. A sharper photo would add to it."
        level.number > levelFor(before).number -> "The Ledger ran your report, and your name is getting around."
        else -> "The Ledger ran your report. Word of it is spreading."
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
