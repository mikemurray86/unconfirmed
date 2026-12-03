package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.FieldCue
import kotlin.math.sin

/**
 * The creature's one fright of the case: it lunges at the player out of nowhere, big enough to
 * fill the screen, with a sting and a hard buzz. The screen shakes, and in a moment it's simply
 * gone, between one frame and the next. Then [onDone]. [frames] are the creature's, loaded ahead
 * so nothing holds up the lunge.
 */
@Composable
fun JumpScare(frames: List<Painter>, modifier: Modifier = Modifier, onDone: () -> Unit) {
    val sound = LocalSound.current
    val haptics = LocalHapticFeedback.current
    val done by rememberUpdatedState(onDone)
    // Which side it comes from, chosen once.
    val fromRight = remember { kotlin.random.Random.nextBoolean() }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        sound?.cue(FieldCue.SCARE)
        val buzzes = mutableListOf(0f, 0.09f, 0.22f)
        val start = withFrameNanos { it }
        while (t < SCARE_SECONDS) {
            t = (withFrameNanos { it } - start) / 1e9f
            if (buzzes.isNotEmpty() && t >= buzzes.first()) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                buzzes.removeAt(0)
            }
        }
        done()
    }
    Canvas(modifier.fillMaxSize().semantics { contentDescription = "Something lunges at you" }) {
        val w = size.width
        val h = size.height
        // The dark closes in at the edges, then lifts again once it's gone.
        val dark = if (t < GONE_AT) (t / 0.05f).coerceAtMost(1f) else ((SCARE_SECONDS - t) / (SCARE_SECONDS - GONE_AT))
        drawRect(
            Brush.radialGradient(
                listOf(Color.Black.copy(alpha = 0.15f * dark), Color.Black.copy(alpha = 0.85f * dark)),
                Offset(w / 2, h * 0.45f),
                maxOf(w, h) * 0.75f,
            ),
        )
        if (t >= GONE_AT) return@Canvas
        // A pale flash on the instant it lands.
        val hit = t - LUNGE_SECONDS
        if (hit in 0f..0.08f) drawRect(Color.White.copy(alpha = 0.45f * (1 - hit / 0.08f)))
        // In from the side fast, slowing as it fills the view.
        val p = (t / LUNGE_SECONDS).coerceAtMost(1f)
        val ease = 1 - (1 - p) * (1 - p) * (1 - p)
        val box = maxOf(w, h) * (0.7f + 0.45f * ease)
        val side = if (fromRight) 1f else -1f
        // Its head, near the top of the art's box and towards the way it faces, lands just above
        // the middle of the screen.
        val headX = if (fromRight) HEAD.x else 1 - HEAD.x
        val left = w / 2 - box * headX + side * (1 - ease) * w
        val top = h * 0.36f - box * HEAD.y
        // The whole view shakes, hardest as it lands.
        val shake = 14.dp.toPx() * (1 - (t / GONE_AT)).coerceAtLeast(0f)
        val jolt = Offset(sin(t * 91f) * shake, sin(t * 67f + 1f) * shake)
        val frame = frames[((t * 3f * frames.size).toInt()) % frames.size]
        translate(left + jolt.x, top + jolt.y) {
            // The art faces left, so it's turned round when it comes in from the left.
            scale(if (fromRight) 1f else -1f, 1f, pivot = Offset(box / 2, box / 2)) {
                with(frame) { draw(Size(box, box)) }
            }
        }
    }
}

/** Where a creature's head is in its art, as fractions of the box, for art facing left. */
private val HEAD = Offset(0.42f, 0.24f)

/** How long it takes to lunge in from the side, in seconds. */
private const val LUNGE_SECONDS = 0.18f

/** When it's gone, all at once. */
private const val GONE_AT = 0.75f

/** How long the whole fright lasts, with the dark lifting at the end. */
private const val SCARE_SECONDS = 1.3f
