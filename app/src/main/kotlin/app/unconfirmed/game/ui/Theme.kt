package app.unconfirmed.game.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.unconfirmed.game.R

val Amber = Color(0xFFE0A43A)
val Moss = Color(0xFF7FA66A)
val Signal = Color(0xFF6FC7D9)
val Warning = Color(0xFFE2725B)

/** A worn typewriter face for field notes: the scene readout and case-file headings. */
val FieldFont = FontFamily(Font(R.font.special_elite))

/**
 * A book face for the Cryptipedia's printed pages. The files are variable fonts: older phones that
 * can't vary them draw the regular weight and let bold be synthesized.
 */
val BookFont = FontFamily(
    Font(
        R.font.libre_baskerville,
        FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.libre_baskerville,
        FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        R.font.libre_baskerville_italic,
        FontWeight.Normal,
        FontStyle.Italic,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
)

private val Colors = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF1B1408),
    secondary = Moss,
    tertiary = Signal,
    background = Color(0xFF0C0F0D),
    onBackground = Color(0xFFE6E2D6),
    surface = Color(0xFF151A16),
    onSurface = Color(0xFFE6E2D6),
    surfaceVariant = Color(0xFF232A24),
    onSurfaceVariant = Color(0xFFB1B3A4),
    error = Warning,
)

@Composable
fun UnconfirmedTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
