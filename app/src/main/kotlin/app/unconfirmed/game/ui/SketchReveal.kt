package app.unconfirmed.game.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.unconfirmed.shared.JournalRank
import kotlin.math.hypot

/**
 * The prize for confirming a creature: its finished sketch, shaded in on a blank page as if by
 * hand, then stamped. Tapping anywhere finishes the drawing at once, and with the phone's animations
 * turned off it's finished from the start. [onDone] goes on to the results.
 */
@Composable
fun SketchReveal(creatureId: String, name: String, onDone: () -> Unit) {
    val sketch = creatureSketch(creatureId) ?: return
    val haptics = LocalHapticFeedback.current
    // Kept, so turning a tablet or coming back to the game doesn't draw it all again.
    var finished by rememberSaveable { mutableStateOf(false) }
    var clock by remember { mutableFloatStateOf(0f) }
    val seconds = if (finished) END_SECONDS else clock

    LaunchedEffect(finished) {
        if (finished) return@LaunchedEffect
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            finished = true
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        var stamped = false
        while (clock < END_SECONDS) {
            clock = (withFrameNanos { it } - start) / 1e9f
            if (!stamped && clock >= STAMP_AT + STAMP_SECONDS) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                stamped = true
            }
        }
        finished = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .desk()
            .clickable(
                remember { MutableInteractionSource() },
                indication = null,
                enabled = !finished,
                onClickLabel = "Finish the drawing",
            ) { finished = true }
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PaperSheet(
            Modifier.widthIn(max = 440.dp).fillMaxWidth(),
            fill = BookPaper,
            seed = name.hashCode(),
            tilt = tiltFor(name, 1.2f),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(PlatePaper).framed()) {
                    Image(
                        painterResource(sketch),
                        contentDescription = "A finished sketch of the $name",
                        contentScale = ContentScale.Fit,
                        colorFilter = PencilOnPaper,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .shadedIn { ((seconds - DRAW_FROM) / DRAW_SECONDS).coerceIn(0f, 1f) },
                    )
                }
                // Comes down from over the page, and lands across the plate's lower edge. It's there
                // unseen from the start, so its place is kept however big the text is.
                val fall = ((seconds - STAMP_AT) / STAMP_SECONDS).coerceIn(0f, 1f)
                RubberStamp(
                    JournalRank.CONFIRMED.label,
                    rankInk(JournalRank.CONFIRMED),
                    Modifier
                        .zIndex(1f)
                        .offset(y = (-14).dp)
                        .graphicsLayer {
                            val scale = 2.4f - 1.4f * fall * fall
                            scaleX = scale
                            scaleY = scale
                            alpha = fall
                            // Fades without a layer of its own, which would cut off the tilted corners.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        },
                    angle = -7f,
                    size = 27,
                )
                val written = ((seconds - CAPTION_AT) / CAPTION_SECONDS).coerceIn(0f, 1f)
                Column(
                    Modifier.padding(top = 2.dp).graphicsLayer { alpha = written },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        name,
                        fontFamily = BookFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 32.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    BookItalic("Drawn from life", size = 15, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        Spacer(Modifier.height(30.dp))
        // Its place is kept while the sketch is drawn, so nothing moves when it turns up.
        Box(Modifier.graphicsLayer { alpha = if (finished) 1f else 0f }) {
            if (finished) {
                InkButton("Add to the Cryptipedia", onDone)
            } else {
                Spacer(Modifier.height(44.dp))
            }
        }
    }
}

/**
 * Uncovers what it's on the way a pencil would shade it: a long zigzag worked down from the top left
 * corner, over and over, faint at first and firmer on each pass, with the next setting off before the
 * last is done. [progress] runs from 0, a blank page, to 1, all of it.
 */
private fun Modifier.shadedIn(progress: () -> Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
        val lines = PASSES.mapIndexed { i, pass -> zigzag(size, pass.strokes, seed = 5 + i * 6) }
        val mask = Paint().apply { blendMode = BlendMode.DstIn }
        onDrawWithContent {
            drawContent()
            val p = progress()
            if (p >= 1f) return@onDrawWithContent
            drawContext.canvas.saveLayer(size.toRect(), mask)
            PASSES.forEachIndexed { i, pass ->
                val amount = (p - pass.from) / (pass.to - pass.from)
                shade(lines[i], amount, size.width * pass.width, Color.Black.copy(alpha = pass.weight))
            }
            drawContext.canvas.restore()
        }
    }

/**
 * One pass of the shading: how many strokes it takes, how thick they are as a share of the picture,
 * how dark it leaves it, and how far through the drawing it starts and ends.
 */
private class Pass(val strokes: Int, val width: Float, val weight: Float, val from: Float, val to: Float)

private val PASSES = listOf(
    Pass(strokes = 64, width = 0.012f, weight = 0.35f, from = 0f, to = 0.6f),
    Pass(strokes = 78, width = 0.015f, weight = 0.5f, from = 0.14f, to = 0.8f),
    Pass(strokes = 58, width = 0.05f, weight = 1f, from = 0.34f, to = 1f),
)

/** The corners of a zigzag of [strokes] that covers a box of [size], uneven, as a hand would make it. */
private fun zigzag(size: Size, strokes: Int, seed: Int): List<Offset> = List(strokes + 1) { i ->
    val along = -0.04f + 1.08f * i / strokes + paperNoise(seed, i, 1) * 0.004f
    // The strokes slant, so they're short in the corners and longest through the middle.
    val reach = minOf(along, 1 - along) + 0.07f + paperNoise(seed, i) * 0.045f
    val side = if (i % 2 == 0) 1 else -1
    Offset((along + reach * side) * size.width, (along - reach * side) * size.height)
}

/** Draws the first [amount] of the line through [points], by its length. */
private fun DrawScope.shade(points: List<Offset>, amount: Float, width: Float, color: Color) {
    if (amount <= 0f) return
    val lengths = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }
    var left = lengths.sum() * amount.coerceAtMost(1f)
    for (i in lengths.indices) {
        if (left <= 0f) return
        val part = (left / lengths[i]).coerceAtMost(1f)
        val from = points[i]
        drawLine(color, from, from + (points[i + 1] - from) * part, width, StrokeCap.Round)
        left -= lengths[i]
    }
}

// When each part comes, in seconds: a breath on the blank page, the drawing, the caption, the stamp.
private const val DRAW_FROM = 0.5f
private const val DRAW_SECONDS = 3.2f
private const val CAPTION_AT = 3.6f
private const val CAPTION_SECONDS = 0.4f
private const val STAMP_AT = 4.2f
private const val STAMP_SECONDS = 0.16f
private const val END_SECONDS = 4.9f
