package app.unconfirmed.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.ClueType

private val MarkInk = Color(0xFF0C0F0D)
private val MarkMud = Color(0xFF5A4532)
private val MarkMudDark = Color(0xFF3E2D21)
private val MarkPlastic = Color(0xFF2B2F2C)
private val MarkCamo = Color(0xFF55603F)
private val MarkCamoDark = Color(0xFF3A4330)
private val MarkWood = Color(0xFF7A5C3E)
private val MarkPaper = Color(0xFFEDE3CC)
private val MarkStone = Color(0xFF8C8F88)
private val MarkTuft = Color(0xFF6B5240)
private val MarkRed = Color(0xFFE0433A)

/**
 * A small drawing of a clue of [type] lying where the player found it: a print pressed in a patch
 * of mud ([trait] says whose), a dropped recorder still blinking, a trail camera strapped to a
 * stake, a folded sketch weighed down with a stone, or a tuft caught on a twig.
 */
@Composable
fun ClueMark(type: ClueType, trait: String?, modifier: Modifier = Modifier) {
    val blink by rememberInfiniteTransition(label = "clue light").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "clue light",
    )
    Canvas(modifier.size(44.dp)) {
        when (type) {
            ClueType.FOOTPRINTS -> drawPrintInMud(trait)
            ClueType.AUDIO -> drawRecorder(blink)
            ClueType.TRAIL_CAM -> drawTrailCam(blink)
            ClueType.WITNESS_SKETCH -> drawFoldedSketch()
            ClueType.SAMPLE -> drawTuft()
        }
    }
}

private fun DrawScope.drawPrintInMud(trait: String?) {
    val w = size.width
    val h = size.height
    val ink = 1.3.dp.toPx()
    drawOval(MarkMud, Offset(w * 0.04f, h * 0.3f), Size(w * 0.92f, h * 0.6f))
    drawOval(MarkInk.copy(alpha = 0.6f), Offset(w * 0.04f, h * 0.3f), Size(w * 0.92f, h * 0.6f), style = Stroke(ink))
    val shape = printShape(trait)
    // The print, seen from a little above: squashed, and turned to point off to one side.
    translate(w / 2, h * 0.6f) {
        scale(w * 1.5f, h * 0.9f, pivot = Offset.Zero) {
            rotate(-25f, pivot = Offset.Zero) {
                shape.pits.forEach { drawPath(it, MarkMudDark) }
            }
        }
    }
}

private fun DrawScope.drawRecorder(blink: Float) {
    val w = size.width
    val h = size.height
    val ink = 1.3.dp.toPx()
    rotate(-14f) {
        val top = Offset(w * 0.3f, h * 0.18f)
        val body = Size(w * 0.4f, h * 0.68f)
        drawRoundRect(MarkPlastic, top, body, CornerRadius(w * 0.06f))
        drawRoundRect(MarkInk, top, body, CornerRadius(w * 0.06f), style = Stroke(ink))
        for (k in 0 until 4) {
            val y = h * (0.28f + 0.06f * k)
            drawLine(Color.White.copy(alpha = 0.35f), Offset(w * 0.37f, y), Offset(w * 0.63f, y), ink * 0.7f)
        }
        drawRoundRect(
            Color(0xFF9DB3BA),
            Offset(w * 0.36f, h * 0.56f),
            Size(w * 0.28f, h * 0.12f),
            CornerRadius(
                w * 0.02f,
            ),
        )
        drawCircle(MarkRed.copy(alpha = 0.35f + 0.65f * blink), w * 0.035f, Offset(w * 0.5f, h * 0.77f))
    }
}

private fun DrawScope.drawTrailCam(blink: Float) {
    val w = size.width
    val h = size.height
    val ink = 1.3.dp.toPx()
    drawLine(MarkWood, Offset(w * 0.5f, h * 0.06f), Offset(w * 0.5f, h * 0.98f), w * 0.1f, StrokeCap.Round)
    val top = Offset(w * 0.24f, h * 0.3f)
    val body = Size(w * 0.52f, h * 0.44f)
    drawRoundRect(MarkCamo, top, body, CornerRadius(w * 0.06f))
    drawCircle(MarkCamoDark, w * 0.08f, Offset(w * 0.34f, h * 0.62f))
    drawCircle(MarkCamoDark, w * 0.06f, Offset(w * 0.66f, h * 0.38f))
    drawRoundRect(MarkInk, top, body, CornerRadius(w * 0.06f), style = Stroke(ink))
    // The strap round the stake.
    drawLine(MarkInk.copy(alpha = 0.8f), Offset(w * 0.2f, h * 0.52f), Offset(w * 0.8f, h * 0.52f), ink * 1.4f)
    drawCircle(MarkInk, w * 0.09f, Offset(w * 0.5f, h * 0.42f))
    drawCircle(Color(0xFF9DB3BA), w * 0.05f, Offset(w * 0.5f, h * 0.42f))
    drawCircle(MarkRed.copy(alpha = 0.3f + 0.7f * blink), w * 0.03f, Offset(w * 0.67f, h * 0.65f))
}

private fun DrawScope.drawFoldedSketch() {
    val w = size.width
    val h = size.height
    val ink = 1.2.dp.toPx()
    val page = Path().apply {
        moveTo(w * 0.1f, h * 0.5f)
        lineTo(w * 0.5f, h * 0.32f)
        lineTo(w * 0.92f, h * 0.48f)
        lineTo(w * 0.52f, h * 0.7f)
        close()
    }
    drawPath(page, MarkPaper)
    drawPath(page, MarkInk.copy(alpha = 0.7f), style = Stroke(ink))
    drawLine(MarkInk.copy(alpha = 0.3f), Offset(w * 0.3f, h * 0.41f), Offset(w * 0.72f, h * 0.59f), ink)
    // A pencilled figure showing through the paper.
    drawLine(MarkInk.copy(alpha = 0.45f), Offset(w * 0.56f, h * 0.43f), Offset(w * 0.6f, h * 0.55f), ink)
    drawCircle(MarkInk.copy(alpha = 0.45f), w * 0.03f, Offset(w * 0.55f, h * 0.41f), style = Stroke(ink * 0.8f))
    drawOval(MarkStone, Offset(w * 0.14f, h * 0.4f), Size(w * 0.26f, h * 0.18f))
    drawOval(MarkInk.copy(alpha = 0.7f), Offset(w * 0.14f, h * 0.4f), Size(w * 0.26f, h * 0.18f), style = Stroke(ink))
}

private fun DrawScope.drawTuft() {
    val w = size.width
    val h = size.height
    val ink = 1.3.dp.toPx()
    drawLine(MarkWood, Offset(w * 0.08f, h * 0.86f), Offset(w * 0.86f, h * 0.2f), w * 0.07f, StrokeCap.Round)
    drawLine(MarkWood, Offset(w * 0.5f, h * 0.53f), Offset(w * 0.7f, h * 0.62f), w * 0.04f, StrokeCap.Round)
    val at = Offset(w * 0.5f, h * 0.53f)
    for (k in 0 until 9) {
        val a = -0.9f + 0.22f * k
        val tip = at + Offset(kotlin.math.cos(a) * w * 0.3f, kotlin.math.sin(a) * h * 0.08f + h * 0.22f)
        val strand = Path().apply {
            moveTo(at.x, at.y)
            quadraticTo(at.x + (tip.x - at.x) * 0.4f, at.y + h * 0.18f, tip.x, tip.y)
        }
        drawPath(strand, MarkTuft, style = Stroke(ink * 1.1f, cap = StrokeCap.Round))
    }
}
