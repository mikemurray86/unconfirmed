package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.unconfirmed.shared.LURE_CATCH_SECONDS
import app.unconfirmed.shared.LURE_KNOCK_SECONDS
import app.unconfirmed.shared.LURE_LAND_SECONDS
import app.unconfirmed.shared.LURE_WHISTLE_FROM_SECONDS
import app.unconfirmed.shared.LURE_WHISTLE_TO_SECONDS
import app.unconfirmed.shared.Lure
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private val Wood = Color(0xFF8A6A45)
private val WoodDark = Color(0xFF5E4630)
private val Flesh = Color(0xFFB4544A)
private val Bone = Color(0xFFE8E0CC)
private val Scale = Color(0xFF9DB3BA)
private val Brass = Color(0xFFC79A3E)
internal val LureInk = Color(0xFF0C0F0D)

/** A small drawing of [lure], in the same inked style as the clue art. */
@Composable
fun LureIcon(lure: Lure, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp)) { drawLure(lure) }
}

private fun DrawScope.drawLure(lure: Lure) {
    val w = size.width
    val h = size.height
    val ink = 1.5.dp.toPx()
    when (lure) {
        Lure.KNOCKING_STICK -> rotate(-35f) {
            drawLine(LureInk, Offset(w * 0.1f, h / 2), Offset(w * 0.9f, h / 2), ink * 5, StrokeCap.Round)
            drawLine(Wood, Offset(w * 0.1f, h / 2), Offset(w * 0.9f, h / 2), ink * 3.4f, StrokeCap.Round)
            // A knot, and a stub where a twig was snapped off.
            drawCircle(WoodDark, ink * 1.1f, Offset(w * 0.42f, h / 2))
            drawLine(Wood, Offset(w * 0.65f, h / 2), Offset(w * 0.74f, h * 0.36f), ink * 1.6f, StrokeCap.Round)
        }
        Lure.RAW_MEAT -> {
            drawLine(LureInk, Offset(w * 0.55f, h * 0.45f), Offset(w * 0.88f, h * 0.18f), ink * 3.4f, StrokeCap.Round)
            drawLine(Bone, Offset(w * 0.55f, h * 0.45f), Offset(w * 0.88f, h * 0.18f), ink * 2f, StrokeCap.Round)
            drawCircle(Bone, ink * 1.6f, Offset(w * 0.9f, h * 0.14f))
            drawCircle(Bone, ink * 1.6f, Offset(w * 0.84f, h * 0.12f))
            val meat = Path().apply {
                moveTo(w * 0.12f, h * 0.6f)
                cubicTo(w * 0.1f, h * 0.3f, w * 0.5f, h * 0.22f, w * 0.62f, h * 0.42f)
                cubicTo(w * 0.75f, h * 0.62f, w * 0.55f, h * 0.88f, w * 0.32f, h * 0.84f)
                cubicTo(w * 0.18f, h * 0.82f, w * 0.13f, h * 0.72f, w * 0.12f, h * 0.6f)
                close()
            }
            drawPath(meat, Flesh)
            drawPath(meat, LureInk, style = Stroke(ink))
            drawCircle(Bone.copy(alpha = 0.8f), ink * 1.8f, Offset(w * 0.36f, h * 0.58f))
        }
        Lure.FISH -> {
            val body = Path().apply {
                moveTo(w * 0.1f, h / 2)
                quadraticTo(w * 0.4f, h * 0.2f, w * 0.7f, h / 2)
                quadraticTo(w * 0.4f, h * 0.8f, w * 0.1f, h / 2)
                close()
            }
            val tail = Path().apply {
                moveTo(w * 0.66f, h / 2)
                lineTo(w * 0.92f, h * 0.3f)
                lineTo(w * 0.86f, h / 2)
                lineTo(w * 0.92f, h * 0.7f)
                close()
            }
            drawPath(tail, Scale)
            drawPath(tail, LureInk, style = Stroke(ink))
            drawPath(body, Scale)
            drawPath(body, LureInk, style = Stroke(ink))
            drawCircle(LureInk, ink * 0.9f, Offset(w * 0.22f, h * 0.46f))
            drawLine(LureInk, Offset(w * 0.32f, h * 0.38f), Offset(w * 0.32f, h * 0.62f), ink * 0.7f)
        }
        Lure.LANTERN -> {
            drawCircle(
                Brush.radialGradient(
                    listOf(Amber.copy(alpha = 0.55f), Color.Transparent),
                    Offset(w / 2, h * 0.58f),
                    w * 0.45f,
                ),
                w * 0.45f,
                Offset(w / 2, h * 0.58f),
            )
            drawArc(
                LureInk,
                200f,
                140f,
                false,
                Offset(w * 0.34f, h * 0.06f),
                Size(w * 0.32f, h * 0.3f),
                style = Stroke(ink),
            )
            drawRect(Brass, Offset(w * 0.3f, h * 0.24f), Size(w * 0.4f, h * 0.08f))
            drawRect(Amber.copy(alpha = 0.9f), Offset(w * 0.34f, h * 0.32f), Size(w * 0.32f, h * 0.44f))
            drawRect(LureInk, Offset(w * 0.34f, h * 0.32f), Size(w * 0.32f, h * 0.44f), style = Stroke(ink))
            drawRect(Brass, Offset(w * 0.28f, h * 0.76f), Size(w * 0.44f, h * 0.1f))
            drawLine(LureInk, Offset(w / 2, h * 0.32f), Offset(w / 2, h * 0.76f), ink * 0.7f)
        }
        Lure.WHISTLE -> {
            drawArc(
                Bone.copy(alpha = 0.7f),
                120f,
                300f,
                false,
                Offset(w * 0.06f, h * 0.1f),
                Size(w * 0.36f, h * 0.36f),
                style = Stroke(ink),
            )
            drawRect(Brass, Offset(w * 0.3f, h * 0.42f), Size(w * 0.42f, h * 0.16f))
            drawRect(LureInk, Offset(w * 0.3f, h * 0.42f), Size(w * 0.42f, h * 0.16f), style = Stroke(ink))
            drawCircle(Brass, w * 0.16f, Offset(w * 0.72f, h * 0.56f))
            drawCircle(LureInk, w * 0.16f, Offset(w * 0.72f, h * 0.56f), style = Stroke(ink))
            drawRect(LureInk, Offset(w * 0.4f, h * 0.44f), Size(w * 0.08f, h * 0.05f))
        }
    }
}

/**
 * [lure] lying on the [ground] a few steps ahead, first at [bearing] while the player faces
 * [heading], with a faint glint so it can be noticed. Tap to pick it up. [onPassed] is called if they
 * walk on past it.
 */
@Composable
fun BaitOnGround(
    lure: Lure,
    ground: SceneGround,
    heading: Double,
    bearing: Double,
    onPickUp: () -> Unit,
    onPassed: () -> Unit,
    modifier: Modifier = Modifier,
    /** Whether to tell a new player they can pick it up, with a nudge to turn if it's out of view. */
    tip: Boolean = false,
) {
    OnGround(
        heading = heading,
        ground = ground,
        spot = rememberLaid(ground, bearing, BAIT_DISTANCE, onPassed),
        description = "${lure.title} lying on the ground. Tap to pick it up.",
        tip = if (tip) "${lure.title} on the ground! Tap it to pick it up." else null,
        onTap = onPickUp,
        modifier = modifier,
    ) { LureIcon(lure) }
}

/** How far ahead bait lies when it turns up, in metres. */
private const val BAIT_DISTANCE = 9f

/** The bait the player is carrying, to pick one to set out. Each kind is listed once, with how many. */
@Composable
fun BaitDialog(carried: List<Lure>, onUse: (Lure) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Use bait", fontFamily = FontFamily.Serif) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                carried.groupingBy { it }.eachCount().forEach { (lure, count) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onUse(lure) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LureIcon(lure)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(
                                if (count > 1) "${lure.title} ×$count" else lure.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                lure.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Keep it for now") } },
    )
}

/** A short line over the scene saying what just happened, like picking up or setting out bait. */
@Composable
fun FieldNotice(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = FieldFont,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
            .widthIn(max = 280.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(LureInk.copy(alpha = 0.62f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** How long the picture of bait being set out stays over the scene. */
private const val BAIT_USED_SECONDS = 2.6f

/** How far down the scene the lure is set out: on the ground ahead, below the line saying what was done. */
private const val BAIT_USED_HEIGHT = 0.72f

/** The room it has around the lure, for the rings and glow that spread from it. */
private val BAIT_USED_SIZE = 260.dp

/** How much bigger than in the case file the lure is drawn while it's set out. */
private const val BAIT_USED_SCALE = 1.9f

/**
 * [lure] being set out, over the scene for a couple of seconds and in time with its sound: the
 * stick knocks three times, meat or fish drops to the ground, the lantern is lit, or the whistle
 * sounds. Then [onDone]. Like the sound, it shows what the player did, never whether it worked.
 * [modifier] gives it the whole scene, and it sets the lure out on the ground ahead.
 */
@Composable
fun BaitUsed(lure: Lure, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val done by rememberUpdatedState(onDone)
    val haptics = LocalHapticFeedback.current
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        // A light tap in the hand at each knock, landing, or catch, as if doing it.
        val beats = when (lure) {
            Lure.KNOCKING_STICK -> LURE_KNOCK_SECONDS.toList()
            Lure.RAW_MEAT, Lure.FISH -> listOf(LURE_LAND_SECONDS)
            Lure.LANTERN -> listOf(LURE_CATCH_SECONDS)
            Lure.WHISTLE -> listOf(LURE_WHISTLE_FROM_SECONDS)
        }
        var felt = 0
        val start = withFrameNanos { it }
        while (t < BAIT_USED_SECONDS) {
            t = (withFrameNanos { it } - start) / 1e9f
            while (felt < beats.size && t >= beats[felt]) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                felt++
            }
        }
        done()
    }
    val fade = (t / 0.15f).coerceAtMost(1f) * ((BAIT_USED_SECONDS - t) / 0.4f).coerceIn(0f, 1f)
    val density = LocalDensity.current
    Box(
        modifier
            .layout { measurable, constraints ->
                // Centred across the scene, with the lure itself at [BAIT_USED_HEIGHT] down it.
                val box = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    box.place(
                        (constraints.maxWidth - box.width) / 2,
                        (constraints.maxHeight * BAIT_USED_HEIGHT - box.height / 2f).roundToInt(),
                    )
                }
            }
            .size(BAIT_USED_SIZE)
            .semantics { contentDescription = "${lure.title} set out" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(BAIT_USED_SIZE)) { drawBaitSetOut(lure, t, fade) }
        LureIcon(
            lure,
            Modifier.graphicsLayer {
                alpha = fade
                scaleX = BAIT_USED_SCALE
                scaleY = BAIT_USED_SCALE
                val motion = lureMotion(lure, t)
                rotationZ = motion.degrees
                translationY = with(density) { motion.dropDp.dp.toPx() }
                transformOrigin = TransformOrigin(0.5f, 0.8f)
            },
        )
    }
}

/** How the lure itself moves while it's set out: turned [degrees], and [dropDp] down from where it rests. */
private class LureMotion(val degrees: Float, val dropDp: Float)

private fun lureMotion(lure: Lure, t: Float): LureMotion = when (lure) {
    // Drawn back, then brought hard against the trunk, at each knock.
    Lure.KNOCKING_STICK -> LureMotion(
        LURE_KNOCK_SECONDS.sumOf { at ->
            val u = t - at
            when {
                u in -0.2f..-0.05f -> -35.0 * (u + 0.2f) / 0.15f
                u in -0.05f..0f -> -35.0 * -u / 0.05f
                else -> 0.0
            }
        }.toFloat(),
        0f,
    )
    // Falls to the ground, and bounces once.
    Lure.RAW_MEAT, Lure.FISH -> {
        val u = t - LURE_LAND_SECONDS
        val drop = if (u < 0f) {
            val p = t / LURE_LAND_SECONDS
            -90f * (1f - p * p)
        } else {
            -10f * sin(PI.toFloat() * (u / 0.2f).coerceAtMost(1f))
        }
        LureMotion(if (lure == Lure.FISH && u >= 0f) 8f * exp(-u * 4f) * sin(u * 30f) else 0f, drop)
    }
    // Lifted a little, and swinging gently on its handle.
    Lure.LANTERN -> LureMotion(6f * sin(t * 3f), -8f * (t / 0.5f).coerceAtMost(1f))
    // Trembling while it's blown.
    Lure.WHISTLE -> LureMotion(
        if (t in LURE_WHISTLE_FROM_SECONDS..LURE_WHISTLE_TO_SECONDS) 3f * sin(t * 60f) else 0f,
        0f,
    )
}

/** What spreads from the lure as it's set out: knocks ringing out, ripples, the lantern's light, the whistle's call. */
private fun DrawScope.drawBaitSetOut(lure: Lure, t: Float, fade: Float) {
    val centre = Offset(size.width / 2, size.height / 2)
    val ink = 2.dp.toPx()
    when (lure) {
        Lure.KNOCKING_STICK -> LURE_KNOCK_SECONDS.forEach { at ->
            val p = (t - at) / 0.6f
            if (p in 0f..1f) {
                drawCircle(
                    Bone.copy(alpha = 0.75f * (1f - p) * fade),
                    12.dp.toPx() + 80.dp.toPx() * p,
                    centre,
                    style = Stroke(ink * (1.5f - p)),
                )
            }
        }
        Lure.RAW_MEAT, Lure.FISH -> {
            val ground = centre + Offset(0f, 22.dp.toPx())
            val color = if (lure == Lure.FISH) Scale else Bone
            val ripples = if (lure == Lure.FISH) listOf(0f, 0.25f, 0.5f) else listOf(0f)
            ripples.forEach { delay ->
                val p = (t - LURE_LAND_SECONDS - delay) / 1.1f
                if (p in 0f..1f) {
                    val w = 24.dp.toPx() + 170.dp.toPx() * p
                    drawOval(
                        color.copy(alpha = 0.7f * (1f - p) * fade),
                        topLeft = ground - Offset(w / 2, w * 0.14f),
                        size = Size(w, w * 0.28f),
                        style = Stroke(ink * (1.4f - p)),
                    )
                }
            }
        }
        Lure.LANTERN -> {
            val strike = t - 0.1f
            if (strike in 0f..0.25f) {
                drawCircle(Color.White.copy(alpha = (1f - strike / 0.25f) * fade), 4.dp.toPx(), centre)
            }
            val lit = ((t - LURE_CATCH_SECONDS) / 0.5f).coerceIn(0f, 1f)
            if (lit > 0f) {
                val flicker = 0.5f + 0.08f * sin(t * 23f) + 0.05f * sin(t * 37f)
                val radius = 30.dp.toPx() + 100.dp.toPx() * lit
                drawCircle(
                    Brush.radialGradient(
                        listOf(Amber.copy(alpha = flicker * lit * fade), Color.Transparent),
                        centre,
                        radius,
                    ),
                    radius,
                    centre,
                )
            }
        }
        Lure.WHISTLE -> {
            if (t < LURE_WHISTLE_FROM_SECONDS) return
            // Waves keep spreading for a moment after the whistle stops.
            val stopped = ((t - LURE_WHISTLE_TO_SECONDS) / 0.5f).coerceIn(0f, 1f)
            repeat(3) { k ->
                val p = ((t - LURE_WHISTLE_FROM_SECONDS) * 1.2f + k / 3f) % 1f
                val r = 24.dp.toPx() + 80.dp.toPx() * p
                val alpha = 0.8f * (1f - p) * (1f - stopped) * fade
                listOf(-40f, 140f).forEach { from ->
                    drawArc(
                        Bone.copy(alpha = alpha),
                        from,
                        80f,
                        false,
                        centre - Offset(r, r),
                        Size(r * 2, r * 2),
                        style = Stroke(ink, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}
