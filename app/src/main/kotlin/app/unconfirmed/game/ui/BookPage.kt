package app.unconfirmed.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex

/*
 * The Cryptipedia is drawn as a printed book: cloth boards, cream pages with a shadow down the
 * spine and the page block showing at the fore-edge, a running head and a folio on every page.
 */

/** The book's cloth binding, and the gilt lettering on it. */
val BookCloth = Color(0xFF26392D)
val Gilt = Color(0xFFCDB06A)

/** Printed pages, a little whiter than the notebook's. */
val BookPaper = Color(0xFFF4ECD6)

/** The red printers use for rubrics: headings and initials. */
val Rubric = Color(0xFF8E2C20)

/** Which side of the spine a page lies, so its shadow and its edges go the right way. */
enum class PageSide { LEFT, RIGHT }

/** Body text: justified, the first line indented, hyphenated where the phone can. */
val BookBody = TextStyle(
    fontFamily = BookFont,
    fontSize = 15.sp,
    lineHeight = 24.sp,
    textAlign = TextAlign.Justify,
    hyphens = Hyphens.Auto,
    lineBreak = LineBreak.Paragraph,
    textIndent = TextIndent(firstLine = 18.sp),
    color = Ink,
)

/** The book's boards: cloth round the edges of the pages, with a shadow on the desk. */
fun Modifier.bookCover(): Modifier = drawBehind {
    val r = CornerRadius(6.dp.toPx())
    drawRoundRect(
        Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(3.dp.toPx(), 5.dp.toPx()),
        size = size,
        cornerRadius = r,
    )
    drawRoundRect(BookCloth, cornerRadius = r)
    val inset = 3.dp.toPx()
    drawRoundRect(
        Color.Black.copy(alpha = 0.25f),
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2, size.height - inset * 2),
        cornerRadius = r,
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
    )
}.padding(10.dp)

/**
 * One printed page: the running head across the top ([headLeft] and [headRight], in small capitals
 * over a rule), the [content] in between, and the [footer] or the [folio] at the foot.
 */
@Composable
fun BookPage(
    side: PageSide,
    headLeft: String,
    headRight: String,
    folio: String?,
    modifier: Modifier = Modifier,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val spine = if (side == PageSide.RIGHT) 14.dp else 0.dp
    val fore = if (side == PageSide.LEFT) 14.dp else 0.dp
    Column(
        modifier
            .pageBlock(side)
            .padding(start = 18.dp + spine, end = 18.dp + fore, top = 12.dp, bottom = 8.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Ink) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                SmallCaps(headLeft, size = 10, color = Ink.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
                SmallCaps(headRight, size = 10, color = Ink.copy(alpha = 0.6f), textAlign = TextAlign.End)
            }
            Rule(double = true)
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), content = content)
            Rule()
            Row(
                Modifier.fillMaxWidth().height(32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (footer != null) {
                    footer()
                } else if (folio != null) {
                    Text(folio, fontFamily = BookFont, fontSize = 12.sp, color = Ink.copy(alpha = 0.7f))
                }
            }
        }
    }
}

/**
 * The paper of a page, with the edges of the pages beneath showing at its fore-edge and foot, and
 * the curve into the spine shaded.
 */
private fun Modifier.pageBlock(side: PageSide): Modifier = drawBehind {
    val step = 1.6.dp.toPx()
    val dx = if (side == PageSide.RIGHT) step else -step
    for (i in 3 downTo 1) {
        drawRect(Color(0xFFDCD0B2), topLeft = Offset(dx * i, step * i), size = size)
        drawRect(
            Ink.copy(alpha = 0.18f),
            topLeft = Offset(dx * i, step * i),
            size = size,
            style = androidx.compose.ui.graphics.drawscope.Stroke(0.6.dp.toPx()),
        )
    }
    drawRect(BookPaper)
    val gutter = 30.dp.toPx()
    val dark = Color(0xFF3A2C18).copy(alpha = 0.22f)
    if (side == PageSide.RIGHT) {
        drawRect(
            Brush.horizontalGradient(listOf(dark, Color.Transparent), 0f, gutter),
            size = Size(gutter, size.height),
        )
    } else {
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, dark), size.width - gutter, size.width),
            topLeft = Offset(size.width - gutter, 0f),
            size = Size(gutter, size.height),
        )
    }
}

/** A printer's rule across the page; a thick and a thin one together where [double]. */
@Composable
fun Rule(modifier: Modifier = Modifier, double: Boolean = false) {
    Box(
        modifier.fillMaxWidth().height(if (double) 5.dp else 1.dp).drawBehind {
            drawLine(
                Ink.copy(alpha = 0.55f),
                Offset(0f, 0.5f),
                Offset(size.width, 0.5f),
                if (double) 1.5.dp.toPx() else 0.7.dp.toPx(),
            )
            if (double) {
                val y = size.height - 0.5f
                drawLine(Ink.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 0.6.dp.toPx())
            }
        },
    )
}

/** Capitals set small and spaced, as a printer sets headings when the face has no true small caps. */
@Composable
fun SmallCaps(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 12,
    color: Color = Ink,
    spacing: Float = 1.6f,
    textAlign: TextAlign? = null,
    bold: Boolean = false,
) {
    Text(
        text.uppercase(),
        modifier = modifier,
        fontFamily = BookFont,
        fontSize = size.sp,
        letterSpacing = spacing.sp,
        color = color,
        textAlign = textAlign,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
    )
}

/** A section's rubric: red small capitals, centred between two short rules. */
@Composable
fun RubricHeading(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp).semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Rule(Modifier.weight(1f))
        SmallCaps(text, size = 12, color = Rubric, spacing = 2.4f)
        Rule(Modifier.weight(1f))
    }
}

/** A printer's flower, set between parts of a page. */
@Composable
fun Fleuron(modifier: Modifier = Modifier) {
    Text(
        "❦",
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        fontSize = 20.sp,
        color = Rubric.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
    )
}

/** Italic book text, for captions, notes and glosses. */
@Composable
fun BookItalic(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 14,
    color: Color = Ink.copy(alpha = 0.8f),
    textAlign: TextAlign? = null,
) {
    Text(
        text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = BookFont,
            fontStyle = FontStyle.Italic,
            fontSize = size.sp,
            lineHeight = (size * 1.5f).sp,
            color = color,
            textAlign = textAlign ?: TextAlign.Unspecified,
        ),
    )
}

/** A bookmark flag standing up from the top of the book: see [Bookmarks]. */
class Bookmark(val label: String, val color: Color, val selected: Boolean, val onClick: () -> Unit)

/** How far a bookmark tucks down into the book, out of sight behind the pages. */
val BOOKMARK_TUCK = 14.dp

/**
 * Paper index tabs stuck into the top of the book, the way a researcher marks a journal for coming
 * back to: the sections along the left, and [back] at the right, at the back of the book. Each is
 * hand-cut, a little crooked, and labelled in pencil; the open section's tab stands proud of the
 * others. Lay the book over them, [BOOKMARK_TUCK] down, so their feet disappear into the pages.
 */
@Composable
fun Bookmarks(sections: List<Bookmark>, back: List<Bookmark>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.Bottom) {
        sections.forEach { BookmarkFlag(it, Role.Tab) }
        Spacer(Modifier.weight(1f))
        back.forEach { BookmarkFlag(it, Role.Tab) }
    }
}

@Composable
private fun BookmarkFlag(mark: Bookmark, role: Role) {
    val height = if (mark.selected) 52.dp else 42.dp
    val seed = mark.label.hashCode() and 0xFFF
    Box(
        Modifier
            .padding(horizontal = 4.dp)
            .height(height + BOOKMARK_TUCK)
            .graphicsLayer {
                rotationZ = tiltFor(mark.label, 1.8f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .drawBehind {
                val edge = wobblyRect(size, seed, 1.dp.toPx(), step = 18.dp.toPx())
                drawPath(edge, Color.Black.copy(alpha = 0.25f), style = androidx.compose.ui.graphics.drawscope.Fill)
                translate(left = -1.5.dp.toPx(), top = -1.dp.toPx()) {
                    drawPath(edge, mark.color)
                    // A tab further back in the book sits in the shade of the pages in front of it.
                    if (!mark.selected) drawPath(edge, Color.Black.copy(alpha = 0.1f))
                    drawPath(
                        edge,
                        Ink.copy(alpha = 0.3f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()),
                    )
                }
            }
            .then(
                if (role == Role.Tab) {
                    Modifier.selectable(mark.selected, role = Role.Tab, onClick = mark.onClick)
                } else {
                    Modifier.clickable(role = role, onClick = mark.onClick)
                },
            )
            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Text(
            mark.label,
            fontFamily = HandFont,
            fontSize = 19.sp,
            color = Ink.copy(alpha = if (mark.selected) 0.85f else 0.65f),
            maxLines = 1,
        )
    }
}

/**
 * Pages that turn: swiping across lifts the page from the spine edge and swings it over, showing
 * the next lying beneath, shaded until the turning page is out of the way.
 */
@Composable
fun TurningPages(
    state: PagerState,
    key: (Int) -> Any,
    modifier: Modifier = Modifier,
    page: @Composable (Int) -> Unit,
) {
    HorizontalPager(
        state = state,
        modifier = modifier.clipToBounds(),
        key = key,
        beyondViewportPageCount = 1,
    ) { index ->
        // 0 for the open page, rising to 1 as it's turned away, and -1 for the one beneath it.
        val offset = (state.currentPage - index) + state.currentPageOffsetFraction
        val turning = offset > 0f && offset < 1f
        val beneath = offset < 0f && offset > -1f
        Box(
            Modifier
                // The turning page over the open one, and the open one over the next.
                .zIndex(if (offset > 0f) 2f else 1f + offset)
                .graphicsLayer {
                    // Hold the turning page and the one beneath still over the spine. Pages already
                    // turned, or still to come, stay off to the side where the pager put them.
                    if (turning || beneath) translationX = offset * size.width
                    if (turning) {
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        cameraDistance = 48f * density
                        rotationY = -offset * 95f
                    }
                }
                .drawWithContent {
                    drawContent()
                    if (beneath) drawRect(Color.Black.copy(alpha = 0.28f * -offset))
                    // A lifting page catches less light the further it turns.
                    if (turning) {
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.3f * offset)),
                            ),
                        )
                    }
                },
        ) { page(index) }
    }
}

/** A line that can be tapped, as a printed cross-reference: italic, in the rubric's red. */
@Composable
fun CrossReference(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BookItalic(
        text,
        modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 10.dp),
        size = 15,
        color = Rubric,
    )
}

/** Room left free at the foot of a scrolling page, so its last line doesn't sit on the rule. */
val PAGE_END: Dp = 20.dp
