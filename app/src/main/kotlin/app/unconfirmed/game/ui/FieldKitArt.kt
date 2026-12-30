package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.CamCatch
import app.unconfirmed.shared.RECORDING_SECONDS
import app.unconfirmed.shared.Suspect
import app.unconfirmed.shared.familiarCamText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.sin
import kotlinx.coroutines.isActive

/** The trail cam's night-vision green. */
private val CamGreen = Color(0xFF9CE38A)
private val CamDark = Color(0xFF07120A)
private val TapeRed = Color(0xFFE0533A)

/**
 * The trail cam's picture, with what it shows, until the player puts the cam back in the kit.
 * [creatureId] is the case's creature, and [familiar] the one in the picture if it's [CamCatch.FAMILIAR].
 */
@Composable
fun TrailCamDialog(catch: CamCatch, creatureId: String, familiar: Suspect?, seed: Int, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Trail cam", fontFamily = FontFamily.Serif) },
        text = {
            Column {
                TrailCamStill(catch, familiar?.id ?: creatureId, seed)
                Spacer(Modifier.height(12.dp))
                Text(familiar?.let(::familiarCamText) ?: catch.text)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Back in the kit") } },
    )
}

/** Turns the art into the cam's flat green, light parts glowing and dark parts sinking into the night. */
private val NightVision = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.10f, 0.20f, 0.04f, 0f, 0f,
            0.30f, 0.55f, 0.12f, 0f, 10f,
            0.08f, 0.16f, 0.04f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * A still from the trail cam: grainy night-vision green, trunks in the dark, a timestamp burned
 * in, and whatever tripped it. The case's creature is never more than a smear at the edge of the
 * frame. Only a familiar, which isn't it, is caught plainly.
 */
@Composable
private fun TrailCamStill(catch: CamCatch, creatureId: String, seed: Int) {
    val frames = when (catch) {
        CamCatch.DEER -> CreatureFrames.deer
        CamCatch.RACCOON -> CreatureFrames.raccoon
        CamCatch.OWL -> CreatureFrames.owl
        CamCatch.SHAPE, CamCatch.FAMILIAR -> creatureFrames(creatureId)
        CamCatch.EMPTY, CamCatch.EYESHINE -> null
    }
    val painter = frames?.let { painterResource(it[Math.floorMod(seed, it.size)]) }
    val stamp = remember {
        "CAM-01  " + SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date())
    }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(2.dp))
            .semantics { contentDescription = "A grainy night-vision still from the trail cam" },
    ) {
        Canvas(Modifier.matchParentSize()) { drawCamStill(catch, creatureId, painter, seed) }
        Text(
            stamp,
            fontFamily = FieldFont,
            color = CamGreen.copy(alpha = 0.85f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
        )
        Text(
            "IR ●",
            fontFamily = FieldFont,
            color = CamGreen.copy(alpha = 0.85f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
        )
    }
}

private fun DrawScope.drawCamStill(catch: CamCatch, creatureId: String, painter: Painter?, seed: Int) {
    val w = size.width
    val h = size.height
    // The flash lights the middle and leaves the corners black.
    drawRect(CamDark)
    drawCircle(
        Brush.radialGradient(
            listOf(CamGreen.copy(alpha = 0.28f), Color.Transparent),
            Offset(w * 0.5f, h * 0.6f),
            w * 0.6f,
        ),
        w * 0.6f,
        Offset(w * 0.5f, h * 0.6f),
    )
    // The ground, lit near the cam, and trunks standing in the dark.
    drawRect(CamGreen.copy(alpha = 0.12f), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
    for (i in 0 until 5) {
        val x = w * (0.08f + 0.21f * i + 0.05f * camNoise(seed, i))
        val thick = w * (0.03f + 0.04f * camNoise(seed, i + 10))
        val near = camNoise(seed, i + 20)
        drawRect(
            CamGreen.copy(alpha = 0.08f + 0.2f * near),
            Offset(x - thick / 2, 0f),
            Size(thick, h * (0.74f + 0.1f * near)),
        )
    }
    val box = h * 0.62f
    when (catch) {
        CamCatch.DEER, CamCatch.RACCOON, CamCatch.OWL -> painter?.let {
            val scale = when (catch) {
                CamCatch.RACCOON -> 0.6f
                CamCatch.OWL -> 0.75f
                else -> 1f
            }
            val b = box * scale
            val top = if (catch == CamCatch.OWL) h * 0.12f else h * 0.8f - b * 0.95f
            translate(w * (0.32f + 0.3f * camNoise(seed, 30)) - b / 2, top) {
                with(it) { draw(Size(b, b), alpha = 0.9f, colorFilter = NightVision) }
            }
        }
        // Somewhere near the middle, at a size that goes with its own, and up in the air if it flies.
        CamCatch.FAMILIAR -> painter?.let {
            val b = h * (artMeters(creatureId) * FAMILIAR_FRAME_PER_METER).coerceIn(0.3f, 0.8f)
            val top = if (flies(creatureId)) h * 0.06f else h * 0.8f - b * 0.95f
            translate(w * (0.4f + 0.2f * camNoise(seed, 30)) - b / 2, top) {
                with(it) { draw(Size(b, b), alpha = 0.9f, colorFilter = NightVision) }
            }
        }
        // Half out of the frame and smeared along the way it went, as if it knew the cam was there.
        CamCatch.SHAPE -> painter?.let {
            val b = h * 0.95f
            val right = seed % 2 == 0
            val x = if (right) w - b * 0.45f else -b * 0.55f
            for (k in 0 until 5) {
                val smear = (if (right) -1 else 1) * k * b * 0.05f
                translate(x + smear, h * 0.84f - b * 0.95f) {
                    scale(if (right) -1f else 1f, 1f, pivot = Offset(b / 2, b / 2)) {
                        with(it) { draw(Size(b, b), alpha = 0.32f - k * 0.05f, colorFilter = NightVision) }
                    }
                }
            }
        }
        // Eyeshine, well above where a deer's would be.
        CamCatch.EYESHINE -> {
            val at = Offset(w * (0.3f + 0.4f * camNoise(seed, 40)), h * 0.22f)
            for (side in listOf(-1f, 1f)) {
                val c = at + Offset(side * w * 0.025f, 0f)
                drawCircle(
                    Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f), Color.Transparent), c, w * 0.03f),
                    w * 0.03f,
                    c,
                )
            }
        }
        // A branch caught swinging across the lens.
        CamCatch.EMPTY -> drawLine(
            CamGreen.copy(alpha = 0.3f),
            Offset(w * 0.1f, h * 0.05f),
            Offset(w * 0.7f, h * 0.35f),
            strokeWidth = w * 0.03f,
        )
    }
    // Sensor noise and scan lines.
    for (i in 0 until 700) {
        val x = camNoise(seed + i, 1) * w
        val y = camNoise(seed + i, 2) * h
        drawRect(CamGreen.copy(alpha = 0.05f + 0.12f * camNoise(seed + i, 3)), Offset(x, y), Size(1.5f, 1.5f))
    }
    var y = 0f
    while (y < h) {
        drawLine(Color.Black.copy(alpha = 0.18f), Offset(0f, y), Offset(w, y), 1f)
        y += 3.dp.toPx()
    }
}

/** How much of the frame's height each metre of a familiar's art fills, as far off as it walks by. */
private const val FAMILIAR_FRAME_PER_METER = 0.35f

private fun camNoise(i: Int, k: Int): Float {
    val x = sin(i * 127.1 + k * 311.7) * 43758.5453
    return (x - floor(x)).toFloat()
}

/**
 * The recorder running over the scene: a red light, a level meter jumping to the hiss and a count
 * down of the seconds left. After [RECORDING_SECONDS], [onDone].
 */
@Composable
fun RecordingOverlay(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val done by rememberUpdatedState(onDone)
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (isActive) {
            t = (withFrameNanos { it } - start) / 1e9f
            if (t >= RECORDING_SECONDS) {
                done()
                break
            }
        }
    }
    val left = (RECORDING_SECONDS - t).coerceAtLeast(0.0).toInt() + 1
    Column(
        modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(LureInk.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "Recording. Stand still and listen." },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.size(10.dp).clip(CircleShape)
                    .background(TapeRed.copy(alpha = if ((t * 2).toInt() % 2 == 0) 1f else 0.3f)),
            )
            Text("REC  0:0$left", fontFamily = FieldFont, color = MaterialTheme.colorScheme.onBackground)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.width(200.dp).height(28.dp)) {
            val bars = 32
            val gap = size.width / bars
            for (i in 0 until bars) {
                val level = 0.15f + 0.35f * camNoise(i + (t * 12).toInt(), 5) * (0.6f + 0.4f * sin(t * 3f + i * 0.4f))
                val bar = size.height * level.coerceIn(0.05f, 1f)
                drawRect(
                    MeterInk.copy(alpha = 0.7f),
                    Offset(i * gap + gap * 0.2f, (size.height - bar) / 2),
                    Size(gap * 0.6f, bar),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Stand still and listen.",
            fontFamily = FieldFont,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
        )
    }
}

/** The meter's colour, fixed so it can be used while drawing. */
private val MeterInk = Color(0xFFE6E2D6)
