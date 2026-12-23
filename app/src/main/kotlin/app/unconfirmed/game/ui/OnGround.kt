package app.unconfirmed.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Something small lying at a [spot] on the [ground], while the player faces [heading], with a faint
 * glint so it can be noticed. [content] draws it, and it grows as the player walks up to it. Tapping
 * it calls [onTap], unless that's null and it's only there to be seen. A new player gets the [tip] over it, or a nudge
 * which way to turn while it's out of view.
 */
@Composable
fun OnGround(
    heading: Double,
    ground: SceneGround,
    spot: GroundSpot,
    description: String,
    tip: String?,
    onTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
    glint: Color = Color.White,
    content: @Composable () -> Unit,
) {
    val shine by rememberInfiniteTransition(label = "glint").animateFloat(
        0.25f,
        0.75f,
        infiniteRepeatable(tween(1_400), RepeatMode.Reverse),
        label = "glint",
    )
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val (w, h) = with(density) { maxWidth.toPx() to maxHeight.toPx() }
        val (bearing, distance) = spot.seenFrom(ground)
        val at = sceneGroundPoint(w, h, heading, bearing, distance.coerceAtLeast(0.5f))
        val half = with(density) { (GROUND_TARGET / 2).toPx() }
        val size = (GROUND_FULL_SIZE_METERS / distance.coerceAtLeast(0.5f)).coerceIn(GROUND_SMALLEST, GROUND_LARGEST)
        if (at.x < -half || at.x > w + half) {
            if (tip != null) {
                val left = at.x < 0
                val text = "Something's lying on the ground over this way. Turn to find it."
                FieldTip(
                    if (left) "← $text" else "$text →",
                    Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).padding(12.dp),
                )
            }
            return@BoxWithConstraints
        }
        // Right at the player's feet, it's below the bottom of the view.
        if (at.y > h + half * 2) return@BoxWithConstraints
        if (tip != null) {
            // Just above it, where the eye already is, however many lines the tip takes.
            val gap = with(density) { GROUND_TIP_GAP.toPx() }
            FieldTip(
                tip,
                Modifier
                    .width(GROUND_TIP_WIDTH)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            placeable.place(
                                (at.x - placeable.width / 2f)
                                    .coerceIn(gap * 2, (w - placeable.width - gap * 2).coerceAtLeast(gap * 2))
                                    .roundToInt(),
                                (at.y - half * 1.4f - gap - placeable.height).coerceAtLeast(0f).roundToInt(),
                            )
                        }
                    },
            )
        }
        Box(
            Modifier
                .offset { IntOffset((at.x - half).roundToInt(), (at.y - half * 1.4f).roundToInt()) }
                .graphicsLayer {
                    // Grown from where it touches the ground, and never so small that it's hard to tap.
                    transformOrigin = TransformOrigin(0.5f, 0.7f)
                    scaleX = size
                    scaleY = size
                }
                .size(GROUND_TARGET)
                .semantics { contentDescription = description }
                .then(if (onTap != null) Modifier.clickable(role = Role.Button, onClick = onTap) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(GROUND_TARGET)) {
                drawCircle(
                    Brush.radialGradient(listOf(glint.copy(alpha = shine * 0.5f), Color.Transparent)),
                    this.size.minDimension / 2,
                )
            }
            content()
        }
    }
}

/** How wide a tip over something on the ground is, and the room left between it and the thing. */
private val GROUND_TIP_WIDTH = 280.dp
private val GROUND_TIP_GAP = 4.dp

/** How far off something on the ground is drawn at its own size, in metres, and the least and most it's scaled by. */
private const val GROUND_FULL_SIZE_METERS = 6f
private const val GROUND_SMALLEST = 0.75f
private const val GROUND_LARGEST = 1.8f

/** How big a target something on the ground makes, so it's easy to tap. */
private val GROUND_TARGET = 64.dp
