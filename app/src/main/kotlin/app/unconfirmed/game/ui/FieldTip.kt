package app.unconfirmed.game.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.Tip

/**
 * A tip over the scene for a new player, on something they can tap there. It stays until they've
 * done it once, and its amber edge pulses so it's seen. Tips never take taps themselves, so the
 * thing they point at can still be tapped through them.
 */
@Composable
fun FieldTip(text: String, modifier: Modifier = Modifier) {
    val pulse by rememberTipPulse()
    val shape = RoundedCornerShape(6.dp)
    Text(
        text,
        fontFamily = FieldFont,
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = modifier
            .widthIn(max = 260.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(shape)
            .background(TipInk.copy(alpha = 0.78f))
            .border(2.dp, Amber.copy(alpha = pulse), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/** The slow pulse of a tip's amber edge, and of anything outside the scene that the tip points to. */
@Composable
internal fun rememberTipPulse(): State<Float> = rememberInfiniteTransition(label = "tip pulse").animateFloat(
    0.45f,
    1f,
    infiniteRepeatable(tween(900), RepeatMode.Reverse),
    label = "tip pulse",
)

/**
 * The one tip to show now, so two never cover each other, or null for none. What's only there a
 * moment comes first: the creature, then a sign, which goes unexplained if there's a clue or bait
 * lying there too, as it'd be hard to tell which the tip meant; there'll be another. Next a
 * [notice] has the scene to itself, as the rest will still be there after it: a clue, bait, a
 * landmark, then the toolbar. While there's a clue or bait to tap, nothing else is pointed out, so
 * no other tip can lie over it. Tips in [known] aren't shown again.
 */
internal fun tipToShow(
    known: Set<Tip>,
    sighting: Boolean,
    sign: Boolean,
    notice: Boolean,
    clue: Boolean,
    bait: Boolean,
    landmark: Boolean,
    toolbar: Boolean,
): Tip? = when {
    sighting -> Tip.SIGHTING.takeIf { it !in known }
    sign -> Tip.SIGN.takeIf { it !in known && !clue && !bait }
    notice -> null
    clue -> Tip.CLUE.takeIf { it !in known }
    bait -> Tip.BAIT.takeIf { it !in known }
    landmark && Tip.LANDMARK !in known -> Tip.LANDMARK
    toolbar && Tip.TOOLBAR !in known -> Tip.TOOLBAR
    else -> null
}

private val TipInk = Color(0xFF0C0F0D)
