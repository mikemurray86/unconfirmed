package app.unconfirmed.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.CreaturePage
import app.unconfirmed.shared.Evidence
import app.unconfirmed.shared.FameStanding
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.JournalFilter
import app.unconfirmed.shared.JournalRank
import app.unconfirmed.shared.JournalSection
import app.unconfirmed.shared.SectionKind
import app.unconfirmed.shared.TOP_FAME_LEVEL
import app.unconfirmed.shared.bestPhoto
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.casesIn
import app.unconfirmed.shared.loreFor
import app.unconfirmed.shared.regionOf
import app.unconfirmed.shared.stateName
import java.text.DateFormat
import java.util.Date

/** The newest encounters listed in an article; the rest are in the Case Log. */
private const val ENCOUNTERS_IN_ARTICLE = 3

internal const val CRYPTIPEDIA = "Cryptipedia"

/**
 * The Cryptipedia's contents: a title, a note on how far the author's name has spread, then a
 * chapter for each state, home first, with every creature in it and the page its article is on.
 * Only what's been recorded is counted, never what's left: that's for the player to wonder about.
 */
@Composable
internal fun ContentsPage(
    side: PageSide,
    sections: List<JournalSection>,
    bound: List<CreaturePage>,
    /** Each chapter's number in the full contents, by its kind and state. */
    parts: Map<Pair<SectionKind, String?>, Int>,
    anyPages: Boolean,
    showDebunked: Boolean,
    entries: List<JournalEntry>,
    areaState: String?,
    fame: FameStanding?,
    filter: JournalFilter,
    onFilter: (JournalFilter) -> Unit,
    /** The creature open on the facing page, when the book lies open on a wide screen. */
    selected: String?,
    onOpen: (String) -> Unit,
) {
    val folios = bound.withIndex().associate { (index, page) -> page.creatureId to index + 1 }
    BookPage(side, CRYPTIPEDIA, "Contents", folio = "iii") {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 16.dp, bottom = PAGE_END)) {
            item(key = "title") {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    BookItalic("The", size = 14, textAlign = TextAlign.Center)
                    SmallCaps(CRYPTIPEDIA, size = 24, spacing = 4f, bold = true, textAlign = TextAlign.Center)
                    BookItalic(
                        "A field guide to the unconfirmed",
                        size = 14,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    fame?.let {
                        BookItalic(
                            "By the author, known to the papers as ${it.title}",
                            size = 12,
                            color = Ink.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Fleuron()
                }
            }
            item(key = "note") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entries.isEmpty()) {
                        Text("No reports filed yet. Close a case and it will be written up here.", style = BookBody)
                    }
                    if (areaState != null && fame != null) EditionNote(areaState, fame)
                }
            }
            if (anyPages) {
                item(key = "heading") {
                    Column {
                        RubricHeading("Contents")
                        FilterLine(filter, showDebunked, onFilter)
                        BookItalic(
                            "$MARK_CONFIRMED confirmed  $MARK_DOCUMENTED documented  " +
                                "$MARK_SIGHTED sighted  $MARK_RUMORED rumored" +
                                if (showDebunked) "  $MARK_DEBUNKED debunked" else "",
                            size = 11,
                            color = Ink.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp),
                        )
                    }
                }
            }
            if (sections.isEmpty() && anyPages) {
                item(key = "empty") {
                    BookItalic("Nothing under that heading yet.", modifier = Modifier.padding(top = 12.dp))
                }
            }
            sections.forEach { section ->
                val number = parts[section.kind to section.state] ?: 0
                item(key = "section-${section.kind}-${section.state}") { Chapter(number, section) }
                items(section.pages, key = { it.creatureId }) { page ->
                    ContentsLine(page, folios[page.creatureId], page.creatureId == selected, onOpen)
                }
            }
        }
    }
}

/**
 * A note to this edition on how far word of the author's work has spread: which states' reports are
 * reaching them, and a hint at how close they are to the next or to losing one, without numbers.
 */
@Composable
private fun EditionNote(home: String, fame: FameStanding) {
    if (casesIn(home).isEmpty()) return
    val reached = fame.open
    val top = fame.level >= TOP_FAME_LEVEL
    val spread = if (top) {
        "Word of my work has reached every state. Reports come in from all over the country."
    } else if (reached.isEmpty()) {
        "Word hasn't got beyond ${stateName(home)} yet. Good photos and the right names will get me noticed."
    } else {
        // A few of the nearest by name, and the rest left to the imagination.
        val names = reached.take(3).map(::stateName)
        val list = when {
            reached.size > names.size -> names.joinToString(", ") + " and farther afield"
            names.size == 1 -> names.single()
            else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
        }
        "Word has spread beyond ${stateName(home)}. Reports are coming in from $list."
    }
    val hint = when {
        fame.nearDrop -> " One more wrong name and some of the papers will drop me."
        !top && fame.progress >= 0.75f -> " A few more good photos and another paper will be calling."
        else -> ""
    }
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Rubric)) { append("Note to this edition. ") }
            append(spread + hint)
        },
        style = BookBody.copy(
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = Ink.copy(alpha = 0.85f),
            textAlign = TextAlign.Start,
            textIndent = TextIndent(),
        ),
    )
}

/** The contents' filters, set as a line of small capitals; the one in use is in ink and underlined. */
@Composable
private fun FilterLine(filter: JournalFilter, showDebunked: Boolean, onFilter: (JournalFilter) -> Unit) {
    val shown = JournalFilter.entries.filter { it != JournalFilter.DEBUNKED || showDebunked }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        shown.forEach { each ->
            val on = each == filter
            Box(
                Modifier
                    .selectable(on, role = Role.RadioButton) { onFilter(each) }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .drawBehind {
                        if (on) {
                            val y = size.height + 2.dp.toPx()
                            drawLine(Rubric, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                        }
                    },
            ) {
                SmallCaps(
                    when (each) {
                        JournalFilter.ALL -> "All"
                        JournalFilter.SEEN -> "Seen"
                        JournalFilter.RUMORED -> "Rumored"
                        JournalFilter.DEBUNKED -> "Debunked"
                    },
                    size = 11,
                    color = if (on) Ink else Ink.copy(alpha = 0.45f),
                    bold = on,
                )
            }
        }
    }
}

/** A chapter of the contents: a state, the creatures met farther off, or the ordinary animals. */
@Composable
private fun Chapter(number: Int, section: JournalSection) {
    val seen = section.pages.count { it.best != null }
    Column(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp).semantics(mergeDescendants = true) { heading() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SmallCaps("Part ${roman(number)}", size = 10, color = Rubric, spacing = 2.4f)
        Text(
            when (section.kind) {
                SectionKind.STATE -> stateName(section.state.orEmpty())
                SectionKind.ELSEWHERE -> "Met Farther Afield"
                SectionKind.ORDINARY -> "Ordinary Animals"
            },
            fontFamily = BookFont,
            fontSize = 20.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (seen > 0 && section.kind == SectionKind.STATE) {
            BookItalic("$seen recorded", size = 12, color = Ink.copy(alpha = 0.55f))
        }
    }
}

/**
 * One creature in the contents: its mark, its name, dots across to the page its article is on. A
 * creature known only by rumour is set in italic.
 */
@Composable
private fun ContentsLine(page: CreaturePage, folio: Int?, selected: Boolean, onOpen: (String) -> Unit) {
    val rumored = page.best == null || page.best == JournalRank.RUMORED
    val paper = if (selected) SelectedLine else BookPaper
    Row(
        Modifier
            .fillMaxWidth()
            .background(paper)
            .semantics(mergeDescendants = true) { contentDescription = "${page.name}, ${statusOf(page)}, page $folio" }
            .clickable(role = Role.Button) { onOpen(page.creatureId) }
            .padding(vertical = 9.dp)
            .drawBehind {
                // The leader: a row of dots along the baseline, which the name and number sit over.
                val y = size.height - 5.dp.toPx()
                var x = 20.dp.toPx()
                while (x < size.width) {
                    drawCircle(Ink.copy(alpha = 0.45f), 0.9.dp.toPx(), Offset(x, y))
                    x += 5.dp.toPx()
                }
            },
        verticalAlignment = Alignment.Bottom,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            Text(
                markOf(page),
                modifier = Modifier.width(20.dp).background(paper),
                fontSize = 13.sp,
                color = inkOf(page),
            )
            Text(
                page.name,
                modifier = Modifier.weight(1f, fill = false).background(paper).padding(end = 4.dp),
                fontFamily = BookFont,
                fontSize = 16.sp,
                fontStyle = if (rumored) FontStyle.Italic else FontStyle.Normal,
                color = if (rumored) Ink.copy(alpha = 0.65f) else Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            folio?.toString().orEmpty(),
            modifier = Modifier.background(paper).padding(start = 4.dp),
            fontFamily = BookFont,
            fontSize = 14.sp,
            color = Ink.copy(alpha = 0.8f),
        )
    }
}

/** The contents line of the article open on the facing page, faintly shaded. */
private val SelectedLine = Color(0xFFEADCC0)

/** The page facing the contents before any article is turned to: the book's title page. */
@Composable
internal fun TitlePage(side: PageSide, empty: Boolean) {
    BookPage(side, CRYPTIPEDIA, "", folio = null) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BookItalic("The", size = 16, textAlign = TextAlign.Center)
            SmallCaps(CRYPTIPEDIA, size = 30, spacing = 5f, bold = true, textAlign = TextAlign.Center)
            Rule(Modifier.padding(vertical = 10.dp).widthIn(max = 160.dp), double = true)
            BookItalic(
                "Being a true account of creatures reported across America, and never proven",
                size = 15,
                textAlign = TextAlign.Center,
            )
            Fleuron(Modifier.padding(top = 18.dp))
            BookItalic(
                if (empty) "Nothing to write up yet." else "Turn to any entry from the contents.",
                size = 13,
                color = Ink.copy(alpha = 0.55f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * A creature's article: its headword and where it's reported, its plate and the best photograph
 * taken of it, the field-guide description, its history as far as the player has earned it, the
 * evidence found and the newest encounters on record. The foot of the page turns to the articles
 * either side; [onTurn] takes the index to turn to, which is one less than its page number.
 */
@Composable
internal fun CreatureArticle(
    page: CreaturePage,
    side: PageSide,
    folio: Int,
    previous: CreaturePage?,
    next: CreaturePage?,
    onTurn: (Int) -> Unit,
    onOpenReport: (String) -> Unit,
    onAllReports: () -> Unit,
    /** The author's specialist score for the creature, or null before any report counts towards one. */
    specialist: Int? = null,
) {
    val best = bestPhoto(page.entries)
    val bestScene = best?.let { (entry, _) -> caseById(entry.caseId)?.scene }
    var viewingBest by rememberSaveable { mutableStateOf(false) }
    BookPage(
        side,
        CRYPTIPEDIA,
        stateName(page.state),
        folio = null,
        footer = {
            TurnLink(previous?.let { "‹ ${it.name}" }, TextAlign.Start, Modifier.weight(1f)) { onTurn(folio - 2) }
            Text("$folio", fontFamily = BookFont, fontSize = 12.sp, color = Ink.copy(alpha = 0.75f))
            TurnLink(next?.let { "${it.name} ›" }, TextAlign.End, Modifier.weight(1f)) { onTurn(folio) }
        },
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = PAGE_END)) {
            Text(
                page.name,
                fontFamily = BookFont,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 34.sp,
                modifier = Modifier.semantics { heading() },
            )
            BookItalic(investigated(page), size = 14, modifier = Modifier.padding(top = 2.dp))
            SmallCaps(
                statusOf(page),
                size = 11,
                color = inkOf(page),
                spacing = 2f,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (specialist != null) {
                SmallCaps(
                    "Specialist score ${signed(specialist)}",
                    size = 11,
                    color = if (specialist < 0) Rubric else Ink.copy(alpha = 0.75f),
                    spacing = 2f,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Rule(Modifier.padding(top = 10.dp, bottom = 16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Plate(page, folio, Modifier.fillMaxWidth(0.78f).widthIn(max = 340.dp))
            }
            RubricHeading("Description")
            Text(withInitial(page.fieldNotes), style = BookBody.copy(textIndent = TextIndent()))
            LoreSection(page)
            // The author's best photograph is filed with the evidence.
            val photo: (@Composable () -> Unit)? = if (best != null && bestScene != null) {
                {
                    PhotoFigure(
                        best.first,
                        Modifier.fillMaxWidth(0.78f).widthIn(max = 340.dp),
                        onOpen = { viewingBest = true },
                    ) {
                        PhotoImage(
                            best.second,
                            page.creatureId,
                            bestScene,
                            best.first.region ?: regionOf(best.first.state),
                            Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                null
            }
            EvidenceSection(page, photo)
            RubricHeading("Encounters on Record")
            if (page.entries.isEmpty()) {
                BookItalic("None. Only rumors so far.", size = 15)
            }
            page.entries.take(ENCOUNTERS_IN_ARTICLE).forEach {
                RegisterLine(it, showCreature = false, selected = false, onOpenReport)
            }
            if (page.entries.size > ENCOUNTERS_IN_ARTICLE) {
                CrossReference("See all ${page.entries.size} in the Case Log →", onAllReports)
            }
        }
    }
    if (viewingBest && best != null && bestScene != null) {
        val (entry, photo) = best
        PhotoViewer(photo, page.creatureId, bestScene, entry.region ?: regionOf(entry.state)) { viewingBest = false }
    }
}

/** A score with a true minus sign, which a book would set rather than a hyphen. */
internal fun signed(score: Int): String = if (score < 0) "−${-score}" else "$score"

/** The name of the article either side, at the foot of the page, to turn to it. */
@Composable
private fun TurnLink(text: String?, align: TextAlign, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text.orEmpty(),
        modifier = modifier
            .then(if (text != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
        fontFamily = BookFont,
        fontStyle = FontStyle.Italic,
        fontSize = 12.sp,
        color = Ink.copy(alpha = 0.6f),
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The first letter of a paragraph raised and set in the rubric's red, as an article opens. */
private fun withInitial(text: String) = buildAnnotatedString {
    if (text.isEmpty()) return@buildAnnotatedString
    withStyle(SpanStyle(color = Rubric, fontSize = 30.sp, fontWeight = FontWeight.Bold)) { append(text.first()) }
    append(text.drop(1))
}

/**
 * Where the author has investigated the creature, the first few states by name. A rumor names only
 * the paper it came from, so nothing gives away where else it's said to be.
 */
private fun investigated(page: CreaturePage): String {
    val names = page.investigatedIn.map(::stateName)
    val list = when {
        names.isEmpty() -> return "Rumored in ${stateName(page.state)}; not yet investigated"
        names.size == 1 -> names.single()
        names.size <= 3 -> names.dropLast(1).joinToString(", ") + " and " + names.last()
        else -> names.take(2).joinToString(", ") + " and ${names.size - 2} other states"
    }
    return "Investigated in $list"
}

/**
 * The creature engraved as a plate, in sepia inside a ruled frame. Until it's been seen it's only a
 * shape, drawn from what witnesses said; a sighting brings it out blurred, as half-remembered, and
 * better evidence shows it sharp. Confirming it earns the finished sketch in its place.
 */
@Composable
private fun Plate(page: CreaturePage, folio: Int, modifier: Modifier = Modifier) {
    val rank = page.best
    val seen = page.debunked || (rank != null && rank != JournalRank.RUMORED)
    val hazy = !page.debunked && rank == JournalRank.SIGHTED
    val sketch = if (page.sketched) creatureSketch(page.creatureId) else null
    Column(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = when {
                sketch != null -> "Plate: a finished sketch of the ${page.name}"
                seen -> "Plate: the ${page.name}"
                else -> "Plate: the outline of the ${page.name}"
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(PlatePaper).framed()) {
            if (sketch != null) {
                Image(
                    painterResource(sketch),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = PencilOnPaper,
                    modifier = Modifier.fillMaxSize().padding(6.dp),
                )
            } else {
                Image(
                    painterResource(creatureArt(page.creatureId)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = if (seen) Sepia else ColorFilter.tint(Color(0xFF4A3F33).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .then(if (hazy) Modifier.blur(2.5.dp) else Modifier),
                )
            }
        }
        BookItalic(
            "Plate $folio. The ${page.name}" + when {
                !seen -> ", from witnesses' accounts."
                hazy -> ", after a sighting."
                sketch != null -> ", drawn from life."
                else -> "."
            },
            size = 12,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (rank == JournalRank.DOCUMENTED && !page.ordinary) {
            BookItalic(
                "A sharper photograph will finish this sketch.",
                size = 12,
                color = Rubric,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** A plate's paper, a shade lighter than the page, as if printed on coated stock. */
internal val PlatePaper = Color(0xFFF9F4E6)

/** The best photograph taken of the creature, set as a figure with the date it was taken. */
@Composable
private fun PhotoFigure(
    entry: JournalEntry,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    image: @Composable () -> Unit,
) {
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.finishedAtMillis))
    Column(
        modifier.clickable(onClickLabel = "View photo full screen", role = Role.Button, onClick = onOpen),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(PlatePaper).framed().padding(6.dp)) { image() }
        BookItalic(
            "Fig. 1. Photographed on $date.",
            size = 12,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** A plate's frame: a thick rule and a thin one inside it. */
internal fun Modifier.framed(): Modifier = drawBehind {
    drawRect(Ink.copy(alpha = 0.75f), style = Stroke(1.4.dp.toPx()))
    val inset = 3.5.dp.toPx()
    drawRect(
        Ink.copy(alpha = 0.45f),
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, size.height - inset * 2),
        style = Stroke(0.6.dp.toPx()),
    )
}

/** Old photographic sepia: grey, then warmed. */
private val Sepia = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * Lays a black-on-white drawing on the page as warm ink: the darker the pencil, the more it covers,
 * and bare paper lets the plate show through.
 */
internal val PencilOnPaper = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 36f,
            0f, 0f, 0f, 0f, 29f,
            0f, 0f, 0f, 0f, 22f,
            -1f, 0f, 0f, 0f, 255f,
        ),
    ),
)

/**
 * The creature's history, as far as the author has earned it (see [loreFor]). Passages still to be
 * written are left as blank, greyed lines, with a note on how to fill them in.
 */
@Composable
private fun LoreSection(page: CreaturePage) {
    val lore = loreFor(page) ?: return
    RubricHeading("History")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lore.unlocked.forEach { Text(it, style = BookBody) }
        repeat(lore.locked) { Unwritten((page.creatureId.hashCode() and 0xFFF) + it * 31) }
    }
    if (lore.locked > 0) {
        val unseen = page.best == null || page.best == JournalRank.RUMORED
        BookItalic(
            if (unseen) {
                "This history will be written once the creature has been seen."
            } else {
                "The rest of this history waits on better evidence from the field."
            },
            size = 13,
            color = Rubric,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/** A passage not yet written: a few grey lines where the text will go. Keep [seed] small. */
@Composable
private fun Unwritten(seed: Int) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics {
            contentDescription =
                "A passage still to be written"
        },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(0.94f, 1f, 0.97f, 0.35f + (paperNoise(seed, 3) + 1f) * 0.15f).forEachIndexed { i, length ->
            Row {
                if (i == 0) Spacer(Modifier.width(18.dp))
                Box(
                    Modifier
                        .fillMaxWidth(length)
                        .height(7.dp)
                        .background(Ink.copy(alpha = 0.08f), RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

/**
 * The evidence on this creature: the best [photo] taken of it first, then one figure for each kind
 * of clue found so far, two to a row, and a line naming the kinds its cases can turn up that the
 * author hasn't collected yet. Tapping a figure shows it full size.
 */
@Composable
private fun EvidenceSection(page: CreaturePage, photo: (@Composable () -> Unit)?) {
    if (page.clueTypes.isEmpty() && photo == null) return
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    RubricHeading("Evidence")
    if (photo != null) {
        Box(Modifier.fillMaxWidth().padding(bottom = 16.dp), contentAlignment = Alignment.Center) { photo() }
    }
    val found = page.evidence.associateBy { it.clue.type }
    val collected = page.clueTypes.filter { it in found }
    val missing = page.clueTypes.filter { it !in found }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        collected.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { type ->
                    val evidence = found.getValue(type)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.clickable(role = Role.Button) { viewing = type.name }) {
                            ClueArt(type, evidence.trait, evidence.seed, Modifier.padding(end = 3.dp, bottom = 3.dp))
                        }
                        BookItalic(
                            "${type.title}.",
                            size = 12,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (missing.isNotEmpty()) {
            val names = missing.map { it.title.lowercase() }
            val list = if (names.size ==
                1
            ) {
                names.single()
            } else {
                names.dropLast(1).joinToString(", ") + " and " + names.last()
            }
            BookItalic(
                (if (collected.isEmpty()) "None collected yet. To be found: " else "Still to be found: ") + "$list.",
                size = 14,
                color = Ink.copy(alpha = 0.6f),
            )
        }
    }
    val open = viewing?.let { name -> page.evidence.firstOrNull { it.clue.type.name == name } }
    if (open != null) EvidenceViewer(open) { viewing = null }
}

/** The same wobble the card had in the case file, so it looks like the one the player found. */
private val Evidence.seed: Int get() = (caseId + clue.id).hashCode()

/** A found clue, full size, with the note that came with it. */
@Composable
private fun EvidenceViewer(evidence: Evidence, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(evidence.clue.type.title, fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ClueArt(evidence.clue.type, evidence.trait, evidence.seed, Modifier.padding(end = 4.dp, bottom = 4.dp))
                Spacer(Modifier.height(14.dp))
                Text(evidence.clue.text)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

/** What a creature is known as: its best rank, or Debunked for an ordinary animal seen through. */
internal fun statusOf(page: CreaturePage): String =
    if (page.debunked) "Debunked" else (page.best ?: JournalRank.RUMORED).label

private const val MARK_CONFIRMED = "✦"
private const val MARK_DOCUMENTED = "◆"
private const val MARK_SIGHTED = "◇"
private const val MARK_RUMORED = "○"
private const val MARK_DEBUNKED = "†"

/** The printed mark set beside a creature in the contents, for its status. */
private fun markOf(page: CreaturePage): String = when {
    page.debunked -> MARK_DEBUNKED
    else -> when (page.best) {
        JournalRank.CONFIRMED -> MARK_CONFIRMED
        JournalRank.DOCUMENTED -> MARK_DOCUMENTED
        JournalRank.SIGHTED -> MARK_SIGHTED
        null, JournalRank.RUMORED -> MARK_RUMORED
    }
}

/** The ink a creature's status is printed in. */
private fun inkOf(page: CreaturePage): Color = if (page.debunked) Rubric else rankInk(page.best ?: JournalRank.RUMORED)

/** I, II, III: chapters are numbered the old way. */
private fun roman(number: Int): String {
    val numerals = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    var left = number
    return buildString {
        numerals.forEach { (value, numeral) ->
            while (left >= value) {
                append(numeral)
                left -= value
            }
        }
    }
}
