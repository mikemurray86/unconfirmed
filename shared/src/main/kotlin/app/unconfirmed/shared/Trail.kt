package app.unconfirmed.shared

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Each hint turns at least this far from the last one, so the trail feels like it wanders. */
const val MIN_TURN_DEGREES = 60.0

/**
 * A suggested heading, clockwise from north, for each of a case's clues. They're only a
 * suggestion: a clue turns up after walking far enough in any direction, so the game never sends
 * anyone towards a particular spot.
 */
fun suggestedBearings(seed: Long, count: Int): List<Double> {
    val random = SeededRandom(seed xor 0x747261696CL)
    val bearings = mutableListOf<Double>()
    var heading = random.nextDouble() * 360.0
    repeat(count) {
        bearings += heading
        val turn = MIN_TURN_DEGREES + random.nextDouble() * (360.0 - 2 * MIN_TURN_DEGREES)
        heading = (heading + turn) % 360.0
    }
    return bearings
}

/** The direction hint for the next clue, or null once every clue is found. */
fun nextHint(case: ActiveCase): Double? = case.bearings.getOrNull(case.cluesFound)

/** Whether [case] has turned up its clue of [type] yet. */
fun clueFound(case: ActiveCase, definition: CaseDefinition, type: ClueType): Boolean =
    foundClues(case, definition).any { it.type == type }

/**
 * What the prints in the trail ahead look like on [case]: the creature's own, as its footprints
 * clue gives them, once that clue has turned up, or null until then, while they're only smudges.
 * The trail shows the way, and must never give away a clue the player hasn't found.
 */
fun trailPrints(case: ActiveCase, definition: CaseDefinition): String? =
    if (clueFound(case, definition, ClueType.FOOTPRINTS)) definition.answer.traits[ClueType.FOOTPRINTS] else null

/**
 * The call the player hears from far off on [case], and on the recorder: the creature's own once
 * its audio clue has turned up, and until then [CALL_UNCLEAR], too faint to say what made it.
 */
fun farCallKind(case: ActiveCase, definition: CaseDefinition): String =
    if (clueFound(case, definition, ClueType.AUDIO)) {
        definition.answer.traits[ClueType.AUDIO] ?: CALL_NONE
    } else {
        CALL_UNCLEAR
    }

/** How far apart one foot's print is from the next, in metres, along a creature's trail. */
const val TRAIL_STRIDE = 1.4

/** How far the trail wanders either side of the way it's heading, at most, in degrees. */
const val TRAIL_WANDER_DEGREES = 28.0

/**
 * One print in a creature's trail on the ground: where it is, in metres east and north, which way
 * the foot points, in degrees clockwise from north, and which foot it is.
 */
data class TrailPrint(val east: Double, val north: Double, val bearing: Double, val left: Boolean)

/**
 * A creature's trail, starting at [east], [north] and heading roughly towards [bearing], for
 * [length] metres. It never runs straight: it swings from side to side as it goes, and now and
 * then it crosses ground too hard to take a print, so there's a stretch with none.
 */
fun windingTrail(seed: Long, east: Double, north: Double, bearing: Double, length: Double): List<TrailPrint> {
    val random = SeededRandom(seed xor 0x77696E64L)
    // Two slow swings of different lengths, so the wandering never quite repeats.
    val slow = 70.0 + random.nextDouble() * 50.0
    val quick = 18.0 + random.nextDouble() * 10.0
    val slowPhase = random.nextDouble() * 2 * PI
    val quickPhase = random.nextDouble() * 2 * PI
    val gapPhase = random.nextDouble() * 2 * PI
    val prints = mutableListOf<TrailPrint>()
    var x = east
    var y = north
    var walked = 0.0
    var left = random.nextDouble() < 0.5
    val step = TRAIL_STRIDE / 2
    while (walked < length) {
        val heading = bearing + trailWander(walked, slow, quick, slowPhase, quickPhase)
        val radians = Math.toRadians(heading)
        x += sin(radians) * step
        y += cos(radians) * step
        walked += step
        if (!trailGap(walked, gapPhase)) {
            // Each foot lands a little to its own side of the line the creature walks.
            val side = if (left) -TRAIL_FOOT_SPREAD else TRAIL_FOOT_SPREAD
            prints += TrailPrint(
                east = x + cos(radians) * side,
                north = y - sin(radians) * side,
                bearing = (heading + 360.0) % 360.0,
                left = left,
            )
        }
        left = !left
    }
    return prints
}

/** How far off its general heading the trail has swung [walked] metres along it, in degrees. */
private fun trailWander(walked: Double, slow: Double, quick: Double, slowPhase: Double, quickPhase: Double): Double =
    TRAIL_WANDER_DEGREES *
        (0.7 * sin(2 * PI * walked / slow + slowPhase) + 0.3 * sin(2 * PI * walked / quick + quickPhase))

/** Whether [walked] metres along, the trail crosses ground that won't take a print. About one stretch in seven. */
private fun trailGap(walked: Double, phase: Double): Boolean = sin(2 * PI * walked / 23.0 + phase) > 0.78

/** How far each print sits from the middle of the trail, in metres. */
private const val TRAIL_FOOT_SPREAD = 0.18
