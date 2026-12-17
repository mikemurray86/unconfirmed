package app.unconfirmed.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.Clue
import app.unconfirmed.shared.NOTES_LIMIT
import app.unconfirmed.shared.Suspect
import app.unconfirmed.shared.SuspectMark
import app.unconfirmed.shared.fieldGuideFor
import app.unconfirmed.shared.foundClues
import app.unconfirmed.shared.isLetter

/**
 * The player's field notes, opened from the toolbar over the scene: the story from the paper, the
 * clues so far, somewhere to write, and the suspects to cross out or keep an eye on. The game never says whether the notes
 * are right. [onReread] opens a clue, by its number from 1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldNotesSheet(
    case: ActiveCase,
    definition: CaseDefinition,
    onReread: (Int) -> Unit,
    onMark: (String, SuspectMark?) -> Unit,
    onNotes: (String) -> Unit,
    onClose: () -> Unit,
) {
    val clues = foundClues(case, definition)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
        contentColor = Ink,
        dragHandle = { BottomSheetDefaults.DragHandle(color = Ink.copy(alpha = 0.4f)) },
    ) {
        Column(
            Modifier
                .imePadding()
                .verticalScroll(rememberScrollState())
                .readable()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Field notes", fontFamily = HandFont, fontSize = 32.sp, lineHeight = 36.sp)

            // The story or letter that started it, as it was written: the first thing there is to go on.
            NotesHeading(if (definition.isLetter) "What the letter said" else "What the paper said")
            Text(case.title(definition), fontFamily = HeadlineFont, fontSize = 18.sp, lineHeight = 21.sp)
            Text(definition.lead, fontFamily = HandFont, fontSize = 17.sp, lineHeight = 21.sp)

            NotesHeading("What I've found")
            if (clues.isEmpty()) {
                PencilText("Nothing yet. Each clue you find goes in here.")
            } else {
                clues.forEachIndexed { index, clue -> NotedClue(clue) { onReread(index + 1) } }
            }

            NotesHeading("What I think")
            NotesField(case.notes, onNotes)

            NotesHeading("Who it could be")
            PencilText("Mark them up however you like. Nobody will say if you're right while the case is open.")
            fieldGuideFor(definition, case.falseReports).forEach { suspect ->
                NotedSuspect(suspect, case.suspectMarks[suspect.id]) { onMark(suspect.id, it) }
            }
        }
    }
}

@Composable
private fun NotesHeading(text: String) {
    Text(
        text,
        fontFamily = HandFont,
        fontSize = 22.sp,
        color = RedPencil,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun PencilText(text: String) {
    Text(text, fontFamily = HandFont, fontSize = 17.sp, lineHeight = 21.sp, color = BluePencil)
}

/** A clue as the player noted it down. Tapping it opens its picture. */
@Composable
private fun NotedClue(clue: Clue, onReread: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Look at it again", onClick = onReread)
            .padding(vertical = 4.dp),
    ) {
        Text(clue.type.title, fontFamily = FieldFont, fontSize = 15.sp)
        Text(clue.text, fontFamily = HandFont, fontSize = 17.sp, lineHeight = 21.sp)
    }
}

/** Somewhere to write. What's typed is held here too, so the cursor never waits on the save. */
@Composable
private fun NotesField(saved: String, onNotes: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(saved) }
    BasicTextField(
        value = text,
        onValueChange = {
            text = it.take(NOTES_LIMIT)
            onNotes(text)
        },
        textStyle = TextStyle(fontFamily = HandFont, fontSize = 19.sp, lineHeight = 25.sp, color = BluePencil),
        cursorBrush = SolidColor(BluePencil),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { field ->
            Box {
                if (text.isEmpty()) {
                    Text(
                        "Write anything here.",
                        fontFamily = HandFont,
                        fontSize = 19.sp,
                        color = Ink.copy(alpha = 0.6f),
                    )
                }
                field()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .semantics { contentDescription = "Your notes on this case" }
            .drawBehind {
                val y = size.height - 1.dp.toPx()
                drawLine(Ink.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            },
    )
}

/** A suspect with the player's [mark] beside it. Once crossed out, only the name is left. */
@Composable
private fun NotedSuspect(suspect: Suspect, mark: SuspectMark?, onMark: (SuspectMark?) -> Unit) {
    val crossed = mark == SuspectMark.CROSSED_OUT
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            suspect.name,
            fontFamily = HandFont,
            fontSize = 21.sp,
            color = if (crossed) Ink.copy(alpha = 0.6f) else Ink,
            textDecoration = if (crossed) TextDecoration.LineThrough else null,
        )
        if (!crossed) Text(suspect.entry, fontFamily = HandFont, fontSize = 17.sp, lineHeight = 21.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MarkToggle("Maybe", mark == SuspectMark.MAYBE, BluePencil, "${suspect.name}: maybe") {
                onMark(SuspectMark.MAYBE.takeIf { _ -> it })
            }
            MarkToggle("Cross out", crossed, RedPencil, "Cross out ${suspect.name}") {
                onMark(SuspectMark.CROSSED_OUT.takeIf { _ -> it })
            }
        }
    }
}

/** A small pencilled box that fills in when it's [on]. */
@Composable
private fun MarkToggle(text: String, on: Boolean, color: Color, description: String, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier
            .toggleable(on, role = Role.Checkbox, onValueChange = onChange)
            .semantics { contentDescription = description }
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (on) "✓ $text" else text,
            fontFamily = HandFont,
            fontSize = 17.sp,
            color = if (on) Paper else color,
            modifier = Modifier
                .background(if (on) color else Color.Transparent, shape)
                .border(1.5.dp, color, shape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}
