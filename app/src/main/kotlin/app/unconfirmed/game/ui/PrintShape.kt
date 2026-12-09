package app.unconfirmed.game.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The prints a creature leaves in its trail across the scene, one shape for each kind of print a
 * footprints clue can show. Like ClueArt.kt, this keeps its own copy of the trait names.
 */
private const val DEEP = "deep"
private const val SHALLOW = "shallow"
private const val CLAWED = "clawed"
private const val HOOVES = "hooves"
private const val PADDED = "padded"
private const val CANINE = "canine"
private const val BIRD = "bird"

/**
 * One print, drawn in metres on the ground with the toes pointing up the screen (away from the
 * viewer) and the print centred on the origin. [pits] are pressed in, and [depth] says how deep,
 * from faint to sharp.
 */
class PrintShape(val pits: List<Path>, val depth: Float)

/** The print for a creature whose footprints clue shows [trait]. */
fun printShape(trait: String?): PrintShape = SHAPES.getOrPut(trait ?: "") { makeShape(trait) }

private val SHAPES = HashMap<String, PrintShape>()

private fun makeShape(trait: String?): PrintShape = when (trait) {
    // A big, deep sole, wide at the front, with a row of toes.
    DEEP -> PrintShape(
        listOf(
            Path().apply {
                moveTo(0f, -0.2f)
                cubicTo(0.12f, -0.2f, 0.09f, 0.05f, 0.05f, 0.2f)
                quadraticTo(0f, 0.24f, -0.05f, 0.2f)
                cubicTo(-0.09f, 0.05f, -0.12f, -0.2f, 0f, -0.2f)
                close()
            },
            Path().apply {
                for (k in 0 until 5) {
                    val x = -0.075f + 0.037f * k
                    val y = -0.235f + kotlin.math.abs(k - 2) * 0.012f
                    addOval(Rect(Offset(x, y), 0.019f))
                }
            },
        ),
        depth = 1f,
    )
    // Barely pressed in: a faint, narrow oval.
    SHALLOW -> PrintShape(
        listOf(Path().apply { addOval(Rect(-0.05f, -0.14f, 0.05f, 0.14f)) }),
        depth = 0.45f,
    )
    // A round pad with five toes splayed in front, each ending in a scratch.
    CLAWED -> PrintShape(
        listOf(
            Path().apply { addOval(Rect(-0.055f, -0.035f, 0.055f, 0.055f)) },
            Path().apply {
                for (k in 0 until 5) {
                    val a = (-60f + 30f * k) * PI.toFloat() / 180f
                    val dir = Offset(sin(a), -cos(a))
                    val toe = dir * 0.1f
                    addOval(Rect(toe, 0.018f))
                    // The claw: a thin sliver out past the toe.
                    val tip = dir * 0.16f
                    val side = Offset(dir.y, -dir.x) * 0.006f
                    moveTo(toe.x + side.x, toe.y + side.y)
                    lineTo(tip.x, tip.y)
                    lineTo(toe.x - side.x, toe.y - side.y)
                    close()
                }
            },
        ),
        depth = 0.85f,
    )
    // A cloven hoof: two halves with a gap between.
    HOOVES -> PrintShape(
        listOf(
            Path().apply {
                for (side in listOf(-1f, 1f)) {
                    val inner = side * 0.008f
                    val outer = side * 0.05f
                    moveTo(inner, -0.07f)
                    quadraticTo(outer, -0.06f, outer, 0.01f)
                    quadraticTo(outer, 0.07f, inner, 0.07f)
                    close()
                }
            },
        ),
        depth = 0.9f,
    )
    // A big cat's print: a three-lobed heel pad and four round toes in an arc, no claws.
    PADDED -> PrintShape(
        listOf(
            Path().apply {
                moveTo(-0.07f, 0.01f)
                cubicTo(-0.07f, -0.05f, 0.07f, -0.05f, 0.07f, 0.01f)
                quadraticTo(0.06f, 0.06f, 0.024f, 0.047f)
                quadraticTo(0f, 0.07f, -0.024f, 0.047f)
                quadraticTo(-0.06f, 0.06f, -0.07f, 0.01f)
                close()
            },
            Path().apply {
                for (k in 0 until 4) {
                    val a = (-48f + 32f * k) * PI.toFloat() / 180f
                    val toe = Offset(sin(a) * 0.094f, -cos(a) * 0.1f - 0.02f)
                    addOval(Rect(toe.x - 0.023f, toe.y - 0.029f, toe.x + 0.023f, toe.y + 0.029f))
                }
            },
        ),
        depth = 0.85f,
    )
    // A dog's print, narrower than a cat's: an oval of four toes round a small triangular pad, the
    // two middle toes well forward, each with the dot of a claw ahead of it.
    CANINE -> PrintShape(
        listOf(
            Path().apply {
                moveTo(0f, 0.008f)
                quadraticTo(0.026f, 0.008f, 0.024f, 0.03f)
                quadraticTo(0f, 0.042f, -0.024f, 0.03f)
                quadraticTo(-0.026f, 0.008f, 0f, 0.008f)
                close()
            },
            Path().apply {
                for ((x, y) in listOf(-0.026f to -0.008f, -0.01f to -0.03f, 0.01f to -0.03f, 0.026f to -0.008f)) {
                    addOval(Rect(x - 0.008f, y - 0.011f, x + 0.008f, y + 0.011f))
                    addOval(Rect(Offset(x * 1.15f, y - 0.019f), 0.0035f))
                }
            },
        ),
        depth = 0.75f,
    )
    // A big bird's: three long, thin toes splayed forward from a narrow heel, and a stub behind.
    BIRD -> PrintShape(
        listOf(
            Path().apply {
                for (a in listOf(-32f, 0f, 32f)) {
                    val rad = a * PI.toFloat() / 180f
                    val dir = Offset(sin(rad), -cos(rad))
                    val side = Offset(dir.y, -dir.x) * 0.006f
                    val tip = dir * 0.1f
                    moveTo(side.x, side.y)
                    lineTo(tip.x + side.x * 0.4f, tip.y + side.y * 0.4f)
                    lineTo(tip.x - side.x * 0.4f, tip.y - side.y * 0.4f)
                    lineTo(-side.x, -side.y)
                    close()
                }
                addOval(Rect(-0.008f, -0.008f, 0.008f, 0.03f))
            },
        ),
        depth = 0.6f,
    )
    // No prints of its own: a scuff where something brushed the ground, and a few kicked-up bits.
    else -> PrintShape(
        listOf(
            Path().apply {
                moveTo(-0.03f, -0.16f)
                quadraticTo(0.07f, -0.05f, 0.04f, 0.14f)
                quadraticTo(0f, 0.18f, -0.04f, 0.12f)
                quadraticTo(-0.07f, -0.02f, -0.03f, -0.16f)
                close()
            },
            Path().apply {
                addOval(Rect(Offset(0.08f, -0.1f), 0.012f))
                addOval(Rect(Offset(-0.08f, 0.02f), 0.01f))
                addOval(Rect(Offset(0.07f, 0.09f), 0.009f))
            },
        ),
        depth = 0.55f,
    )
}
