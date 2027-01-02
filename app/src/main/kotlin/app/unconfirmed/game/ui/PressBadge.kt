package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.FameStanding
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/*
 * The player's press badge, which grows up with their fame. A local crank has only a scrap torn
 * from a notebook with PRESS scrawled on it, taped to the desk; a podcaster has a sticky note. Once
 * the papers take them on, it's a laminated press pass clipped on, and once they're known across
 * their part of the country, an official one, printed in navy and gold.
 *
 * Every look is the same height, about a button's, so the desk above the papers doesn't change
 * size as the player rises. Each shows the player's progress towards the next level in its own way,
 * red when one more wrong name would cost them a level.
 */

/** As tall as an [InkButton], so the badge lines up with the Field journal button beside it. */
private val BADGE_HEIGHT = 44.dp

/** How the badge looks at each stage of the player's fame. */
private enum class BadgeLook { SCRAP, STICKY_NOTE, PASS, OFFICIAL }

private fun badgeLook(level: Int): BadgeLook = when {
    level <= 0 -> BadgeLook.SCRAP
    level == 1 -> BadgeLook.STICKY_NOTE
    level <= 3 -> BadgeLook.PASS
    else -> BadgeLook.OFFICIAL
}

/** The player's press badge, hanging [tilt] degrees askew. Home-made ones hang more askew still. */
@Composable
fun PressCard(fame: FameStanding, modifier: Modifier = Modifier, tilt: Float = -1.5f) {
    val look = badgeLook(fame.level)
    val askew = when (look) {
        BadgeLook.SCRAP -> tilt * 2f
        BadgeLook.STICKY_NOTE -> tilt * 1.5f + 1f
        else -> tilt
    }
    Box(
        modifier
            .widthIn(min = 140.dp, max = if (look == BadgeLook.OFFICIAL) 236.dp else 210.dp)
            .height(BADGE_HEIGHT)
            .graphicsLayer { rotationZ = askew }
            .semantics(mergeDescendants = true) {
                val warning = if (fame.nearDrop) ", one wrong name from a drop" else ""
                contentDescription = "Press card: ${fame.title}$warning"
            },
    ) {
        when (look) {
            BadgeLook.SCRAP -> ScrapBadge(fame)
            BadgeLook.STICKY_NOTE -> StickyNoteBadge(fame)
            BadgeLook.PASS -> PassBadge(fame, official = false)
            BadgeLook.OFFICIAL -> PassBadge(fame, official = true)
        }
    }
}

/** The colour of the progress towards the next level: red when one wrong name would drop it. */
private fun progressColor(fame: FameStanding, usual: Color) = if (fame.nearDrop) RedPencil else usual

// --- A scrap of notebook paper -------------------------------------------------------------------

/** Notebook paper, its ruled lines, and its margin. */
private val NotebookPaper = Color(0xFFF4F1E8)
private val NotebookRule = Color(0xFF8FB3D0)
private val NotebookMargin = Color(0xFFD98A86)

/** Masking tape, a little see-through. */
private val MaskingTape = Color(0xC8E3D6AE)

/** Pencil, for what's written on the home-made badges. */
private val Pencil = Color(0xFF4A4640)

/** A scrap torn from a notebook, PRESS scrawled across it in red pen, taped down at one corner. */
@Composable
private fun ScrapBadge(fame: FameStanding) {
    Box(Modifier.fillMaxHeight().drawBehind { drawScrap(fame) }) {
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 1.dp),
            verticalArrangement = Arrangement.spacedBy((-4).dp),
        ) {
            Text(
                "PRESS",
                fontFamily = HandFont,
                fontSize = 15.sp,
                lineHeight = 16.sp,
                letterSpacing = 1.sp,
                color = RedPencil,
                textDecoration = TextDecoration.Underline,
            )
            Text(
                fame.title,
                fontFamily = HandFont,
                fontSize = 16.sp,
                lineHeight = 17.sp,
                color = Pencil,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawScrap(fame: FameStanding) {
    val torn = tornEdge(seed = 41, inset = 2.dp.toPx(), tear = 2.5.dp.toPx(), step = 5.dp.toPx())
    // A soft shadow, offset under the scrap.
    drawPath(Path().apply { addPath(torn, Offset(1.5.dp.toPx(), 2.dp.toPx())) }, Ink.copy(alpha = 0.3f))
    drawPath(torn, NotebookPaper)
    clipPath(torn) {
        val gap = 9.dp.toPx()
        var y = 13.dp.toPx()
        while (y < size.height) {
            drawLine(NotebookRule.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), 0.8.dp.toPx())
            y += gap
        }
        drawLine(NotebookMargin, Offset(10.dp.toPx(), 0f), Offset(10.dp.toPx(), size.height), 1.dp.toPx())
    }
    // A wobbly pencil line along the foot: as far towards the next level as the player has come.
    val y = size.height - 4.5.dp.toPx()
    val start = 16.dp.toPx()
    val end = size.width - 14.dp.toPx()
    val reach = start + (end - start) * fame.progress
    if (fame.progress > 0f) {
        val wobble = Path().apply {
            moveTo(start, y)
            var x = start
            var i = 0
            while (x < reach) {
                x = (x + 6.dp.toPx()).coerceAtMost(reach)
                lineTo(x, y + paperNoise(7, i++) * 1.dp.toPx())
            }
        }
        drawPath(wobble, progressColor(fame, Pencil), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
    // A strip of masking tape over the top left corner, holding it down.
    rotate(-38f, pivot = Offset(6.dp.toPx(), 6.dp.toPx())) {
        drawTape(Offset(-10.dp.toPx(), 1.dp.toPx()), Size(26.dp.toPx(), 9.dp.toPx()))
    }
}

/** A strip of masking tape, its ends torn in little zigzags. */
private fun DrawScope.drawTape(topLeft: Offset, size: Size) {
    val zig = 1.5.dp.toPx()
    val teeth = 4
    val path = Path().apply {
        moveTo(topLeft.x, topLeft.y)
        lineTo(topLeft.x + size.width, topLeft.y)
        for (i in 1..teeth) {
            val x = topLeft.x + size.width + if (i % 2 == 1) -zig else 0f
            lineTo(x, topLeft.y + size.height * i / teeth)
        }
        lineTo(topLeft.x, topLeft.y + size.height)
        for (i in teeth - 1 downTo 0) {
            val x = topLeft.x + if (i % 2 == 1) zig else 0f
            lineTo(x, topLeft.y + size.height * i / teeth)
        }
        close()
    }
    drawPath(path, MaskingTape)
}

/**
 * The outline of a scrap torn from a page, [inset] inside the bounds, its edges wandering up to
 * [tear] in and out every [step]. The right and bottom edges, torn by hand, are rougher.
 */
private fun DrawScope.tornEdge(seed: Int, inset: Float, tear: Float, step: Float): Path {
    val w = size.width
    val h = size.height
    fun n(edge: Int, i: Int) = abs(paperNoise(seed, edge, i))
    return Path().apply {
        moveTo(inset, inset)
        var x = inset
        var i = 0
        while (x < w - inset) {
            x = (x + step).coerceAtMost(w - inset)
            lineTo(x, inset + n(0, i++) * tear * 0.5f)
        }
        var y = inset
        i = 0
        while (y < h - inset) {
            y = (y + step * 0.7f).coerceAtMost(h - inset)
            lineTo(w - inset - n(1, i++) * tear * 1.4f, y)
        }
        x = w - inset
        i = 0
        while (x > inset) {
            x = (x - step).coerceAtLeast(inset)
            lineTo(x, h - inset - n(2, i++) * tear)
        }
        y = h - inset
        i = 0
        while (y > inset) {
            y = (y - step).coerceAtLeast(inset)
            lineTo(inset + n(3, i++) * tear * 0.4f, y)
        }
        close()
    }
}

// --- A sticky note -------------------------------------------------------------------------------

private val NoteYellow = Color(0xFFF7E37E)
private val NoteYellowDeep = Color(0xFFEBCF58)

/** Blue ballpoint, for what's written on the sticky note. */
private val Ballpoint = Color(0xFF2B3F7A)

/** A sticky note, PRESS written on it in ballpoint and boxed in, its bottom corner curling up. */
@Composable
private fun StickyNoteBadge(fame: FameStanding) {
    Box(Modifier.fillMaxHeight().drawBehind { drawStickyNote(fame) }) {
        Column(
            Modifier.padding(start = 10.dp, end = 18.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy((-1).dp),
        ) {
            Text(
                "PRESS",
                fontFamily = HandFont,
                fontSize = 12.sp,
                lineHeight = 13.sp,
                letterSpacing = 2.sp,
                color = RedPencil,
                modifier = Modifier
                    .drawBehind {
                        // Boxed in by hand, the pen going round twice and not quite meeting itself.
                        val stroke = Stroke(1.dp.toPx())
                        drawRect(
                            RedPencil,
                            Offset(-3.dp.toPx(), 0f),
                            Size(size.width + 4.dp.toPx(), size.height),
                            style = stroke,
                        )
                        drawRect(
                            RedPencil.copy(alpha = 0.7f),
                            Offset(-2.dp.toPx(), 1.dp.toPx()),
                            Size(size.width + 3.dp.toPx(), size.height - 1.5.dp.toPx()),
                            style = stroke,
                        )
                    }
                    .padding(horizontal = 1.dp),
            )
            Text(
                fame.title,
                fontFamily = HandFont,
                fontSize = 16.sp,
                lineHeight = 17.sp,
                color = Ballpoint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawStickyNote(fame: FameStanding) {
    val w = size.width
    val h = size.height
    val curl = 11.dp.toPx()
    // The note, its bottom right corner lifted off the desk.
    val note = Path().apply {
        moveTo(0f, 0f)
        lineTo(w, 0f)
        lineTo(w, h - curl)
        lineTo(w - curl, h)
        lineTo(0f, h)
        close()
    }
    drawPath(Path().apply { addPath(note, Offset(1.dp.toPx(), 2.dp.toPx())) }, Ink.copy(alpha = 0.3f))
    drawPath(
        note,
        Brush.verticalGradient(0f to NoteYellowDeep, 0.22f to NoteYellow, 1f to NoteYellow.copy(red = 0.98f)),
    )
    // The glue along the top, a shade darker.
    drawRect(NoteYellowDeep.copy(alpha = 0.45f), size = Size(w, 7.dp.toPx()))
    // The corner curling up, with its shadow on the note under it.
    val flap = Path().apply {
        moveTo(w, h - curl)
        lineTo(w - curl, h)
        lineTo(w - curl * 0.9f, h - curl * 0.9f)
        close()
    }
    drawPath(
        Path().apply {
            moveTo(w - curl * 0.9f, h - curl * 0.9f)
            lineTo(w - curl * 1.25f, h)
            lineTo(w - curl, h)
            close()
        },
        Ink.copy(alpha = 0.18f),
    )
    drawPath(
        flap,
        Brush.linearGradient(listOf(NoteYellowDeep, Color(0xFFFFF4B8)), Offset(w, h), Offset(w - curl, h - curl)),
    )
    // A highlighter stroke along the foot, as far towards the next level as the player has come.
    val y = h - 3.5.dp.toPx()
    val start = 8.dp.toPx()
    val end = w - curl - 4.dp.toPx()
    drawLine(Ballpoint.copy(alpha = 0.12f), Offset(start, y), Offset(end, y), 3.dp.toPx(), StrokeCap.Round)
    if (fame.progress > 0f) {
        val color = progressColor(fame, Ballpoint)
        val reach = start + (end - start) * fame.progress
        drawLine(color, Offset(start, y), Offset(reach, y), 2.dp.toPx(), StrokeCap.Round)
    }
}

// --- A press pass --------------------------------------------------------------------------------

/** Room at the pass's left for the slot its clip goes through. */
private val PASS_SLOT_ROOM = 15.dp

/** Metal, for the pass's clip. */
private val ClipSteel = Color(0xFFA7ADB3)

/** The official pass's colours. */
private val PassNavy = Color(0xFF1F2E4A)
private val PassGold = Color(0xFFD4AF5A)

/**
 * A laminated press pass, clipped on at the left, with an ID photo, a PRESS band, and the player's
 * title. The [official] one is printed in navy and gold, title and all, and carries a foil seal.
 */
@Composable
private fun PassBadge(fame: FameStanding, official: Boolean) {
    BoxWithConstraints(Modifier.fillMaxHeight().drawBehind { drawPass(fame, official) }) {
        // A desk with every icon out squeezes the pass, and half a word looks worse than none.
        val roomy = maxWidth >= FULL_PASS_WIDTH * LocalDensity.current.fontScale
        val label = if (official && roomy) "PRESS · ACCREDITED" else "PRESS"
        Row(
            Modifier.padding(start = PASS_SLOT_ROOM, end = if (official) 30.dp else 14.dp, top = 5.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Canvas(Modifier.size(width = 25.dp, height = 31.dp)) { drawIdPhoto() }
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    label,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 2.sp,
                    color = if (official) PassGold else Card,
                    maxLines = 1,
                    modifier = Modifier
                        .drawBehind {
                            val band = if (official) PassNavy else RedPencil
                            drawRoundRect(band, cornerRadius = CornerRadius(2.dp.toPx()))
                        }
                        .padding(horizontal = 5.dp),
                )
                if (official) {
                    // Printed, and set smaller for a longer title rather than cut off.
                    BasicText(
                        fame.title,
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 15.sp,
                            color = PassNavy,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                } else {
                    Text(
                        fame.title,
                        fontFamily = HandFont,
                        fontSize = 16.sp,
                        lineHeight = 17.sp,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** How wide an official pass has to be to say it's accredited, at the usual text size. */
private val FULL_PASS_WIDTH = 205.dp

/** The pass itself, behind its photo and writing: card, lamination, clip, and the fame strip. */
private fun DrawScope.drawPass(fame: FameStanding, official: Boolean) {
    val corner = CornerRadius(5.dp.toPx())
    val shadow = 2.dp.toPx()
    drawRoundRect(Ink.copy(alpha = 0.35f), topLeft = Offset(shadow, shadow), size = size, cornerRadius = corner)
    drawRoundRect(Card, size = size, cornerRadius = corner)
    // The laminate catches the light across the top.
    drawRoundRect(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.55f),
            0.4f to Color.White.copy(alpha = 0.08f),
            0.41f to Color.Transparent,
            endY = size.height,
        ),
        size = size,
        cornerRadius = corner,
    )
    drawRoundRect(if (official) PassNavy else Ink, size = size, cornerRadius = corner, style = Stroke(1.5.dp.toPx()))
    if (official) {
        // A fine gold rule inside the edge, and the foil seal at the far end.
        val inset = 3.dp.toPx()
        drawRoundRect(
            PassGold,
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(0.8.dp.toPx()),
        )
        drawSeal(Offset(size.width - 16.dp.toPx(), size.height / 2 - 1.dp.toPx()), 9.dp.toPx())
    }

    // The punched slot, and the clip through it that holds the pass on.
    val midY = size.height / 2
    val slotW = 3.5.dp.toPx()
    val slotH = 16.dp.toPx()
    val slotX = 6.dp.toPx()
    drawRoundRect(
        Ink.copy(alpha = 0.7f),
        topLeft = Offset(slotX, midY - slotH / 2),
        size = Size(slotW, slotH),
        cornerRadius = CornerRadius(slotW / 2),
    )
    val clipH = 11.dp.toPx()
    val clipLeft = -5.dp.toPx()
    val clipRight = slotX + slotW / 2
    val clipTop = Offset(clipLeft, midY - clipH / 2)
    val clipSize = Size(clipRight - clipLeft, clipH)
    drawRoundRect(if (official) PassGold else ClipSteel, clipTop, clipSize, CornerRadius(2.dp.toPx()))
    drawRoundRect(Ink, clipTop, clipSize, CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx()))
    drawLine(
        Color.White.copy(alpha = 0.6f),
        Offset(clipLeft + 2.dp.toPx(), clipTop.y + 2.5.dp.toPx()),
        Offset(clipRight - 2.dp.toPx(), clipTop.y + 2.5.dp.toPx()),
        1.dp.toPx(),
        StrokeCap.Round,
    )

    // The fame strip along the bottom edge, from the slot towards the far corner.
    val y = size.height - 4.5.dp.toPx()
    val start = PASS_SLOT_ROOM.toPx()
    val end = size.width - (if (official) 30.dp else 8.dp).toPx()
    val stroke = 3.dp.toPx()
    drawLine(Ink.copy(alpha = 0.15f), Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
    val reach = (end - start) * fame.progress
    if (reach > 0f) {
        drawLine(
            progressColor(fame, if (official) PassGold else BluePencil),
            Offset(start, y),
            Offset(start + reach, y),
            stroke,
            StrokeCap.Round,
        )
    }
}

/** A gold foil seal of [radius]: a scalloped disc with a star stamped in it. */
private fun DrawScope.drawSeal(center: Offset, radius: Float) {
    val scallops = 16
    val rim = Path().apply {
        for (i in 0..scallops * 2) {
            val angle = Math.PI * i / scallops
            val r = if (i % 2 == 0) radius else radius * 0.86f
            val point = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
    val foil = listOf(Color(0xFFF1D88E), PassGold, Color(0xFFA9822F))
    drawPath(rim, Brush.linearGradient(foil, center - Offset(radius, radius), center + Offset(radius, radius)))
    drawPath(rim, Color(0xFF8A6A25), style = Stroke(0.6.dp.toPx()))
    val star = Path().apply {
        for (i in 0 until 10) {
            val angle = -Math.PI / 2 + Math.PI * i / 5
            val r = if (i % 2 == 0) radius * 0.55f else radius * 0.23f
            val point = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
            if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
        }
        close()
    }
    drawPath(star, Color(0xFF8A6A25))
}

/** The pass's ID photo: a head and shoulders in ink on a pale blue backdrop. */
private fun DrawScope.drawIdPhoto() {
    val w = size.width
    val h = size.height
    drawRect(Color(0xFFC9D6DE))
    val ink = Ink.copy(alpha = 0.85f)
    val shoulders = Path().apply {
        moveTo(w * 0.08f, h)
        cubicTo(w * 0.1f, h * 0.72f, w * 0.3f, h * 0.64f, w * 0.5f, h * 0.64f)
        cubicTo(w * 0.7f, h * 0.64f, w * 0.9f, h * 0.72f, w * 0.92f, h)
        close()
    }
    drawPath(shoulders, ink)
    drawOval(ink, topLeft = Offset(w * 0.3f, h * 0.2f), size = Size(w * 0.4f, h * 0.44f))
    drawRect(Ink, style = Stroke(1.dp.toPx()))
}
