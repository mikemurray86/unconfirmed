package app.unconfirmed.game.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.flow.first

/**
 * The ground the player walks over, for keeping what's drawn on top of the scene in its place on it.
 * The scene moves it on as it walks.
 */
class SceneGround {
    /** How far the player has come across the ground, in metres east and north. */
    var walked by mutableStateOf(Offset.Zero)
        internal set

    /** Where something meant to lie at a bearing and distance can really be, clear of any water. Set by the scene. */
    internal var ashore: (Double, Float) -> Pair<Double, Float> = { bearing, distance -> bearing to distance }

    /** A spot [distance] metres off at [bearing] from where the player is now, brought in to the shore if that's in view. */
    fun spot(bearing: Double, distance: Float): GroundSpot {
        // With the water right in front of the player, the shore's at their feet, below the view. Then it lies
        // in the shallows instead.
        val (way, off) = ashore(bearing, distance).takeIf { it.second >= SHORE_NEAREST } ?: (bearing to distance)
        val a = Math.toRadians(way)
        return GroundSpot(walked, Offset(off * sin(a).toFloat(), off * cos(a).toFloat()))
    }
}

/** A spot on the ground, first seen from [from], where the player had got to, and [away] from there, in metres east and north. */
class GroundSpot(private val from: Offset, private val away: Offset) {
    /** Its bearing and distance from the player now. */
    fun seenFrom(ground: SceneGround): Pair<Double, Float> {
        val at = away - (ground.walked - from)
        return Math.toDegrees(atan2(at.x, at.y).toDouble()) to at.getDistance()
    }

    /** Whether the player has gone on past it, or right away from it. */
    fun passed(ground: SceneGround): Boolean =
        (ground.walked - from).getDistance() >= away.getDistance() + PASSED_METERS
}

/** How far to the side of the player's way something on the ground lies, in degrees: near enough to walk right up to. */
fun besideTheWay(side: Int): Double = side * Random.nextDouble(3.0, 5.5)

/**
 * Something lying on the ground, first [distance] metres off at [bearing]. [onPassed] is called once
 * the player has walked on past it.
 */
@Composable
fun rememberLaid(ground: SceneGround, bearing: Double, distance: Float, onPassed: () -> Unit): GroundSpot {
    val passed by rememberUpdatedState(onPassed)
    val spot = remember(ground, bearing, distance) { ground.spot(bearing, distance) }
    LaunchedEffect(spot) {
        snapshotFlow { spot.passed(ground) }.first { it }
        passed()
    }
    return spot
}

/** How near the player something can be brought in to the shore, in metres, and still be easy to see and tap. */
private const val SHORE_NEAREST = 5f

/** How far past something the player goes before it counts as passed, in metres. */
private const val PASSED_METERS = 1f
