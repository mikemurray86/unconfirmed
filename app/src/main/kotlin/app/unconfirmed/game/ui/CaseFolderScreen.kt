package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.stateName
import java.util.Date

/**
 * The folder of cases the player has paused, each the old paper it came from, with how far they'd
 * got. [onResume] takes the case's id.
 */
@Composable
fun CaseFolderScreen(paused: List<ActiveCase>, onResume: (String) -> Unit, onBack: () -> Unit) {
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
            "Cases you're still working",
            fontFamily = HandFont,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            color = Paper,
            modifier = Modifier.semantics { heading() },
        )
        paused.forEachIndexed { index, case ->
            caseById(case.caseId)?.let { PausedCase(case, it, index) { onResume(case.caseId) } }
        }
    }
}

/** One paused case, as the paper it came from: old news by now, with the clues so far pencilled on. */
@Composable
private fun PausedCase(case: ActiveCase, definition: CaseDefinition, index: Int, onResume: () -> Unit) {
    val region = case.region ?: definition.region
    WornSheet(
        seed = case.caseId.hashCode(),
        tilt = if (index % 2 == 0) -0.9f else 0.8f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Masthead(
                stateName(case.state),
                number = null,
                compact = true,
                date = remember(case.startedAtMillis) { case.startedAtMillis?.let(::Date) },
            )
            Text(
                case.title(definition).uppercase(),
                style = HeadStyle.copy(fontSize = 22.sp, color = FadedInk),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(GUTTER)) {
                NewsPhoto(
                    definition.scene,
                    region,
                    definition.id.hashCode(),
                    Modifier.width(116.dp).aspectRatio(NEWS_PHOTO_ASPECT).alpha(0.8f),
                )
                Text(
                    remember(definition, region) { datelined(definition, region, definition.lead) },
                    style = ReportStyle.copy(color = FadedInk),
                    maxLines = REPORT_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Column { ThickRule() }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GUTTER),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${case.cluesFound} of ${case.clues(definition).size} clues\n" +
                        "${formatDistance(case.walkedMeters)} covered",
                    style = NoteStyle,
                    modifier = Modifier.weight(1f),
                )
                InkButton("Resume", onResume)
            }
        }
    }
}

/** How much of the report an old paper shows: enough to remember the case by. */
private const val REPORT_LINES = 9
