package app.unconfirmed.game.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * How the player's head moves as they walk, so the view steps along rather than gliding. It's
 * driven by the distance walked, so the steps keep time with the ground going by: the head eases
 * down as each foot lands, sways towards the foot it's standing on and tips a little with the
 * sway. Every movement is a smooth curve, with no corners to jolt. It eases in as the player sets
 * off and settles back to still when they stop.
 *
 * [FirstPersonScene] moves it on with its clock. Give [headBob] the same one to the scene and to
 * everything drawn on it, so they all move together and taps still land where they're drawn.
 */
class HeadBob {
    /** How many steps have been taken, read only while drawing. */
    private var steps by mutableFloatStateOf(0f)

    /** How much of a full walking bob shows, from 0 standing still to 1 at a steady walk. */
    private var amount by mutableFloatStateOf(0f)

    private var lastWalked = Float.NaN

    /** How fast the player is going, in metres a second, smoothed over the last few ticks. */
    private var pace = 0f

    /** Moves on [seconds] to having walked [walked] metres. Without [animated], it stays still. */
    internal fun step(walked: Float, seconds: Float, animated: Boolean) {
        val moved = if (lastWalked.isNaN()) 0f else walked - lastWalked
        lastWalked = walked
        if (!animated) {
            amount = 0f
            return
        }
        steps += moved / STEP_LENGTH
        // Each tick's pace jitters with the frame timing, so it's smoothed before it sets the bob.
        val now = if (seconds > 0f) abs(moved) / seconds else 0f
        pace += (now - pace) * min(seconds * PACE_RATE, 1f)
        val wanted = min(pace / WALKING_PACE.toFloat(), 1f)
        // Gentle to start stepping, gentler to settle, so a pause in the GPS doesn't stop it dead.
        val rate = if (wanted > amount) RISE_RATE else SETTLE_RATE
        amount += (wanted - amount) * min(seconds * rate, 1f)
        if (amount < 0.001f) amount = 0f
    }

    /** Where the head is in its sway, -1 to 1, peaking mid-step over each foot in turn. */
    internal val sway get() = sin(steps * PI.toFloat()) * amount

    /**
     * How low the head is, -0.5 to 0.5 about where it stands, lowest as each foot lands and highest
     * midway through each step: one smooth wave a step, twice as quick as the sway.
     */
    internal val dip get() = 0.5f * cos(steps * 2 * PI.toFloat()) * amount
}

/**
 * Moves what's drawn the opposite way to the head in [bob], so the view looks like it's carried
 * by someone walking. It's drawn a little larger than its bounds to keep the edges out of sight,
 * so clip whatever holds it.
 */
fun Modifier.headBob(bob: HeadBob): Modifier = graphicsLayer {
    val across = SWAY.toPx()
    val drop = DIP.toPx()
    val tilt = sin(Math.toRadians(ROLL_DEGREES.toDouble())).toFloat()
    // Enough to cover the sway and the dip with the corners turned by the roll, whatever the shape.
    if (size.width > 0f && size.height > 0f) {
        val overscan = max(
            (across + size.height / 2 * tilt) * 2 / size.width,
            (drop / 2 + size.width / 2 * tilt) * 2 / size.height,
        )
        scaleX = 1f + overscan
        scaleY = 1f + overscan
    }
    val sway = bob.sway
    translationX = -sway * across
    // The scene rises as the head drops.
    translationY = -bob.dip * drop
    rotationZ = sway * ROLL_DEGREES
}

/** About the length of one step, in metres: the head dips once each. */
private const val STEP_LENGTH = 0.75f

/** How far the head sways each way at a steady walk. */
private val SWAY = 2.5.dp

/** How far the head drops from the top of a step to a footfall. */
private val DIP = 4.dp

/** How far the view tips each way with the sway, in degrees. */
private const val ROLL_DEGREES = 0.3f

/** How quickly the bob builds as the player sets off, per second. */
private const val RISE_RATE = 2f

/** How quickly it settles once they stop, per second. */
private const val SETTLE_RATE = 1.2f

/** How quickly the smoothed pace follows the real one, per second. */
private const val PACE_RATE = 4f
