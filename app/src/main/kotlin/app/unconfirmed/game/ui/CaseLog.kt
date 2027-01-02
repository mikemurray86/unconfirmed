package app.unconfirmed.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.JournalRank
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.fameTitleAt
import app.unconfirmed.shared.isFalseReport
import app.unconfirmed.shared.regionOf
import app.unconfirmed.shared.reportLog
import app.unconfirmed.shared.stateName
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val REGISTER = "Register of Reports"

/**
 * The Case Log: a printed register of every report the author has filed, newest first under a
 * heading for each month, one line each, so years of casework still fit. [creatureId] narrows it
 * to one creature's reports.
 */
@Composable
internal fun RegisterPage(
    side: PageSide,
    entries: List<JournalEntry>,
    creatureId: String?,
    onClearCreature: () -> Unit,
    /** The report open on the facing page, when the book lies open on a wide screen. */
    selected: String?,
    onOpen: (String) -> Unit,
) {
    val months = reportLog(entries, creatureId)
    val creatureName = creatureId?.let { id -> entries.firstOrNull { it.creatureId == id }?.creatureName }
    BookPage(side, CRYPTIPEDIA, REGISTER, folio = "ii") {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 16.dp, bottom = PAGE_END)) {
            item(key = "title") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    SmallCaps("The Case Log", size = 20, spacing = 3f, bold = true, textAlign = TextAlign.Center)
                    BookItalic(
                        "Being a register of every report filed by the author",
                        size = 13,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (creatureName != null) {
                        CrossReference("Showing the $creatureName only. Show every report ×", onClearCreature)
                    }
                    if (months.isEmpty()) {
                        BookItalic(
                            "No reports filed yet. Close a case and it will be entered here.",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 18.dp),
                        )
                    }
                }
            }
            months.forEach { month ->
                item(key = "month-${month.year}-${month.month}") { RubricHeading(monthTitle(month.year, month.month)) }
                items(month.entries, key = { it.id }) { entry ->
                    RegisterLine(entry, showCreature = creatureId == null, selected = entry.id == selected, onOpen)
                }
            }
        }
    }
}

/** "December 2026", in the phone's language. */
private fun monthTitle(year: Int, month: Int): String {
    val day = Calendar.getInstance().apply {
        clear()
        set(year, month - 1, 1)
    }
    return SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(day.time)
}

/**
 * One report as an entry in the register: its headline, when and where, and the verdict, printed in
 * small capitals: its rank if the author named it right, or Misnamed. Tapping it turns to the slip.
 */
@Composable
internal fun RegisterLine(entry: JournalEntry, showCreature: Boolean, selected: Boolean, onOpen: (String) -> Unit) {
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.finishedAtMillis))
    val details = listOfNotNull(date, entry.creatureName.takeIf { showCreature }, stateName(entry.state))
    val (verdict, ink) = verdictOf(entry)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(Color(0xFFEADCC0)) else Modifier)
            .drawBehind {
                val y = size.height
                drawLine(Ink.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 0.6.dp.toPx())
            }
            .semantics(mergeDescendants = true) {
                contentDescription = "${entry.caseTitle}, " + details.joinToString(", ") + ", $verdict"
            }
            .clickable(role = Role.Button) { onOpen(entry.id) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                entry.caseTitle,
                fontFamily = BookFont,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BookItalic(details.joinToString(" · "), size = 12, color = Ink.copy(alpha = 0.6f))
        }
        SmallCaps(verdict, size = 10, color = ink, spacing = 1.4f)
    }
}

/** What the register records of a report: its rank, Debunked, or Misnamed, and the ink for it. */
private fun verdictOf(entry: JournalEntry): Pair<String, Color> = when {
    entry.correct && caseById(entry.caseId)?.isFalseReport == true -> "Debunked" to Rubric
    entry.correct -> entry.rank.label to rankInk(entry.rank)
    else -> "Misnamed" to Rubric
}

/** A report's typed slip, tipped into the book on a page of its own, with a button to share it. */
@Composable
internal fun ReportPage(entry: JournalEntry, journal: List<JournalEntry>, side: PageSide) {
    val definition = caseById(entry.caseId)
    BookPage(side, REGISTER, stateName(entry.state), folio = null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 18.dp, bottom = PAGE_END)) {
            ReportSlip(entry)
            // A case that's no longer in the game has nothing left to draw its card from.
            if (definition != null) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp)) {
                    SharePastReport(entry, definition, fameTitleAt(journal, entry))
                }
            }
        }
    }
}

/** A report's stamp: its rank, or Debunked for a false report seen through. */
@Composable
internal fun EntryStamp(entry: JournalEntry, modifier: Modifier = Modifier, angle: Float = 6f, size: Int = 13) {
    if (entry.correct && caseById(entry.caseId)?.isFalseReport == true) {
        RubberStamp("Debunked", RedPencil, modifier, angle, size)
    } else {
        RubberStamp(entry.rank.label, rankInk(entry.rank), modifier, angle, size)
    }
}

/** Inks for each rank that read on paper. */
internal fun rankInk(rank: JournalRank): Color = when (rank) {
    JournalRank.RUMORED -> Color(0xFF857A68)
    JournalRank.SIGHTED -> BluePencil
    JournalRank.DOCUMENTED -> Color(0xFFB0701A)
    JournalRank.CONFIRMED -> Color(0xFF3E7A35)
}

/** A typed report, clipped into the journal, with the photos from that encounter. */
@Composable
internal fun ReportSlip(entry: JournalEntry) {
    var viewing by rememberSaveable { mutableStateOf<Int?>(null) }
    val scene = caseById(entry.caseId)?.scene
    val region = entry.region ?: regionOf(entry.state)
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.finishedAtMillis))
    val minutes = entry.startedAtMillis?.let { ((entry.finishedAtMillis - it) / 60_000).coerceAtLeast(1) }
    val tilt = tiltFor(entry.id, 1.2f)
    Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
        PaperSheet(
            fill = Card,
            seed = entry.id.hashCode(),
            tilt = tilt,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("FIELD REPORT", fontFamily = FieldFont, fontSize = 11.sp, letterSpacing = 2.sp, color = RedPencil)
                Row(verticalAlignment = Alignment.Top) {
                    Text(entry.caseTitle, fontFamily = FieldFont, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    EntryStamp(entry)
                }
                Text(
                    "$date · ${stateName(entry.state)}",
                    fontFamily = FieldFont,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = Ink.copy(alpha = 0.65f),
                )
                Text(
                    "Clues ${entry.cluesFound} of ${entry.cluesTotal} · photo ${entry.photoScore} of 100 · " +
                        formatDistance(entry.walkedMeters) + " covered" +
                        (minutes?.let { " in $it min" } ?: ""),
                    fontFamily = FieldFont,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                if (entry.clueIds.isNotEmpty()) {
                    val definition = caseById(entry.caseId)
                    val found = entry.clueIds.mapNotNull { id ->
                        definition?.clues?.firstOrNull { it.id == id }?.type?.title
                    }
                    Text(
                        "Found: " + found.joinToString(", "),
                        fontFamily = FieldFont,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
                Text(
                    if (entry.correct) {
                        "Named it correctly."
                    } else {
                        "Said it was the ${entry.namedName ?: "nothing"}. It was the ${entry.creatureName}."
                    },
                    fontFamily = HandFont,
                    fontSize = 18.sp,
                    color = if (entry.correct) BluePencil else RedPencil,
                )
                if (scene != null && entry.photos.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        entry.photos.forEachIndexed { index, photo ->
                            PhotoPrint(
                                photo,
                                entry.creatureId,
                                scene,
                                region,
                                width = 88.dp,
                                caption = null,
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = tiltFor("${entry.id}-$index", 5f)
                                },
                                onOpen = { viewing = index },
                            )
                        }
                    }
                }
            }
        }
        TapeStrip(Modifier.align(Alignment.TopCenter), angle = tilt * 4)
    }
    val open = viewing?.let { entry.photos.getOrNull(it) }
    if (open != null && scene != null) {
        PhotoViewer(open, entry.creatureId, scene, region) { viewing = null }
    }
}
