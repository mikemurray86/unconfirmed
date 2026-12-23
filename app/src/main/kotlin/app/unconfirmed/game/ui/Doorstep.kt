package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.LURE_KNOCK_SECONDS
import app.unconfirmed.shared.Lure
import app.unconfirmed.shared.TimeOfDay
import app.unconfirmed.shared.Witness
import kotlinx.coroutines.delay

/** Where a call at a house has got to. */
private enum class Call { AT_THE_DOOR, KNOCKING, ANSWERED, NO_ANSWER }

/**
 * Standing at the front door of a house from the walk, filling the scene. The player knocks, on the
 * door itself or with the button, and [onKnock] says so. If [witness] is set by the time they've
 * waited a moment, the door opens on them, and then [onAnswered] is called for what they have to
 * give. Otherwise nobody comes, which [noAnswer] tells. [onLeave] is called when the player goes on
 * their way. [seed] is the house's own, so it's the same colour as it was from the road.
 */
@Composable
fun Doorstep(
    seed: Int,
    time: TimeOfDay,
    witness: Witness?,
    noAnswer: String,
    onKnock: () -> Unit,
    onAnswered: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sound = LocalSound.current
    val haptics = LocalHapticFeedback.current
    // A witness already here means the screen was made again after they came to the door.
    var call by rememberSaveable { mutableStateOf(if (witness != null) Call.ANSWERED else Call.AT_THE_DOOR) }
    val swing = remember { Animatable(0f) }
    val answering by rememberUpdatedState(witness)
    val answered by rememberUpdatedState(onAnswered)
    val knock = {
        if (call == Call.AT_THE_DOOR) {
            call = Call.KNOCKING
            onKnock()
        }
    }
    LaunchedEffect(call) {
        when (call) {
            Call.KNOCKING -> {
                sound?.lure(Lure.KNOCKING_STICK)
                var at = 0f
                for (rap in LURE_KNOCK_SECONDS) {
                    delay(((rap - at) * 1000).toLong())
                    at = rap
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                delay(WAIT_MILLIS)
                call = if (answering != null) Call.ANSWERED else Call.NO_ANSWER
            }
            Call.ANSWERED -> {
                sound?.chime()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                swing.animateTo(1f, tween(SWING_MILLIS))
                delay(GREETING_MILLIS)
                answered()
            }
            Call.AT_THE_DOOR, Call.NO_ANSWER -> Unit
        }
    }
    // Once they've knocked they wait to see who comes, so an answer is never walked out on.
    val canLeave = call == Call.AT_THE_DOOR || call == Call.NO_ANSWER
    BackHandler { if (canLeave) onLeave() }

    val stand = witness?.let { witnessStand(it.figure) }
    val figure = stand?.let { painterResource(it.frames.first()) }
    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = "The front door of a house" }
                // Takes every tap, so nothing in the scene behind can be tapped through it.
                .pointerInput(Unit) {
                    detectTapGestures { if (doorRect(DoorScale(size.width, size.height)).contains(it)) knock() }
                },
        ) {
            drawDoorstep(seed, time, swing.value, figure, stand?.boxMeters ?: 0f)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (call) {
                Call.AT_THE_DOOR -> FieldNotice("Somebody here might have seen something.")
                Call.KNOCKING -> FieldNotice("You knock, and wait.")
                Call.ANSWERED -> witness?.let { FieldNotice("${it.who} comes to the door.") }
                Call.NO_ANSWER -> FieldNotice(noAnswer)
            }
            if (canLeave) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onLeave,
                        colors = ButtonDefaults.buttonColors(containerColor = LureInk, contentColor = Color.White),
                    ) { Text("Walk on") }
                    if (call == Call.AT_THE_DOOR) Button(onClick = knock) { Text("Knock") }
                }
            }
        }
    }
}

/** How long the player waits after knocking before anyone comes, or it's plain nobody will. */
private const val WAIT_MILLIS = 1_400L

/** How long the door takes to open, and how long whoever's there is seen before they speak. */
private const val SWING_MILLIS = 700
private const val GREETING_MILLIS = 1_300L

private val HousePaints =
    listOf(Color(0xFFD9D2BC), Color(0xFF8FA3AE), Color(0xFF93A387), Color(0xFF9A5A48), Color(0xFFC2A468))
private val DoorPaints =
    listOf(Color(0xFF7A2F28), Color(0xFF2F4A5C), Color(0xFF5B4128), Color(0xFF33503C))
internal val HouseTrim = Color(0xFFEDE8DA)

/** The colour a house's boards are painted, and its front door, from its [seed]. */
internal fun housePaint(seed: Int): Color = HousePaints[seed.mod(HousePaints.size)]
internal fun houseDoor(seed: Int): Color = DoorPaints[(seed / 2).mod(DoorPaints.size)]

private val DoorInk = Color(0xFF14181A)
private val PorchBoards = Color(0xFF7C6A54)
private val LampGlow = Color(0xFFFFC46B)
private val Brass = Color(0xFFC79A3E)
private val NightBlue = Color(0xFF0B1220)
private val LowSun = Color(0xFF6A4A4A)

/** A front door's height and width, in metres. */
private const val DOOR_TALL = 2.05f
private const val DOOR_WIDE = 0.95f

/** The scale the doorstep is drawn at in a scene [width] by [height] pixels, and where its floor is. */
private class DoorScale(val width: Int, val height: Int) {
    /** Pixels to the metre. The door leaves room above for the porch light and below for the buttons. */
    val metre = minOf(height * 0.56f / DOOR_TALL, width * 0.6f / DOOR_WIDE)
    val sill = height * 0.74f
}

private fun doorRect(scale: DoorScale): Rect {
    val half = DOOR_WIDE * scale.metre / 2
    return Rect(scale.width / 2f - half, scale.sill - DOOR_TALL * scale.metre, scale.width / 2f + half, scale.sill)
}

/** The door in its wall, [open] from 0 to 1, with [figure] behind it if someone's come, at their real height. */
private fun DrawScope.drawDoorstep(seed: Int, time: TimeOfDay, open: Float, figure: Painter?, boxMeters: Float) {
    val scale = DoorScale(size.width.toInt(), size.height.toInt())
    val m = scale.metre
    val door = doorRect(scale)
    val ink = 0.018f * m
    val lampLit = time != TimeOfDay.DAY

    // Everything outside takes on the light of the hour. Only the lamp and the hall have their own.
    fun lit(color: Color): Color = when (time) {
        TimeOfDay.DAY -> color
        TimeOfDay.DAWN, TimeOfDay.DUSK -> lerp(color, LowSun, 0.35f)
        TimeOfDay.NIGHT -> lerp(color, NightBlue, 0.62f)
    }
    val paint = lit(housePaint(seed))
    val trim = lit(HouseTrim)

    // The boards of the wall, each with a shadow under its lip.
    drawRect(paint, size = Size(size.width, scale.sill))
    val board = 0.16f * m
    var y = scale.sill
    while (y > 0f) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
                y - board,
                y - board * 0.65f,
            ),
            Offset(0f, y - board),
            Size(size.width, board * 0.35f),
        )
        y -= board
    }
    // The porch floor, its boards running away from the player.
    drawRect(lit(PorchBoards), Offset(0f, scale.sill), Size(size.width, size.height - scale.sill))
    val centre = size.width / 2
    for (k in -14..14) {
        drawLine(
            DoorInk.copy(alpha = 0.4f),
            Offset(centre + k * 0.2f * m, scale.sill),
            Offset(centre + k * 0.42f * m, size.height),
            ink * 0.5f,
        )
    }
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
            scale.sill,
            scale.sill + 0.25f * m,
        ),
        Offset(0f, scale.sill),
        Size(size.width, 0.25f * m),
    )

    // The frame, then the hall behind the door, warm and dim, with whoever's come standing in it.
    val edge = 0.11f * m
    drawRect(trim, door.topLeft - Offset(edge, edge), Size(door.width + edge * 2, door.height + edge))
    drawRect(
        DoorInk,
        door.topLeft - Offset(edge, edge),
        Size(door.width + edge * 2, door.height + edge),
        style = Stroke(ink * 0.7f),
    )
    clipRect(door.left, door.top, door.right, door.bottom) {
        drawRect(Color(0xFF2A1D14), door.topLeft, door.size)
        drawRect(
            Brush.radialGradient(
                listOf(LampGlow.copy(alpha = 0.6f), Color.Transparent),
                Offset(door.center.x, door.top + door.height * 0.25f),
                door.height * 0.75f,
            ),
            door.topLeft,
            door.size,
        )
        if (figure != null) {
            val box = boxMeters * m
            translate(door.center.x - box / 2, door.bottom - box * WITNESS_FEET) {
                with(figure) { draw(Size(box, box)) }
            }
        }
    }
    drawDoorLeaf(door, open, lit(houseDoor(seed)), lit(Brass), ink)

    // A mat, squashed by the angle it's seen at.
    val mat = Path().apply {
        moveTo(door.left + 0.06f * m, scale.sill + 0.08f * m)
        lineTo(door.right - 0.06f * m, scale.sill + 0.08f * m)
        lineTo(door.right + 0.04f * m, scale.sill + 0.26f * m)
        lineTo(door.left - 0.04f * m, scale.sill + 0.26f * m)
        close()
    }
    drawPath(mat, lit(Color(0xFF4F5A45)))
    drawPath(mat, DoorInk, style = Stroke(ink * 0.6f))

    // The porch light, beside the door.
    val lamp = Offset(door.right + edge + 0.17f * m, door.top + 0.38f * m)
    if (lampLit) {
        drawCircle(
            Brush.radialGradient(listOf(LampGlow.copy(alpha = 0.5f), Color.Transparent), lamp, 1.3f * m),
            1.3f * m,
            lamp,
        )
    }
    val glass = Size(0.11f * m, 0.18f * m)
    drawRoundRect(
        if (lampLit) LampGlow else lit(Color(0xFFC9CFC8)),
        lamp - Offset(glass.width / 2, glass.height / 2),
        glass,
        CornerRadius(0.02f * m),
    )
    drawRoundRect(
        DoorInk,
        lamp - Offset(glass.width / 2, glass.height / 2),
        glass,
        CornerRadius(0.02f * m),
        style = Stroke(ink),
    )
    drawRect(DoorInk, lamp - Offset(glass.width * 0.65f, glass.height * 0.68f), Size(glass.width * 1.3f, 0.035f * m))
}

/** The door itself, hung on the left and swinging in: the further [open], the less of it is left to see. */
private fun DrawScope.drawDoorLeaf(door: Rect, open: Float, paint: Color, brass: Color, ink: Float) {
    val shown = 1f - 0.86f * open
    // The far edge is further off as it swings in, so it's drawn a little shorter.
    val shrink = door.height * 0.05f * open

    fun at(across: Float, down: Float): Offset {
        val inset = shrink * across
        return Offset(
            door.left + door.width * across * shown,
            door.top + inset + (door.height - inset * 2) * down,
        )
    }

    fun panel(left: Float, top: Float, right: Float, bottom: Float) = Path().apply {
        listOf(at(left, top), at(right, top), at(right, bottom), at(left, bottom))
            .forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    val leaf = panel(0f, 0f, 1f, 1f)
    val face = lerp(paint, Color.Black, 0.3f * open)
    drawPath(leaf, face)
    for ((top, bottom) in listOf(0.07f to 0.42f, 0.54f to 0.93f)) {
        for ((left, right) in listOf(0.12f to 0.46f, 0.54f to 0.88f)) {
            val sunk = panel(left, top, right, bottom)
            drawPath(sunk, lerp(face, Color.Black, 0.16f))
            drawPath(sunk, DoorInk.copy(alpha = 0.6f), style = Stroke(ink * 0.5f))
        }
    }
    drawPath(leaf, DoorInk, style = Stroke(ink))
    val knob = at(0.93f, 0.52f)
    val r = door.width * 0.035f
    drawOval(brass, knob - Offset(r * shown, r), Size(r * 2 * shown, r * 2))
    drawOval(DoorInk, knob - Offset(r * shown, r), Size(r * 2 * shown, r * 2), style = Stroke(ink * 0.5f))
}
