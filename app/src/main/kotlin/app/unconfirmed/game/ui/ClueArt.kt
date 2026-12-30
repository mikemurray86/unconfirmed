package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.unconfirmed.shared.ClueType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

// The picture that comes with each clue: the sample in its evidence bag, the prints in the mud,
// the recording's trace, the trail-cam still and the witness's sketch. Each shows only the trait
// the clue gives, the same for every creature that shares it. All hair is the same dark tuft and
// every upright figure on a trail cam is the same blur, so the art never settles more than the
// clue's words do.

// Traits, as the case files spell them.
private const val DEEP = "deep"
private const val SHALLOW = "shallow"
private const val CLAWED = "clawed"
private const val HOOVES = "hooves"
private const val PADDED = "padded"
private const val CANINE = "canine"
private const val SIX_TOED = "six-toed"
private const val THREE_TOED = "three-toed"
private const val TOELESS = "toeless"
private const val LONG_FOOTED = "long-footed"
private const val HAND = "hand"
private const val BIRD = "bird"
private const val SHRILL = "shrill"
private const val HOWL = "howl"
private const val SPLASH = "splash"
private const val VOICE = "voice"
private const val KNOCK = "knock"
private const val WEEP = "weep"
private const val BARK = "bark"
private const val LAUGH = "laugh"
private const val LOW = "low"
private const val UPRIGHT = "upright"
private const val SHADOW = "shadow"
private const val GLOW = "glow"
private const val HUMPS = "humps"
private const val SMUDGE = "smudge"
private const val HUNCHED = "hunched"
private const val MAN = "man"
private const val WINGED = "winged"
private const val LIZARD = "lizard"
private const val LEGS = "legs"
private const val HORNED = "horned"
private const val HORNED_BEAST = "horned-beast"
private const val TURTLE = "turtle"
private const val TUFT = "tuft"
private const val MANE = "mane"
private const val HAYSTACK = "haystack"
private const val EARS = "ears"
private const val JAWS = "jaws"
private const val JUG = "jug"
private const val LONG_ARMS = "long-arms"
private const val MOUTH = "mouth"
private const val THREE_LEGS = "three-legs"
private const val DOG = "dog"
private const val CAT = "cat"
private const val HOOP = "hoop"
private const val TENTACLES = "tentacles"
private const val FROG = "frog"
private const val SPIDER = "spider"
private const val PENGUIN = "penguin"
private const val MELON = "melon"
private const val SERPENT = "serpent"
private const val WORM = "worm"
private const val PIG = "pig"
private const val HAIR = "hair"
private const val FEATHER = "feather"
private const val SLIME = "slime"
private const val SCALE = "scale"
private const val SILK = "silk"
private const val QUILL = "quill"
private const val SALT = "salt"
private const val THORN = "thorn"
private const val GEM = "gem"

private val HairDark = Color(0xFF2E2119)
private val HairMid = Color(0xFF4B3526)
private val HairLight = Color(0xFF6E5442)
private val FeatherDark = Color(0xFF25201D)
private val FeatherBarb = Color(0xFF4A4038)
private val Quill = Color(0xFFDCCDAA)
private val Mud = Color(0xFF6B5240)
private val MudDark = Color(0xFF4F3B2C)
private val MudPit = Color(0xFF2F2219)
private val MudLip = Color(0xFF8D6F55)
private val RulerYellow = Color(0xFFE6C658)
private val Screen = Color(0xFF16201B)
private val NightGreen = Color(0xFF0E1A12)
private val NightGround = Color(0xFF35513B)
private val NightPale = Color(0xFFCFEBD2)
private val Graphite = Color(0xFF3B3936)

/**
 * The picture for a clue of [type] that shows [trait], on a card that fits the kind of evidence.
 * [seed] keeps the card's hand-drawn wobble steady from one look to the next.
 */
@Composable
fun ClueArt(type: ClueType, trait: String?, seed: Int, modifier: Modifier = Modifier) {
    val text = rememberTextMeasurer()
    val fill = when (type) {
        ClueType.WITNESS_SKETCH -> Paper
        ClueType.AUDIO, ClueType.TRAIL_CAM -> Ink
        else -> Card
    }
    PaperSheet(fill = fill, seed = seed, shadow = 3.dp, modifier = modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .padding(8.dp)
                .semantics { contentDescription = describeClueArt(type, trait) },
        ) {
            when (type) {
                ClueType.SAMPLE -> drawSample(trait, text)
                ClueType.FOOTPRINTS -> drawPrints(trait)
                ClueType.AUDIO -> drawRecording(trait, text)
                ClueType.TRAIL_CAM -> drawTrailCam(trait, text)
                ClueType.WITNESS_SKETCH -> drawSketch(trait, text)
            }
        }
    }
}

private fun describeClueArt(type: ClueType, trait: String?): String = when (type) {
    ClueType.SAMPLE -> when (trait) {
        HAIR -> "A tuft of coarse dark hair in an evidence bag"
        FEATHER -> "A long dark feather in an evidence bag"
        SLIME -> "A swab of clear slime in an evidence bag"
        SCALE -> "A single large scale in an evidence bag"
        SILK -> "A coil of thick, pale silk thread in an evidence bag"
        QUILL -> "A long grey quill with a dark, needle-sharp tip in an evidence bag"
        SALT -> "A thick flake of salt crust, shining in rainbow colors, in an evidence bag"
        THORN -> "A stiff, pale thorn with a root like a hair's in an evidence bag"
        GEM -> "Three rough, uncut stones, red, green and purple, in an evidence bag"
        else -> "An empty evidence bag"
    }
    ClueType.FOOTPRINTS -> when (trait) {
        DEEP -> "Deep, wide prints pressed into the mud beside a ruler"
        SHALLOW -> "Faint, shallow prints far apart in the mud"
        CLAWED -> "Clawed prints on either side of a tail drag in the mud"
        HOOVES -> "A line of cloven hoof prints in the mud"
        PADDED -> "Round prints of four toes and a broad pad, with no claw marks, in the mud"
        CANINE -> "A neat line of narrow, oval dog prints, four toes with claw marks, in the mud"
        SIX_TOED -> "Broad prints like a dog's, but with six toes to each, in the mud"
        TOELESS -> "Small, round, flat prints in the mud, with no toes"
        THREE_TOED -> "Long, deep prints in the mud, with a wide heel and three round toes"
        HAND -> "Handprints pressed flat in the mud, each with four fingers and a crooked thumb"
        LONG_FOOTED -> "Very long, narrow prints in the mud, with three clawed toes"
        BIRD -> "Bird prints in the mud, three long toes splayed forward"
        else -> "Smooth mud beside a ruler, with no prints in it"
    }
    ClueType.AUDIO -> when (trait) {
        SHRILL -> "A recording's trace with sharp, shrill bursts"
        HOWL -> "A recording's trace swelling into one long howl"
        SPLASH -> "A recording's trace with one sudden splash"
        VOICE -> "A recording's trace broken into phrases, like someone singing"
        KNOCK -> "A recording's trace of sharp, evenly spaced taps"
        WEEP -> "A recording's trace of soft, uneven sobs with gasps between them"
        LAUGH -> "A recording's trace of a run of quick, loud bursts that get smaller and further apart"
        BARK -> "A recording's trace with one short, rough burst and a smaller one after it"
        else -> "A recording's trace, flat and silent"
    }
    ClueType.TRAIL_CAM -> when (trait) {
        LOW -> "A trail-cam still of something long and low in the grass"
        UPRIGHT -> "A trail-cam still of a blurred upright figure"
        SHADOW -> "A trail-cam still of a huge shadow across the ground"
        GLOW -> "A trail-cam still of a pale, glowing shape"
        else -> "A trail-cam still of an empty clearing"
    }
    ClueType.WITNESS_SKETCH -> when (trait) {
        HUMPS -> "A pencil sketch of humps in the water and a long neck"
        SMUDGE -> "A pencil sketch that is only a scribbled smudge"
        HUNCHED -> "A pencil sketch of something hunched with its head low"
        MAN -> "A pencil sketch of a tall, man-shaped figure"
        WINGED -> "A pencil sketch of a figure with great wings"
        LIZARD -> "A pencil sketch of something like an alligator"
        LEGS -> "A pencil sketch of a pale body on two long legs"
        HORNED -> "A pencil sketch of a horned, upright figure"
        HORNED_BEAST -> "A pencil sketch of something on four legs with a pair of horns"
        TURTLE -> "A rough pencil sketch of a big round hump on four short legs"
        TUFT -> "A rough pencil sketch of a lump on two thin legs, with a scribble of hair on top"
        MANE -> "A rough pencil sketch of a great scribble of hair on four thin legs"
        HAYSTACK -> "A rough pencil sketch of a haystack with two feet"
        EARS -> "A rough pencil sketch of a round head with two long ears hanging down"
        JAWS -> "A rough pencil sketch of one long wiggle with a pair of toothy jaws at the front"
        JUG -> "A rough pencil sketch of a tall scribble of hair with a jug under one arm"
        LONG_ARMS -> "A rough pencil sketch of a lump on two short legs, with arms that reach the ground"
        MOUTH -> "A rough pencil sketch of something that's nearly all mouth, with a dot for an eye"
        THREE_LEGS -> "A rough pencil sketch of a lump on three thin legs"
        DOG -> "A pencil sketch of an upright figure with a dog's head and pointed ears"
        CAT -> "A pencil sketch of a long, low cat with a long tail"
        HOOP -> "A pencil sketch of a snake bent into a ring, its tail in its mouth"
        TENTACLES -> "A pencil sketch of long arms curling up out of the water"
        FROG -> "A pencil sketch of an upright figure with a wide, flat frog's head and bulging eyes"
        SPIDER -> "A pencil sketch of a round, hairy body on eight jointed legs"
        PENGUIN -> "A pencil sketch of a fat bird standing upright, with flippers for wings"
        SERPENT -> "A pencil sketch of a long snake up in the air, its body bent in waves"
        WORM -> "A rough pencil sketch of a fat worm with a big smile"
        PIG -> "A pencil sketch of an upright figure with a pig's pointed ears and flat, round snout"
        MELON -> "A pencil sketch of a thin little figure with a huge, melon-shaped head and two big round eyes"
        else -> "A pencil sketch"
    }
}

// ---- Shapes -----------------------------------------------------------------------------------

/**
 * An outline in a unit box, and how wide the box is for its height. Points go round the shape
 * and are joined with soft curves, so a handful of them makes a rounded silhouette.
 */
private class Outline(val aspect: Float, val points: List<Offset>)

private fun outline(aspect: Float, vararg xy: Float) =
    Outline(aspect, xy.toList().chunked(2).map { (x, y) -> Offset(x, y) })

private val BIPED = outline(
    0.55f,
    0.50f, 0.02f, 0.58f, 0.04f, 0.60f, 0.12f, 0.58f, 0.18f, 0.74f, 0.24f, 0.80f, 0.40f, 0.82f, 0.58f,
    0.77f, 0.62f, 0.72f, 0.45f, 0.68f, 0.56f, 0.66f, 0.64f, 0.66f, 0.82f, 0.65f, 0.98f, 0.54f, 0.99f,
    0.54f, 0.71f, 0.50f, 0.66f, 0.46f, 0.71f, 0.46f, 0.99f, 0.35f, 0.98f, 0.34f, 0.82f, 0.34f, 0.64f,
    0.32f, 0.56f, 0.28f, 0.45f, 0.23f, 0.62f, 0.18f, 0.58f, 0.20f, 0.40f, 0.26f, 0.24f, 0.42f, 0.18f,
    0.40f, 0.12f, 0.42f, 0.04f,
)

private val LOW_LONG = outline(
    3.2f,
    0.03f, 0.78f, 0.12f, 0.58f, 0.30f, 0.40f, 0.55f, 0.32f, 0.78f, 0.40f, 0.92f, 0.56f, 0.99f, 0.76f,
    0.92f, 0.92f, 0.60f, 0.98f, 0.30f, 0.98f, 0.10f, 0.94f,
)

private val HUNCHED_BEAST = outline(
    1.45f,
    0.08f, 0.64f, 0.12f, 0.52f, 0.24f, 0.46f, 0.32f, 0.26f, 0.46f, 0.20f, 0.58f, 0.30f, 0.78f, 0.44f,
    0.92f, 0.54f, 0.97f, 0.66f, 0.88f, 0.70f, 0.85f, 0.97f, 0.76f, 0.97f, 0.72f, 0.74f, 0.46f, 0.76f,
    0.43f, 0.97f, 0.34f, 0.97f, 0.31f, 0.73f, 0.20f, 0.71f, 0.11f, 0.71f,
)

/** A plain four-legged body, side-on and facing left, with no sign of what kind. Its horns are drawn on top. */
private val FOUR_LEGS = outline(
    1.45f,
    0.02f, 0.50f, 0.03f, 0.40f, 0.12f, 0.32f, 0.21f, 0.27f, 0.30f, 0.30f, 0.40f, 0.24f, 0.60f, 0.27f,
    0.80f, 0.25f, 0.93f, 0.31f, 0.96f, 0.46f, 0.93f, 0.68f, 0.95f, 0.99f, 0.84f, 0.99f,
    0.84f, 0.70f, 0.81f, 0.66f, 0.80f, 0.95f, 0.69f, 0.95f, 0.71f, 0.66f, 0.66f, 0.62f, 0.52f, 0.64f,
    0.48f, 0.68f, 0.48f, 0.99f, 0.37f, 0.99f, 0.38f, 0.70f, 0.35f, 0.66f, 0.34f, 0.95f, 0.23f, 0.95f,
    0.26f, 0.62f, 0.23f, 0.54f, 0.14f, 0.57f, 0.05f, 0.56f,
)

/** A lopsided hump like an upturned bowl, drawn in a hurry. Its legs are only sticks: see the TURTLE sketch. */
private val HUMP_ON_LEGS = outline(
    1.5f,
    0.10f, 0.70f, 0.06f, 0.50f, 0.16f, 0.20f, 0.38f, 0.05f, 0.58f, 0.10f, 0.78f, 0.16f, 0.95f, 0.46f,
    0.93f, 0.68f, 0.70f, 0.75f, 0.45f, 0.69f, 0.26f, 0.74f,
)

/** A leaning potato of a body, with no head to speak of. Its legs and hair are only lines: see TUFT and THREE_LEGS. */
private val LUMP = outline(
    0.62f,
    0.34f, 0.20f, 0.52f, 0.14f, 0.74f, 0.20f, 0.80f, 0.38f, 0.90f, 0.56f, 0.78f, 0.72f, 0.48f, 0.75f,
    0.20f, 0.70f, 0.14f, 0.52f, 0.26f, 0.38f,
)

/** A lopsided wedge, blunt at one end. Its mouth and eye are only lines: see the MOUTH sketch. */
private val WEDGE = outline(
    1.6f,
    0.03f, 0.56f, 0.08f, 0.26f, 0.28f, 0.10f, 0.50f, 0.16f, 0.74f, 0.36f, 0.97f, 0.48f, 0.94f, 0.58f,
    0.70f, 0.70f, 0.44f, 0.90f, 0.18f, 0.88f, 0.06f, 0.76f,
)

/** A bent sausage of a body, no thinner at one end than the other. Its face is only lines: see the WORM sketch. */
private val SAUSAGE = outline(
    2.0f,
    0.02f, 0.34f, 0.08f, 0.08f, 0.22f, 0.04f, 0.38f, 0.22f, 0.54f, 0.42f, 0.70f, 0.40f, 0.86f, 0.24f,
    0.97f, 0.36f, 0.96f, 0.62f, 0.82f, 0.82f, 0.60f, 0.90f, 0.40f, 0.78f, 0.24f, 0.60f, 0.08f, 0.58f,
)

/** How many short lines the MANE sketch's scribble is drawn in. */
private const val SCRIBBLE_STEPS = 96

/** A sagging sack of a body, thicker at one end. Its legs and hair are only lines: see the MANE sketch. */
private val SHAGGY_SACK = outline(
    1.6f,
    0.12f, 0.40f, 0.22f, 0.20f, 0.42f, 0.16f, 0.64f, 0.26f, 0.88f, 0.30f, 0.95f, 0.46f, 0.88f, 0.60f,
    0.62f, 0.60f, 0.40f, 0.70f, 0.18f, 0.66f,
)

/** A tall, narrow shape with no neck, set to the right to leave room for its jug: see the JUG sketch. */
private val TALL_SCRIBBLE = outline(
    0.62f,
    0.66f, 0.03f, 0.78f, 0.07f, 0.84f, 0.18f, 0.92f, 0.34f, 0.94f, 0.60f, 0.90f, 0.88f, 0.66f, 0.92f,
    0.44f, 0.88f, 0.42f, 0.60f, 0.42f, 0.34f, 0.48f, 0.18f, 0.54f, 0.07f,
)

/** An egg of a body with no neck. Its arms and legs are only lines: see the LONG_ARMS sketch. */
private val LUMP_WITH_ARMS = outline(
    0.85f,
    0.50f, 0.03f, 0.62f, 0.06f, 0.67f, 0.16f, 0.74f, 0.30f, 0.76f, 0.52f, 0.68f, 0.70f, 0.50f, 0.74f,
    0.32f, 0.70f, 0.24f, 0.52f, 0.26f, 0.30f, 0.33f, 0.16f, 0.38f, 0.06f,
)

/** A tall heap, wider at the bottom. Its hair and feet are only lines: see the HAYSTACK sketch. */
private val HEAP = outline(
    0.62f,
    0.50f, 0.03f, 0.68f, 0.08f, 0.80f, 0.24f, 0.86f, 0.46f, 0.94f, 0.70f, 0.92f, 0.86f, 0.70f, 0.88f,
    0.50f, 0.86f, 0.28f, 0.89f, 0.07f, 0.85f, 0.08f, 0.66f, 0.16f, 0.44f, 0.20f, 0.22f, 0.33f, 0.07f,
)

private val WINGED_FIGURE = outline(
    1.6f,
    0.50f, 0.08f, 0.56f, 0.12f, 0.56f, 0.22f, 0.70f, 0.14f, 0.86f, 0.10f, 0.99f, 0.18f, 0.92f, 0.38f,
    0.84f, 0.32f, 0.78f, 0.48f, 0.69f, 0.40f, 0.60f, 0.54f, 0.58f, 0.70f, 0.60f, 0.93f, 0.54f, 0.94f,
    0.50f, 0.76f, 0.46f, 0.94f, 0.40f, 0.93f, 0.42f, 0.70f, 0.40f, 0.54f, 0.31f, 0.40f, 0.22f, 0.48f,
    0.16f, 0.32f, 0.08f, 0.38f, 0.01f, 0.18f, 0.14f, 0.10f, 0.30f, 0.14f, 0.44f, 0.22f, 0.44f, 0.12f,
)

private val LIZARD_BODY = outline(
    2.4f,
    0.02f, 0.58f, 0.10f, 0.50f, 0.22f, 0.48f, 0.28f, 0.42f, 0.42f, 0.38f, 0.60f, 0.40f, 0.72f, 0.48f,
    0.86f, 0.56f, 0.99f, 0.62f, 0.86f, 0.66f, 0.72f, 0.66f, 0.70f, 0.80f, 0.62f, 0.80f, 0.60f, 0.68f,
    0.38f, 0.68f, 0.36f, 0.82f, 0.28f, 0.82f, 0.28f, 0.66f, 0.18f, 0.64f, 0.08f, 0.64f,
)

/** Long and low, the head level, a heavy tail curling up behind. */
private val BIG_CAT = outline(
    2.6f,
    0.02f, 0.32f, 0.05f, 0.22f, 0.09f, 0.17f, 0.10f, 0.09f, 0.13f, 0.16f, 0.19f, 0.20f, 0.32f, 0.23f,
    0.50f, 0.23f, 0.62f, 0.25f, 0.69f, 0.30f, 0.76f, 0.40f, 0.84f, 0.56f, 0.92f, 0.58f, 0.97f, 0.46f,
    0.99f, 0.52f, 0.93f, 0.68f, 0.82f, 0.66f, 0.72f, 0.50f, 0.70f, 0.97f, 0.62f, 0.97f, 0.60f, 0.58f,
    0.40f, 0.55f, 0.30f, 0.57f, 0.28f, 0.97f, 0.20f, 0.97f, 0.19f, 0.56f, 0.12f, 0.48f, 0.06f, 0.40f,
)

/**
 * A frog standing like a man, seen from the front: a wide, flat head right on the shoulders with
 * two eyes bulging up off the top, short arms, a pot belly and bowed legs on big feet.
 */
private val FROG_MAN = outline(
    0.62f,
    0.50f, 0.07f, 0.40f, 0.06f, 0.36f, 0.00f, 0.26f, 0.00f, 0.21f, 0.07f, 0.10f, 0.12f, 0.05f, 0.20f,
    0.09f, 0.27f, 0.22f, 0.31f, 0.14f, 0.38f, 0.06f, 0.52f, 0.05f, 0.60f, 0.12f, 0.60f, 0.18f, 0.48f,
    0.17f, 0.62f, 0.22f, 0.74f, 0.14f, 0.84f, 0.04f, 0.97f, 0.30f, 0.98f, 0.30f, 0.90f, 0.38f, 0.80f,
    0.50f, 0.78f, 0.62f, 0.80f, 0.70f, 0.90f, 0.70f, 0.98f, 0.96f, 0.97f, 0.86f, 0.84f, 0.78f, 0.74f,
    0.83f, 0.62f, 0.82f, 0.48f, 0.88f, 0.60f, 0.95f, 0.60f, 0.94f, 0.52f, 0.86f, 0.38f, 0.78f, 0.31f,
    0.91f, 0.27f, 0.95f, 0.20f, 0.90f, 0.12f, 0.79f, 0.07f, 0.74f, 0.00f, 0.64f, 0.00f, 0.60f, 0.06f,
)

/**
 * A penguin standing up, side-on and facing left: a small head and short bill, a fat body leaning
 * back a little onto a short tail, and broad feet. Its flipper is drawn on top: see [PENGUIN_FLIPPER].
 */
private val PENGUIN_BODY = outline(
    0.62f,
    0.06f, 0.17f, 0.20f, 0.11f, 0.34f, 0.03f, 0.47f, 0.03f, 0.55f, 0.12f, 0.64f, 0.28f, 0.75f, 0.48f,
    0.80f, 0.70f, 0.94f, 0.90f, 0.82f, 0.93f, 0.68f, 0.93f, 0.66f, 0.99f, 0.26f, 0.99f, 0.32f, 0.93f,
    0.22f, 0.86f, 0.14f, 0.66f, 0.16f, 0.42f, 0.23f, 0.27f, 0.20f, 0.20f,
)

/** The penguin's flipper, held out a little from its side, in [PENGUIN_BODY]'s box. */
private val PENGUIN_FLIPPER = outline(
    0.62f,
    0.48f, 0.30f, 0.60f, 0.38f, 0.74f, 0.54f, 0.84f, 0.66f, 0.78f, 0.67f, 0.62f, 0.54f, 0.50f, 0.42f,
)

/**
 * A thin little figure seen from the front, below the neck: narrow shoulders, stick arms hanging
 * past the hips and stick legs. Its huge head is drawn on top as an oval: see [sketchMelon].
 */
private val THIN_BODY = outline(
    0.5f,
    0.46f, 0.42f, 0.54f, 0.42f, 0.66f, 0.48f, 0.72f, 0.62f, 0.74f, 0.80f, 0.76f, 0.86f, 0.70f, 0.86f,
    0.68f, 0.64f, 0.64f, 0.56f, 0.62f, 0.66f, 0.62f, 0.72f, 0.62f, 0.98f, 0.70f, 0.99f, 0.56f, 0.99f,
    0.54f, 0.74f, 0.50f, 0.72f, 0.46f, 0.74f, 0.44f, 0.99f, 0.30f, 0.99f, 0.38f, 0.98f, 0.38f, 0.72f,
    0.38f, 0.66f, 0.36f, 0.56f, 0.32f, 0.64f, 0.30f, 0.86f, 0.24f, 0.86f, 0.26f, 0.80f, 0.28f, 0.62f,
    0.34f, 0.48f,
)

private val TWO_LEGS = outline(
    0.45f,
    0.28f, 0.10f, 0.50f, 0.02f, 0.72f, 0.10f, 0.80f, 0.28f, 0.68f, 0.42f, 0.64f, 0.70f, 0.70f, 0.97f,
    0.56f, 0.97f, 0.54f, 0.48f, 0.46f, 0.48f, 0.44f, 0.97f, 0.30f, 0.97f, 0.36f, 0.70f, 0.32f, 0.42f,
    0.20f, 0.28f,
)

/** Where an outline lands in [area], as large as fits while keeping its shape, standing on its foot. */
private fun fit(shape: Outline, area: Rect): Rect {
    val width = minOf(area.width, area.height * shape.aspect)
    val height = width / shape.aspect
    val left = area.left + (area.width - width) / 2
    return Rect(left, area.bottom - height, left + width, area.bottom)
}

/** [shape] drawn into [box], as a closed path of soft curves. */
private fun shapePath(shape: Outline, box: Rect): Path =
    smoothClosed(shape.points.map { Offset(box.left + it.x * box.width, box.top + it.y * box.height) })

private fun smoothClosed(points: List<Offset>): Path {
    fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
    return Path().apply {
        val start = mid(points.last(), points.first())
        moveTo(start.x, start.y)
        points.forEachIndexed { k, point ->
            val next = mid(point, points[(k + 1) % points.size])
            quadraticTo(point.x, point.y, next.x, next.y)
        }
        close()
    }
}

/** A lumpy round blob of [radius] round [center], for slime and pebbles. */
private fun blobPath(center: Offset, radius: Size, seed: Int, lumps: Int = 9, roughness: Float = 0.22f): Path =
    smoothClosed(
        (0 until lumps).map { k ->
            val a = k * 2 * PI.toFloat() / lumps
            val r = 1f + paperNoise(seed, k) * roughness
            Offset(center.x + cos(a) * radius.width * r, center.y + sin(a) * radius.height * r)
        },
    )

private fun DrawScope.label(text: TextMeasurer, words: String, at: Offset, style: TextStyle) {
    drawText(text, words, topLeft = at, style = style)
}

// ---- Samples ----------------------------------------------------------------------------------

/** A clear evidence bag with a red seal and a label, holding whatever was found. */
private fun DrawScope.drawSample(trait: String?, text: TextMeasurer) {
    val w = size.width
    val h = size.height
    val bag = Rect(w * 0.12f, h * 0.04f, w * 0.88f, h * 0.96f)
    val bagPath = wobblyRect(bag.size, 41, 1.2.dp.toPx())

    // Under the plastic.
    translate(bag.left, bag.top) {
        drawPath(bagPath, Color.White.copy(alpha = 0.35f))
    }
    when (trait) {
        HAIR -> drawHairTuft()
        FEATHER -> drawFeather()
        SLIME -> drawSlime()
        SCALE -> drawScale()
        SILK -> drawSilk()
        QUILL -> drawQuill()
        SALT -> drawSalt()
        THORN -> drawThorn()
        GEM -> drawGems()
        else -> Unit
    }
    // The plastic itself: a sheen down one side and the seal across the top.
    translate(bag.left, bag.top) {
        drawPath(bagPath, Ink.copy(alpha = 0.55f), style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round))
    }
    drawLine(
        Color.White.copy(alpha = 0.7f),
        Offset(bag.left + w * 0.05f, bag.top + h * 0.18f),
        Offset(bag.left + w * 0.09f, bag.bottom - h * 0.32f),
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawRect(RedPencil.copy(alpha = 0.85f), Offset(bag.left, bag.top + h * 0.05f), Size(bag.width, h * 0.045f))
    drawLine(
        Ink.copy(alpha = 0.4f),
        Offset(bag.left, bag.top + h * 0.115f),
        Offset(bag.right, bag.top + h * 0.115f),
        1.dp.toPx(),
    )

    // The label, filled in by hand.
    // Down in the right-hand corner, clear of the sample.
    val tag = Rect(bag.right - w * 0.37f, bag.bottom - h * 0.27f, bag.right - w * 0.04f, bag.bottom - h * 0.05f)
    translate(tag.left, tag.top) {
        val path = wobblyRect(tag.size, 43, 0.8.dp.toPx(), step = 30f)
        drawPath(path, Paper)
        drawPath(path, Ink.copy(alpha = 0.7f), style = Stroke(1.dp.toPx()))
    }
    label(
        text,
        "EVIDENCE",
        Offset(tag.left + w * 0.02f, tag.top + h * 0.015f),
        TextStyle(fontFamily = FieldFont, fontSize = 9.sp, color = RedPencil, letterSpacing = 1.sp),
    )
    label(
        text,
        when (trait) {
            HAIR -> "hair"
            FEATHER -> "feather"
            SLIME -> "slime"
            SCALE -> "scale"
            SILK -> "silk"
            QUILL -> "quill"
            SALT -> "salt"
            THORN -> "thorn"
            GEM -> "stones"
            else -> "none found"
        },
        Offset(tag.left + w * 0.02f, tag.top + h * 0.085f),
        TextStyle(fontFamily = HandFont, fontSize = 15.sp, color = BluePencil),
    )

    if (trait !in setOf(HAIR, FEATHER, SLIME, SCALE, SILK, QUILL, SALT, THORN, GEM)) {
        rotate(-12f, Offset(w * 0.58f, h * 0.42f)) {
            val stamp = text.measure(
                "NOTHING FOUND",
                TextStyle(fontFamily = FieldFont, fontSize = 15.sp, letterSpacing = 2.sp),
            )
            val at = Offset(w * 0.58f - stamp.size.width / 2f, h * 0.42f - stamp.size.height / 2f)
            drawText(stamp, color = RedPencil.copy(alpha = 0.85f), topLeft = at)
            val pad = 5.dp.toPx()
            drawRect(
                RedPencil.copy(alpha = 0.85f),
                at - Offset(pad, pad / 2),
                Size(stamp.size.width + pad * 2, stamp.size.height + pad),
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}

/** A tuft of long, coarse, dark hairs, pulled out together at the root, with a few loose ones. */
private fun DrawScope.drawHairTuft() {
    val w = size.width
    val h = size.height
    val root = Offset(w * 0.30f, h * 0.72f)
    val tones = listOf(HairDark, HairMid, HairDark, HairLight, HairMid)
    val count = 46
    for (i in 0 until count) {
        val spread = i / (count - 1f)
        val end = Offset(
            w * (0.54f + 0.22f * spread + 0.04f * paperNoise(5, i)),
            h * (0.22f + 0.28f * (1 - spread) * (1 - spread) + 0.05f * paperNoise(6, i)),
        )
        val wave = h * 0.06f * paperNoise(7, i)
        val start = root + Offset(w * 0.012f * paperNoise(8, i), h * 0.012f * paperNoise(9, i))
        val path = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(
                start.x + (end.x - start.x) * 0.3f,
                start.y + (end.y - start.y) * 0.3f + wave,
                start.x + (end.x - start.x) * 0.7f,
                start.y + (end.y - start.y) * 0.7f - wave,
                end.x,
                end.y,
            )
        }
        drawPath(
            path,
            tones[i % tones.size],
            style = Stroke((1.4f + 1.2f * abs(paperNoise(10, i))).dp.toPx(), cap = StrokeCap.Round),
        )
        // The pale bulb of a root pulled out whole.
        if (i % 4 == 0) drawCircle(HairLight.copy(alpha = 0.8f), 1.6.dp.toPx(), start)
    }
    // A few loose ones that came away on their own.
    for (i in 0 until 3) {
        val from = Offset(w * (0.22f + 0.18f * i), h * (0.30f + 0.12f * (i % 2)))
        val path = Path().apply {
            moveTo(from.x, from.y)
            cubicTo(
                from.x + w * 0.06f,
                from.y - h * 0.08f,
                from.x + w * 0.10f,
                from.y + h * 0.06f,
                from.x + w * 0.16f,
                from.y - h * 0.02f,
            )
        }
        drawPath(path, HairMid, style = Stroke(1.1.dp.toPx(), cap = StrokeCap.Round))
    }
}

/**
 * A long flight feather, laid across the bag on a slant: a bare pale quill, a little down at the
 * base, and a dark vane, wider on one side, with a split where the barbs have come apart.
 */
private fun DrawScope.drawFeather() {
    val w = size.width
    val h = size.height
    val base = Offset(w * 0.22f, h * 0.84f)
    val bend = Offset(w * 0.44f, h * 0.58f)
    val tip = Offset(w * 0.68f, h * 0.20f)
    fun along(t: Float): Offset {
        val u = 1 - t
        return Offset(
            u * u * base.x + 2 * u * t * bend.x + t * t * tip.x,
            u * u * base.y + 2 * u * t * bend.y + t * t * tip.y,
        )
    }
    fun normal(t: Float): Offset {
        val a = along((t - 0.01f).coerceAtLeast(0f))
        val b = along((t + 0.01f).coerceAtMost(1f))
        val len = hypot(b.x - a.x, b.y - a.y)
        return Offset(-(b.y - a.y) / len, (b.x - a.x) / len)
    }
    val vaneStart = 0.2f
    val widest = w * 0.11f
    fun halfWidth(t: Float, side: Float): Float {
        val u = ((t - vaneStart) / (1 - vaneStart)).coerceIn(0f, 1f)
        val profile = sin(PI.toFloat() * u.pow(0.7f)).coerceAtLeast(0f).pow(0.6f)
        return widest * profile * if (side > 0) 1f else 0.6f
    }
    val steps = 40
    val ts = (0..steps).map { vaneStart + (1 - vaneStart) * it / steps }
    val vane = Path().apply {
        ts.forEachIndexed { k, t ->
            val p = along(t) + normal(t) * halfWidth(t, 1f)
            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        ts.reversed().forEach { t ->
            val p = along(t) - normal(t) * halfWidth(t, -1f)
            lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(vane, FeatherDark)
    // Barbs, raking out from the shaft towards the tip.
    clipPath(vane) {
        for (k in 0..70) {
            val t = vaneStart + (1 - vaneStart) * k / 70f
            val from = along(t)
            for (side in listOf(1f, -1f)) {
                val reach = widest * 1.3f
                val to = from + normal(t) * (reach * side) + (along((t + 0.06f).coerceAtMost(1f)) - from) * 0.9f
                drawLine(FeatherBarb, from, to, strokeWidth = 0.8.dp.toPx())
            }
        }
    }
    // A split in the wide side, where the barbs have pulled apart.
    val split = 0.56f
    drawLine(
        Card,
        along(split) + normal(split) * (widest * 0.25f),
        along(split + 0.05f) + normal(split + 0.05f) * (widest * 1.2f),
        strokeWidth = 1.6.dp.toPx(),
    )
    drawPath(vane, Ink, style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
    // Fluffy down at the foot of the vane.
    for (k in 0 until 9) {
        val t = 0.13f + 0.08f * k / 9f
        val side = if (k % 2 == 0) 1f else -1f
        val from = along(t)
        val to = from + normal(t) * (side * widest * (0.5f + 0.3f * abs(paperNoise(12, k)))) + Offset(0f, h * 0.02f)
        val path = Path().apply {
            moveTo(from.x, from.y)
            quadraticTo((from.x + to.x) / 2 + w * 0.02f * paperNoise(13, k), (from.y + to.y) / 2, to.x, to.y)
        }
        drawPath(path, Color(0xFF8A817A), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
    }
    // The shaft, pale and bare at the quill.
    val shaft = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(bend.x, bend.y, tip.x, tip.y)
    }
    drawPath(shaft, Ink, style = Stroke(3.4.dp.toPx(), cap = StrokeCap.Round))
    drawPath(shaft, Quill, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
}

/** A cotton swab, its tip sunk in a glossy smear of clear slime. */
private fun DrawScope.drawSlime() {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.58f, h * 0.44f)
    drawLine(Color(0xFFE9DFC6), Offset(w * 0.26f, h * 0.76f), center, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(Color.White, w * 0.035f, center)
    val smear = blobPath(center, Size(w * 0.17f, h * 0.17f), 51)
    drawPath(smear, Color(0xFFB9CDA1).copy(alpha = 0.6f))
    drawPath(smear, Color(0xFF6E8A58).copy(alpha = 0.7f), style = Stroke(1.2.dp.toPx()))
    // Drips running down the inside of the bag.
    listOf(0.36f to 0.62f, 0.46f to 0.67f).forEachIndexed { k, (x, y) ->
        val drip = blobPath(Offset(w * x, h * y), Size(w * 0.025f, h * 0.04f), 60 + k, lumps = 6, roughness = 0.1f)
        drawPath(drip, Color(0xFFB9CDA1).copy(alpha = 0.6f))
        drawPath(drip, Color(0xFF6E8A58).copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
    }
    // Wet shine.
    drawOval(Color.White.copy(alpha = 0.75f), Offset(w * 0.50f, h * 0.33f), Size(w * 0.07f, h * 0.035f))
    drawOval(Color.White.copy(alpha = 0.55f), Offset(w * 0.64f, h * 0.48f), Size(w * 0.03f, h * 0.02f))
}

/**
 * A strand of silk as thick as fishing line, coiled loosely in the bag, pale and catching the light,
 * with a frayed end where it was cut.
 */
private fun DrawScope.drawSilk() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.52f, h * 0.42f)
    val strand = Path().apply {
        val turns = 3.2f
        val steps = 140
        for (k in 0..steps) {
            val f = k / steps.toFloat()
            val angle = f * turns * 2 * PI.toFloat()
            // Each loop a little off from the last, the way a cut thread falls.
            val r = w * (0.09f + 0.05f * f) * (1f + 0.12f * sin(angle * 0.5f + 1f))
            val p = Offset(c.x + cos(angle) * r * 1.35f + w * 0.07f * f, c.y + sin(angle) * r * 0.7f)
            if (k == 0) moveTo(w * 0.24f, h * 0.70f) else lineTo(p.x, p.y)
        }
        lineTo(w * 0.78f, h * 0.30f)
    }
    drawPath(
        strand,
        Ink.copy(alpha = 0.35f),
        style = Stroke(3.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(strand, Color(0xFFF1ECDF), style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(strand, Color.White.copy(alpha = 0.8f), style = Stroke(0.7.dp.toPx(), cap = StrokeCap.Round))
    // The cut end, splayed into fibers.
    val end = Offset(w * 0.78f, h * 0.30f)
    for (k in -2..2) {
        drawLine(
            Color(0xFFF1ECDF),
            end,
            end + Offset(w * 0.035f, -h * 0.02f + k * h * 0.012f),
            strokeWidth = 0.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Three rough stones, dug up and never cut: a big red one, a green one and a purple one, with a few flat faces each. */
private fun DrawScope.drawGems() {
    val w = size.width
    val h = size.height
    val outline = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round)
    fun closed(points: List<Offset>) = Path().apply {
        points.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }

    fun stone(center: Offset, radius: Float, turn: Float, color: Color) {
        val reach = listOf(1f, 0.86f, 1.04f, 0.92f, 0.82f, 1.02f, 0.9f)
        val rim = reach.mapIndexed { k, r ->
            val a = turn + k * 2f * PI.toFloat() / reach.size
            center + Offset(cos(a) * radius * r, sin(a) * radius * r * 0.86f)
        }
        val face = closed(rim)
        val peak = center - Offset(radius * 0.18f, radius * 0.2f)
        drawPath(face, color)
        // The faces turned to the light are pale, and the ones underneath are dark.
        rim.forEachIndexed { k, p ->
            val next = rim[(k + 1) % rim.size]
            val low = ((p.y + next.y) / 2f - center.y) / radius
            val shade = if (low < 0f) Color.White.copy(alpha = -low * 0.45f) else Ink.copy(alpha = low * 0.45f)
            drawPath(closed(listOf(p, next, peak)), shade)
            drawLine(Color.White.copy(alpha = 0.45f), p, peak, 1.dp.toPx())
        }
        drawPath(face, Ink.copy(alpha = 0.65f), style = outline)
    }
    stone(Offset(w * 0.46f, h * 0.38f), w * 0.13f, 0.3f, Color(0xFFB5304A))
    stone(Offset(w * 0.67f, h * 0.47f), w * 0.075f, 1.1f, Color(0xFF2F8F68))
    stone(Offset(w * 0.32f, h * 0.62f), w * 0.065f, 2.0f, Color(0xFF8257B5))
}

/**
 * A thick flake of salt crust, broken off along ragged edges: white and faceted, with a rainbow sheen
 * across its face, the broken side in shadow, and a few square crystals shaken loose beside it.
 */
private fun DrawScope.drawSalt() {
    val w = size.width
    val h = size.height
    // The corners of its face, clockwise from the top left.
    val rim = listOf(
        0.27f to 0.40f, 0.36f to 0.27f, 0.48f to 0.30f, 0.57f to 0.22f, 0.71f to 0.30f, 0.74f to 0.45f,
        0.66f to 0.54f, 0.55f to 0.53f, 0.45f to 0.62f, 0.33f to 0.56f,
    ).map { (x, y) -> Offset(w * x, h * y) }
    fun closed(points: List<Offset>) = Path().apply {
        points.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    val thick = Offset(w * 0.008f, h * 0.045f)
    val face = closed(rim)
    val edge = Path.combine(PathOperation.Union, closed(rim.map { it + thick }), face)
    val outline = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round)
    drawPath(edge, Color(0xFFA9A99F))
    drawPath(edge, Ink.copy(alpha = 0.6f), style = outline)
    drawPath(face, Color(0xFFF4F2EA))
    drawPath(
        face,
        Brush.linearGradient(
            listOf(
                Color(0xFFE79AA8),
                Color(0xFFEBCB85),
                Color(0xFFA5D9A6),
                Color(0xFF93C9E8),
                Color(0xFFBBA3E2),
            ).map { it.copy(alpha = 0.6f) },
            start = Offset(w * 0.28f, h * 0.30f),
            end = Offset(w * 0.72f, h * 0.55f),
        ),
    )
    clipPath(face) {
        // Facets, running in from the rim to a few points on its face.
        val peaks = listOf(Offset(w * 0.40f, h * 0.44f), Offset(w * 0.53f, h * 0.41f), Offset(w * 0.64f, h * 0.40f))
        rim.forEachIndexed { k, p ->
            val peak = peaks.minBy { hypot(it.x - p.x, it.y - p.y) }
            val next = rim[(k + 1) % rim.size]
            val light = if (k % 2 == 0) Color.White.copy(alpha = 0.5f) else Ink.copy(alpha = 0.07f)
            drawPath(closed(listOf(p, next, peak)), light)
            drawLine(Color.White.copy(alpha = 0.9f), p, peak, 1.dp.toPx())
        }
        peaks.zipWithNext { a, b -> drawLine(Color.White, a, b, 1.2.dp.toPx()) }
    }
    drawPath(face, Ink.copy(alpha = 0.6f), style = outline)
    // Loose crystals: salt breaks into little cubes.
    for ((x, y, turn) in listOf(Triple(0.24f, 0.70f, 12f), Triple(0.33f, 0.77f, -20f), Triple(0.43f, 0.72f, 34f))) {
        val side = w * 0.028f
        val at = Offset(w * x, h * y)
        rotate(turn, at) {
            drawRect(Color(0xFFF4F2EA), at - Offset(side / 2, side / 2), Size(side, side))
            drawRect(Ink.copy(alpha = 0.5f), at - Offset(side / 2, side / 2), Size(side, side), style = outline)
        }
    }
}

/**
 * A single stout thorn: straw-pale, broad at its base and hooked a little on the way to a dark point. A small,
 * pale root trails from the base where it pulled free, as a hair's does.
 */
private fun DrawScope.drawThorn() {
    val w = size.width
    val h = size.height
    val base = Offset(w * 0.35f, h * 0.62f)
    val tip = Offset(w * 0.68f, h * 0.28f)
    val length = hypot(tip.x - base.x, tip.y - base.y)
    val ahead = Offset((tip.x - base.x) / length, (tip.y - base.y) / length)
    val side = Offset(-ahead.y, ahead.x)
    fun at(along: Float, across: Float) = base + ahead * (length * along) + side * (length * across)
    fun Path.to(a: Offset, b: Offset, c: Offset) = cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
    val outline = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round)

    // The root: a thin neck out of the base, swelling to a little bulb.
    val root = Path().apply {
        val from = at(0.03f, 0.035f)
        moveTo(from.x, from.y)
        to(at(-0.06f, 0.015f), at(-0.09f, 0.04f), at(-0.14f, 0.035f))
        to(at(-0.19f, 0.03f), at(-0.19f, -0.025f), at(-0.14f, -0.03f))
        to(at(-0.09f, -0.03f), at(-0.06f, -0.012f), at(0.03f, -0.035f))
        close()
    }
    drawPath(root, Color(0xFFF3E9DC))
    drawPath(root, Ink.copy(alpha = 0.45f), style = outline)

    val thorn = Path().apply {
        val from = at(-0.01f, 0.10f)
        moveTo(from.x, from.y)
        to(at(0.16f, 0.02f), at(0.6f, -0.05f), at(1f, 0.06f))
        to(at(0.66f, -0.14f), at(0.22f, -0.15f), at(-0.01f, -0.12f))
        to(at(-0.05f, -0.06f), at(-0.05f, 0.05f), at(-0.01f, 0.10f))
        close()
    }
    drawPath(
        thorn,
        Brush.linearGradient(
            0f to Color(0xFFB79A62),
            0.3f to Color(0xFFDCCB9A),
            0.7f to Color(0xFFCDB57C),
            1f to Color(0xFF5A3A22),
            start = base,
            end = tip,
        ),
    )
    clipPath(thorn) {
        // Light along its back, and the woody grain at its foot.
        val light = Path().apply {
            val from = at(0.06f, -0.085f)
            moveTo(from.x, from.y)
            to(at(0.3f, -0.11f), at(0.55f, -0.09f), at(0.78f, -0.035f))
        }
        drawPath(light, Color.White.copy(alpha = 0.6f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        for (across in listOf(-0.05f, 0f, 0.045f)) {
            drawLine(Ink.copy(alpha = 0.25f), at(-0.02f, across), at(0.16f, across * 0.6f - 0.02f), 1.dp.toPx())
        }
    }
    drawPath(thorn, Ink.copy(alpha = 0.6f), style = outline)
}

/**
 * A single long quill laid across the bag on a slant: smoky grey, thickest a third of the way
 * along, banded faintly, with a dark, needle-sharp tip and a pale root where it pulled free.
 */
private fun DrawScope.drawQuill() {
    val w = size.width
    val h = size.height
    val root = Offset(w * 0.20f, h * 0.78f)
    val bend = Offset(w * 0.45f, h * 0.52f)
    val tip = Offset(w * 0.74f, h * 0.22f)
    fun along(t: Float): Offset {
        val u = 1 - t
        return Offset(
            u * u * root.x + 2 * u * t * bend.x + t * t * tip.x,
            u * u * root.y + 2 * u * t * bend.y + t * t * tip.y,
        )
    }
    fun normal(t: Float): Offset {
        val a = along((t - 0.01f).coerceAtLeast(0f))
        val b = along((t + 0.01f).coerceAtMost(1f))
        val len = hypot(b.x - a.x, b.y - a.y)
        return Offset(-(b.y - a.y) / len, (b.x - a.x) / len)
    }
    val widest = w * 0.022f

    // Thickest a third of the way along, rounded at the root and drawn out to a point.
    fun halfWidth(t: Float): Float =
        widest * if (t < 0.33f) 0.55f + 0.45f * sin(t / 0.33f * PI.toFloat() / 2) else ((1 - t) / 0.67f).pow(0.8f)
    val steps = 48
    val ts = (0..steps).map { it / steps.toFloat() }
    val body = Path().apply {
        ts.forEachIndexed { k, t ->
            val p = along(t) + normal(t) * halfWidth(t)
            if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        ts.reversed().forEach { t ->
            val p = along(t) - normal(t) * halfWidth(t)
            lineTo(p.x, p.y)
        }
        close()
    }
    drawPath(
        body,
        Brush.linearGradient(
            listOf(Color(0xFFD9D4CA), Color(0xFF8E8A84), Color(0xFF6A6661), Color(0xFF221E1B)),
            start = root,
            end = tip,
        ),
    )
    clipPath(body) {
        // Faint bands round the shaft.
        for (k in 1..7) {
            val t = 0.2f + 0.08f * k
            drawLine(
                Ink.copy(alpha = 0.18f),
                along(t) + normal(t) * widest * 1.2f,
                along(t) - normal(t) * widest * 1.2f,
                strokeWidth = 1.2.dp.toPx(),
            )
        }
        // A shine along the upper edge.
        val shine = Path().apply {
            ts.filter { it in 0.08f..0.8f }.forEachIndexed { k, t ->
                val p = along(t) + normal(t) * halfWidth(t) * 0.45f
                if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        drawPath(shine, Color.White.copy(alpha = 0.45f), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
    }
    drawPath(body, Ink, style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
    // Tiny backward barbs near the point, the way a porcupine's catch.
    for (k in 0 until 5) {
        val t = 0.84f + 0.025f * k
        for (side in listOf(1f, -1f)) {
            val from = along(t) + normal(t) * (halfWidth(t) * side)
            val to = from + normal(t) * (w * 0.008f * side) - (along(t + 0.02f) - along(t)) * 0.8f
            drawLine(Ink.copy(alpha = 0.8f), from, to, strokeWidth = 0.7.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** One big scale, ridged with growth lines and shining like old bronze. */
private fun DrawScope.drawScale() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.56f, h * 0.38f)
    val rw = w * 0.16f
    val rh = h * 0.25f
    fun shield(k: Float) = Path().apply {
        moveTo(c.x - rw * k, c.y - rh * 0.55f * k)
        quadraticTo(c.x, c.y - rh * 0.85f * k, c.x + rw * k, c.y - rh * 0.55f * k)
        quadraticTo(c.x + rw * 1.05f * k, c.y + rh * 0.35f * k, c.x, c.y + rh * k)
        quadraticTo(c.x - rw * 1.05f * k, c.y + rh * 0.35f * k, c.x - rw * k, c.y - rh * 0.55f * k)
        close()
    }
    val outer = shield(1f)
    drawPath(
        outer,
        Brush.linearGradient(
            listOf(Color(0xFF8A8C46), Color(0xFF55602F), Color(0xFF353E22)),
            start = Offset(c.x - rw, c.y - rh),
            end = Offset(c.x + rw, c.y + rh),
        ),
    )
    for (k in listOf(0.8f, 0.6f, 0.4f)) {
        drawPath(shield(k), Ink.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
    }
    drawLine(Ink.copy(alpha = 0.3f), Offset(c.x, c.y - rh * 0.7f), Offset(c.x, c.y + rh * 0.9f), 1.dp.toPx())
    drawOval(Color.White.copy(alpha = 0.4f), Offset(c.x - rw * 0.7f, c.y - rh * 0.45f), Size(rw * 0.5f, rh * 0.18f))
    drawPath(outer, Ink, style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round))
}

// ---- Footprints -------------------------------------------------------------------------------

/** Mud, photographed from above next to a ruler, with whatever prints are in it. */
private fun DrawScope.drawPrints(trait: String?) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Mud, MudDark)))
    for (k in 0 until 90) {
        val at = Offset(w * (0.5f + 0.5f * paperNoise(71, k)), h * (0.5f + 0.5f * paperNoise(72, k)))
        val tone = if (k % 3 == 0) MudLip else MudPit
        drawCircle(tone.copy(alpha = 0.35f), (0.8f + abs(paperNoise(73, k)) * 1.6f).dp.toPx(), at)
    }
    when (trait) {
        DEEP -> {
            deepPrint(Offset(w * 0.30f, h * 0.56f), -10f)
            deepPrint(Offset(w * 0.64f, h * 0.30f), 6f)
        }
        SHALLOW -> {
            shallowPrint(Offset(w * 0.14f, h * 0.70f), -20f)
            shallowPrint(Offset(w * 0.86f, h * 0.18f), -20f)
            // A pencilled tape line between them, measuring the stride.
            drawLine(
                Paper.copy(alpha = 0.7f),
                Offset(w * 0.20f, h * 0.64f),
                Offset(w * 0.80f, h * 0.24f),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())),
            )
        }
        CLAWED -> {
            val drag = Path().apply {
                moveTo(w * 0.02f, h * 0.62f)
                cubicTo(w * 0.30f, h * 0.48f, w * 0.60f, h * 0.60f, w * 0.98f, h * 0.38f)
            }
            drawPath(drag, MudPit.copy(alpha = 0.6f), style = Stroke(h * 0.035f, cap = StrokeCap.Round))
            drawPath(drag, MudLip.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
            clawedPrint(Offset(w * 0.22f, h * 0.30f), -70f)
            clawedPrint(Offset(w * 0.48f, h * 0.76f), -110f)
            clawedPrint(Offset(w * 0.76f, h * 0.20f), -70f)
        }
        HOOVES -> {
            hoofPrint(Offset(w * 0.20f, h * 0.68f), 30f)
            hoofPrint(Offset(w * 0.42f, h * 0.40f), 30f)
            hoofPrint(Offset(w * 0.60f, h * 0.62f), 30f)
            hoofPrint(Offset(w * 0.80f, h * 0.30f), 30f)
        }
        // A dog walks its prints in a near-straight line; a bird's toes splay out ahead of it.
        CANINE -> {
            shapedPrint(trait, Offset(w * 0.22f, h * 0.66f), 62f, h * 2.6f)
            shapedPrint(trait, Offset(w * 0.50f, h * 0.46f), 58f, h * 2.6f)
            shapedPrint(trait, Offset(w * 0.78f, h * 0.26f), 62f, h * 2.6f)
        }
        SIX_TOED -> {
            shapedPrint(trait, Offset(w * 0.30f, h * 0.60f), 24f, h * 1.7f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.36f), 30f, h * 1.7f)
        }
        // Short legs, so they come close together, in two rows.
        TOELESS -> {
            shapedPrint(trait, Offset(w * 0.18f, h * 0.66f), 64f, h * 2.6f)
            shapedPrint(trait, Offset(w * 0.34f, h * 0.36f), 64f, h * 2.6f)
            shapedPrint(trait, Offset(w * 0.52f, h * 0.56f), 64f, h * 2.6f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.24f), 64f, h * 2.6f)
        }
        THREE_TOED -> {
            shapedPrint(trait, Offset(w * 0.30f, h * 0.55f), 20f, h * 1.45f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.42f), 28f, h * 1.45f)
        }
        HAND -> {
            shapedPrint(trait, Offset(w * 0.30f, h * 0.58f), 18f, h * 2.3f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.38f), 26f, h * 2.3f)
        }
        LONG_FOOTED -> {
            shapedPrint(trait, Offset(w * 0.30f, h * 0.55f), 24f, h * 1.9f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.45f), 30f, h * 1.9f)
        }
        BIRD -> {
            shapedPrint(trait, Offset(w * 0.30f, h * 0.66f), 50f, h * 1.9f)
            shapedPrint(trait, Offset(w * 0.68f, h * 0.36f), 66f, h * 1.9f)
        }
        PADDED -> {
            paddedPrint(Offset(w * 0.26f, h * 0.60f), -15f)
            paddedPrint(Offset(w * 0.52f, h * 0.30f), -15f)
            paddedPrint(Offset(w * 0.80f, h * 0.58f), -15f)
        }
        else -> {
            // An evidence marker on smooth, empty mud.
            val m = Offset(w * 0.56f, h * 0.48f)
            val tent = Path().apply {
                moveTo(m.x - w * 0.06f, m.y + h * 0.08f)
                lineTo(m.x, m.y - h * 0.08f)
                lineTo(m.x + w * 0.06f, m.y + h * 0.08f)
                close()
            }
            drawPath(tent, RulerYellow)
            drawPath(tent, Ink, style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round))
            drawCircle(Ink, w * 0.012f, Offset(m.x, m.y + h * 0.03f))
        }
    }
    drawRuler()
}

private fun DrawScope.drawRuler() {
    val w = size.width
    val h = size.height
    val top = h * 0.86f
    drawRect(RulerYellow, Offset(w * 0.04f, top), Size(w * 0.70f, h * 0.10f))
    drawRect(Ink, Offset(w * 0.04f, top), Size(w * 0.70f, h * 0.10f), style = Stroke(1.2.dp.toPx()))
    for (k in 0..28) {
        val x = w * 0.04f + w * 0.70f * k / 28f
        val long = k % 4 == 0
        drawLine(Ink, Offset(x, top), Offset(x, top + h * if (long) 0.05f else 0.025f), 1.dp.toPx())
    }
}

/** A big, deep print: a dark pit with a raised lip, wide at the front with vague toe dents. */
private fun DrawScope.deepPrint(at: Offset, angle: Float) {
    val w = size.width
    val h = size.height
    rotate(angle, at) {
        val length = h * 0.36f
        val width = w * 0.11f
        val sole = Path().apply {
            moveTo(at.x, at.y - length / 2)
            cubicTo(
                at.x + width * 0.75f,
                at.y - length / 2,
                at.x + width * 0.55f,
                at.y + length * 0.2f,
                at.x + width * 0.3f,
                at.y + length / 2,
            )
            quadraticTo(at.x, at.y + length * 0.58f, at.x - width * 0.3f, at.y + length / 2)
            cubicTo(
                at.x - width * 0.55f,
                at.y + length * 0.2f,
                at.x - width * 0.75f,
                at.y - length / 2,
                at.x,
                at.y - length / 2,
            )
            close()
        }
        translate(2.dp.toPx(), 2.dp.toPx()) { drawPath(sole, MudLip, style = Stroke(3.dp.toPx())) }
        drawPath(sole, Brush.verticalGradient(listOf(MudPit, Color(0xFF3E2D21)), at.y - length / 2, at.y + length / 2))
        drawPath(sole, Ink.copy(alpha = 0.6f), style = Stroke(1.2.dp.toPx()))
        for (k in 0 until 4) {
            val x = at.x + width * (-0.45f + 0.3f * k)
            // The outer toes sit a little further back than the middle ones.
            val y = at.y - length * 0.56f + abs(k - 1.5f) * length * 0.02f
            drawCircle(MudPit, width * 0.12f, Offset(x, y))
            drawCircle(Ink.copy(alpha = 0.5f), width * 0.12f, Offset(x, y), style = Stroke(1.dp.toPx()))
        }
    }
}

/** A faint, shallow print, barely pressed in. */
private fun DrawScope.shallowPrint(at: Offset, angle: Float) {
    rotate(angle, at) {
        val s = Size(size.width * 0.08f, size.height * 0.20f)
        drawOval(MudPit.copy(alpha = 0.3f), at - Offset(s.width / 2, s.height / 2), s)
        drawOval(MudLip.copy(alpha = 0.4f), at - Offset(s.width / 2, s.height / 2), s, style = Stroke(1.dp.toPx()))
    }
}

/** Splayed toes ending in scratches, either side of a round pad. */
private fun DrawScope.clawedPrint(at: Offset, angle: Float) {
    val r = size.height * 0.06f
    rotate(angle, at) {
        drawOval(MudPit.copy(alpha = 0.8f), at - Offset(r, r * 0.8f), Size(r * 2, r * 1.6f))
        for (k in 0 until 5) {
            val a = (-60f + 30f * k) * PI.toFloat() / 180f
            val toe = at + Offset(sin(a), -cos(a)) * (r * 2.1f)
            drawLine(
                MudPit.copy(alpha = 0.8f),
                at + Offset(sin(a), -cos(a)) * r,
                toe,
                strokeWidth = r * 0.45f,
                cap = StrokeCap.Round,
            )
            drawLine(
                Ink.copy(alpha = 0.7f),
                toe,
                toe + Offset(sin(a), -cos(a)) * (r * 0.8f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** A big cat's print: a broad, three-lobed heel pad and four round toes in an arc, and no claws. */
private fun DrawScope.paddedPrint(at: Offset, angle: Float) {
    val r = size.height * 0.05f
    rotate(angle, at) {
        val pad = Path().apply {
            moveTo(at.x - r * 1.5f, at.y + r * 0.2f)
            cubicTo(
                at.x - r * 1.5f,
                at.y - r * 1.1f,
                at.x + r * 1.5f,
                at.y - r * 1.1f,
                at.x + r * 1.5f,
                at.y + r * 0.2f,
            )
            quadraticTo(at.x + r * 1.3f, at.y + r * 1.3f, at.x + r * 0.5f, at.y + r * 1.0f)
            quadraticTo(at.x, at.y + r * 1.5f, at.x - r * 0.5f, at.y + r * 1.0f)
            quadraticTo(at.x - r * 1.3f, at.y + r * 1.3f, at.x - r * 1.5f, at.y + r * 0.2f)
            close()
        }
        drawPath(pad, MudPit.copy(alpha = 0.8f))
        drawPath(pad, MudLip.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        for (k in 0 until 4) {
            val a = (-48f + 32f * k) * PI.toFloat() / 180f
            val toe = at + Offset(sin(a) * r * 2.0f, -cos(a) * r * 2.1f - r * 0.4f)
            drawOval(MudPit.copy(alpha = 0.8f), toe - Offset(r * 0.5f, r * 0.62f), Size(r, r * 1.24f))
            drawOval(
                MudLip.copy(alpha = 0.6f),
                toe - Offset(r * 0.5f, r * 0.62f),
                Size(r, r * 1.24f),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}

/**
 * A print drawn from its shape in the scene's trail (see [printShape]), [scale] pixels to the metre,
 * pressed into the mud like the others.
 */
private fun DrawScope.shapedPrint(trait: String?, at: Offset, angle: Float, pxPerMeter: Float) {
    val shape = printShape(trait)
    translate(at.x, at.y) {
        rotate(angle, Offset.Zero) {
            scale(pxPerMeter, pxPerMeter, Offset.Zero) {
                shape.pits.forEach { drawPath(it, MudPit.copy(alpha = 0.85f)) }
            }
            scale(pxPerMeter * 1.04f, pxPerMeter * 1.04f, Offset.Zero) {
                shape.pits.forEach {
                    drawPath(it, MudLip.copy(alpha = 0.35f), style = Stroke(1.dp.toPx() / pxPerMeter))
                }
            }
        }
    }
}

/** A cloven hoof: two halves with a gap between. */
private fun DrawScope.hoofPrint(at: Offset, angle: Float) {
    val w = size.width * 0.035f
    val l = size.height * 0.13f
    rotate(angle, at) {
        for (side in listOf(-1f, 1f)) {
            val half = Path().apply {
                val inner = at.x + side * w * 0.2f
                val outer = at.x + side * w * 1.2f
                moveTo(inner, at.y - l / 2)
                quadraticTo(outer, at.y - l * 0.4f, outer, at.y + l * 0.1f)
                quadraticTo(outer, at.y + l / 2, inner, at.y + l / 2)
                close()
            }
            drawPath(half, MudPit.copy(alpha = 0.85f))
            drawPath(half, MudLip.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        }
    }
}

// ---- Recordings -------------------------------------------------------------------------------

/** The recorder's screen: a grid and the sound's trace across it. */
/** The words of the sung line in a [VOICE] recording: where each starts and ends, and its pitch. */
private val SUNG_WORDS = listOf(
    Triple(0.08f, 0.15f, 300f),
    Triple(0.17f, 0.24f, 340f),
    Triple(0.26f, 0.38f, 380f),
    Triple(0.50f, 0.57f, 340f),
    Triple(0.59f, 0.66f, 300f),
    Triple(0.68f, 0.86f, 260f),
)

private fun DrawScope.drawRecording(trait: String?, text: TextMeasurer) {
    val w = size.width
    val h = size.height
    drawRect(Screen)
    for (k in 1 until 8) drawLine(Signal.copy(alpha = 0.08f), Offset(w * k / 8f, 0f), Offset(w * k / 8f, h), 1f)
    for (k in 1 until 6) drawLine(Signal.copy(alpha = 0.08f), Offset(0f, h * k / 6f), Offset(w, h * k / 6f), 1f)
    val middle = h * 0.56f
    drawLine(Signal.copy(alpha = 0.25f), Offset(0f, middle), Offset(w, middle), 1f)

    fun level(x: Float): Float = when (trait) {
        SHRILL -> {
            val bursts = listOf(0.22f, 0.30f, 0.58f, 0.80f).sumOf { c -> exp(-((x - c) / 0.025f).pow(2)).toDouble() }
            bursts.toFloat() * sin(x * 520f) * 0.95f
        }
        HOWL -> {
            val swell = sin(PI.toFloat() * ((x - 0.08f) / 0.84f).coerceIn(0f, 1f)).coerceAtLeast(0f).pow(1.4f)
            swell * sin(x * 110f + 6f * sin(x * 5f)) * 0.85f
        }
        SPLASH -> {
            val hit = if (x < 0.38f) 0f else exp(-(x - 0.38f) * 9f)
            hit * paperNoise(81, (x * 600).toInt()) * 0.95f
        }
        // A line of song: separate words, each a steady note with a soft start and end, the pitch
        // stepping up and down from word to word, and a breath between phrases.
        VOICE -> SUNG_WORDS.sumOf { (start, end, pitch) ->
            val t = ((x - start) / (end - start)).coerceIn(0f, 1f)
            val swell = if (x < start || x > end) 0f else sin(PI.toFloat() * t).coerceAtLeast(0f).pow(0.5f)
            (swell * sin(x * pitch)).toDouble()
        }.toFloat() * 0.7f
        // Sharp taps at a steady beat, each dying away fast, like a hammer on rock.
        KNOCK -> {
            val beat = 0.085f
            val since = ((x - 0.06f) % beat + beat) % beat
            if (x < 0.06f || x > 0.92f) 0f else exp(-since * 140f) * sin(x * 900f) * 0.9f
        }
        // Soft sobs, each swelling and falling away, getting weaker, with breathy hiss between.
        WEEP -> {
            val sob = 0.2f
            val u = ((x - 0.08f) % sob + sob) % sob / sob
            val k = ((x - 0.08f) / sob).toInt()
            if (x < 0.08f || k >= 4) {
                0f
            } else if (u < 0.62f) {
                sin(PI.toFloat() * u / 0.62f) * sin(x * 260f) * (0.6f - 0.08f * k)
            } else {
                paperNoise(83, (x * 600).toInt()) * 0.12f
            }
        }
        // A run of quick bursts that swell, then shrink and spread out, and a long one to finish.
        LAUGH -> (0 until 9).sumOf { k ->
            val start = 0.06f + 0.076f * k + 0.0024f * k * (k - 1)
            val long = if (k == 8) 0.15f else 0.062f
            val u = (x - start) / long
            val size = if (k < 3) 0.7f + 0.15f * k else 1f - 0.09f * (k - 2)
            if (u < 0f || u > 1f) 0.0 else (sin(PI.toFloat() * u) * size * sin(x * (430f - 18f * k))).toDouble()
        }.toFloat() * 0.95f
        // One short, rough burst, loud at once and gone fast, then a smaller one after a pause.
        BARK -> listOf(0.24f to 1f, 0.58f to 0.55f).sumOf { (start, size) ->
            val u = x - start
            val long = 0.09f * size + 0.025f
            if (u < 0f || u > long) {
                0.0
            } else {
                val env = (u / 0.006f).coerceAtMost(1f) * exp(-u * 18f) * sin(PI.toFloat() * u / long)
                (env * size * (0.7f * sin(x * 420f) + 0.5f * paperNoise(84, (x * 600).toInt()))).toDouble()
            }
        }.toFloat() * 1.1f
        else -> paperNoise(82, (x * 600).toInt()) * 0.02f
    }
    val trace = Path().apply {
        val steps = 600
        for (k in 0..steps) {
            val x = k / steps.toFloat()
            val y = middle - level(x) * h * 0.34f
            if (k == 0) moveTo(0f, y) else lineTo(x * w, y)
        }
    }
    drawPath(trace, Signal.copy(alpha = 0.25f), style = Stroke(4.dp.toPx(), join = StrokeJoin.Round))
    drawPath(trace, Signal, style = Stroke(1.2.dp.toPx(), join = StrokeJoin.Round))

    val style = TextStyle(fontFamily = FieldFont, fontSize = 10.sp, color = Signal.copy(alpha = 0.85f))
    drawCircle(Warning, 3.dp.toPx(), Offset(w * 0.04f, h * 0.08f))
    label(text, "REC  02:14:37", Offset(w * 0.07f, h * 0.035f), style)
    label(
        text,
        if (trait == SHRILL ||
            trait == HOWL ||
            trait == SPLASH ||
            trait == VOICE ||
            trait == KNOCK ||
            trait == WEEP ||
            trait == LAUGH ||
            trait == BARK
        ) {
            "-12 dB"
        } else {
            "-60 dB"
        },
        Offset(w * 0.80f, h * 0.035f),
        style,
    )
}

// ---- Trail cam --------------------------------------------------------------------------------

/** A grainy night-vision still, stamped with the camera's clock. */
private fun DrawScope.drawTrailCam(trait: String?, text: TextMeasurer) {
    val w = size.width
    val h = size.height
    val ground = h * 0.66f
    drawRect(Brush.verticalGradient(listOf(NightGreen, Color(0xFF213826)), endY = ground))
    drawRect(Brush.verticalGradient(listOf(NightGround, Color(0xFF243A29)), ground, h), Offset(0f, ground))
    // Trunks either side, black against the infrared.
    drawRect(Color(0xFF07100A), Offset(w * 0.04f, 0f), Size(w * 0.07f, ground + h * 0.06f))
    drawRect(Color(0xFF07100A), Offset(w * 0.86f, 0f), Size(w * 0.05f, ground + h * 0.03f))

    val area = Rect(w * 0.22f, h * 0.18f, w * 0.80f, ground + h * 0.06f)
    when (trait) {
        LOW -> blurredFigure(
            shapePath(
                LOW_LONG,
                fit(
                    LOW_LONG,
                    Rect(
                        area.left,
                        ground - h * 0.18f,
                        area.right,
                        ground + h * 0.06f,
                    ),
                ),
            ),
        )
        UPRIGHT -> blurredFigure(shapePath(BIPED, fit(BIPED, area)))
        SHADOW -> {
            // Only the shadow of something passing over, sweeping the ground.
            val shadow = blobPath(Offset(w * 0.52f, ground + h * 0.12f), Size(w * 0.36f, h * 0.09f), 91, lumps = 11)
            for (k in 0 until 4) {
                translate(w * 0.025f * k, 0f) { drawPath(shadow, Color.Black.copy(alpha = 0.22f)) }
            }
        }
        GLOW -> {
            val box = fit(TWO_LEGS, area)
            drawCircle(
                Brush.radialGradient(
                    listOf(NightPale.copy(alpha = 0.55f), Color.Transparent),
                    center = box.center,
                    radius = box.height * 0.7f,
                ),
                radius = box.height * 0.7f,
                center = box.center,
            )
            drawPath(shapePath(TWO_LEGS, box), NightPale.copy(alpha = 0.95f))
        }
        else -> Unit
    }
    // Grass in front, hiding where things meet the ground.
    for (k in 0 until 50) {
        val x = w * k / 50f + w * 0.01f * paperNoise(92, k)
        val tall = h * (0.06f + 0.06f * abs(paperNoise(93, k)))
        drawLine(
            Color(0xFF0B160E),
            Offset(x, h * 0.9f),
            Offset(
                x + w * 0.01f * paperNoise(94, k),
                ground + h * 0.12f - tall,
            ),
            2.dp.toPx(),
            StrokeCap.Round,
        )
    }
    // Grain.
    for (k in 0 until 260) {
        val at = Offset(w * (0.5f + 0.5f * paperNoise(95, k)), h * (0.5f + 0.5f * paperNoise(96, k)))
        drawCircle(NightPale.copy(alpha = 0.12f), 0.8.dp.toPx(), at)
    }
    drawRect(Color.Black.copy(alpha = 0.75f), Offset(0f, h * 0.88f), Size(w, h * 0.12f))
    val style = TextStyle(fontFamily = FieldFont, fontSize = 10.sp, color = NightPale)
    label(text, "CAM 02   03:47:12 AM   41°F", Offset(w * 0.04f, h * 0.895f), style)
    label(text, "IR", Offset(w * 0.04f, h * 0.03f), style)
}

/** A dark shape on the trail cam, smeared by its own movement. */
private fun DrawScope.blurredFigure(shape: Path) {
    for (k in 3 downTo 1) {
        translate(-size.width * 0.018f * k, 0f) { drawPath(shape, Color(0xFF050A06).copy(alpha = 0.2f)) }
    }
    drawPath(shape, Color(0xFF050A06).copy(alpha = 0.9f))
}

// ---- Witness sketches -------------------------------------------------------------------------

/** A page of lined paper with the witness's pencil drawing on it. */
private fun DrawScope.drawSketch(trait: String?, text: TextMeasurer) {
    val w = size.width
    val h = size.height
    var y = h * 0.1f
    while (y < h) {
        drawLine(BluePencil.copy(alpha = 0.18f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
        y += h * 0.1f
    }
    drawLine(RedPencil.copy(alpha = 0.3f), Offset(w * 0.08f, 0f), Offset(w * 0.08f, h), 1.dp.toPx())

    val area = Rect(w * 0.16f, h * 0.08f, w * 0.92f, h * 0.86f)
    when (trait) {
        HUMPS -> sketchHumps(area)
        SMUDGE -> sketchSmudge(area)
        HUNCHED -> pencil(shapePath(HUNCHED_BEAST, fit(HUNCHED_BEAST, area)))
        WINGED -> pencil(shapePath(WINGED_FIGURE, fit(WINGED_FIGURE, area)))
        LIZARD -> pencil(shapePath(LIZARD_BODY, fit(LIZARD_BODY, area)))
        LEGS -> pencil(shapePath(TWO_LEGS, fit(TWO_LEGS, area)))
        HORNED -> {
            val box = fit(BIPED, Rect(area.left, area.top + h * 0.1f, area.right, area.bottom))
            pencil(shapePath(BIPED, box))
            for (side in listOf(-1f, 1f)) {
                // Each horn sweeps out from the top of the head and curls up to a point.
                val x = { f: Float -> box.left + box.width * (0.5f + side * f) }
                val y = { f: Float -> box.top + box.height * f }
                val horn = Path().apply {
                    moveTo(x(0.04f), y(0.04f))
                    quadraticTo(x(0.22f), y(0.04f), x(0.26f), y(-0.12f))
                    quadraticTo(x(0.16f), y(-0.01f), x(0.09f), y(0.08f))
                    close()
                }
                drawPath(horn, Graphite.copy(alpha = 0.55f))
                drawPath(horn, Graphite, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
            }
        }
        HORNED_BEAST -> {
            val box = fit(FOUR_LEGS, Rect(area.left, area.top + h * 0.12f, area.right, area.bottom))
            pencil(shapePath(FOUR_LEGS, box))
            // The far horn first, a little ahead of the near one. Each curves up and back to a point.
            for (root in listOf(0.135f, 0.215f)) {
                val x = { f: Float -> box.left + box.width * (root + f) }
                val y = { f: Float -> box.top + box.height * f }
                val horn = Path().apply {
                    moveTo(x(-0.03f), y(0.32f))
                    quadraticTo(x(-0.07f), y(0.12f), x(0.04f), y(0.02f))
                    quadraticTo(x(0.00f), y(0.15f), x(0.025f), y(0.30f))
                    close()
                }
                drawPath(horn, Graphite.copy(alpha = 0.55f))
                drawPath(horn, Graphite, style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
            }
        }
        TURTLE -> {
            // Only the gist: a big round hump, four sticks for legs and a scribbled loop where a head might be.
            val box = fit(HUMP_ON_LEGS, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(HUMP_ON_LEGS, box))
            val stick = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for ((x, foot) in listOf(0.22f to 0.93f, 0.36f to 0.99f, 0.66f to 0.95f, 0.82f to 0.98f)) {
                val leg = Path().apply {
                    moveTo(at(x, 0.72f).x, at(x, 0.72f).y)
                    lineTo(at(x + 0.015f, foot).x, at(x + 0.015f, foot).y)
                    lineTo(at(x - 0.04f, foot + 0.01f).x, at(x - 0.04f, foot + 0.01f).y)
                }
                drawPath(leg, Graphite.copy(alpha = 0.9f), style = stick)
            }
            drawOval(
                Graphite.copy(alpha = 0.9f),
                topLeft = at(-0.03f, 0.50f),
                size = Size(box.width * 0.11f, box.height * 0.13f),
                style = Stroke(1.5.dp.toPx()),
            )
        }
        TUFT -> {
            // Only the gist: a lump, two sticks for legs and a zigzag of hair. No face, and no feet worth the name.
            val box = fit(LUMP, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(LUMP, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for ((x, foot) in listOf(0.38f to 0.97f, 0.62f to 0.99f)) {
                val heel = at(x - 0.02f, foot)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.73f), heel, line.width, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), heel, at(x - 0.12f, foot), line.width, StrokeCap.Round)
            }
            val hair = Path().apply {
                moveTo(at(0.38f, 0.18f).x, at(0.38f, 0.18f).y)
                val up = listOf(at(0.36f, 0.04f), at(0.49f, 0f), at(0.64f, 0.03f))
                val down = listOf(at(0.46f, 0.15f), at(0.56f, 0.14f), at(0.67f, 0.17f))
                for ((tip, dip) in up zip down) {
                    lineTo(tip.x, tip.y)
                    lineTo(dip.x, dip.y)
                }
            }
            drawPath(hair, Graphite.copy(alpha = 0.9f), style = line)
        }
        MANE -> {
            // Only the gist: a sack on four sticks, and one long scribble round and round where the hair was.
            val box = fit(SHAGGY_SACK, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(SHAGGY_SACK, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for ((x, foot) in listOf(0.24f to 0.97f, 0.40f to 0.94f, 0.70f to 0.99f, 0.86f to 0.95f)) {
                val heel = at(x - 0.02f, foot)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.58f), heel, line.width, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), heel, at(x - 0.07f, foot), line.width, StrokeCap.Round)
            }
            val scribble = Path()
            for (i in 0..SCRIBBLE_STEPS) {
                // Loops drifting along the front of the body, each a little off the last.
                val turn = i / 12f * 2 * PI.toFloat()
                val drift = i / SCRIBBLE_STEPS.toFloat()
                val reach = 0.75f + 0.25f * sin(turn * 0.37f)
                val p = at(0.20f + 0.26f * drift + 0.17f * reach * cos(turn), 0.42f + 0.33f * reach * sin(turn))
                if (i == 0) scribble.moveTo(p.x, p.y) else scribble.lineTo(p.x, p.y)
            }
            drawPath(scribble, Graphite.copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
        }
        HAYSTACK -> {
            // Only the gist: a heap, a lot of lines down it, and two feet. No face and no arms.
            val box = fit(HEAP, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(HEAP, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (x in listOf(0.34f, 0.64f)) {
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.87f), at(x, 0.98f), line.width, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.98f), at(x - 0.15f, 0.98f), line.width, StrokeCap.Round)
            }
            val hair = Path()
            for (i in 0 until 13) {
                val u = (i - 6) / 6f
                val from = at(0.50f + u * 0.14f, 0.09f + 0.07f * abs(u) + 0.05f * (i % 3))
                val bend = at(0.50f + u * 0.34f, 0.40f)
                val to = at(0.50f + u * 0.37f, 0.80f - 0.07f * (i * 5 % 4))
                hair.moveTo(from.x, from.y)
                hair.quadraticTo(bend.x, bend.y, to.x, to.y)
            }
            drawPath(hair, Graphite.copy(alpha = 0.8f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }
        EARS -> {
            // Only the gist: a circle, two long loops, and two sticks for a body that ran out of paper. No face.
            val mid = Offset(area.center.x, area.top + area.height * 0.34f)
            val r = area.height * 0.25f
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for ((grow, alpha) in listOf(1f to 0.9f, 1.07f to 0.45f)) {
                drawCircle(Graphite.copy(alpha = alpha), r * grow, mid, style = line)
                for (side in listOf(-1f, 1f)) {
                    val root = mid + Offset(side * r * 0.86f, -r * 0.5f)
                    val tip = mid + Offset(side * r * 1.55f * grow, r * 1.75f * grow)
                    val ear = Path().apply {
                        moveTo(root.x, root.y)
                        cubicTo(root.x + side * r * 1.3f, root.y, tip.x + side * r * 0.6f, tip.y, tip.x, tip.y)
                        cubicTo(tip.x - side * r * 0.6f, tip.y, root.x + side * r * 0.1f, mid.y + r, root.x, root.y)
                    }
                    drawPath(ear, Graphite.copy(alpha = alpha), style = line)
                }
            }
            for (side in listOf(-1f, 1f)) {
                val top = mid + Offset(side * r * 0.3f, r * 1.02f)
                val foot = top + Offset(side * r * 0.1f, r * 1.4f)
                drawLine(Graphite.copy(alpha = 0.9f), top, foot, line.width, StrokeCap.Round)
            }
        }
        JAWS -> {
            // Only the gist: two wavy lines that meet at the back, and a pair of jaws. No eye and no fins.
            val half = minOf(area.width / 2.2f, area.height) / 2
            val corner = Offset(half * 2.2f, half)
            val box = Rect(area.center - corner, area.center + corner)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val wiggle = { edge: Float ->
                Path().apply {
                    for (n in 0..60) {
                        val t = n / 60f
                        val wave = 0.17f * sin(t * 5f * PI.toFloat() + 0.6f) * (0.35f + 0.65f * t)
                        val p = at(0.30f + 0.68f * t, 0.50f + wave + edge * 0.10f * (1f - t))
                        if (n == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                }
            }
            for (edge in listOf(-1f, 1f)) drawPath(wiggle(edge), Graphite.copy(alpha = 0.9f), style = line)
            drawPath(wiggle(-0.8f), Graphite.copy(alpha = 0.4f), style = line)
            // Each jaw is a long wedge, with a zigzag for its teeth.
            for (side in listOf(-1f, 1f)) {
                val hinge = at(0.31f, 0.50f)
                val tip = at(0.03f, 0.50f + side * 0.24f)
                val back = at(0.30f, 0.534f + side * 0.10f)
                val jaw = Path().apply {
                    moveTo(back.x, back.y)
                    lineTo(tip.x, tip.y)
                    for (n in 1..12) {
                        val t = n / 12f
                        val bite = if (n % 2 == 1) -side * box.height * 0.07f * (1f - t * 0.6f) else 0f
                        lineTo(tip.x + (hinge.x - tip.x) * t, tip.y + (hinge.y - tip.y) * t + bite)
                    }
                }
                drawPath(jaw, Graphite.copy(alpha = 0.9f), style = line)
            }
        }
        JUG -> {
            // Only the gist: a tall shape scribbled over with hair, two feet, and a jug held out in front. No face.
            val box = fit(TALL_SCRIBBLE, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(TALL_SCRIBBLE, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (k in 0..6) {
                val x = 0.47f + 0.065f * k
                val top = 0.10f + 0.03f * abs(k - 3)
                val hair = Path().apply {
                    moveTo(at(x, top).x, at(x, top).y)
                    for (n in 1..5) {
                        val y = top + 0.14f * n
                        val side = if ((n + k) % 2 == 0) 0.05f else -0.05f
                        quadraticTo(at(x + side, y).x, at(x, y - 0.07f).y, at(x, y).x, at(x, y).y)
                    }
                }
                drawPath(hair, Graphite.copy(alpha = 0.55f), style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
            }
            for (x in listOf(0.56f, 0.76f)) {
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.90f), at(x, 0.98f), line.width, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.98f), at(x - 0.10f, 0.98f), line.width, StrokeCap.Round)
            }
            val jug = Path().apply {
                moveTo(at(0.17f, 0.36f).x, at(0.17f, 0.36f).y)
                lineTo(at(0.17f, 0.41f).x, at(0.17f, 0.41f).y)
                quadraticTo(at(0.02f, 0.45f).x, at(0.02f, 0.45f).y, at(0.04f, 0.62f).x, at(0.04f, 0.62f).y)
                lineTo(at(0.40f, 0.62f).x, at(0.40f, 0.62f).y)
                quadraticTo(at(0.42f, 0.45f).x, at(0.42f, 0.45f).y, at(0.28f, 0.41f).x, at(0.28f, 0.41f).y)
                lineTo(at(0.28f, 0.36f).x, at(0.28f, 0.36f).y)
                close()
            }
            drawPath(jug, Paper)
            drawPath(jug, Graphite.copy(alpha = 0.9f), style = line)
            val arm = Path().apply {
                moveTo(at(0.62f, 0.38f).x, at(0.62f, 0.38f).y)
                quadraticTo(at(0.56f, 0.60f).x, at(0.56f, 0.60f).y, at(0.24f, 0.55f).x, at(0.24f, 0.55f).y)
            }
            drawPath(arm, Graphite.copy(alpha = 0.9f), style = line)
        }
        LONG_ARMS -> {
            // Only the gist: a lump, two short sticks for legs, and two long ones for arms, gone over twice. No face.
            val box = fit(LUMP_WITH_ARMS, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(LUMP_WITH_ARMS, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for (x in listOf(0.40f, 0.60f)) {
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.70f), at(x, 0.97f), line.width, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, 0.97f), at(x - 0.08f, 0.97f), line.width, StrokeCap.Round)
            }
            for (side in listOf(-1f, 1f)) {
                for ((out, alpha) in listOf(0f to 0.9f, 0.025f to 0.6f)) {
                    val arm = Path().apply {
                        moveTo(at(0.5f + side * 0.20f, 0.24f).x, at(0.5f, 0.24f).y)
                        quadraticTo(
                            at(0.5f + side * (0.44f + out), 0.44f).x,
                            at(0.5f, 0.44f).y,
                            at(0.5f + side * (0.37f + out), 0.96f).x,
                            at(0.5f, 0.96f).y,
                        )
                    }
                    drawPath(arm, Graphite.copy(alpha = alpha), style = line)
                }
            }
        }
        MOUTH -> {
            // Only the gist: a wedge with one great gash of a mouth, gone over twice, and a dot.
            val box = fit(WEDGE, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(WEDGE, box))
            for ((rise, alpha) in listOf(0f to 0.9f, 0.04f to 0.6f)) {
                val gash = Path().apply {
                    moveTo(at(0.02f, 0.60f + rise).x, at(0.02f, 0.60f + rise).y)
                    quadraticTo(
                        at(0.30f, 0.86f + rise).x,
                        at(0.30f, 0.86f + rise).y,
                        at(0.66f, 0.42f - rise).x,
                        at(0.66f, 0.42f - rise).y,
                    )
                    quadraticTo(
                        at(0.30f, 0.56f + rise).x,
                        at(0.30f, 0.56f + rise).y,
                        at(0.02f, 0.60f + rise).x,
                        at(0.02f, 0.60f + rise).y,
                    )
                }
                if (rise == 0f) drawPath(gash, Graphite.copy(alpha = 0.45f))
                drawPath(gash, Graphite.copy(alpha = alpha), style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
            }
            drawCircle(Graphite.copy(alpha = 0.9f), 3.dp.toPx(), at(0.24f, 0.30f))
        }
        THREE_LEGS -> {
            // Only the gist: a lump, and three sticks for legs. No face and no arms.
            val box = fit(LUMP, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(LUMP, box))
            val line = 2.dp.toPx()
            val legs = listOf(Triple(0.26f, 0.68f, 0.96f), Triple(0.50f, 0.74f, 0.99f), Triple(0.76f, 0.70f, 0.95f))
            for ((x, y, foot) in legs) {
                val heel = at(x + (x - 0.5f) * 0.7f, foot)
                drawLine(Graphite.copy(alpha = 0.9f), at(x, y), heel, line, StrokeCap.Round)
                drawLine(Graphite.copy(alpha = 0.9f), heel, heel - Offset(box.width * 0.10f, 0f), line, StrokeCap.Round)
            }
        }
        MAN -> pencil(shapePath(BIPED, fit(BIPED, area)))
        DOG -> {
            // Man-shaped, but with pointed ears and a long muzzle out to one side.
            val box = fit(BIPED, Rect(area.left, area.top + h * 0.1f, area.right, area.bottom))
            val x = { f: Float -> box.left + box.width * f }
            val y = { f: Float -> box.top + box.height * f }
            val head = Path().apply {
                moveTo(x(0.43f), y(0.05f))
                lineTo(x(0.45f), y(-0.08f))
                lineTo(x(0.50f), y(0.02f))
                lineTo(x(0.56f), y(-0.08f))
                lineTo(x(0.58f), y(0.05f))
                lineTo(x(0.58f), y(0.15f))
                lineTo(x(0.44f), y(0.15f))
                lineTo(x(0.22f), y(0.12f))
                lineTo(x(0.22f), y(0.09f))
                close()
            }
            pencil(shapePath(BIPED, box))
            pencil(head)
        }
        CAT -> pencil(shapePath(BIG_CAT, fit(BIG_CAT, area)))
        HOOP -> sketchHoop(area)
        TENTACLES -> sketchTentacles(area)
        SPIDER -> sketchSpider(area)
        PENGUIN -> {
            val box = fit(PENGUIN_BODY, area)
            pencil(shapePath(PENGUIN_BODY, box))
            pencil(shapePath(PENGUIN_FLIPPER, box))
            drawCircle(Graphite, box.width * 0.035f, Offset(box.left + box.width * 0.33f, box.top + box.height * 0.10f))
        }
        MELON -> sketchMelon(area)
        SERPENT -> sketchSerpent(area)
        WORM -> {
            // Only the gist: a sausage, a dot and a smile. No fin and no tail.
            val box = fit(SAUSAGE, area)
            val at = { x: Float, y: Float -> Offset(box.left + box.width * x, box.top + box.height * y) }
            pencil(shapePath(SAUSAGE, box))
            val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            for ((drop, alpha) in listOf(0f to 0.9f, 0.05f to 0.6f)) {
                val from = at(0.05f, 0.40f + drop)
                val dip = at(0.16f, 0.68f + drop)
                val to = at(0.27f, 0.32f + drop)
                val smile = Path().apply {
                    moveTo(from.x, from.y)
                    quadraticTo(dip.x, dip.y, to.x, to.y)
                }
                drawPath(smile, Graphite.copy(alpha = alpha), style = line)
            }
            drawCircle(Graphite.copy(alpha = 0.9f), 3.dp.toPx(), at(0.16f, 0.24f))
        }
        PIG -> sketchPig(area)
        FROG -> {
            val box = fit(FROG_MAN, area)
            val x = { f: Float -> box.left + box.width * f }
            val y = { f: Float -> box.top + box.height * f }
            pencil(shapePath(FROG_MAN, box))
            // The mouth right across the head, and the pupils in the bulging eyes.
            val mouth = Path().apply {
                moveTo(x(0.17f), y(0.21f))
                quadraticTo(x(0.50f), y(0.28f), x(0.83f), y(0.21f))
            }
            drawPath(mouth, Graphite, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
            for (eye in listOf(0.31f, 0.69f)) drawCircle(Graphite, box.width * 0.035f, Offset(x(eye), y(0.08f)))
        }
        else -> Unit
    }
    label(
        text,
        if (trait == SMUDGE) "it was too dark" else "what I saw",
        Offset(w * 0.12f, h * 0.88f),
        TextStyle(fontFamily = HandFont, fontSize = 14.sp, color = Graphite.copy(alpha = 0.8f)),
    )
}

/**
 * The Dover Demon as a witness draws it: a stick of a body under a head as big as the rest of it,
 * shaped like a melon on end, with two big round eyes and nothing else for a face, and long thin
 * fingers trailing from each hand.
 */
private fun DrawScope.sketchMelon(area: Rect) {
    val box = fit(THIN_BODY, area)
    val x = { f: Float -> box.left + box.width * f }
    val y = { f: Float -> box.top + box.height * f }
    pencil(shapePath(THIN_BODY, box))
    val head = Path().apply { addOval(Rect(x(0.14f), y(0.0f), x(0.86f), y(0.47f))) }
    pencil(head)
    for (eye in listOf(0.36f, 0.64f)) {
        drawCircle(Graphite, box.width * 0.1f, Offset(x(eye), y(0.27f)))
        drawCircle(Paper, box.width * 0.03f, Offset(x(eye) - box.width * 0.03f, y(0.255f)))
    }
    val stroke = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round)
    for ((hand, side) in listOf(0.27f to -1f, 0.73f to 1f)) {
        for (k in 0 until 3) {
            val spread = (k - 1) * 0.04f
            val finger = Path().apply {
                moveTo(x(hand), y(0.86f))
                quadraticTo(x(hand + spread + side * 0.02f), y(0.91f), x(hand + spread * 1.6f + side * 0.01f), y(0.95f))
            }
            drawPath(finger, Graphite, style = stroke)
        }
    }
}

/**
 * A man's body with a pig's head set on it, seen from the front: a wide face with heavy jowls, two
 * pointed ears tipping outward, small dots for eyes and a flat, round snout with two nostrils.
 */
private fun DrawScope.sketchPig(area: Rect) {
    val box = fit(BIPED, Rect(area.left, area.top + size.height * 0.08f, area.right, area.bottom))
    val x = { f: Float -> box.left + box.width * f }
    val y = { f: Float -> box.top + box.height * f }
    pencil(shapePath(BIPED, box))
    val head = Path().apply {
        moveTo(x(0.50f), y(-0.04f))
        cubicTo(x(0.64f), y(-0.04f), x(0.68f), y(0.04f), x(0.69f), y(0.10f))
        cubicTo(x(0.70f), y(0.17f), x(0.60f), y(0.21f), x(0.50f), y(0.21f))
        cubicTo(x(0.40f), y(0.21f), x(0.30f), y(0.17f), x(0.31f), y(0.10f))
        cubicTo(x(0.32f), y(0.04f), x(0.36f), y(-0.04f), x(0.50f), y(-0.04f))
        close()
    }
    // Paper behind the head first, so the body's outline doesn't show through the face.
    drawPath(head, Paper)
    pencil(head)
    for (side in listOf(-1f, 1f)) {
        val out = { f: Float -> x(0.5f + side * f) }
        val ear = Path().apply {
            moveTo(out(0.07f), y(-0.03f))
            quadraticTo(out(0.14f), y(-0.11f), out(0.27f), y(-0.10f))
            quadraticTo(out(0.26f), y(-0.01f), out(0.17f), y(0.03f))
            close()
        }
        drawPath(ear, Paper)
        pencil(ear)
        drawCircle(Graphite, box.width * 0.02f, Offset(out(0.09f), y(0.055f)))
    }
    val snout = Path().apply { addOval(Rect(x(0.40f), y(0.09f), x(0.60f), y(0.165f))) }
    drawPath(snout, Paper)
    drawPath(snout, Graphite, style = Stroke(1.5.dp.toPx()))
    for (nostril in listOf(0.46f, 0.54f)) drawCircle(Graphite, box.width * 0.02f, Offset(x(nostril), y(0.127f)))
}

/** A snake bent into a hoop, the head biting down on the tail, with lines to show it rolling. */
private fun DrawScope.sketchHoop(area: Rect) {
    val r = minOf(area.width, area.height) * 0.36f
    val c = Offset(area.center.x + r * 0.15f, area.center.y)
    val thick = r * 0.24f
    val ring = Path().apply {
        addOval(Rect(c - Offset(r + thick / 2, r + thick / 2), Size((r + thick / 2) * 2, (r + thick / 2) * 2)))
        addOval(Rect(c - Offset(r - thick / 2, r - thick / 2), Size((r - thick / 2) * 2, (r - thick / 2) * 2)))
        fillType = PathFillType.EvenOdd
    }
    pencil(ring)
    // The head at the top, a little wider than the body, biting the tail.
    val head = Path().apply {
        addOval(Rect(Offset(c.x - r * 0.42f, c.y - r - thick * 0.9f), Size(r * 0.5f, thick * 1.8f)))
    }
    pencil(head)
    drawCircle(Graphite, thick * 0.12f, Offset(c.x - r * 0.3f, c.y - r - thick * 0.2f))
    // Speed lines behind it.
    for (k in 0 until 3) {
        val yy = c.y - r * 0.5f + k * r * 0.5f
        drawLine(
            Graphite.copy(alpha = 0.6f),
            Offset(c.x + r * 1.35f, yy),
            Offset(c.x + r * 1.75f, yy),
            1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * A long snake up in the air: its body runs in waves from a blunt head down to a thin tail, with
 * clouds round it and the treetops small along the bottom of the page.
 */
private fun DrawScope.sketchSerpent(area: Rect) {
    val thick = area.height * 0.06f
    val steps = 60
    val left = area.left + area.width * 0.14f
    val span = area.width * 0.82f
    val middle = area.top + area.height * 0.42f
    val spine = (0..steps).map { k ->
        val f = k / steps.toFloat()
        // The bends grow from the neck back.
        val swing = area.height * (0.05f + 0.1f * minOf(1f, f * 2f))
        Offset(left + span * f, middle + swing * sin(f * 3.6f * PI.toFloat()))
    }
    val upper = mutableListOf<Offset>()
    val lower = mutableListOf<Offset>()
    spine.forEachIndexed { k, p ->
        val along = spine[minOf(steps, k + 1)] - spine[maxOf(0, k - 1)]
        val length = hypot(along.x, along.y)
        val f = k / steps.toFloat()
        val half = thick * (0.7f + 0.3f * minOf(1f, f * 4f)) * (1f - f.pow(3)) + thick * 0.06f
        val across = Offset(along.y / length, -along.x / length) * half
        upper += p + across
        lower += p - across
    }
    val body = Path().apply {
        (upper + lower.reversed()).forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    val neck = spine.first()
    val skull = Rect(neck + Offset(-thick * 2.7f, -thick * 1.3f), Size(thick * 3.4f, thick * 2.3f))
    val head = Path().apply { addOval(skull) }
    pencil(Path.combine(PathOperation.Union, body, head))
    drawCircle(Graphite, thick * 0.26f, neck + Offset(-thick * 1.4f, -thick * 0.5f))

    val line = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    // A cloud above and one below, each a row of bumps on a flat base.
    for ((x, y) in listOf(0.62f to 0.1f, 0.2f to 0.72f)) {
        val bump = area.width * 0.06f
        val cloud = Path().apply {
            moveTo(area.left + area.width * x, area.top + area.height * y)
            repeat(3) { relativeQuadraticTo(bump / 2, -bump * 1.1f, bump, 0f) }
            close()
        }
        drawPath(cloud, Graphite.copy(alpha = 0.6f), style = line)
    }
    // Treetops, far below.
    val tree = area.width / 14
    val woods = Path().apply {
        moveTo(area.left, area.bottom)
        repeat(14) { k -> relativeQuadraticTo(tree / 2, -tree * (0.7f + 0.35f * (k % 3)), tree, 0f) }
    }
    drawPath(woods, Graphite.copy(alpha = 0.7f), style = line)
}

/**
 * A spider from above: a round, hairy body and a smaller head, eight legs bent at the knee and
 * splayed out all round, and short bristles scribbled along its edge.
 */
private fun DrawScope.sketchSpider(area: Rect) {
    val r = minOf(area.width, area.height) * 0.17f
    val body = Offset(area.center.x + r * 0.35f, area.center.y + r * 0.1f)
    val head = Offset(body.x - r * 1.25f, body.y - r * 0.05f)
    val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Four legs a side: out and up to the knee, then down and out to the foot.
    for (side in listOf(-1f, 1f)) {
        for (k in 0 until 4) {
            val root = Offset(head.x + r * (0.55f + 0.2f * k), head.y + side * r * 0.35f)
            val spread = (-50f + 33f * k) * PI.toFloat() / 180f
            val knee = Offset(
                root.x + cos(spread) * r * 1.0f - r * 0.2f,
                root.y + side * (r * 0.95f + sin(abs(spread)) * r * 0.2f),
            )
            val foot = Offset(knee.x + cos(spread) * r * 1.15f - r * 0.3f * (1 - k / 3f), knee.y + side * r * 0.75f)
            val leg = Path().apply {
                moveTo(root.x, root.y)
                quadraticTo((root.x + knee.x) / 2, knee.y - side * r * 0.15f, knee.x, knee.y)
                lineTo(foot.x, foot.y)
            }
            drawPath(leg, Graphite, style = stroke)
            translate(1.dp.toPx(), -0.6.dp.toPx()) {
                drawPath(leg, Graphite.copy(alpha = 0.35f), style = Stroke(1.dp.toPx()))
            }
        }
    }
    val abdomen = Path().apply { addOval(Rect(body, r)) }
    val front = Path().apply { addOval(Rect(head, r * 0.62f)) }
    pencil(abdomen)
    pencil(front)
    // Bristles round the body.
    for (k in 0 until 22) {
        val a = k / 22f * 2 * PI.toFloat()
        val from = body + Offset(cos(a) * r, sin(a) * r)
        drawLine(
            Graphite.copy(alpha = 0.7f),
            from,
            from + Offset(cos(a + 0.3f), sin(a + 0.3f)) * (r * 0.16f),
            1.dp.toPx(),
        )
    }
    // Two eyes on the head, and fangs.
    for (side in listOf(-1f, 1f)) {
        drawCircle(Graphite, r * 0.08f, head + Offset(-r * 0.25f, side * r * 0.18f))
        drawLine(
            Graphite,
            head + Offset(-r * 0.55f, side * r * 0.12f),
            head + Offset(-r * 0.75f, side * r * 0.05f),
            1.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Arms curling up out of a wavy waterline, thick at the root and thinning to a curl. */
private fun DrawScope.sketchTentacles(area: Rect) {
    val water = area.top + area.height * 0.82f
    for ((k, lean) in listOf(-0.32f, -0.1f, 0.12f, 0.34f).withIndex()) {
        val root = Offset(area.center.x + area.width * lean * 0.7f, water)
        val height = area.height * (0.55f + 0.18f * (k % 2))
        val bend = area.width * 0.16f * if (k % 2 == 0) -1f else 1f
        val tip = Offset(root.x + bend, water - height)
        val arm = Path().apply {
            moveTo(root.x - area.width * 0.035f, root.y)
            cubicTo(
                root.x - area.width * 0.03f,
                root.y - height * 0.5f,
                tip.x - bend * 0.6f,
                tip.y + height * 0.2f,
                tip.x,
                tip.y,
            )
            quadraticTo(tip.x + bend * 0.35f, tip.y + height * 0.08f, tip.x + bend * 0.1f, tip.y + height * 0.16f)
            cubicTo(
                tip.x - bend * 0.3f,
                tip.y + height * 0.3f,
                root.x + area.width * 0.03f,
                root.y - height * 0.4f,
                root.x + area.width * 0.035f,
                root.y,
            )
            close()
        }
        pencil(arm)
    }
    val waves = Path().apply {
        moveTo(area.left, water)
        var x = area.left
        while (x < area.right) {
            quadraticTo(x + area.width * 0.04f, water - area.height * 0.03f, x + area.width * 0.08f, water)
            x += area.width * 0.08f
        }
    }
    drawPath(waves, Graphite, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
}

/** A shape in pencil: a sketchy doubled outline and some shading hatched across it. */
private fun DrawScope.pencil(shape: Path) {
    clipPath(shape) {
        var x = -size.height
        while (x < size.width) {
            drawLine(Graphite.copy(alpha = 0.3f), Offset(x, size.height), Offset(x + size.height, 0f), 1.dp.toPx())
            x += 5.dp.toPx()
        }
    }
    drawPath(shape, Graphite.copy(alpha = 0.9f), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
    translate(1.2.dp.toPx(), -0.8.dp.toPx()) {
        drawPath(shape, Graphite.copy(alpha = 0.35f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
    }
}

/** Humps breaking the surface, and a long neck with a small head at one end. */
private fun DrawScope.sketchHumps(area: Rect) {
    val water = area.top + area.height * 0.7f
    val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val waves = Path().apply {
        moveTo(area.left, water)
        var x = area.left
        while (x < area.right) {
            x += area.width * 0.06f
            quadraticTo(x - area.width * 0.03f, water + area.height * 0.03f, x, water)
        }
    }
    listOf(0.42f to 0.12f, 0.62f to 0.1f, 0.80f to 0.075f).forEach { (cx, r) ->
        val hump = Path().apply {
            moveTo(area.left + area.width * (cx - r), water)
            cubicTo(
                area.left + area.width * (cx - r),
                water - area.height * r * 2.6f,
                area.left + area.width * (cx + r),
                water - area.height * r * 2.6f,
                area.left + area.width * (cx + r),
                water,
            )
        }
        clipPath(
            Path().apply {
                addPath(hump)
                close()
            },
        ) {
            var x = area.left
            while (x < area.right) {
                drawLine(
                    Graphite.copy(alpha = 0.3f),
                    Offset(x, water),
                    Offset(
                        x + area.height * 0.3f,
                        water - area.height * 0.3f,
                    ),
                    1.dp.toPx(),
                )
                x += 5.dp.toPx()
            }
        }
        drawPath(hump, Graphite, style = stroke)
    }
    val neck = Path().apply {
        moveTo(area.left + area.width * 0.14f, water)
        cubicTo(
            area.left + area.width * 0.24f,
            water - area.height * 0.3f,
            area.left + area.width * 0.06f,
            area.top + area.height * 0.25f,
            area.left + area.width * 0.16f,
            area.top + area.height * 0.08f,
        )
    }
    drawPath(neck, Graphite, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
    drawOval(
        Graphite,
        Offset(area.left + area.width * 0.13f, area.top + area.height * 0.02f),
        Size(area.width * 0.10f, area.height * 0.08f),
    )
    drawPath(waves, Graphite.copy(alpha = 0.8f), style = stroke)
}

/** Nothing the witness could make out: a scribbled-over smudge and a question mark. */
private fun DrawScope.sketchSmudge(area: Rect) {
    val c = area.center
    val path = Path().apply {
        moveTo(c.x, c.y)
        for (k in 0..160) {
            val a = k * 0.35f
            val r = area.height * (0.12f + 0.22f * abs(sin(k * 0.05f))) * (1f + 0.15f * paperNoise(101, k))
            lineTo(c.x + cos(a) * r * 1.5f, c.y + sin(a) * r * 0.8f)
        }
    }
    drawPath(path, Graphite.copy(alpha = 0.55f), style = Stroke(1.4.dp.toPx(), join = StrokeJoin.Round))
    val mark = Path().apply {
        val x = area.right - area.width * 0.08f
        val y = area.top + area.height * 0.1f
        val r = area.height * 0.08f
        arcTo(Rect(x - r, y, x + r, y + r * 2), 180f, 270f, true)
        lineTo(x, y + r * 3f)
    }
    drawPath(mark, Graphite, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(
        Graphite,
        1.6.dp.toPx(),
        Offset(
            area.right - area.width * 0.08f,
            area.top + area.height * 0.1f + area.height * 0.32f,
        ),
    )
}
