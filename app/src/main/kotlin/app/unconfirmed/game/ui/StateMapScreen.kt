package app.unconfirmed.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.StateMap
import app.unconfirmed.shared.stateName

/** A way out of the map that isn't a state, like "Outside the United States". */
data class MapChoice(val label: String, val code: String?)

/**
 * A map of the United States to tap a state on, on a page of the journal. Tapping a state picks it
 * and names it, and the button under the map confirms. Pinch to zoom in on the small states.
 *
 * Only [pickable] states can be chosen; the rest are drawn faintly and say why when tapped, with
 * [notPickableNote]. [current] is shown already chosen. [choices] are offered as buttons beside the
 * map, for answers that aren't a state. [home], if given, is shaded in blue pencil so the player can
 * find their way around from it, and [open] states more lightly. [upcoming] states are outlined in
 * dots: places the player could reach before long.
 */
@Composable
fun StateMapScreen(
    title: String,
    note: String,
    pickable: Set<String>,
    current: String?,
    confirmLabel: (String) -> String,
    notPickableNote: (String) -> String,
    choices: List<MapChoice>,
    onPick: (String?) -> Unit,
    onBack: (() -> Unit)?,
    home: String? = null,
    open: Set<String> = emptySet(),
    upcoming: Set<String> = emptySet(),
    /** Anything to show between the note and the map, such as how far word of the player has spread. */
    summary: (@Composable () -> Unit)? = null,
    /** States picked so far, when the player picks several before going on. Marked like [current]. */
    picks: Set<String> = emptySet(),
    /**
     * For picking several states: called with a pickable state when it's tapped, in place of
     * selecting it alone. The way on is then left to [actions].
     */
    onToggle: ((String) -> Unit)? = null,
    /** Buttons of the screen's own, after the ones for the selected state and the [choices]. */
    actions: (@Composable () -> Unit)? = null,
) {
    onBack?.let { BackHandler(onBack = it) }
    var selected by rememberSaveable { mutableStateOf(current?.takeIf { it in pickable }) }
    var tappedOff by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .desk()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        onBack?.let { InkButton("← Back", it, fill = Paper) }
        PaperSheet(seed = 51, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, fontFamily = HandFont, fontSize = 30.sp, lineHeight = 34.sp)
                Text(note, fontFamily = HandFont, fontSize = 18.sp, lineHeight = 22.sp, color = BluePencil)
                summary?.invoke()
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    UsMap(
                        pickable = pickable,
                        selected = selected,
                        home = home,
                        open = open,
                        upcoming = upcoming,
                        picks = picks,
                        onTap = { code ->
                            if (code in pickable && onToggle != null) {
                                onToggle(code)
                                tappedOff = null
                            } else if (code in pickable) {
                                selected = code
                                tappedOff = null
                            } else {
                                tappedOff = code
                            }
                        },
                    )
                }
                selected?.let {
                    Text(stateName(it), fontFamily = HandFont, fontSize = 24.sp)
                }
                val off = tappedOff
                when {
                    off != null -> Text(
                        notPickableNote(off),
                        fontFamily = HandFont,
                        fontSize = 20.sp,
                        color = RedPencil,
                    )
                    selected == null && picks.isEmpty() -> Text(
                        "Tap a state. Pinch or double-tap the map to zoom in on the small ones.",
                        fontFamily = HandFont,
                        fontSize = 20.sp,
                        color = BluePencil,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    selected?.let { code -> InkButton(confirmLabel(code), { onPick(code) }) }
                    choices.forEach { choice -> InkButton(choice.label, { onPick(choice.code) }, fill = Card) }
                    actions?.invoke()
                }
            }
        }
    }
}

/**
 * The map itself: states in ink on paper, the picked one in red pencil, [home] in blue and [open]
 * states in a lighter blue. [upcoming] states are outlined in dots.
 */
@Composable
private fun UsMap(
    pickable: Set<String>,
    selected: String?,
    home: String?,
    open: Set<String>,
    upcoming: Set<String>,
    picks: Set<String> = emptySet(),
    onTap: (String) -> Unit,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // The tap detector below is set up once, so it reads the newest onTap through this. Calling the
    // first one would act on the picks as they stood when the map opened, allowing only one pick.
    val currentOnTap by rememberUpdatedState(onTap)
    // Built once, a unit wide, and scaled to the box when drawn.
    val paths = remember {
        StateMap.outlines.map { state ->
            state.code to Path().apply {
                fillType = PathFillType.EvenOdd
                state.rings.forEach { ring ->
                    moveTo(ring[0], ring[1])
                    for (i in 2 until ring.size step 2) lineTo(ring[i], ring[i + 1])
                    close()
                }
            }
        }
    }
    // Short enough to leave room for the title and the buttons, on a phone held sideways too.
    val maxHeight = (LocalConfiguration.current.screenHeightDp - 300).coerceAtLeast(220).dp
    Box(
        Modifier
            .widthIn(max = maxHeight / StateMap.aspect)
            .fillMaxWidth()
            .aspectRatio(1f / StateMap.aspect)
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { centroid, panChange, zoomChange, _ ->
                    val newZoom = (zoom * zoomChange).coerceIn(1f, 5f)
                    // Zoom about the fingers, then keep the map filling the box.
                    val scaled = (pan - centroid) * (newZoom / zoom) + centroid + panChange
                    val maxX = size.width * (newZoom - 1f)
                    val maxY = size.height * (newZoom - 1f)
                    pan = Offset(scaled.x.coerceIn(-maxX, 0f), scaled.y.coerceIn(-maxY, 0f))
                    zoom = newZoom
                }
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                }
                .semantics { contentDescription = "Map of the United States" }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            // In on the spot tapped, keeping it under the finger, or back out.
                            val newZoom = if (zoom > 1.01f) 1f else DOUBLE_TAP_ZOOM
                            val onScreen = tap * zoom + pan
                            val scaled = onScreen - tap * newZoom
                            val maxX = size.width * (newZoom - 1f)
                            val maxY = size.height * (newZoom - 1f)
                            pan = Offset(scaled.x.coerceIn(-maxX, 0f), scaled.y.coerceIn(-maxY, 0f))
                            zoom = newZoom
                        },
                        onTap = { tap ->
                            val width = size.width.toFloat()
                            // A finger's width, measured on the map as it's zoomed now.
                            val slop = 14.dp.toPx() / zoom / width
                            StateMap.stateAt(tap.x / width, tap.y / width, slop)?.let(currentOnTap)
                        },
                    )
                },
        ) {
            val outline = 1.dp.toPx() / zoom / size.width
            val dot = 3.dp.toPx() / zoom / size.width
            val dotted = Stroke(outline * 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dot, dot)))
            scale(size.width, pivot = Offset.Zero) {
                paths.forEach { (code, path) ->
                    val fill = when {
                        code == selected || code in picks -> PickedStateFill
                        code == home -> HomeStateFill
                        code in open && code !in pickable -> OpenStateFill
                        code in pickable -> Card
                        else -> Ink.copy(alpha = 0.12f)
                    }
                    drawPath(path, fill)
                    drawPath(path, Ink.copy(alpha = if (code in pickable) 0.8f else 0.35f), style = Stroke(outline))
                }
                // Drawn over the rest, so a neighbor's solid border doesn't cover the dots.
                paths.filter { (code, _) -> code in upcoming && code !in pickable }.forEach { (_, path) ->
                    drawPath(path, BluePencil, style = dotted)
                }
            }
        }
    }
}

/** A state the player has picked, on the map. */
val PickedStateFill = RedPencil.copy(alpha = 0.75f)

/** The player's home state on the map. */
val HomeStateFill = BluePencil.copy(alpha = 0.45f)

/** A state already sending the player its reports, on the map. */
val OpenStateFill = BluePencil.copy(alpha = 0.2f)

/** How far a double-tap zooms in: enough to make Rhode Island and Delaware easy to hit. */
private const val DOUBLE_TAP_ZOOM = 3f
