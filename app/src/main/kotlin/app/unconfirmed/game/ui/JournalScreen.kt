package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.FameStanding
import app.unconfirmed.shared.JournalEntry
import app.unconfirmed.shared.JournalFilter
import app.unconfirmed.shared.journalPages
import app.unconfirmed.shared.journalSections
import app.unconfirmed.shared.specialistScore
import kotlinx.coroutines.launch

/** The book's two parts, each behind an index tab. */
private enum class JournalTab(val label: String, val color: Color) {
    CONTENTS("Cryptipedia", Color(0xFFDDCB9C)),
    REGISTER("Case Log", Color(0xFFE6DCC4)),
}

/** The Options tab, at the back of the book: old buff card. */
private val OptionsRibbon = Color(0xFFD4C7AA)

/**
 * The player's journal, kept as a printed book, with a bookmark for each part and one at the back
 * for the game's options, whose page the caller supplies. The Cryptipedia's contents list every creature the
 * player has met or could meet, chapter by chapter, state by state; each has an article, with a
 * plate, its history as far as the player has earned it, the evidence found and the encounters on
 * record, and the articles turn like pages. The Case Log is a register of every report.
 */
@Composable
fun JournalScreen(
    entries: List<JournalEntry>,
    areaState: String?,
    fame: FameStanding?,
    /** Whether the book is open at the Options page. Held by the caller, so About and the map can come back to it. */
    optionsOpen: Boolean,
    onOptions: (Boolean) -> Unit,
    /** The Options page, set on whichever side of the spine it's given. */
    optionsPage: @Composable (PageSide) -> Unit,
    onBack: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(JournalTab.CONTENTS) }
    var filter by rememberSaveable { mutableStateOf(JournalFilter.ALL) }
    var openCreatureId by rememberSaveable { mutableStateOf<String?>(null) }
    var openReportId by rememberSaveable { mutableStateOf<String?>(null) }
    var logCreatureId by rememberSaveable { mutableStateOf<String?>(null) }
    // Bumped each time an article is opened from the contents, so the pages open at it afresh.
    var opening by rememberSaveable { mutableIntStateOf(0) }
    val pages = journalPages(entries, areaState, fame?.open.orEmpty())
    // Every article in the order the contents list them, whatever they're filtered to: the page numbers.
    val everySection = journalSections(pages, areaState, fame?.open.orEmpty())
    val bound = everySection.flatMap { it.pages }
    // Chapters keep their numbers whatever the contents are filtered to.
    val parts = everySection.withIndex().associate { (index, section) -> (section.kind to section.state) to index + 1 }
    val open = bound.firstOrNull { it.creatureId == openCreatureId }
    val report = entries.firstOrNull { it.id == openReportId }
    val wide = sideBySide()

    BackHandler {
        when {
            optionsOpen -> onOptions(false)
            report != null -> openReportId = null
            open != null -> openCreatureId = null
            else -> onBack()
        }
    }

    val openCreature: (String) -> Unit = {
        openCreatureId = it
        openReportId = null
        opening++
    }
    val pickTab: (JournalTab) -> Unit = {
        tab = it
        onOptions(false)
        openReportId = null
        if (!wide) openCreatureId = null
    }

    val contents: @Composable (PageSide) -> Unit = { side ->
        when (tab) {
            JournalTab.CONTENTS -> ContentsPage(
                side = side,
                sections = journalSections(pages, areaState, fame?.open.orEmpty(), filter),
                bound = bound,
                parts = parts,
                anyPages = pages.isNotEmpty(),
                showDebunked = pages.any { it.ordinary },
                entries = entries,
                areaState = areaState,
                fame = fame,
                filter = filter,
                onFilter = { filter = it },
                selected = if (wide) open?.creatureId else null,
                onOpen = openCreature,
            )
            JournalTab.REGISTER -> RegisterPage(
                side = side,
                entries = entries,
                creatureId = logCreatureId,
                onClearCreature = { logCreatureId = null },
                selected = if (wide) report?.id else null,
                onOpen = { openReportId = it },
            )
        }
    }

    val articles: @Composable (PageSide) -> Unit = { side ->
        key(opening) {
            val start = bound.indexOfFirst { it.creatureId == openCreatureId }.coerceAtLeast(0)
            val state = rememberPagerState(initialPage = start) { bound.size }
            val scope = rememberCoroutineScope()
            LaunchedEffect(state) {
                snapshotFlow { state.settledPage }.collect {
                    bound.getOrNull(it)?.let { page ->
                        openCreatureId =
                            page.creatureId
                    }
                }
            }
            TurningPages(state, key = { bound[it].creatureId }, modifier = Modifier.fillMaxSize()) { index ->
                val page = bound[index]
                CreatureArticle(
                    page = page,
                    side = side,
                    folio = index + 1,
                    previous = bound.getOrNull(index - 1),
                    next = bound.getOrNull(index + 1),
                    onTurn = { to -> scope.launch { state.animateScrollToPage(to) } },
                    onOpenReport = { openReportId = it },
                    onAllReports = {
                        tab = JournalTab.REGISTER
                        logCreatureId = page.creatureId
                        if (!wide) openCreatureId = null
                    },
                    specialist = if (page.ordinary) null else specialistScore(entries, page.creatureId),
                )
            }
        }
    }

    // The open creature or report, on its own page: the right-hand page when the book lies open.
    val facing: @Composable (PageSide) -> Unit = { side ->
        when {
            report != null -> ReportPage(report, entries, side)
            open != null -> articles(side)
            else -> TitlePage(side, empty = pages.isEmpty())
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .desk()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f).fillMaxWidth().readable(if (wide) SPREAD_WIDTH else READING_WIDTH)) {
            val inside = !wide && !optionsOpen && (open != null || report != null)
            InkButton(
                if (inside) "← Back" else "← Desk",
                {
                    when {
                        inside && report != null -> openReportId = null
                        inside && open != null -> openCreatureId = null
                        else -> onBack()
                    }
                },
                fill = Paper,
            )
            Spacer(Modifier.height(10.dp))
            // Laid down before the book, which then covers their feet.
            Bookmarks(
                sections = JournalTab.entries.map { each ->
                    Bookmark(each.label, each.color, selected = !optionsOpen && each == tab) { pickTab(each) }
                },
                back = listOf(Bookmark("Options", OptionsRibbon, selected = optionsOpen) { onOptions(true) }),
                modifier = Modifier.offset(y = BOOKMARK_TUCK),
            )
            if (wide) {
                Row(Modifier.weight(1f).fillMaxWidth().bookCover(), horizontalArrangement = Arrangement.Start) {
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        if (optionsOpen) optionsPage(PageSide.LEFT) else contents(PageSide.LEFT)
                    }
                    Box(Modifier.weight(1f).fillMaxSize()) { facing(PageSide.RIGHT) }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth().bookCover()) {
                    when {
                        optionsOpen -> optionsPage(PageSide.RIGHT)
                        report != null || open != null -> facing(PageSide.RIGHT)
                        else -> contents(PageSide.RIGHT)
                    }
                }
            }
        }
    }
}

/** The widest the open book's two pages go together, so they read as a book on a big screen. */
private val SPREAD_WIDTH = 1100.dp
