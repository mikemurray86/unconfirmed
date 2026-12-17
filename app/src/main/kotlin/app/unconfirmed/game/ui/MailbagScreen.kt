package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.Letter
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.stateName

/**
 * The player's mailbag: the readers' [letters] waiting for them, each a short case to go out on.
 * [onChoose] takes the letter's case id.
 */
@Composable
fun MailbagScreen(letters: List<Letter>, onChoose: (String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .desk()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .readable()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        InkButton("← Back", onBack, fill = Paper)
        Text(
            "Mailbag",
            fontFamily = HandFont,
            fontSize = 32.sp,
            color = Paper,
            modifier = Modifier.semantics { heading() },
        )
        if (letters.isEmpty()) {
            Text("No letters waiting.", fontFamily = HandFont, fontSize = 18.sp, color = Paper.copy(alpha = 0.8f))
        }
        letters.forEach { letter ->
            caseById(letter.caseId)?.let { LetterSheet(it) { onChoose(letter.caseId) } }
        }
    }
}

/** One letter, as it came. */
@Composable
private fun LetterSheet(case: CaseDefinition, onChoose: () -> Unit) {
    PaperSheet(seed = case.id.hashCode(), tilt = tiltFor(case.id, 0.8f), modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .ruledLines(margin = 32.dp)
                .padding(start = 40.dp, end = 16.dp, top = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stateName(case.state),
                fontFamily = HandFont,
                fontSize = 16.sp,
                color = Ink.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.End),
            )
            Text(case.lead, fontFamily = HandFont, fontSize = 19.sp, lineHeight = 28.sp)
            InkButton("Look into it", onChoose, Modifier.align(Alignment.End))
        }
    }
}
