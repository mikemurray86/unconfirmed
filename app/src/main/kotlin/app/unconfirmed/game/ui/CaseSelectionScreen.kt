package app.unconfirmed.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.unconfirmed.game.WorldStatus
import app.unconfirmed.shared.ActiveCase
import app.unconfirmed.shared.CaseDefinition
import app.unconfirmed.shared.FameStanding
import app.unconfirmed.shared.FollowUp
import app.unconfirmed.shared.Region
import app.unconfirmed.shared.Scene
import app.unconfirmed.shared.TimeOfDay
import app.unconfirmed.shared.caseById
import app.unconfirmed.shared.mastheadCredit
import app.unconfirmed.shared.photoCaption
import app.unconfirmed.shared.stateName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The case list, as a stack of the local paper on the desk: each open report has a front page of
 * its own, and the player swipes the top paper aside to see the next. Tapping a story opens it as a
 * clipping to read in full, and take the case from. Paused cases are in a folder beside the journal
 * ([onOpenFolder]), to leave the paper its height; a wide desk has room for them as clippings.
 *
 * Once neighboring states' papers reach the player, each is a stack of its own below the local
 * one, and scrolling up or down moves between the stacks. Debug builds print every state's papers.
 * [letters] is how many readers' letters are waiting in the mailbag, or null before it has opened.
 *
 * Once the player picks whose reports to follow up each day, the picked state's stack is on top,
 * over their own, and [onChangeWire] takes them back to the map to pick another; it's null before then. [fame] is shown as a press card on the desk.
 */
@Composable
fun CaseSelectionScreen(
    status: WorldStatus.ChoosingCase,
    paused: List<ActiveCase>,
    onChoose: (String) -> Unit,
    onResume: (String) -> Unit,
    onOpenJournal: () -> Unit,
    letters: Int? = null,
    onOpenMail: () -> Unit = {},
    onOpenFolder: () -> Unit = {},
    onChangeWire: (() -> Unit)? = null,
    fame: FameStanding? = null,
) {
    // The player's press card stands where the game's name would, once there's a name to put on it.
    val title: @Composable (tilt: Float) -> Unit = { tilt ->
        if (fame != null) {
            // Clear of the clip, which hangs off the badge's left edge.
            PressCard(fame, Modifier.padding(start = 6.dp), tilt)
        } else {
            Text(
                "Unconfirmed",
                fontFamily = HandFont,
                fontSize = 22.sp,
                color = Paper.copy(alpha = 0.7f),
            )
        }
    }
    val desk = Modifier
        .fillMaxSize()
        .desk()
        .safeDrawingPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp)

    val wide = sideBySide()
    if (wide && LocalConfiguration.current.screenHeightDp < SHORT_SCREEN) {
        // A short, wide window, such as a tablet's split screen: no height to spare, and not enough
        // width for a strip of desk beside the paper. The clippings go up beside the journal, in
        // place of the title.
        Column(desk, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(end = 12.dp)) {
                    if (paused.isNotEmpty()) PausedClippings(paused, status.state, onResume) else title(-1f)
                }
                onChangeWire?.let { InkButton("Change state", it, Modifier.padding(end = 8.dp), fill = Card) }
                DeskButtons(letters, onOpenMail, onOpenJournal)
            }
            Papers(status, paused.isNotEmpty(), onChoose, Modifier.weight(1f).fillMaxWidth())
        }
        return
    }
    if (wide) {
        // A wide desk: the clippings and the journal sit to one side, and the paper gets the full
        // height of the screen.
        Row(desk, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(RAIL_WIDTH).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                title(-1.5f)
                DeskButtons(letters, onOpenMail, onOpenJournal)
                onChangeWire?.let { WireLink(status, it) }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    if (paused.isNotEmpty()) PausedClippings(paused, status.state, onResume, stacked = true)
                }
            }
            Papers(status, paused.isNotEmpty(), onChoose, Modifier.weight(1f).fillMaxHeight())
        }
        return
    }

    Column(desk, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 8.dp)) { title(-1f) }
            DeskButtons(letters, onOpenMail, onOpenJournal, paused.size, onOpenFolder)
        }
        // A tall, narrow desk has no height to spare for a line of its own: the way back to the map
        // goes on the line above the papers.
        Papers(status, paused.isNotEmpty(), onChoose, Modifier.weight(1f).fillMaxWidth(), onChangeWire)
    }
}

/**
 * The case folder, the mailbag and the field journal, side by side as drawn icons. The folder is only
 * there while cases are [paused], with how many on its corner. The mailbag is only there once it's
 * open ([letters] isn't null), with how many letters are waiting on its corner.
 */
@Composable
private fun DeskButtons(
    letters: Int?,
    onOpenMail: () -> Unit,
    onOpenJournal: () -> Unit,
    paused: Int = 0,
    onOpenFolder: () -> Unit = {},
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (paused > 0) {
            val open = if (paused == 1) "1 case" else "$paused cases"
            DeskIcon("Case folder, $open still open", paused, onOpenFolder) { drawFolder(it) }
        }
        letters?.let { count ->
            val waiting = if (count == 1) "1 letter waiting" else "$count letters waiting"
            DeskIcon("Mailbag, $waiting", count, onOpenMail) { drawEnvelope(it) }
        }
        DeskIcon("Field journal", null, onOpenJournal) { drawJournal(it) }
    }
}

/** A square paper card on the desk with a drawing on it, and a count on its corner when [badge] is over 0. */
@Composable
private fun DeskIcon(description: String, badge: Int?, onClick: () -> Unit, draw: DrawScope.(Color) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink = if (pressed) 2.dp else 0.dp
    Box {
        Box(
            Modifier
                .offset(sink, sink)
                .size(DESK_ICON)
                .inkPanel(Newsprint, description.hashCode(), shadow = 3.dp - sink)
                .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(11.dp),
        ) {
            Canvas(Modifier.fillMaxSize()) { draw(Ink) }
        }
        if (badge != null && badge > 0) {
            Text(
                "$badge",
                fontFamily = HandFont,
                fontSize = 15.sp,
                lineHeight = 15.sp,
                color = Paper,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 7.dp, y = (-7).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(RedPencil)
                    .wrapContentHeight(),
            )
        }
    }
}

private val DESK_ICON = 50.dp

private fun DrawScope.deskInk() = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** A card folder with a tab, and a sheet of paper sticking out of the top. */
private fun DrawScope.drawFolder(ink: Color) {
    val w = size.width
    val h = size.height
    val back = Path().apply {
        moveTo(w * 0.02f, h * 0.86f)
        lineTo(w * 0.02f, h * 0.16f)
        lineTo(w * 0.36f, h * 0.16f)
        lineTo(w * 0.46f, h * 0.28f)
        lineTo(w * 0.98f, h * 0.28f)
        lineTo(w * 0.98f, h * 0.86f)
        close()
    }
    drawPath(back, Manila)
    drawPath(back, ink, style = deskInk())
    val sheet = androidx.compose.ui.geometry.Rect(w * 0.14f, h * 0.36f, w * 0.86f, h * 0.7f)
    drawRect(Paper, sheet.topLeft, sheet.size)
    drawRect(ink, sheet.topLeft, sheet.size, style = Stroke(1.4.dp.toPx()))
    val front = androidx.compose.ui.geometry.Rect(w * 0.02f, h * 0.48f, w * 0.98f, h * 0.86f)
    drawRoundRect(Manila, front.topLeft, front.size, CornerRadius(w * 0.04f))
    drawRoundRect(ink, front.topLeft, front.size, CornerRadius(w * 0.04f), style = deskInk())
}

/** A card folder's buff. */
private val Manila = Color(0xFFDDC48E)

/** An envelope seen from the back, its flap folded down to a point. */
private fun DrawScope.drawEnvelope(ink: Color) {
    val w = size.width
    val h = size.height
    val body = androidx.compose.ui.geometry.Rect(0f, h * 0.18f, w, h * 0.86f)
    drawRoundRect(Paper, body.topLeft, body.size, CornerRadius(w * 0.06f))
    drawRoundRect(ink, body.topLeft, body.size, CornerRadius(w * 0.06f), style = deskInk())
    val flap = Path().apply {
        moveTo(w * 0.02f, h * 0.22f)
        lineTo(w * 0.5f, h * 0.58f)
        lineTo(w * 0.98f, h * 0.22f)
    }
    drawPath(flap, ink, style = deskInk())
    drawLine(ink.copy(alpha = 0.5f), Offset(w * 0.04f, h * 0.82f), Offset(w * 0.38f, h * 0.5f), 1.4.dp.toPx())
    drawLine(ink.copy(alpha = 0.5f), Offset(w * 0.96f, h * 0.82f), Offset(w * 0.62f, h * 0.5f), 1.4.dp.toPx())
}

/** A field journal, closed: its cover and spine, a label, and a ribbon hanging out of the bottom. */
private fun DrawScope.drawJournal(ink: Color) {
    val w = size.width
    val h = size.height
    val ribbon = Path().apply {
        moveTo(w * 0.62f, h * 0.84f)
        lineTo(w * 0.62f, h)
        lineTo(w * 0.68f, h * 0.95f)
        lineTo(w * 0.74f, h)
        lineTo(w * 0.74f, h * 0.84f)
    }
    drawPath(ribbon, RedPencil)
    val cover = androidx.compose.ui.geometry.Rect(w * 0.14f, 0f, w * 0.9f, h * 0.88f)
    drawRoundRect(Paper, cover.topLeft, cover.size, CornerRadius(w * 0.06f))
    drawRoundRect(ink, cover.topLeft, cover.size, CornerRadius(w * 0.06f), style = deskInk())
    drawLine(ink, Offset(w * 0.28f, 0f), Offset(w * 0.28f, h * 0.88f), 2.2.dp.toPx())
    val label = androidx.compose.ui.geometry.Rect(w * 0.4f, h * 0.22f, w * 0.8f, h * 0.42f)
    drawRect(ink, label.topLeft, label.size, style = Stroke(1.4.dp.toPx()))
    drawLine(ink.copy(alpha = 0.6f), Offset(w * 0.46f, h * 0.32f), Offset(w * 0.74f, h * 0.32f), 1.4.dp.toPx())
}

/** Whose reports the player is following up today, and the way back to the map to pick another. */
@Composable
private fun WireLink(status: WorldStatus.ChoosingCase, onChange: () -> Unit) {
    Text(
        (status.wireFrom?.let { "Following up ${stateName(it)}" } ?: "Only your own paper today") + " · change →",
        fontFamily = HandFont,
        fontSize = 18.sp,
        color = Amber,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onChange)
            .padding(vertical = 4.dp),
    )
}

/** Below this height, in dp, a wide screen is a phone on its side and has no height to spare. */
private const val SHORT_SCREEN = 480

/** Room under the pile for the arrows that turn the papers. */
private val PILE_CONTROLS_HEIGHT = 48.dp

/** How wide the strip of desk beside the papers is, when the screen is wide enough for one. */
private val RAIL_WIDTH = 240.dp

/** The widest a paper is printed. Past this, a tablet shows it on the desk rather than edge to edge. */
private val PAPER_MAX_WIDTH = 880.dp

/**
 * The player's own state's pile of papers, then any neighboring states' piles below it, or in debug
 * builds every state's piles, one above the next. A state picked off the map goes above the
 * player's own instead, and the papers open on it. With [onChangeWire], the line above the papers
 * also says whose reports the player is following up, with the way back to the map to change it.
 */
@Composable
private fun Papers(
    status: WorldStatus.ChoosingCase,
    hasPaused: Boolean,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
    onChangeWire: (() -> Unit)? = null,
) {
    val editions = remember(status) { editionsOf(status) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        // A paper the size of a tablet keeps a newspaper's proportions and lies on the desk, with
        // desk showing round it, rather than stretching down the whole screen with nothing on it.
        val width = minOf(maxWidth, PAPER_MAX_WIDTH)
        val height = if (width < 600.dp) {
            maxHeight
        } else {
            val page = if (maxWidth > maxHeight) width * 0.68f else width * 0.95f
            minOf(maxHeight, page + PILE_CONTROLS_HEIGHT)
        }
        val paper = Modifier.width(width).height(height)
        if (editions.size == 1) {
            if (onChangeWire == null) {
                LonePile(editions.single(), status, hasPaused, onChoose, paper)
            } else {
                Column(paper, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PileLabel(wireLabel(status), onChangeWire)
                    LonePile(editions.single(), status, hasPaused, onChoose, Modifier.weight(1f).fillMaxWidth())
                }
            }
            return@BoxWithConstraints
        }
        // A state picked off the map is the one the player chose to follow up today, so its pile is
        // the one they see first. Otherwise they start on their own.
        val opening = status.wireFrom ?: status.state
        val first = editions.indexOfFirst { it.state == opening }.coerceAtLeast(0)
        Piles(editions, first, status, hasPaused, onChoose, paper, onChangeWire)
    }
}

/** Whose reports the player is following up today, for the line above a lone pile. */
private fun wireLabel(status: WorldStatus.ChoosingCase): String =
    status.wireFrom?.let { "Following up ${stateName(it)}" } ?: "Only your own paper today"

/**
 * The line above the papers: [text] about the pile on top, and with [onChangeWire], a link at its
 * end back to the map to follow up a different state.
 */
@Composable
private fun PileLabel(text: String, onChangeWire: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text,
            fontFamily = HandFont,
            fontSize = 15.sp,
            color = Amber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        onChangeWire?.let {
            Text(
                "change state →",
                fontFamily = HandFont,
                fontSize = 15.sp,
                color = Amber,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .semantics { contentDescription = "Change which state to follow up" }
                    .clickable(role = Role.Button, onClick = it)
                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

/** How far a pile has to be pulled, as a share of its height, to go on to the next state's. */
private const val PILE_TURN_THRESHOLD = 0.2f

/**
 * Several states' piles of papers, one on top of the next. Swiping the top pile up lifts it off the
 * desk to show the next state's pile under it, and swiping down puts the last one back. As with
 * the papers in a pile, where the piles are is a single number, counted in piles: 1.4 means the
 * first pile is gone and the second is 40% of the way off.
 */
@Composable
private fun Piles(
    editions: List<Edition>,
    first: Int,
    status: WorldStatus.ChoosingCase,
    hasPaused: Boolean,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
    onChangeWire: (() -> Unit)? = null,
) {
    val count = editions.size
    val last = (count - 1).toFloat()
    val position = remember { Animatable(first.toFloat()) }
    val scope = rememberCoroutineScope()
    // Open on the [first] pile, and go back to it whenever the app comes back to the front, the
    // player pretends to be somewhere else or picks another state to follow up, rather than
    // wherever they last left the piles.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(status.state, status.wireFrom, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { position.snapTo(first.toFloat()) }
    }
    LaunchedEffect(count) { if (position.value > last) position.snapTo(last) }
    val base by remember { derivedStateOf { floor(position.value).toInt().coerceIn(0, count - 1) } }
    val showing by remember { derivedStateOf { position.value.roundToInt().coerceIn(0, count - 1) } }
    var from by remember { mutableIntStateOf(0) }
    // Each state's pile keeps its place while another state's is on top.
    val piles = remember { mutableMapOf<String?, PileState>() }
    fun pileOf(edition: Edition) = piles.getOrPut(edition.state) { PileState() }

    fun turnTo(pile: Int) {
        scope.launch {
            position.animateTo(
                pile.coerceIn(0, count - 1).toFloat(),
                spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            )
        }
    }

    val debug = status.elsewhere.isNotEmpty()
    val edition = editions[showing]
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (onChangeWire != null) 2.dp else 6.dp)) {
        val label = when {
            debug -> "Debug: ${stateName(edition.state)} · ${showing + 1} of $count" +
                (if (edition.state == status.state) " · you are here" else "") +
                " · swipe up or down for other states"
            // A picked state's pile is on top, with the player's own under it.
            edition.state == status.wireFrom && showing < count - 1 ->
                "${stateName(edition.state)}'s paper · swipe up for yours"
            edition.state == status.state && status.wireFrom != null && showing == count - 1 ->
                "Your paper · swipe down for ${stateName(status.wireFrom)}'s"
            edition.state == status.state -> "Your paper · swipe up for the neighbors'"
            showing < count - 1 -> "${stateName(edition.state)}'s paper · swipe up for more"
            else -> "${stateName(edition.state)}'s paper · swipe down to go home"
        }
        PileLabel(label, onChangeWire)
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .semantics {
                    customActions = buildList {
                        if (showing < count - 1) {
                            add(
                                CustomAccessibilityAction("Next state's paper") {
                                    turnTo(showing + 1)
                                    true
                                },
                            )
                        }
                        if (showing > 0) {
                            add(
                                CustomAccessibilityAction("Previous state's paper") {
                                    turnTo(showing - 1)
                                    true
                                },
                            )
                        }
                    }
                },
        ) {
            val height = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val drag = rememberDraggableState { delta ->
                val next = position.value - delta / height
                // Past the first or last pile it gives a little, with resistance, then springs back.
                val resisted = when {
                    next > last -> last + (next - last) * 0.35f
                    next < 0f -> next * 0.35f
                    else -> next
                }
                scope.launch { position.snapTo(resisted.coerceIn(-LAST_PAPER_GIVE, last + LAST_PAPER_GIVE)) }
            }
            val lift = with(LocalDensity.current) { 18.dp.toPx() }
            Box(
                Modifier
                    .fillMaxSize()
                    .draggable(
                        state = drag,
                        orientation = Orientation.Vertical,
                        onDragStarted = { from = showing },
                        onDragStopped = { velocity ->
                            val speed = velocity / height
                            val pulled = position.value - from
                            turnTo(
                                when {
                                    speed < -FLING_SPEED || (speed <= 0f && pulled >= PILE_TURN_THRESHOLD) -> from + 1
                                    speed > FLING_SPEED || (speed >= 0f && pulled <= -PILE_TURN_THRESHOLD) -> from - 1
                                    else -> from
                                },
                            )
                        },
                    ),
            ) {
                // The pile under the top one waits on the desk, a little smaller and lower, and the
                // top one is drawn last, over it.
                val lowest = (base + 1).coerceAtMost(count - 1)
                for (index in lowest downTo base) {
                    key(editions[index].state ?: "") {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val depth = index - position.value
                                    if (depth <= 0f) {
                                        // Lifted up and off the desk, turning a little as it goes.
                                        translationY = depth * height * 1.05f
                                        rotationZ = depth * 5f * (if (index % 2 == 0) 1f else -1f)
                                    } else {
                                        val scale = 1f - 0.06f * depth.coerceAtMost(1f)
                                        scaleX = scale
                                        scaleY = scale
                                        translationY = lift * depth.coerceAtMost(1f)
                                    }
                                },
                        ) {
                            PaperStack(
                                editions[index],
                                status,
                                hasPaused,
                                onChoose,
                                pileOf(editions[index]),
                                Modifier.fillMaxSize(),
                                active = index == showing,
                            )
                        }
                    }
                }
            }
        }
        // The arrows stay put on the desk under the piles, and turn whichever state's is on top.
        PileControls(pileOf(edition), paperCount(edition))
    }
}

/** What one paper in a pile is about. */
private sealed interface Page {
    val key: String

    /** A case to take. */
    data class Story(val case: CaseDefinition) : Page {
        override val key get() = case.id
    }

    /** The paper's follow-up on the player's own report. */
    data class Report(val followUp: FollowUp) : Page {
        override val key get() = "report-${followUp.entry.id}"
    }

    data object SlowNews : Page {
        override val key get() = "slow-news"
    }
}

/**
 * One state's papers: the cases reported in [state], each printed on a front page of its own. A
 * [followUp] is one more page, over the cases or under them, and never stands in for one.
 */
private data class Edition(val state: String?, val cases: List<CaseDefinition>, val followUp: FollowUp? = null) {
    val pages: List<Page> = run {
        val stories = cases.map { Page.Story(it) }.ifEmpty { listOf(Page.SlowNews) }
        val report = listOfNotNull(followUp?.let { Page.Report(it) })
        if (followUp?.leads == true) report + stories else stories + report
    }
}

/**
 * The player's own state's papers first, then each neighboring state's whose stories have reached
 * them, nearest first. In debug builds it's every state's papers instead, in alphabetical order by
 * the state's name. The player's state is always there, even on a slow news day. The follow-up on
 * the player's own report goes in whichever pile they see first.
 */
private fun editionsOf(status: WorldStatus.ChoosingCase): List<Edition> {
    val opening = status.wireFrom ?: status.state
    return stateEditions(status).map { if (it.state == opening) it.copy(followUp = status.followUp) else it }
}

private fun stateEditions(status: WorldStatus.ChoosingCase): List<Edition> {
    val home = Edition(status.state, status.local)
    if (status.elsewhere.isEmpty()) {
        val wire = status.wire.groupBy { it.state }.map { (state, cases) -> Edition(state, cases) }
        // A state picked off the map goes on top of the player's own paper.
        return if (status.wireFrom != null) wire + home else listOf(home) + wire
    }
    val others = (status.wire + status.elsewhere)
        .filter { it.state != status.state }
        .groupBy { it.state }
        .map { (state, cases) -> Edition(state, cases) }
    return (others + home).sortedBy { stateName(it.state) }
}

/** How far the top paper has to be pulled, as a share of its width, to go on to the next. */
private const val TURN_THRESHOLD = 0.25f

/** A flick faster than this, in widths a second, turns the paper however far it was pulled. */
private const val FLING_SPEED = 1.2f

/** How many papers show under the top one. Any further down are hidden by the pile. */
private const val PILE_DEPTH = 3

/** How far past the last paper it can be pulled, as a share of its width, before it springs back. */
private const val LAST_PAPER_GIVE = 0.12f

/**
 * Where one state's pile of papers has got to: a single number, counted in papers. 1.4 means the
 * first paper is gone, and the second is 40% of the way off. Every paper's place, tilt and depth is
 * worked out from it, so dragging, flinging and the arrow buttons all move the papers the same way.
 * It's kept apart from the papers so the arrows under a pile can be drawn once, outside it.
 */
private class PileState {
    val position = Animatable(0f)

    /** The paper on top, of [count]. */
    fun showing(count: Int): Int = position.value.roundToInt().coerceIn(0, count - 1)
}

/** Turns [pile], of [count] papers, to [paper]. */
private fun CoroutineScope.turnPile(pile: PileState, paper: Int, count: Int) {
    launch {
        pile.position.animateTo(
            paper.coerceIn(0, count - 1).toFloat(),
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        )
    }
}

/** How many papers are in [edition]'s pile: a slow news day still has its one. */
private fun paperCount(edition: Edition) = edition.pages.size

/** One state's pile of papers with its arrows under it, for when it's the only pile on the desk. */
@Composable
private fun LonePile(
    edition: Edition,
    status: WorldStatus.ChoosingCase,
    hasPaused: Boolean,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pile = remember(edition.state) { PileState() }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PaperStack(edition, status, hasPaused, onChoose, pile, Modifier.weight(1f).fillMaxWidth())
        PileControls(pile, paperCount(edition))
    }
}

/**
 * A pile of papers, one per page in [edition], placed from [pile]. The top one can be read and
 * tapped; swiping it left slides it off to show the one beneath, and swiping right brings the last
 * one back on top. Only the papers: the arrows under them are [PileControls].
 */
@Composable
private fun PaperStack(
    edition: Edition,
    status: WorldStatus.ChoosingCase,
    hasPaused: Boolean,
    onChoose: (String) -> Unit,
    pile: PileState,
    modifier: Modifier = Modifier,
    /** False for a pile lying under another state's: its papers can't be tapped, and show no live ad. */
    active: Boolean = true,
) {
    val count = paperCount(edition)
    val last = (count - 1).toFloat()
    val position = pile.position
    val scope = rememberCoroutineScope()
    LaunchedEffect(pile, count) { if (position.value > last) position.snapTo(last) }

    val base by remember(pile, count) { derivedStateOf { floor(position.value).toInt().coerceIn(0, count - 1) } }
    val showing = pile.showing(count)
    // The paper on top when the current drag began; letting go turns at most one paper from it.
    var from by remember { mutableIntStateOf(0) }

    fun turnTo(paper: Int) = scope.turnPile(pile, paper, count)

    BoxWithConstraints(
        modifier.semantics {
            // No count of how many papers there are, to keep what's out there a mystery.
            stateDescription = if (showing < count - 1) "More papers underneath" else "Last paper"
            customActions = buildList {
                if (showing < count - 1) {
                    add(
                        CustomAccessibilityAction("Next paper") {
                            turnTo(showing + 1)
                            true
                        },
                    )
                }
                if (showing > 0) {
                    add(
                        CustomAccessibilityAction("Previous paper") {
                            turnTo(showing - 1)
                            true
                        },
                    )
                }
            }
        },
    ) {
        val width = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val drag = rememberDraggableState { delta ->
            val next = position.value - delta / width
            // Past the last paper it gives a little, with resistance, then springs back.
            val resisted = if (next > last) last + (next - last) * 0.35f else next
            scope.launch { position.snapTo(resisted.coerceIn(0f, last + LAST_PAPER_GIVE)) }
        }
        val papers = Modifier.draggable(
            state = drag,
            orientation = Orientation.Horizontal,
            enabled = count > 1,
            onDragStarted = { from = showing },
            onDragStopped = { velocity ->
                val speed = velocity / width
                val pulled = position.value - from
                turnTo(
                    when {
                        speed < -FLING_SPEED || (speed <= 0f && pulled >= TURN_THRESHOLD) -> from + 1
                        speed > FLING_SPEED || (speed >= 0f && pulled <= -TURN_THRESHOLD) -> from - 1
                        else -> from
                    },
                )
            },
        )
        Box(papers.fillMaxSize().padding(bottom = 18.dp)) {
            // Drawn from the bottom of the pile up, so the top paper is drawn last, over the rest.
            val lowest = (base + PILE_DEPTH).coerceAtMost(count - 1)
            for (index in lowest downTo base) {
                val page = edition.pages[index]
                key(page.key) {
                    val seed = page.seedIn(edition)
                    // Only the top two can be seen; the rest are just edges showing under them.
                    val printed = index <= base + 1
                    LoosePaper(
                        index = index,
                        seed = seed,
                        position = { position.value },
                        width = width,
                    ) {
                        FrontPage(
                            edition = edition,
                            page = page,
                            status = status,
                            number = index + 1,
                            hasPaused = hasPaused,
                            printed = printed,
                            onTop = active && index == showing,
                            onChoose = onChoose,
                        )
                    }
                }
            }
        }
    }
}

/** The arrows under [pile], of [count] papers, that turn its papers. Nothing for a lone paper. */
@Composable
private fun PileControls(pile: PileState, count: Int, modifier: Modifier = Modifier) {
    if (count <= 1) return
    val scope = rememberCoroutineScope()
    val showing = pile.showing(count)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DeskLink("← Back", enabled = showing > 0) { scope.turnPile(pile, showing - 1, count) }
        Text(
            if (showing < count - 1) "swipe for more" else "that's all for today",
            fontFamily = HandFont,
            fontSize = 15.sp,
            color = Paper.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        DeskLink("Next →", enabled = showing < count - 1) { scope.turnPile(pile, showing + 1, count) }
    }
}

/**
 * One paper in the pile, placed from the pile's [position]. A paper still on the pile sits a little
 * lower and more askew the deeper it is; one being taken off slides away to the left, turning as
 * it goes. All of it is worked out while drawing, so a drag doesn't recompose the page.
 */
@Composable
private fun LoosePaper(index: Int, seed: Int, position: () -> Float, width: Float, content: @Composable () -> Unit) {
    val askew = paperNoise(seed, 7) * 2.4f
    val sideways = paperNoise(seed, 8)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // How far down the pile this paper is: 0 on top, 1 just under it, below 0 going off.
                val depth = index - position()
                if (depth <= 0f) {
                    translationX = depth * width * 1.15f
                    rotationZ = depth * 9f
                } else {
                    val settled = depth.coerceAtMost(1f)
                    val shown = depth.coerceAtMost(PILE_DEPTH.toFloat())
                    translationY = shown * 6.dp.toPx()
                    translationX = sideways * settled * 5.dp.toPx()
                    rotationZ = askew * settled
                    scaleX = 1f - 0.015f * shown
                    scaleY = scaleX
                }
                alpha = if (depth <= -1f) 0f else 1f
            },
    ) {
        content()
    }
}

/** What sets how this page's paper is cut and how it lies. */
private fun Page.seedIn(edition: Edition): Int = if (this is Page.SlowNews) edition.state.hashCode() else key.hashCode()

/**
 * The front page for [page]: masthead, the story with its photo, and the ad below it. Papers deep
 * in the pile, which can't be read, are left blank ([printed] false) so they cost nothing to draw.
 */
@Composable
private fun FrontPage(
    edition: Edition,
    page: Page,
    status: WorldStatus.ChoosingCase,
    number: Int,
    hasPaused: Boolean,
    printed: Boolean,
    onTop: Boolean,
    onChoose: (String) -> Unit,
) {
    val seed = page.seedIn(edition)
    PaperSheet(fill = Newsprint, seed = seed, shadow = 3.dp, modifier = Modifier.fillMaxSize()) {
        if (!printed) return@PaperSheet
        val name = stateName(edition.state)
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            // A short, wide page, such as a tablet's split screen, has no height to spare for the ad
            // under the story, so it's set as a broadsheet with the ad in a column of its own. Only
            // when there's room for both columns: a portrait phone's paper can be wider than it's
            // tall once paused cases take some of the height, but it's far too narrow for two.
            val broadsheet = maxWidth > maxHeight &&
                maxHeight < COMPACT_PAGE_HEIGHT &&
                maxWidth >= MIN_STORY_WIDTH + MIN_AD_COLUMN_WIDTH + 24.dp
            // The story keeps a readable width, and the ad's column narrows if it has to.
            val adColumn = (maxWidth - MIN_STORY_WIDTH).coerceIn(MIN_AD_COLUMN_WIDTH, AD_COLUMN_WIDTH)
            // The photo grows with the page, so a tablet's is in proportion to its paper.
            val photoHeight = (maxHeight * 0.4f).coerceIn(220.dp, 360.dp)
            // A short page, such as a phone on its side, sets the masthead and headline smaller and
            // leaves the report off. A portrait phone's page can be as short once the desk above it
            // fills up, but it's tall for its width, and the report still fits under the headline.
            val compact = maxHeight < COMPACT_PAGE_HEIGHT && maxWidth > maxHeight * 0.8f
            val story: @Composable (Modifier) -> Unit = { modifier ->
                when (page) {
                    Page.SlowNews -> SlowNewsDay(name, hasPaused, modifier)
                    is Page.Report -> FollowUpStory(page.followUp, onTop, photoHeight, compact, modifier)
                    is Page.Story -> LeadStory(
                        case = page.case,
                        region = status.regionOf(page.case),
                        headline = status.headlineOf(page.case),
                        teaser = status.teaserOf(page.case),
                        enabled = onTop,
                        onChoose = onChoose,
                        photoHeight = photoHeight,
                        compact = compact,
                        caption = photoCaption(status.fameLevel),
                        modifier = modifier,
                    )
                }
            }
            // Ruled off from the story, so the ad can't be mistaken for the case or tapped by
            // accident while picking it. Only the top paper shows a real ad: the one under it can't
            // be seen, and AdMob doesn't allow ads that load where nobody can see them.
            val ad: @Composable (Modifier) -> Unit = { modifier ->
                AdSlot(modifier, index = number - 1, live = onTop)
            }
            Column(Modifier.fillMaxSize()) {
                Masthead(name, number, compact, mastheadCredit(status.fameLevel).takeUnless { compact })
                Spacer(Modifier.height(10.dp))
                if (broadsheet) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        story(Modifier.weight(1f).fillMaxHeight())
                        ColumnRule()
                        Column(
                            Modifier.width(adColumn).fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                        ) { ad(Modifier) }
                    }
                } else {
                    story(Modifier.weight(1f))
                    Spacer(Modifier.height(10.dp))
                    ThickRule()
                    ad(Modifier.padding(vertical = 8.dp))
                    ThickRule()
                }
            }
        }
    }
}

/**
 * The paper's name, over a line with its [stateName] edition, [date] and [number]. An old paper can
 * leave out its date, for a case saved without one, and its number.
 */
@Composable
internal fun Masthead(
    stateName: String,
    number: Int?,
    compact: Boolean = false,
    credit: String? = null,
    date: Date? = remember { Date() },
) {
    val details = remember(stateName, number, date) {
        listOfNotNull(
            "$stateName edition",
            date?.let { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US).format(it) },
            number?.let { "No. $it" },
        ).joinToString("  ·  ").uppercase()
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            "The Night Ledger",
            fontFamily = MastheadFont,
            fontSize = if (compact) 28.sp else 38.sp,
            lineHeight = if (compact) 30.sp else 42.sp,
            maxLines = 1,
        )
        ThickRule()
        Text(
            details,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 3.dp),
        )
        ThickRule()
        // Once the paper has heard of the player, it says so under the masthead.
        credit?.let {
            Text(
                it,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * The story of a case to take, with a picture of the kind of place it's set in. Tapping it opens the
 * whole story as a clipping, which asks whether to take the case.
 */
@Composable
private fun LeadStory(
    case: CaseDefinition,
    region: Region,
    headline: String,
    teaser: String,
    enabled: Boolean,
    onChoose: (String) -> Unit,
    /** The tallest the photo may be. */
    photoHeight: Dp = 220.dp,
    /** True on a short page, such as a phone on its side: the headline and teaser take less room. */
    compact: Boolean = false,
    /** The caption under the photo. */
    caption: String = photoCaption(0),
    modifier: Modifier = Modifier,
) {
    val report = remember(case.id, region) { datelined(case, region, case.lead) }
    var reading by rememberSaveable(case.id) { mutableStateOf(false) }
    NewsStory(
        headline = headline,
        teaser = teaser,
        report = report,
        caption = caption,
        note = "Investigate →",
        onClick = { reading = true }.takeIf { enabled },
        photoHeight = photoHeight,
        compact = compact,
        modifier = modifier,
    ) { NewsPhoto(case.scene, region, case.id.hashCode(), it) }
    if (!reading) return
    Clipping(
        headline = headline,
        seed = case.id.hashCode(),
        onClose = { reading = false },
        actions = {
            InkButton("Take the case", {
                reading = false
                onChoose(case.id)
            })
            InkButton("Back to the papers", { reading = false }, fill = Card)
        },
    ) {
        NewsPhoto(case.scene, region, case.id.hashCode(), Modifier.width(150.dp).aspectRatio(NEWS_PHOTO_ASPECT))
        Text(caption, style = CaptionStyle)
        Text(teaser, style = ReportStyle, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
        Text(report, style = ReportStyle)
    }
}

/**
 * A story cut out of the paper to read in full: its headline, then [story], which scrolls if it's
 * long. The [actions] stay in view under it.
 */
@Composable
private fun Clipping(
    headline: String,
    seed: Int,
    onClose: () -> Unit,
    actions: @Composable () -> Unit,
    story: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onClose) {
        PaperSheet(fill = Newsprint, seed = seed, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        headline.uppercase(),
                        fontFamily = HeadlineFont,
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        textAlign = TextAlign.Center,
                    )
                    story()
                }
                actions()
            }
        }
    }
}

/**
 * The paper's follow-up on the player's own report, with their photo. The page only has room for
 * the start of it, so tapping it opens the whole story as a clipping.
 */
@Composable
private fun FollowUpStory(
    followUp: FollowUp,
    enabled: Boolean,
    photoHeight: Dp,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    // The paper only follows up cases that are still in the game.
    val case = caseById(followUp.entry.caseId) ?: return
    val region = followUp.entry.region ?: case.region
    var reading by rememberSaveable(followUp.entry.id) { mutableStateOf(false) }
    NewsStory(
        headline = followUp.headline,
        teaser = followUp.teaser,
        report = remember(followUp) { datelined(case, region, followUp.report) },
        caption = followUp.caption,
        note = "Read on →",
        onClick = { reading = true }.takeIf { enabled },
        photoHeight = photoHeight,
        compact = compact,
        photoAspect = followUp.photoAspect,
        modifier = modifier,
    ) { FollowUpPhoto(followUp, case, region, it) }
    if (reading) FollowUpClipping(followUp, case, region) { reading = false }
}

/** The player's photo as the paper prints it, or a picture of the place when none came out. */
@Composable
private fun FollowUpPhoto(followUp: FollowUp, case: CaseDefinition, region: Region, modifier: Modifier = Modifier) {
    val photo = followUp.photo
    if (photo == null) {
        NewsPhoto(case.scene, region, followUp.entry.id.hashCode(), modifier)
    } else {
        Box(modifier.printedInInk(photo.timeOfDay)) {
            PhotoImage(photo, followUp.entry.creatureId, case.scene, region, Modifier.fillMaxSize())
        }
    }
}

/** A player's photo is square. */
private val FollowUp.photoAspect: Float get() = if (photo != null) 1f else NEWS_PHOTO_ASPECT

/** The whole follow-up, cut out of the paper: all of the story, with the corrections and briefs under it. */
@Composable
private fun FollowUpClipping(followUp: FollowUp, case: CaseDefinition, region: Region, onClose: () -> Unit) {
    val photo = followUp.photo
    var viewing by rememberSaveable { mutableStateOf(false) }
    Clipping(
        headline = followUp.headline,
        seed = followUp.entry.id.hashCode(),
        onClose = onClose,
        actions = { InkButton("Back to the papers", onClose, fill = Card) },
    ) {
        val open = if (photo != null) {
            Modifier.clickable(role = Role.Button, onClickLabel = "Open the photo") { viewing = true }
        } else {
            Modifier
        }
        FollowUpPhoto(followUp, case, region, open.width(200.dp).aspectRatio(followUp.photoAspect))
        Text(followUp.caption, style = CaptionStyle)
        Text(datelined(case, region, followUp.report), style = ReportStyle)
        Column { ThickRule() }
        followUp.briefs.forEach {
            Text(it, style = ReportStyle, fontStyle = FontStyle.Italic, modifier = Modifier.fillMaxWidth())
        }
    }
    if (viewing && photo != null) {
        PhotoViewer(photo, followUp.entry.creatureId, case.scene, region) { viewing = false }
    }
}

/**
 * Prints a color picture the way the paper does: in grey, in halftone dots, with a ruled edge. A
 * photo taken in the dark is printed a good deal lighter than life, since ink only darkens it.
 */
private fun Modifier.printedInInk(time: TimeOfDay): Modifier = drawWithCache {
    val gain = if (time == TimeOfDay.DAY) 1.1f else 2.1f
    val grey = Paint().apply {
        colorFilter = ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(0f)
                timesAssign(ColorMatrix().apply { setToScale(gain, gain, gain, 1f) })
            },
        )
    }
    onDrawWithContent {
        drawIntoCanvas { canvas ->
            canvas.saveLayer(size.toRect(), grey)
            drawContent()
            canvas.restore()
        }
        halftone()
        drawRect(Ink, style = Stroke(1.5.dp.toPx()))
    }
}

/** How wide a news photo is for its height. */
internal const val NEWS_PHOTO_ASPECT = 0.8f

/**
 * A page's one story: a big headline across the page, then a photo and the start of the report.
 * The [photo] takes whatever height the page has left, so the story always fits on a single sheet.
 * [note] is the red-pencil line at its foot, saying what tapping it does, if anything.
 */
@Composable
private fun NewsStory(
    headline: String,
    teaser: String,
    report: AnnotatedString,
    caption: String,
    note: String?,
    onClick: (() -> Unit)?,
    /** The tallest the photo may be. */
    photoHeight: Dp,
    /** True on a short page, such as a phone on its side: the headline and teaser take less room. */
    compact: Boolean,
    modifier: Modifier = Modifier,
    photoAspect: Float = NEWS_PHOTO_ASPECT,
    photo: @Composable (Modifier) -> Unit,
) {
    val story = modifier
        .fillMaxWidth()
        .semantics { contentDescription = "$headline. $teaser" }
        .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val title = headline.uppercase()
    BoxWithConstraints(story) {
        val width = maxWidth
        val height = maxHeight
        // A page can have the height for the full layout and still not for this story, with a long
        // headline or large text, so it's measured rather than guessed.
        val across = remember(title, teaser, compact, width, height, density) {
            if (compact) null else measurer.fitHeadlineAcross(density, title, teaser, width, height)
        }
        if (across != null) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(STORY_GAP)) {
                Text(title, style = HeadStyle.copy(fontSize = across), modifier = Modifier.fillMaxWidth())
                Text(teaser, style = TeaserStyle, modifier = Modifier.fillMaxWidth())
                WrappedReport(
                    report,
                    photoHeight,
                    caption,
                    note,
                    photoAspect,
                    Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                    photo,
                )
            }
            return@BoxWithConstraints
        }
        // A short page has no height for the photo under the headline, so it stands down the left
        // of the story instead.
        val fit = remember(title, teaser, note, width, height, density) {
            measurer.fitCompactStory(density, title, teaser, note, width, height)
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(GUTTER)) {
            if (fit.photoWidth > 0.dp) {
                val frame = Modifier.width(fit.photoWidth).height(fit.photoWidth / photoAspect)
                photo(Modifier.align(Alignment.CenterVertically).then(frame))
            }
            // No room for the report itself: the teaser tells enough, and the note to investigate
            // always shows.
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(HEADS_GAP, Alignment.CenterVertically),
            ) {
                Text(title, style = HeadStyle.copy(fontSize = fit.headline), modifier = Modifier.fillMaxWidth())
                if (fit.teaser) Text(teaser, style = TeaserStyle, modifier = Modifier.fillMaxWidth())
                note?.let { RedNote(it, Modifier.align(Alignment.End)) }
            }
        }
    }
}

/** How a headline is set. Its size depends on the room it has. */
internal val HeadStyle =
    TextStyle(fontFamily = HeadlineFont, lineHeight = 1.05.em, textAlign = TextAlign.Center, color = Ink)

/** How the line under a headline is set. */
private val TeaserStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontStyle = FontStyle.Italic,
    fontSize = 15.sp,
    lineHeight = 19.sp,
    textAlign = TextAlign.Center,
    color = Ink,
)

/** How a note in red pencil is set. */
internal val NoteStyle = TextStyle(fontFamily = HandFont, fontSize = 18.sp, color = RedPencil)

/** The gap between a full page's headline, teaser and report. */
private val STORY_GAP = 6.dp

/** The fewest lines of a report worth printing under its headline. */
private const val LEAST_REPORT_LINES = 4

/**
 * The size to set [headline] across a full page, with the whole [teaser] and a few lines of the
 * report under it. Null when there isn't the height for that.
 */
private fun TextMeasurer.fitHeadlineAcross(
    density: Density,
    headline: String,
    teaser: String,
    width: Dp,
    height: Dp,
): TextUnit? = with(density) {
    val across = Constraints(maxWidth = width.roundToPx().coerceAtLeast(1))
    val teaserHeight = measure(teaser, TeaserStyle, constraints = across).size.height
    val report = ReportStyle.lineHeight.toPx() * LEAST_REPORT_LINES + (INVESTIGATE_HEIGHT + 8.dp).toPx()
    val room = height.toPx() - teaserHeight - report - (STORY_GAP * 2).toPx()
    listOf(26, 24, 22, 20, 18).map { it.sp }.firstOrNull { size ->
        val head = measure(headline, HeadStyle.copy(fontSize = size), constraints = across)
        head.lineCount <= 3 &&
            head.multiParagraph.intrinsics.minIntrinsicWidth <= across.maxWidth &&
            head.size.height <= room
    }
}

/** The gap between a short page's headline, teaser and note. */
private val HEADS_GAP = 4.dp

/** How a story fits a short page: a photo [photoWidth] wide, or none, and whether there's room for the teaser. */
private data class CompactFit(val photoWidth: Dp, val headline: TextUnit, val teaser: Boolean)

/**
 * The best way to fit a story on a short page without cutting any of its words off. The photo gives
 * up its room first, then the headline is set smaller, and only then is the teaser left out.
 */
private fun TextMeasurer.fitCompactStory(
    density: Density,
    headline: String,
    teaser: String,
    note: String?,
    width: Dp,
    height: Dp,
): CompactFit = with(density) {
    // As tall as the story allows, and no more than about a third of its width.
    fun photo(share: Float) = if (share == 0f) 0.dp else minOf(height * 0.8f, width * share)

    fun fits(fit: CompactFit): Boolean {
        val column = if (fit.photoWidth > 0.dp) width - fit.photoWidth - GUTTER else width
        val across = Constraints(maxWidth = column.roundToPx().coerceAtLeast(1))
        val head = measure(headline, HeadStyle.copy(fontSize = fit.headline), constraints = across)
        // A word too long for the line would be broken in two.
        if (head.multiParagraph.intrinsics.minIntrinsicWidth > across.maxWidth) return false
        val teaserHeight = if (fit.teaser) measure(teaser, TeaserStyle, constraints = across).size.height else 0
        val noteHeight = note?.let { measure(it, NoteStyle, constraints = across).size.height } ?: 0
        val gaps = HEADS_GAP.roundToPx() * ((if (fit.teaser) 1 else 0) + (if (note != null) 1 else 0))
        return head.size.height + teaserHeight + noteHeight + gaps <= height.roundToPx()
    }

    val shares = listOf(0.35f, 0.28f, 0.2f, 0f)
    val withTeaser = shares.flatMap { share -> listOf(20, 18, 16).map { CompactFit(photo(share), it.sp, true) } } +
        listOf(0.2f, 0f).map { CompactFit(photo(it), 14.sp, true) }
    val without = listOf(0.2f, 0f).flatMap { share ->
        listOf(18, 16, 14, 12, 10).map { CompactFit(photo(share), it.sp, false) }
    }
    (withTeaser + without).firstOrNull(::fits) ?: without.last()
}

/** How a report is set: a serif body, with room between the lines like a paper's. */
internal val ReportStyle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 14.sp, lineHeight = 19.sp, color = Ink)

/** How the caption under a news photo is set. */
private val CaptionStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontStyle = FontStyle.Italic,
    fontSize = 10.sp,
    lineHeight = 12.sp,
    color = Ink.copy(alpha = 0.7f),
)

/** The most room the caption takes under the photo: three lines, on the narrowest photo. */
private val CAPTION_MAX_HEIGHT = 38.dp

/** Room for the red-pencil note, such as the one to investigate, at the foot of the report. */
private val INVESTIGATE_HEIGHT = 30.dp

/** The narrowest a news photo can be and still have its caption set under it. */
private val MIN_CAPTIONED_PHOTO_WIDTH = 72.dp

/** The gap between the photo and the report beside it. */
internal val GUTTER = 12.dp

/**
 * The report set the way a paper sets it: the photo and its caption in the top left corner, the
 * report running down beside them, and once it's past them, on across the whole column. Whatever
 * doesn't fit is cut off with an ellipsis, and the [note] always shows under it.
 */
@Composable
private fun WrappedReport(
    report: AnnotatedString,
    photoMaxHeight: Dp,
    caption: String,
    note: String?,
    photoAspect: Float,
    modifier: Modifier = Modifier,
    photo: @Composable (Modifier) -> Unit,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        // Two fifths of the column, and short enough to leave room for its caption and the note.
        val widest = maxWidth * 0.42f / photoAspect
        val captioned = minOf(photoMaxHeight, maxHeight - CAPTION_MAX_HEIGHT - INVESTIGATE_HEIGHT, widest)
        // A photo too narrow to set its caption under drops the caption, and takes its room instead.
        val hasCaption = captioned * photoAspect >= MIN_CAPTIONED_PHOTO_WIDTH
        val photoHeight = if (hasCaption) {
            captioned
        } else {
            minOf(photoMaxHeight, maxHeight - INVESTIGATE_HEIGHT, widest)
        }.coerceAtLeast(0.dp)
        val photoWidth = photoHeight * photoAspect
        val besideWidth = (maxWidth - photoWidth - GUTTER).coerceAtLeast(0.dp)
        val density = LocalDensity.current
        val captionHeight = remember(photoWidth, density, caption) {
            with(density) {
                val layout = measurer.measure(
                    caption,
                    CaptionStyle,
                    maxLines = 3,
                    constraints = Constraints(maxWidth = photoWidth.roundToPx()),
                )
                layout.size.height.toDp()
            }
        }
        // Where the report runs out of room beside the photo: the end of its last line that ends
        // above the caption's foot. The rest carries on under them.
        val bodyHeight = maxHeight
        val wrap = remember(report, besideWidth, photoHeight, captionHeight, bodyHeight, density) {
            with(density) {
                val layout = measurer.measure(
                    report,
                    ReportStyle,
                    constraints = Constraints(maxWidth = besideWidth.roundToPx()),
                )
                val foot = (photoHeight + if (hasCaption) 4.dp + captionHeight else 0.dp).toPx()
                val last = (0 until layout.lineCount).lastOrNull { layout.getLineBottom(it) <= foot }
                val split = last?.let { layout.getLineEnd(it) } ?: 0
                // Whether a line of the rest fits under the photo before the note to investigate.
                val besideBottom = last?.let { layout.getLineBottom(it) } ?: 0f
                val under = bodyHeight.toPx() - maxOf(foot, besideBottom) - (INVESTIGATE_HEIGHT + 4.dp).toPx()
                ReportWrap(lines = (last ?: -1) + 1, split = split, runsOn = under >= ReportStyle.lineHeight.toPx())
            }
        }
        val split = wrap.split
        Column(Modifier.fillMaxSize()) {
            Row(horizontalArrangement = Arrangement.spacedBy(GUTTER)) {
                Column(Modifier.width(photoWidth), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    photo(Modifier.size(photoWidth, photoHeight))
                    if (hasCaption) Text(caption, style = CaptionStyle, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                if (split < report.length && !wrap.runsOn) {
                    // Nothing more fits under the photo, so the report ends beside it, cut off.
                    // A text box can't have no lines, so with room for none there's no report at all.
                    if (wrap.lines > 0) {
                        Text(
                            report,
                            style = ReportStyle,
                            maxLines = wrap.lines,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(besideWidth),
                        )
                    }
                } else {
                    Column(Modifier.width(besideWidth)) {
                        Text(report.subSequence(0, split), style = ReportStyle)
                        // A report that fits beside the photo has the note right under its end.
                        if (split >= report.length) {
                            note?.let { RedNote(it, Modifier.align(Alignment.End).padding(top = 4.dp)) }
                        }
                    }
                }
            }
            if (split < report.length && wrap.runsOn) {
                Text(
                    report.subSequence(split, report.length),
                    style = ReportStyle,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (split < report.length) {
                note?.let { RedNote(it, Modifier.align(Alignment.End).padding(top = 4.dp)) }
            }
        }
    }
}

/**
 * Where a report breaks: the first [lines] fit beside the photo, ending at character [split], and
 * [runsOn] says whether any of the rest fits under it.
 */
private data class ReportWrap(val lines: Int, val split: Int, val runsOn: Boolean)

/** The opening of a report: where it's from in bold capitals, then [body]. */
internal fun datelined(case: CaseDefinition, region: Region, body: String) = buildAnnotatedString {
    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp))
    append("${(case.place ?: case.scene.place(region)).uppercase()}, ${stateName(case.state).uppercase()} — ")
    pop()
    append(body)
}

/** A note in red pencil in the margin, so the story reads as something to tap. */
@Composable
private fun RedNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = NoteStyle, modifier = modifier)
}

@Composable
private fun SlowNewsDay(stateName: String, hasPaused: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        Text(
            "NOTHING STRANGE IN ${stateName.uppercase()}",
            fontFamily = HeadlineFont,
            fontSize = 30.sp,
            lineHeight = 32.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            if (hasPaused) {
                "No other sightings have been reported in $stateName yet. Your open cases are still waiting."
            } else {
                "A slow news day. No sightings have been reported in $stateName yet."
            },
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The stories the player clipped out and kept, side by side above the pile. */
@Composable
private fun PausedClippings(
    paused: List<ActiveCase>,
    here: String?,
    onResume: (String) -> Unit,
    /** True to pin them one under another, down the side of a wide desk. */
    stacked: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "Cases you're still working",
            fontFamily = HandFont,
            fontSize = 15.sp,
            color = Paper.copy(alpha = 0.8f),
        )
        if (stacked) {
            paused.forEachIndexed { index, case ->
                caseById(case.caseId)?.let { definition ->
                    PausedClipping(case, definition, here, index, onResume, Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            paused.forEachIndexed { index, case ->
                caseById(case.caseId)?.let { definition ->
                    PausedClipping(case, definition, here, index, onResume, Modifier.weight(1f))
                }
            }
            // A lone clipping takes half the desk, not all of it.
            if (paused.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** A story the player clipped out and kept, with how far they'd got. */
@Composable
private fun PausedClipping(
    case: ActiveCase,
    definition: CaseDefinition,
    here: String?,
    index: Int,
    onResume: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tilt = if (index % 2 == 0) -1.6f else 1.3f
    Box(modifier) {
        PaperSheet(
            fill = Newsprint,
            seed = definition.id.hashCode(),
            tilt = tilt,
            shadow = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .semantics { contentDescription = "Paused: ${case.title(definition)}" }
                .clickable(role = Role.Button) { onResume(case.caseId) },
        ) {
            Column(
                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    case.title(definition).uppercase(),
                    fontFamily = HeadlineFont,
                    fontSize = 12.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${case.cluesFound}/${case.clues(definition).size} clues · " +
                        if (case.state == here) "Resume →" else "In ${stateName(case.state)} →",
                    fontFamily = HandFont,
                    fontSize = 13.sp,
                    lineHeight = 14.sp,
                    color = RedPencil,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        TapeStrip(Modifier.align(Alignment.TopCenter), angle = tilt * 3, width = 44.dp)
    }
}

@Composable
private fun DeskLink(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        fontFamily = HandFont,
        fontSize = 16.sp,
        color = Paper.copy(alpha = if (enabled) 0.6f else 0.2f),
        modifier = Modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/**
 * Below this height, in dp, a front page hasn't room for the photo under the headline as well as
 * the ad, so the photo goes beside the headline and the report itself is left out.
 */
private val COMPACT_PAGE_HEIGHT = 480.dp

/** How wide the ad's column is on a broadsheet: a banner's 320 dp and a little to spare. */
private val AD_COLUMN_WIDTH = 330.dp

/** The narrowest the ad's column gets on a broadsheet, to leave the story room. */
private val MIN_AD_COLUMN_WIDTH = 240.dp

/** The room a broadsheet's story needs beside the ad, for its headline and a photo. */
private val MIN_STORY_WIDTH = 340.dp

/** A thin rule down the page between a broadsheet's columns. */
@Composable
private fun ColumnRule() {
    VerticalDivider(thickness = 0.5.dp, color = Ink)
}

@Composable
internal fun ThickRule() {
    HorizontalDivider(thickness = 2.dp, color = Ink)
    Spacer(Modifier.height(2.dp))
    HorizontalDivider(thickness = 0.5.dp, color = Ink)
}

/** Where a story is filed from, for its dateline, in the words used in that part of the country. */
private fun Scene.place(region: Region): String = when (this) {
    Scene.LAKE_SHORE -> if (region == Region.HAWAII) "The shore" else "Lakeshore"
    Scene.TIMBER -> when (region) {
        Region.NORTHWEST, Region.ALASKA -> "Timber country"
        Region.DESERT -> "Pine country"
        Region.SOUTH -> "Piney woods"
        Region.HAWAII -> "Upland forest"
        Region.PLAINS -> "Creek bottoms"
        Region.MIDWEST, Region.EAST -> "The deep woods"
    }
    Scene.PASTURE -> when (region) {
        Region.NORTHWEST, Region.DESERT, Region.PLAINS -> "Ranch country"
        Region.MIDWEST, Region.EAST, Region.SOUTH -> "Farm country"
        Region.ALASKA -> "Out on the tundra"
        Region.HAWAII -> "Upcountry"
    }
    Scene.RIDGE -> when (region) {
        Region.DESERT -> "Mesa country"
        Region.EAST -> "Up on the ridge"
        else -> "High ridge"
    }
    Scene.RIVER_TOWN -> "Riverside"
    Scene.PINE_BARRENS -> "Pine Barrens"
}

/**
 * A grainy newspaper photo of the kind of place the story is set in, printed in halftone dots,
 * with a dark smudge somewhere that might be anything. The smudge is the same for every creature,
 * so the photo never gives the answer away.
 */
@Composable
internal fun NewsPhoto(scene: Scene, region: Region, seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.clipToBounds()) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF8E8A80), Color(0xFFB9B4A6)), endY = size.height * 0.6f),
        )
        val horizon = size.height * 0.58f
        drawRect(Color(0xFF5E5A52), topLeft = Offset(0f, horizon), size = Size(size.width, size.height - horizon))
        drawScenery(scene, region, horizon, seed)
        val smudge = Offset(size.width * (0.3f + 0.4f * (paperNoise(seed, 5) + 1) / 2), horizon - size.height * 0.08f)
        drawCircle(
            Brush.radialGradient(
                listOf(Ink.copy(alpha = 0.85f), Ink.copy(alpha = 0.4f), Color.Transparent),
                center = smudge,
                radius = size.minDimension * 0.16f,
            ),
            radius = size.minDimension * 0.16f,
            center = smudge,
        )
        drawCircle(
            RedPencil.copy(alpha = 0.8f),
            radius = size.minDimension * 0.22f,
            center = smudge,
            style = Stroke(2.dp.toPx()),
        )
        halftone()
        drawRect(Ink, style = Stroke(1.5.dp.toPx()))
    }
}

private fun DrawScope.drawScenery(scene: Scene, region: Region, horizon: Float, seed: Int) {
    val dark = Color(0xFF3A372F)
    val mid = Color(0xFF6E6A60)

    // The far horizon behind open country, in the region's own shape.
    fun distance(height: Float) = when (region) {
        Region.DESERT -> drawMesas(horizon, height * 1.6f, mid, seed)
        Region.PLAINS, Region.MIDWEST -> drawHills(horizon, height * 0.25f, mid, seed)
        Region.HAWAII -> drawVolcano(horizon, height * 2.4f, mid)
        else -> drawHills(horizon, height, mid, seed)
    }
    when (scene) {
        Scene.TIMBER, Scene.PINE_BARRENS -> {
            val short = scene == Scene.PINE_BARRENS
            val count = if (short) 9 else 7
            for (i in 0..count) {
                val x = size.width * i / count + paperNoise(seed, i) * 8.dp.toPx()
                val h = size.height * (if (short) 0.22f else 0.42f) * (0.7f + 0.3f * (paperNoise(seed, i, 2) + 1))
                val w = h * (if (short) 0.6f else 0.42f)
                val color = if (i % 2 == 0) dark else mid
                val shape = when {
                    short -> "pine"
                    region == Region.HAWAII -> "palm"
                    region == Region.MIDWEST || region == Region.EAST || region == Region.PLAINS -> "round"
                    region == Region.SOUTH && i % 2 == 1 -> "round"
                    else -> "pine"
                }
                when (shape) {
                    "round" -> {
                        drawLine(color, Offset(x, horizon + 2), Offset(x, horizon - h * 0.5f), w * 0.12f)
                        drawOval(color, Offset(x - w * 0.65f, horizon - h), Size(w * 1.3f, h * 0.7f))
                    }
                    "palm" -> {
                        drawLine(color, Offset(x, horizon + 2), Offset(x + w * 0.3f, horizon - h), w * 0.08f)
                        for (k in -2..2) {
                            drawLine(
                                color,
                                Offset(x + w * 0.3f, horizon - h),
                                Offset(x + w * 0.3f + k * w * 0.35f, horizon - h + abs(k) * h * 0.12f + h * 0.05f),
                                w * 0.07f,
                            )
                        }
                    }
                    else -> drawPath(
                        Path().apply {
                            moveTo(x, horizon - h)
                            lineTo(x + w / 2, horizon + 2)
                            lineTo(x - w / 2, horizon + 2)
                            close()
                        },
                        color,
                    )
                }
            }
            if (short) {
                for (i in 0..24) {
                    val x = size.width * i / 24f
                    drawLine(dark, Offset(x, size.height), Offset(x + 3.dp.toPx(), size.height * 0.8f), 1.dp.toPx())
                }
            }
        }
        Scene.LAKE_SHORE -> {
            distance(size.height * 0.1f)
            drawRect(Color(0xFF9C988C), topLeft = Offset(0f, horizon), size = Size(size.width, size.height * 0.3f))
            for (i in 1..5) {
                val y = horizon + size.height * 0.05f * i
                drawLine(mid, Offset(size.width * 0.1f * i, y), Offset(size.width * (0.4f + 0.1f * i), y), 1.dp.toPx())
            }
        }
        Scene.PASTURE -> {
            distance(size.height * 0.05f)
            val posts = 6
            for (i in 0..posts) {
                val x = size.width * i / posts
                drawLine(dark, Offset(x, horizon + size.height * 0.08f), Offset(x, size.height * 0.92f), 3.dp.toPx())
            }
            drawLine(dark, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.72f), 2.dp.toPx())
        }
        Scene.RIDGE -> if (region == Region.DESERT) {
            drawMesas(horizon, size.height * 0.28f, mid, seed)
        } else {
            // Two bands of broad, uneven peaks: a pale far range and a dark near ridge.
            listOf(mid to 0.3f, dark to 0.16f).forEachIndexed { band, (color, height) ->
                val peaks = Path().apply {
                    moveTo(0f, horizon)
                    val count = 3 + band
                    for (i in 0..count) {
                        val x = size.width * (i + 0.2f * paperNoise(seed, i, band)) / count
                        lineTo(x, horizon - size.height * height * (1f + 0.4f * paperNoise(seed, i, band + 4)))
                        lineTo(x + size.width / count / 2, horizon - size.height * height * 0.35f)
                    }
                    lineTo(size.width, horizon)
                    close()
                }
                drawPath(peaks, color)
            }
        }
        Scene.RIVER_TOWN -> {
            var x = 0f
            var i = 0
            while (x < size.width) {
                val w = size.width * (0.12f + 0.06f * (paperNoise(seed, i) + 1))
                val h = size.height * (0.18f + 0.12f * (paperNoise(seed, i, 3) + 1))
                drawRect(if (i % 2 == 0) dark else mid, Offset(x, horizon - h), Size(w - 2.dp.toPx(), h + 2))
                x += w
                i++
            }
        }
    }
}

/** Flat-topped mesas with sheer sides along the horizon. */
private fun DrawScope.drawMesas(horizon: Float, height: Float, color: Color, seed: Int) {
    var x = -size.width * 0.05f
    var i = 0
    while (x < size.width) {
        val w = size.width * (0.18f + 0.1f * (paperNoise(seed, i, 11) + 1))
        if (i % 2 == 0) {
            val top = horizon - height * (0.6f + 0.2f * (paperNoise(seed, i, 12) + 1))
            drawPath(
                Path().apply {
                    moveTo(x, horizon)
                    lineTo(x + w * 0.12f, top)
                    lineTo(x + w * 0.88f, top)
                    lineTo(x + w, horizon)
                    close()
                },
                color,
            )
        }
        x += w
        i++
    }
}

/** A broad volcano rising from the sea. */
private fun DrawScope.drawVolcano(horizon: Float, height: Float, color: Color) {
    drawPath(
        Path().apply {
            moveTo(size.width * 0.05f, horizon)
            quadraticTo(size.width * 0.3f, horizon - height * 1.05f, size.width * 0.45f, horizon - height)
            quadraticTo(size.width * 0.62f, horizon - height * 1.05f, size.width * 0.95f, horizon)
            close()
        },
        color,
    )
}

private fun DrawScope.drawHills(horizon: Float, height: Float, color: Color, seed: Int) {
    drawPath(
        Path().apply {
            moveTo(0f, horizon)
            for (i in 0..4) {
                val x0 = size.width * i / 4
                quadraticTo(
                    x0 + size.width / 8,
                    horizon - height * (1 + paperNoise(seed, i, 9)),
                    x0 + size.width / 4,
                    horizon,
                )
            }
            close()
        },
        color,
    )
}

/** Overprints the photo with a grid of dots, like cheap newspaper printing. */
private fun DrawScope.halftone() {
    val step = 3.5.dp.toPx()
    val (width, height) = size
    val dots = buildList {
        var y = step / 2
        var row = 0
        while (y < height) {
            var x = if (row % 2 == 0) step / 2 else step
            while (x < width) {
                add(Offset(x, y))
                x += step
            }
            y += step
            row++
        }
    }
    drawPoints(dots, PointMode.Points, Ink.copy(alpha = 0.22f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
}
