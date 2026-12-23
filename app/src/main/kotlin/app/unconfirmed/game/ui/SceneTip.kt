package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.Landmark
import kotlin.math.roundToInt

/**
 * A tip for a new player, saying what to do with something in the scene. It sits over the thing's
 * [bounds] as last drawn, against the sky, so it never hides the thing or anything lying on the
 * ground in front of it. [framed] marks the thing's corners too, for something small and still that
 * could be taken for scenery. There's no tip until the thing's been drawn, or while it's off to one
 * side of the screen, where there'd be nothing to tap.
 */
@Composable
internal fun SceneTip(bounds: Rect?, text: String, modifier: Modifier = Modifier, framed: Boolean = false) {
    if (bounds == null) return
    val density = LocalDensity.current
    val gap = with(density) { TIP_GAP.toPx() }
    val clear = with(density) { TIP_TOP_CLEAR.toPx() }
    val target = if (framed) frameRound(bounds, with(density) { FRAME_MIN.toPx() }, gap / 2) else bounds
    val pulse by rememberTipPulse()
    Layout(
        content = {
            FieldTip(text)
            Canvas(Modifier.fillMaxSize()) { if (framed) drawCorners(target, pulse) }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val tip = measurables[0].measure(loose)
        val frame = measurables[1].measure(loose)
        layout(width, height) {
            if (bounds.center.x < 0f || bounds.center.x > width) return@layout
            frame.place(0, 0)
            tip.place(
                (target.center.x - tip.width / 2f)
                    .coerceIn(gap, (width - tip.width - gap).coerceAtLeast(gap))
                    .roundToInt(),
                tipTop(target, tip.height.toFloat(), height.toFloat(), gap, clear).roundToInt(),
            )
        }
    }
}

/**
 * How far down the scene to put a tip [tip] tall for the thing at [target], in a scene [height]
 * tall: over it if that leaves the top [clear] for the readout, or else under it if that's clear of
 * the controls along the bottom. Something that fills the scene has it across its top.
 */
internal fun tipTop(target: Rect, tip: Float, height: Float, gap: Float, clear: Float): Float {
    val over = target.top - gap - tip
    val under = target.bottom + gap
    return when {
        over >= clear -> over
        under + tip <= height * TIP_ROOM -> under
        else -> clear.coerceAtMost((height - tip).coerceAtLeast(0f))
    }
}

/** The frame to mark round [bounds], [room] clear of it and at least [least] each way, so it's easy to see. */
internal fun frameRound(bounds: Rect, least: Float, room: Float): Rect {
    val halfWidth = maxOf(bounds.width / 2 + room, least / 2)
    val halfHeight = maxOf(bounds.height / 2 + room, least / 2)
    val at = bounds.center
    return Rect(at.x - halfWidth, at.y - halfHeight, at.x + halfWidth, at.y + halfHeight)
}

/** The four corners of [frame], like a viewfinder's. */
private fun DrawScope.drawCorners(frame: Rect, alpha: Float) {
    val arm = minOf(frame.width, frame.height) * 0.28f
    val color = Amber.copy(alpha = alpha)
    val stroke = 2.5.dp.toPx()
    for ((corner, x, y) in listOf(
        Triple(frame.topLeft, 1f, 1f),
        Triple(frame.topRight, -1f, 1f),
        Triple(frame.bottomLeft, 1f, -1f),
        Triple(frame.bottomRight, -1f, -1f),
    )) {
        drawLine(color, corner, corner + Offset(x * arm, 0f), stroke, StrokeCap.Round)
        drawLine(color, corner, corner + Offset(0f, y * arm), stroke, StrokeCap.Round)
    }
}

/** What to call a landmark in a tip, so a new player knows what to look for. */
internal val Landmark.inWords: String
    get() = when (this) {
        Landmark.CABIN -> "an empty cabin"
        Landmark.TRUCK -> "a rusted truck"
        Landmark.SIGNPOST -> "a trail sign"
        Landmark.FALLEN_TREE -> "a fallen tree"
        Landmark.CAIRN -> "a pile of stones"
        Landmark.FIRE_RING -> "a ring of stones"
        Landmark.HOUSE -> "a house"
    }

/** The room left between a tip and the thing it's about. */
private val TIP_GAP = 12.dp

/** The top of the scene kept clear of tips, for the readout and the clue numbers under it. */
internal val TIP_TOP_CLEAR = 136.dp

/** The smallest a frame round something gets, however far off it is. */
private val FRAME_MIN = 48.dp

/** How far down the scene a tip can reach, clear of the controls along the bottom. */
private const val TIP_ROOM = 0.75f
