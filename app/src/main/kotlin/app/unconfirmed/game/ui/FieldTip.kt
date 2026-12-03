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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * A tip over the scene for a new player, on something they can tap there. It stays until they've
 * done it once, and its amber edge pulses so it's seen. Tips never take taps themselves, so the
 * thing they point at can still be tapped through them.
 */
@Composable
fun FieldTip(text: String, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "tip pulse").animateFloat(
        0.45f,
        1f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "tip pulse",
    )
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

private val TipInk = Color(0xFF0C0F0D)
