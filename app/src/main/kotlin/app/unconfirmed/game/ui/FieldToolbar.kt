package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.Lure

/** One of the tools along the bottom of the scene, and what it's showing right now. */
class FieldTool(
    /** The word under the icon: a name, or how far there is to go while it's waiting. */
    val label: String,
    /** What a screen reader says for it. */
    val description: String,
    val icon: ToolIcon,
    /** Whether tapping it does anything. A dimmed tool can still be tapped, to hear why it's waiting. */
    val ready: Boolean = true,
    /** How far through its wait it is, from 0 to 1, drawn as a ring filling round it. */
    val progress: Float? = null,
    /** A small number on its corner: guesses left, bait carried. */
    val badge: Int? = null,
    /** Whether it glows: while a tip over the scene is telling a new player to tap it, or while it has something waiting. */
    val glows: Boolean = false,
    val onClick: () -> Unit,
)

/** What's drawn for a tool. */
sealed interface ToolIcon {
    data object CaseFile : ToolIcon
    data object Notes : ToolIcon
    data object Guess : ToolIcon
    data object TrailCam : ToolIcon
    data object Recorder : ToolIcon
    class Bait(val lure: Lure) : ToolIcon
}

/**
 * The case file and field kit along the bottom of the scene, with one line of how the walk is
 * going over them. It takes a strip, so the scene keeps most of the screen.
 */
@Composable
fun FieldToolbar(status: @Composable () -> Unit, tools: List<FieldTool>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surface)
            .toolbarEdge(side = false)
            .safeBottomPadding()
            .padding(top = 6.dp, bottom = 4.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) { status() }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            tools.forEach { ToolButton(it, Modifier.weight(1f)) }
        }
    }
}

/** The same tools in a column down the side, for a wide screen. */
@Composable
fun FieldToolRail(tools: List<FieldTool>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surface)
            .toolbarEdge(side = true)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
            .width(TOOL_RAIL_WIDTH)
            // A short window, such as a tablet's split screen, hasn't the height for every tool.
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        tools.forEach { ToolButton(it, Modifier.fillMaxWidth()) }
    }
}

/** How wide the column of tools is on a wide screen. */
val TOOL_RAIL_WIDTH = 76.dp

@Composable
private fun ToolButton(tool: FieldTool, modifier: Modifier = Modifier) {
    val color = when {
        tool.glows -> Amber
        else -> MaterialTheme.colorScheme.onBackground.copy(alpha = if (tool.ready) 0.92f else 0.45f)
    }
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = tool.onClick)
            .semantics { contentDescription = tool.description }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(TOOL_ICON_BOX), contentAlignment = Alignment.Center) {
            if (tool.glows) ToolGlow()
            tool.progress?.let { progress ->
                Canvas(Modifier.size(TOOL_ICON_BOX)) {
                    val stroke = 2.5.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    drawArc(
                        Amber,
                        -90f,
                        360f * progress.coerceIn(0f, 1f),
                        false,
                        Offset(inset, inset),
                        arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }
            when (val icon = tool.icon) {
                // The bait's own drawing, so it shows what's in the kit.
                is ToolIcon.Bait -> Box(Modifier.size(TOOL_ICON)) { LureIcon(icon.lure, Modifier.size(TOOL_ICON)) }
                else -> Canvas(Modifier.size(TOOL_ICON)) {
                    when (icon) {
                        ToolIcon.CaseFile -> drawFolder(color)
                        ToolIcon.Notes -> drawNotebook(color)
                        ToolIcon.Guess -> drawMagnifier(color)
                        ToolIcon.TrailCam -> drawTrailCam(color)
                        ToolIcon.Recorder -> drawRecorder(color)
                        is ToolIcon.Bait -> Unit
                    }
                }
            }
            tool.badge?.let { count ->
                Text(
                    "$count",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = LureInk,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .clip(CircleShape)
                        .background(if (tool.ready) Amber else Amber.copy(alpha = 0.5f))
                        .padding(horizontal = 5.dp),
                )
            }
        }
        Text(
            tool.label,
            fontFamily = FieldFont,
            fontSize = 11.sp,
            maxLines = 1,
            color = color,
        )
    }
}

/** An amber glow behind a tool, pulsing in step with the edge of the tip that points to it. */
@Composable
private fun ToolGlow() {
    val pulse = rememberTipPulse()
    Canvas(Modifier.size(TOOL_ICON_BOX)) {
        val strength = pulse.value
        // Faded out by the button's own edge, which would cut it off.
        val reach = size.minDimension / 2 + 4.dp.toPx()
        drawCircle(
            Brush.radialGradient(
                listOf(Amber.copy(alpha = 0.7f * strength), Color.Transparent),
                center,
                reach,
            ),
            reach,
        )
        val stroke = 2.dp.toPx()
        drawCircle(Amber.copy(alpha = strength), (size.minDimension - stroke) / 2, style = Stroke(stroke))
    }
}

/** How big each tool's drawing is, and the room round it for its ring. */
private val TOOL_ICON = 26.dp
private val TOOL_ICON_BOX = 40.dp

/**
 * The clues as a row of small marks: a tick for each one found, to tap and read again, the number
 * of the one being looked for in amber, and the rest still to come.
 */
@Composable
fun CluePips(total: Int, found: Int, onReread: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            val number = index + 1
            val done = index < found
            val searching = index == found
            val base = Modifier
                .size(CLUE_PIP)
                .clip(CircleShape)
                .background(if (done) Moss else LureInk.copy(alpha = 0.62f))
                .then(
                    if (done) {
                        Modifier
                            .clickable(role = Role.Button, onClickLabel = "Read again") { onReread(number) }
                    } else {
                        Modifier.border(
                            1.5.dp,
                            if (searching) Amber else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            CircleShape,
                        )
                    },
                )
                .semantics {
                    contentDescription = when {
                        done -> "Clue $number found"
                        searching -> "Clue $number, keep looking"
                        else -> "Clue $number, still out there"
                    }
                }
            Box(base, contentAlignment = Alignment.Center) {
                Text(
                    if (done) "✓" else "$number",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        done -> LureInk
                        searching -> Amber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

private val CLUE_PIP = 30.dp

/** The case file's amber edge, along the top of the strip or down the side of the column. */
private fun Modifier.toolbarEdge(side: Boolean): Modifier = drawBehind {
    val amber = Amber.copy(alpha = 0.7f)
    val thickness = 2.dp.toPx()
    if (side) {
        drawRect(amber, size = Size(thickness, size.height))
    } else {
        drawRect(amber, size = Size(size.width, thickness))
    }
}

private fun DrawScope.ink() = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** A case folder with its tab and a page poking out. */
private fun DrawScope.drawFolder(color: Color) {
    val w = size.width
    val h = size.height
    val back = Path().apply {
        moveTo(w * 0.06f, h * 0.82f)
        lineTo(w * 0.06f, h * 0.2f)
        lineTo(w * 0.38f, h * 0.2f)
        lineTo(w * 0.46f, h * 0.3f)
        lineTo(w * 0.94f, h * 0.3f)
        lineTo(w * 0.94f, h * 0.82f)
        close()
    }
    drawPath(back, color, style = ink())
    drawRect(color.copy(alpha = color.alpha * 0.5f), Offset(w * 0.2f, h * 0.36f), Size(w * 0.6f, h * 0.12f))
    val front = Path().apply {
        moveTo(w * 0.06f, h * 0.82f)
        lineTo(w * 0.14f, h * 0.46f)
        lineTo(w * 0.98f, h * 0.46f)
        lineTo(w * 0.94f, h * 0.82f)
        close()
    }
    drawPath(front, color.copy(alpha = color.alpha * 0.25f))
    drawPath(front, color, style = ink())
}

/** A pocket notebook, spiral bound along the top, with a few lines written in it. */
private fun DrawScope.drawNotebook(color: Color) {
    val w = size.width
    val h = size.height
    val page = Rect(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.94f)
    drawRoundRect(color.copy(alpha = color.alpha * 0.25f), page.topLeft, page.size, CornerRadius(w * 0.07f))
    drawRoundRect(color, page.topLeft, page.size, CornerRadius(w * 0.07f), style = ink())
    repeat(4) { k ->
        val x = w * (0.29f + k * 0.14f)
        drawLine(color, Offset(x, h * 0.06f), Offset(x, h * 0.25f), 1.6.dp.toPx(), StrokeCap.Round)
    }
    repeat(3) { k ->
        val y = h * (0.44f + k * 0.15f)
        val end = if (k == 2) 0.52f else 0.7f
        drawLine(
            color.copy(alpha = color.alpha * 0.7f),
            Offset(w * 0.3f, y),
            Offset(w * end, y),
            1.4.dp.toPx(),
            StrokeCap.Round,
        )
    }
}

/** A magnifying glass, for naming what it is. */
private fun DrawScope.drawMagnifier(color: Color) {
    val w = size.width
    val lens = Offset(w * 0.42f, w * 0.42f)
    val r = w * 0.27f
    drawCircle(color.copy(alpha = color.alpha * 0.18f), r, lens)
    drawCircle(color, r, lens, style = ink())
    drawLine(color, Offset(w * 0.62f, w * 0.62f), Offset(w * 0.9f, w * 0.9f), 3.6.dp.toPx(), StrokeCap.Round)
    drawArc(
        color.copy(alpha = color.alpha * 0.6f),
        200f,
        60f,
        false,
        lens - Offset(r * 0.65f, r * 0.65f),
        Size(r * 1.3f, r * 1.3f),
        style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
    )
}

/** A trail cam: a boxy camera with its lens and the strap that goes round the tree. */
private fun DrawScope.drawTrailCam(color: Color) {
    val w = size.width
    val h = size.height
    drawLine(color, Offset(0f, h * 0.32f), Offset(w, h * 0.32f), 1.6.dp.toPx(), StrokeCap.Round)
    val body = Rect(w * 0.18f, h * 0.12f, w * 0.82f, h * 0.9f)
    drawRoundRect(
        color.copy(alpha = color.alpha * 0.25f),
        body.topLeft,
        body.size,
        CornerRadius(w * 0.1f),
    )
    drawRoundRect(color, body.topLeft, body.size, CornerRadius(w * 0.1f), style = ink())
    drawCircle(color, w * 0.15f, Offset(w * 0.5f, h * 0.56f), style = ink())
    drawCircle(color, w * 0.05f, Offset(w * 0.5f, h * 0.56f))
    drawCircle(color, w * 0.035f, Offset(w * 0.32f, h * 0.24f))
}

/** A field recorder's microphone on its handle. */
private fun DrawScope.drawRecorder(color: Color) {
    val w = size.width
    val h = size.height
    val head = Rect(w * 0.34f, h * 0.06f, w * 0.66f, h * 0.58f)
    drawRoundRect(
        color.copy(alpha = color.alpha * 0.25f),
        head.topLeft,
        head.size,
        CornerRadius(w * 0.16f),
    )
    drawRoundRect(color, head.topLeft, head.size, CornerRadius(w * 0.16f), style = ink())
    repeat(3) { k ->
        val y = h * (0.2f + k * 0.11f)
        drawLine(color.copy(alpha = color.alpha * 0.6f), Offset(w * 0.42f, y), Offset(w * 0.58f, y), 1.2.dp.toPx())
    }
    drawArc(
        color,
        20f,
        140f,
        false,
        Offset(w * 0.2f, h * 0.2f),
        Size(w * 0.6f, h * 0.56f),
        style = ink(),
    )
    drawLine(color, Offset(w * 0.5f, h * 0.76f), Offset(w * 0.5f, h * 0.94f), 1.8.dp.toPx(), StrokeCap.Round)
    drawLine(color, Offset(w * 0.34f, h * 0.94f), Offset(w * 0.66f, h * 0.94f), 1.8.dp.toPx(), StrokeCap.Round)
}
