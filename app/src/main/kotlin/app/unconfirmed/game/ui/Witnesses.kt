package app.unconfirmed.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.WitnessFigure
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.isActive

/**
 * How a witness looks: their [stand] frames, facing the player while they talk, and their [walk]
 * frames, in profile going off. Each set has its own height and fill, as the walk leans and bends at
 * the knee. [strideMeters] is how far one cycle of the walk carries them, and [speed] their pace.
 * [headTop] (hat and all) and [chin] are where their head falls in the standing art, in units of
 * its 100-unit box, for framing their portrait.
 */
private class WitnessLook(
    val stand: List<Int>,
    val standHeight: Float,
    val standFill: Float,
    val walk: List<Int>,
    val walkHeight: Float,
    val walkFill: Float,
    val strideMeters: Double,
    val speed: Double,
    val headTop: Float,
    val chin: Float,
)

/*
 * The girl is about seven, 1.22 m to the top of her hair, which is 84.5 units of her standing art,
 * so a unit is 1.44 cm. Walking she's 80 units, 1.15 m. Her legs are 31 units from hip to ankle
 * swinging 26° either way, so a step is 2 × 31 × sin 26° ≈ 27 units and a cycle two of them, 54
 * units: 0.78 m. A child's unhurried walk is about a metre a second.
 *
 * Everyone else is drawn by the one person rig, so they're worked out the same way: their height to
 * the top of the hat over the share of the box they fill gives the unit, and a cycle is
 * 4 × (hip to ankle) × sin(swing). Grown men are 1.82 m in their caps (the ranger 1.88 m in his
 * campaign hat) with 40-unit legs swinging 22°, about 1.27 m a cycle at 1.3 m/s. The woman is 1.66 m,
 * the grandparents 1.58 m and 1.72 m and slower, 0.9 m/s, and the boy, eight or so, 1.32 m.
 */
private fun lookOf(figure: WitnessFigure): WitnessLook = when (figure) {
    WitnessFigure.GIRL -> WitnessLook(
        stand = CreatureFrames.childStand,
        standHeight = 1.22f,
        standFill = 0.845f,
        walk = CreatureFrames.childWalk,
        walkHeight = 1.15f,
        walkFill = 0.8f,
        strideMeters = 0.78,
        speed = 1.0,
        headTop = 10.5f,
        chin = 28.0f,
    )
    WitnessFigure.FARMER -> WitnessLook(
        stand = CreatureFrames.farmerStand,
        standHeight = 1.82f,
        standFill = 0.860f,
        walk = CreatureFrames.farmerWalk,
        walkHeight = 1.83f,
        walkFill = 0.863f,
        strideMeters = 1.27,
        speed = 1.3,
        headTop = 9.2f,
        chin = 23.1f,
    )
    WitnessFigure.DECKHAND -> WitnessLook(
        stand = CreatureFrames.deckhandStand,
        standHeight = 1.82f,
        standFill = 0.864f,
        walk = CreatureFrames.deckhandWalk,
        walkHeight = 1.83f,
        walkFill = 0.870f,
        strideMeters = 1.26,
        speed = 1.2,
        headTop = 8.8f,
        chin = 23.0f,
    )
    WitnessFigure.RANGER -> WitnessLook(
        stand = CreatureFrames.rangerStand,
        standHeight = 1.88f,
        standFill = 0.880f,
        walk = CreatureFrames.rangerWalk,
        walkHeight = 1.89f,
        walkFill = 0.887f,
        strideMeters = 1.28,
        speed = 1.3,
        headTop = 7.2f,
        chin = 23.1f,
    )
    WitnessFigure.HUNTER -> WitnessLook(
        stand = CreatureFrames.hunterStand,
        standHeight = 1.82f,
        standFill = 0.860f,
        walk = CreatureFrames.hunterWalk,
        walkHeight = 1.83f,
        walkFill = 0.863f,
        strideMeters = 1.27,
        speed = 1.3,
        headTop = 9.2f,
        chin = 23.1f,
    )
    WitnessFigure.WOMAN -> WitnessLook(
        stand = CreatureFrames.womanStand,
        standHeight = 1.66f,
        standFill = 0.824f,
        walk = CreatureFrames.womanWalk,
        walkHeight = 1.67f,
        walkFill = 0.827f,
        strideMeters = 1.15,
        speed = 1.25,
        headTop = 12.8f,
        chin = 26.0f,
    )
    WitnessFigure.GRANDMOTHER -> WitnessLook(
        stand = CreatureFrames.grandmaStand,
        standHeight = 1.58f,
        standFill = 0.804f,
        walk = CreatureFrames.grandmaWalk,
        walkHeight = 1.57f,
        walkFill = 0.797f,
        strideMeters = 1.07,
        speed = 0.9,
        headTop = 14.8f,
        chin = 29.5f,
    )
    WitnessFigure.GRANDFATHER -> WitnessLook(
        stand = CreatureFrames.grandpaStand,
        standHeight = 1.72f,
        standFill = 0.814f,
        walk = CreatureFrames.grandpaWalk,
        walkHeight = 1.74f,
        walkFill = 0.825f,
        strideMeters = 1.22,
        speed = 0.9,
        headTop = 13.8f,
        chin = 27.6f,
    )
    WitnessFigure.BOY -> WitnessLook(
        stand = CreatureFrames.boyStand,
        standHeight = 1.32f,
        standFill = 0.840f,
        walk = CreatureFrames.boyWalk,
        walkHeight = 1.32f,
        walkFill = 0.840f,
        strideMeters = 0.88,
        speed = 1.1,
        headTop = 11.2f,
        chin = 29.1f,
    )
    WitnessFigure.HIKER -> WitnessLook(
        stand = CreatureFrames.hikerStand,
        standHeight = 1.82f,
        standFill = 0.860f,
        walk = CreatureFrames.hikerWalk,
        walkHeight = 1.83f,
        walkFill = 0.865f,
        strideMeters = 1.27,
        speed = 1.3,
        headTop = 9.2f,
        chin = 23.1f,
    )
}

/**
 * A witness's head and shoulders, for the clue they handed over: their first standing frame, the
 * [size] to draw it at in dp, and how far to move it [down] so their chin sits at the middle of a
 * 56 dp circle. Everyone's head comes out the same size, whatever their height.
 */
internal class WitnessPortrait(val frame: Int, val size: Float, val down: Float)

internal fun witnessPortrait(figure: WitnessFigure): WitnessPortrait {
    val look = lookOf(figure)
    val size = PORTRAIT_HEAD / (look.chin - look.headTop) * 100f
    return WitnessPortrait(look.stand.first(), size, size * (0.5f - look.chin / 100f))
}

/** A witness standing: their frames, and how tall the art's box is in metres. Their feet are near its foot. */
internal class WitnessStand(val frames: List<Int>, val boxMeters: Float)

internal fun witnessStand(figure: WitnessFigure): WitnessStand =
    lookOf(figure).let { WitnessStand(it.stand, it.standHeight / it.standFill) }

/** How far down their box a witness's feet are, as a fraction of it. */
internal const val WITNESS_FEET = 0.95f

/** How tall a head, hat to chin, is drawn in a portrait, in dp. */
private const val PORTRAIT_HEAD = 26.25f

/** How long the standing loop takes, in seconds: a slow shift of weight, not a fidget. */
private const val STAND_LOOP_SECONDS = 4.0

/** How long a witness takes to walk off once they've said their piece, fading out over the last part. */
private const val LEAVE_SECONDS = 4.5
private const val FADE_SECONDS = 1.5

/** Where a witness sets off from when they leave, and which way they go, as a compass bearing. */
private class Leaving(val bearing: Double, val distance: Float, val way: Double) {
    val footing = Footing()
}

/** How near the player comes to a witness, in metres, before they start talking without being tapped. */
private const val MEETING_METERS = 3.5f

/** How far the player has to have walked for that, so someone who turns up close by doesn't talk at once. */
private const val MEETING_WALK = 1f

/**
 * A witness in the scene: standing [distance] metres off at [bearing] while [staying], facing the
 * player, then walking off once they're not, and fading out. They keep their place on the ground, so
 * the player walks up to them, and [onMet] is called when they get there. They leave from where the
 * scene last put them ([hit]), straight away from any water so they never walk into it, and
 * otherwise off to the side they're on. [onGone] is called when they're out of sight. Null when
 * there's no [figure].
 */
@Composable
fun rememberWitness(
    figure: WitnessFigure?,
    bearing: Double,
    distance: Float,
    staying: Boolean,
    heading: Double,
    hit: CreatureHit,
    onMet: () -> Unit,
    onGone: () -> Unit,
): SceneCreature? {
    val standing = remember(figure, bearing, distance) { Footing() }
    var elapsed by remember(figure) { mutableDoubleStateOf(0.0) }
    var leaving by remember(figure) { mutableStateOf<Leaving?>(null) }
    val facing by rememberUpdatedState(heading)
    val gone by rememberUpdatedState(onGone)
    val met by rememberUpdatedState(onMet)
    val footing by rememberUpdatedState(standing)
    LaunchedEffect(figure, staying) {
        if (figure == null) return@LaunchedEffect
        if (!staying) {
            val (from, off) = hit.placed ?: (bearing to distance)
            val side = if (turnDegrees(facing, from) < 0) -1.0 else 1.0
            leaving = Leaving(from, off, hit.landward ?: (from + side * 90.0))
        }
        elapsed = 0.0
        var greeted = false
        val begin = withFrameNanos { it }
        while (isActive) {
            val t = (withFrameNanos { it } - begin) / 1e9
            elapsed = t
            val near = hit.placed?.let { it.second <= MEETING_METERS } == true
            if (staying && !greeted && near && footing.walked >= MEETING_WALK) {
                greeted = true
                met()
            }
            if (!staying && t >= LEAVE_SECONDS) {
                gone()
                break
            }
        }
    }
    figure ?: return null
    val look = lookOf(figure)
    val going = leaving
    if (staying || going == null) {
        return SceneCreature(
            frames = look.stand.map { painterResource(it) },
            motion = CreatureMotion.STANDS,
            heightMeters = look.standHeight,
            bearing = bearing,
            distance = distance,
            visibility = 1f,
            movingRight = false,
            stride = (elapsed / STAND_LOOP_SECONDS).toFloat(),
            fill = look.standFill,
            footprint = 0.16f,
            onLand = true,
            footing = standing,
            // [WitnessGuide] points the way instead, more plainly than the creature's faint chevron.
            pointer = false,
        )
    }
    val t = elapsed.coerceAtMost(LEAVE_SECONDS)
    val travelled = look.speed * t

    // Walked in a straight line across the ground from where they stood, east and north of the player.
    fun at(walked: Double): Pair<Double, Double> {
        val from = Math.toRadians(going.bearing)
        val way = Math.toRadians(going.way)
        val east = going.distance * sin(from) + walked * sin(way)
        val north = going.distance * cos(from) + walked * cos(way)
        return Math.toDegrees(atan2(east, north)) to hypot(east, north)
    }
    val (now, off) = at(travelled)
    // They face the way they're crossing the screen; walking straight off, the way they set out.
    val drift = turnDegrees(now, at(travelled + 0.5).first)
    val right = if (abs(drift) > 0.05) drift > 0 else turnDegrees(facing, going.way) > 0
    return SceneCreature(
        frames = look.walk.map { painterResource(it) },
        motion = CreatureMotion.WALKS,
        heightMeters = look.walkHeight,
        bearing = now,
        distance = off.toFloat(),
        visibility = ((LEAVE_SECONDS - t) / FADE_SECONDS).coerceIn(0.0, 1.0).toFloat(),
        movingRight = right,
        stride = (travelled / look.strideMeters).toFloat(),
        fill = look.walkFill,
        footprint = 0.18f,
        onLand = true,
        footing = going.footing,
        pointer = false,
    )
}

/**
 * Helps the player find a witness waiting at [bearing] while they face [heading]. [drawn] is where
 * the scene last drew them, as it keeps it for tapping, which can be a little off [bearing] where
 * the water's in the way; null while they're out of view. Then an arrow at the edge of the screen
 * points the way to turn. With [tip], for a new player, a line of text says what to do: over the
 * arrow while they're out of view, and just above their head once they're in it.
 */
@Composable
fun WitnessGuide(heading: Double, bearing: Double, drawn: Rect?, tip: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val w = with(LocalDensity.current) { maxWidth.toPx() }
        val gap = with(LocalDensity.current) { 8.dp.toPx() }
        if (drawn == null) {
            val left = turnDegrees(heading, bearing) < 0
            val side = if (left) Alignment.CenterStart else Alignment.CenterEnd
            TurnArrow(left, Modifier.align(side).padding(horizontal = 12.dp))
            if (tip) {
                FieldTip(
                    "Someone's over this way, wanting to tell you something. Turn to find them.",
                    Modifier.align(side).padding(start = 12.dp, end = 12.dp, bottom = 160.dp).width(260.dp),
                )
            }
            return@BoxWithConstraints
        }
        if (!tip) return@BoxWithConstraints
        FieldTip(
            "Someone saw something and wants to tell you about it. Tap them.",
            Modifier
                .width(280.dp)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.place(
                            (drawn.center.x - placeable.width / 2f)
                                .coerceIn(gap * 2, (w - placeable.width - gap * 2).coerceAtLeast(gap * 2))
                                .roundToInt(),
                            (drawn.top - gap - placeable.height).coerceAtLeast(0f).roundToInt(),
                        )
                    }
                },
        )
    }
}

/** A pulsing amber arrow pointing [left] or right, the way to turn. */
@Composable
private fun TurnArrow(left: Boolean, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "turn arrow").animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "turn arrow",
    )
    Canvas(modifier.size(48.dp)) {
        val dir = if (left) -1f else 1f
        val nudge = pulse * 6.dp.toPx() * dir
        val cx = size.width / 2 + nudge
        val cy = size.height / 2
        drawCircle(Color.Black.copy(alpha = 0.45f), size.minDimension / 2, Offset(size.width / 2, cy))
        val arrow = Path().apply {
            moveTo(cx - dir * 7.dp.toPx(), cy - 12.dp.toPx())
            lineTo(cx + dir * 7.dp.toPx(), cy)
            lineTo(cx - dir * 7.dp.toPx(), cy + 12.dp.toPx())
        }
        drawPath(
            arrow,
            Amber.copy(alpha = 0.7f + 0.3f * pulse),
            style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
