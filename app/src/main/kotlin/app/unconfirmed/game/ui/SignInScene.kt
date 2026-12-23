package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.Sign
import app.unconfirmed.shared.SignFinding
import app.unconfirmed.shared.SignKind
import app.unconfirmed.shared.cue
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** A sign on show in the scene: what it is, its spot on the ground, and a count so the same sign twice starts afresh. */
class ShownSign(val sign: Sign, val spot: GroundSpot, val id: Int)

/** Where a sign turns up on the [ground] while the player faces [heading]: off to one side, but in view for as long as it lasts. */
fun signSpot(kind: SignKind, ground: SceneGround, heading: Double): GroundSpot {
    val side = if (Random.nextBoolean()) 1 else -1
    val off = if (kind == SignKind.BIRDS) Random.nextDouble(8.0, 18.0) else Random.nextDouble(4.0, 8.0)
    return ground.spot(heading + side * off, SIGN_DISTANCE.getValue(kind))
}

/**
 * Something catching the player's eye: birds bursting up out of the trees, eyes shining in the
 * dark, or a bush shaking, a little to one side of the way they face. Its sound plays as it
 * starts, so the player knows to look. Tapping it while it lasts shows what it was, and calls
 * [onLook]: the animal behind a false alarm making off, bait lying there, or a glimmer where the creature has been.
 * Once that's over, [onDone] gets what it was, so it can be told in words without hiding the sight
 * itself; or null once it's slipped by untouched ([onMissed]). [tip] tells a new player what to do.
 */
@Composable
fun SignInScene(
    shown: ShownSign,
    ground: SceneGround,
    heading: Double,
    tip: Boolean,
    onLook: (SignFinding) -> Unit,
    onMissed: () -> Unit,
    onDone: (SignFinding?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sound = LocalSound.current
    val haptics = LocalHapticFeedback.current
    val sign = shown.sign
    var t by remember(shown) { mutableFloatStateOf(0f) }
    // When the player tapped it, in seconds since it started, or null while they haven't.
    var lookedAt by remember(shown) { mutableStateOf<Float?>(null) }
    val missed by rememberUpdatedState(onMissed)
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(shown) {
        sound?.cue(sign.kind.cue)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val start = withFrameNanos { it }
        while (true) {
            t = (withFrameNanos { it } - start) / 1e9f
            val looked = lookedAt
            if (looked == null && t >= SIGN_SECONDS) {
                missed()
                break
            }
            if (looked != null && t >= looked + revealSeconds(sign.finding)) break
        }
        done(if (lookedAt != null) sign.finding else null)
    }
    val looked = lookedAt
    // The sign itself fades in, and away again when it slips by or once it's been looked at.
    val fade = if (looked == null) {
        (t / 0.4f).coerceAtMost(1f) * ((SIGN_SECONDS - t) / 1f).coerceIn(0f, 1f)
    } else {
        (1f - (t - looked) / 0.35f).coerceIn(0f, 1f)
    }
    val density = LocalDensity.current
    val frames = animalFrames(sign.finding)?.map { painterResource(it) }
    BoxWithConstraints(modifier) {
        val (w, h) = with(density) { maxWidth.toPx() to maxHeight.toPx() }
        val (bearing, off) = shown.spot.seenFrom(ground)
        val distance = off.coerceAtLeast(SIGN_NEAREST)
        val foot = sceneGroundPoint(w, h, heading, bearing, distance)
        val perMetre = scenePxPerDegree(w, h) * (180f / PI.toFloat()) / distance
        val target = targetOf(sign.kind, foot, perMetre)
        Canvas(Modifier.fillMaxSize()) {
            if (fade > 0f) {
                when (sign.kind) {
                    SignKind.BIRDS -> drawBirds(target, perMetre, t, fade)
                    SignKind.EYES -> drawShiningEyes(target, perMetre, t, fade)
                    SignKind.RUSTLE -> drawShakingBush(foot, perMetre, t, fade)
                }
            }
            if (looked != null) drawFinding(sign, frames, foot, target, perMetre, t - looked, shown.id)
        }
        if (looked != null) {
            // Bait found in the bush lies where the bush was, until it's taken along.
            sign.lure?.let { lure ->
                OnGround(
                    heading = heading,
                    ground = ground,
                    spot = shown.spot,
                    description = "${lure.title} in the bushes.",
                    tip = null,
                    onTap = null,
                    modifier = Modifier.fillMaxSize(),
                ) { LureIcon(lure) }
            }
        }
        if (looked == null && fade > 0.2f) {
            val half = with(density) { (SIGN_TARGET / 2).toPx() }
            Box(
                Modifier
                    .offset { IntOffset((target.x - half).roundToInt(), (target.y - half).roundToInt()) }
                    .size(SIGN_TARGET)
                    .semantics { contentDescription = "Something moving out there. Tap to take a look." }
                    .clickable(role = Role.Button) {
                        lookedAt = t
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sign.finding.cue?.let { sound?.cue(it) }
                        onLook(sign.finding)
                    },
            )
            if (tip) {
                val gap = with(density) { 8.dp.toPx() }
                val clear = with(density) { TIP_TOP_CLEAR.toPx() }
                FieldTip(
                    "Something's moving out there! Tap it to take a look.",
                    Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        // Over it, clear of anything on the ground; but birds climb, so theirs goes under.
                        val top = if (sign.kind == SignKind.BIRDS) {
                            (target.y + half + gap).coerceAtMost(h - placeable.height - gap)
                        } else {
                            tipTop(Rect(target, half), placeable.height.toFloat(), h, gap, clear)
                        }
                        layout(placeable.width, placeable.height) {
                            placeable.place(
                                (target.x - placeable.width / 2f)
                                    .coerceIn(gap, (w - placeable.width - gap).coerceAtLeast(gap)).roundToInt(),
                                top.roundToInt(),
                            )
                        }
                    },
                )
            }
        }
    }
}

/** How long a sign lasts before it slips by, in seconds. Long enough to look up and tap it. */
private const val SIGN_SECONDS = 7f

/** How long what it turned out to be stays on show. */
private const val REVEAL_SECONDS = 2.6f

/** How long what [finding] turned out to be is on show: until the animal's gone, or the glimmer has faded. */
private fun revealSeconds(finding: SignFinding): Float = ANIMALS[finding]?.seconds ?: REVEAL_SECONDS

/** How big a target a sign makes, so a quick tap near it counts. */
private val SIGN_TARGET = 120.dp

/**
 * How far off each kind of sign is: birds over the far trees, eyes back in the dark, and the bush
 * nearer, but still ahead of someone who walks towards it the whole time it lasts.
 */
private val SIGN_DISTANCE = mapOf(SignKind.BIRDS to 30f, SignKind.EYES to 16f, SignKind.RUSTLE to 14f)

/** A sign is never drawn nearer than this, in metres, however far the player has walked. */
private const val SIGN_NEAREST = 2f

/** Where on screen to tap a sign: the treetops the birds burst from, the eyes, or the bush. */
private fun targetOf(kind: SignKind, ground: Offset, perMetre: Float): Offset = when (kind) {
    SignKind.BIRDS -> ground - Offset(0f, TREETOP_METERS * perMetre)
    SignKind.EYES -> ground - Offset(0f, EYE_METERS * perMetre)
    SignKind.RUSTLE -> ground - Offset(0f, 0.55f * perMetre)
}

/** How high the birds burst from, and how high the eyes shine, in metres. */
private const val TREETOP_METERS = 9f
private const val EYE_METERS = 1.1f

private val SignInk = Color(0xFF1B211C)
private val EyeShine = Color(0xFFFFE15A)
private val Glimmer = Color(0xFFFFC85A)

/** A flock bursting up from the treetops at [from], spreading as it climbs away. */
private fun DrawScope.drawBirds(from: Offset, perMetre: Float, t: Float, fade: Float) {
    val size = maxOf(0.35f * perMetre, 7.dp.toPx())
    val width = 1.6.dp.toPx()
    for (k in 0 until 9) {
        val spread = (k - 4) / 4f
        val start = from + Offset(spread * size * 2f, noise(k) * size)
        // Up fast at first, then off to the sides as the flock opens out.
        val climb = (1 - kotlin.math.exp(-t * 0.45f)) * size * 14f
        val drift = spread * t * size * 3.2f + sin(t * 1.3f + k) * size * 0.6f
        val at = start + Offset(drift, -climb)
        val flap = sin(t * 17f + k * 1.9f)
        val wing = size * (0.5f + 0.35f * flap)
        val bird = Path().apply {
            moveTo(at.x - size, at.y - wing * 0.5f)
            quadraticTo(at.x - size * 0.45f, at.y - wing * 0.1f, at.x, at.y + size * 0.15f)
            quadraticTo(at.x + size * 0.45f, at.y - wing * 0.1f, at.x + size, at.y - wing * 0.5f)
        }
        drawPath(bird, SignInk.copy(alpha = 0.85f * fade), style = Stroke(width, cap = StrokeCap.Round))
    }
}

/** Two eyes shining back out of the dark, blinking now and then. */
private fun DrawScope.drawShiningEyes(at: Offset, perMetre: Float, t: Float, fade: Float) {
    val blink = (t % 2.3f) in 1.85f..2.0f
    if (blink) return
    val r = maxOf(0.035f * perMetre, 2.5.dp.toPx())
    val apart = maxOf(0.13f * perMetre, 11.dp.toPx())
    for (side in listOf(-1f, 1f)) {
        val eye = at + Offset(side * apart / 2, 0f)
        drawCircle(
            Brush.radialGradient(listOf(EyeShine.copy(alpha = 0.5f * fade), Color.Transparent), eye, r * 5f),
            r * 5f,
            eye,
        )
        drawCircle(EyeShine.copy(alpha = fade), r, eye)
    }
}

/**
 * A low shrub, about a metre and a half across, that suddenly thrashes as something pushes through
 * it: the whole bush whips side to side from its base in two or three shoves, its outer leaves
 * flailing, and a few leaves torn loose. Between shoves it's still.
 */
private fun DrawScope.drawShakingBush(ground: Offset, perMetre: Float, t: Float, fade: Float) {
    val m = perMetre
    // How hard it's being shoved just now: a sharp jolt that dies away, three times over.
    val shoves = BUSH_SHOVES.map { at ->
        val u = t - at
        if (u in 0f..0.9f) sin(u * 34f) * (1 - u / 0.9f) * (1 - u / 0.9f) else 0f
    }
    val shove = shoves.sum()
    val thrash = BUSH_SHOVES.sumOf { at ->
        val u = t - at
        (if (u in 0f..0.9f) 1f - u / 0.9f else 0f).toDouble()
    }.toFloat()
    // Leant over from its base: the higher up a leaf is, the further it swings.
    val lean = shove * 0.22f
    drawOval(Color.Black.copy(alpha = 0.22f * fade), ground - Offset(0.8f * m, 0.07f * m), Size(1.6f * m, 0.14f * m))
    // A few bare stems at the foot.
    for (k in 0 until 5) {
        val x = (k - 2) * 0.18f
        val top = Offset((x * 1.6f + lean * 0.5f) * m, -0.5f * m)
        drawLine(BushStem.copy(alpha = fade), ground + Offset(x * m, 0f), ground + top, 0.035f * m, StrokeCap.Round)
    }
    for (i in 0 until BUSH_CLUSTERS) {
        // Clusters fill a low dome, darker at the back and bottom, lighter on top.
        val a = noise(i * 3 + 1)
        val b = (noise(i * 3 + 2) + 1f) / 2f
        val x = a * 0.72f * kotlin.math.sqrt(1f - b * 0.55f)
        val y = 0.12f + b * 0.82f * (1f - a * a * 0.5f)
        val flail = sin(t * 31f + i * 1.7f) * 0.06f * thrash * y
        val centre = ground + Offset((x + lean * y + flail) * m, -y * m)
        val r = (0.13f + 0.05f * noise(i * 3 + 3)) * m
        val tone = when {
            y > 0.7f -> BushLight
            y > 0.4f -> BushMid
            else -> BushDark
        }
        drawOval(tone.copy(alpha = fade), centre - Offset(r, r * 0.72f), Size(r * 2, r * 1.44f))
        drawOval(
            SignInk.copy(alpha = 0.35f * fade),
            centre - Offset(r, r * 0.72f),
            Size(r * 2, r * 1.44f),
            style = Stroke(0.8.dp.toPx()),
        )
    }
    // Leaves torn loose by each shove, flicked up and fluttering down.
    BUSH_SHOVES.forEachIndexed { s, at ->
        val u = t - at
        if (u !in 0f..1.3f) return@forEachIndexed
        for (k in 0 until 5) {
            val dir = (k - 2f) * 0.45f + noise(s * 7 + k) * 0.25f
            val leaf =
                ground + Offset(dir * m * u + sin(u * 9f + k) * 0.05f * m, -0.9f * m - (2.4f * u - 2.2f * u * u) * m)
            val size = 0.06f * m
            drawOval(
                BushLight.copy(alpha = fade * (1 - u / 1.3f)),
                leaf - Offset(size, size * 0.5f),
                Size(size * 2, size * (0.4f + 0.6f * kotlin.math.abs(sin(u * 12f + k)))),
            )
        }
    }
}

/** When something shoves through the bush, in seconds after the sign starts. */
private val BUSH_SHOVES = listOf(0.6f, 2.0f, 3.8f)

/** How many leaf clusters make up the bush. */
private const val BUSH_CLUSTERS = 26

private val BushDark = Color(0xFF26331F)
private val BushMid = Color(0xFF34442B)
private val BushLight = Color(0xFF465A38)
private val BushStem = Color(0xFF3B3226)

/**
 * What the sign turned out to be, [u] seconds after the player looked: the animal behind a false
 * alarm making off, at its own size and pace, so it's glimpsed rather than shown; or for the
 * creature's own sign, a glimmer where it's been. [frames] are the animal's, if it's one.
 */
private fun DrawScope.drawFinding(
    sign: Sign,
    frames: List<Painter>?,
    ground: Offset,
    target: Offset,
    perMetre: Float,
    u: Float,
    seed: Int,
) {
    val animal = ANIMALS[sign.finding]
    if (animal == null || frames == null) {
        val fade = ((REVEAL_SECONDS - u) / 0.7f).coerceIn(0f, 1f) * (u / 0.15f).coerceAtMost(1f)
        drawGlimmer(target, perMetre, u, fade)
        return
    }
    if (u >= animal.seconds) return
    val fade = ((animal.seconds - u) / 0.3f).coerceIn(0f, 1f) * (u / 0.08f).coerceAtMost(1f)
    val right = seed % 2 == 0
    val dir = if (right) 1f else -1f
    // The owl climbs away from its perch, smaller as it goes; the others run off along the ground.
    val (at, scale) = when (sign.finding) {
        SignFinding.OWL -> {
            val away = 1f + u * 0.9f
            (target + Offset(dir * u * 1.2f * perMetre, -u * 1.6f * perMetre)) to 1f / away
        }
        else -> (ground + Offset(dir * u * animal.speed * perMetre, 0f)) to 1f
    }
    val box = animal.boxMeters * perMetre * scale
    val frame = frames[((u * animal.cyclesPerSecond * frames.size).toInt()) % frames.size]
    // The art faces left, with its feet near the bottom of its box; the owl is centred on its body.
    val top = if (sign.finding == SignFinding.OWL) at.y - box * 0.52f else at.y - box * 0.95f
    translate(at.x - box / 2, top) {
        scale(if (right) -1f else 1f, 1f, pivot = Offset(box / 2, box / 2)) {
            with(frame) { draw(Size(box, box), alpha = fade) }
        }
    }
}

/**
 * How an ordinary animal is drawn making off: the height of its art's box in metres, how fast it
 * goes, in metres a second, how many strides or wingbeats a second, and how long it's in sight.
 */
private class Animal(val boxMeters: Float, val speed: Float, val cyclesPerSecond: Float, val seconds: Float)

private val ANIMALS = mapOf(
    // A deer about a metre at the shoulder, bounding off at a sprint.
    SignFinding.DEER to Animal(boxMeters = 2.7f, speed = 11f, cyclesPerSecond = 2.4f, seconds = 1.3f),
    // A raccoon at a hurried trot, close to the ground.
    SignFinding.RACCOON to Animal(boxMeters = 1.6f, speed = 3.5f, cyclesPerSecond = 4f, seconds = 1.6f),
    // An owl with a wingspan of well over a metre, beating slowly as it lifts away.
    SignFinding.OWL to Animal(boxMeters = 2.2f, speed = 0f, cyclesPerSecond = 2.2f, seconds = 1.8f),
)

/** Each ordinary animal's frames, for the false alarm it's behind. */
private fun animalFrames(finding: SignFinding): List<Int>? = when (finding) {
    SignFinding.DEER -> CreatureFrames.deer
    SignFinding.RACCOON -> CreatureFrames.raccoon
    SignFinding.OWL -> CreatureFrames.owl
    else -> null
}

/** Where the creature has been: a soft glow that swells and fades, with a ring going out from it. */
private fun DrawScope.drawGlimmer(at: Offset, m: Float, u: Float, fade: Float) {
    val swell = (u / 0.6f).coerceAtMost(1f)
    drawCircle(
        Brush.radialGradient(listOf(Glimmer.copy(alpha = 0.55f * fade), Color.Transparent), at, 0.9f * m * swell + 1f),
        0.9f * m * swell + 1f,
        at,
    )
    for (k in 0 until 2) {
        val p = ((u - k * 0.5f) / 1.4f).coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) continue
        drawCircle(Glimmer.copy(alpha = 0.7f * (1 - p) * fade), (0.2f + 1.3f * p) * m, at, style = Stroke(2.dp.toPx()))
    }
}

/** A repeatable number from -1 to 1 for [i]. */
private fun noise(i: Int): Float {
    val x = sin(i * 12.9898f) * 43758.547f
    return (x - kotlin.math.floor(x)) * 2f - 1f
}
