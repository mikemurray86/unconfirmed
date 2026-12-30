package app.unconfirmed.shared

/*
 * The player's field kit: a trail cam and a sound recorder, carried on every case. Each works
 * like a sign: what it catches is the creature's at the same odds a sign is (see [realSignChance]),
 * and a real catch brings the next clue, or the creature, close (see [drawCloser]). What makes
 * them different is the wait. The cam sends its picture only after a good walk, and the recorder
 * needs a rest between takes, so there's always something coming up as the player walks on.
 */

/** How far the player walks after setting the trail cam before it sends a picture. */
const val CAM_DEVELOP_METERS = 200.0

/** How far the player walks after a recording before the recorder can be used again. */
const val RECORDER_REST_METERS = 120.0

/** How long a recording runs, in seconds. */
const val RECORDING_SECONDS = 8.0

/** What turns up in the trail cam's picture. [real] ones are the creature. */
enum class CamCatch(val real: Boolean, val text: String) {
    EMPTY(false, "Nothing but branches, caught moving in the wind."),
    DEER(false, "A deer, its eyes white in the flash."),
    RACCOON(false, "A raccoon, nosing right up to the lens."),
    OWL(false, "An owl, a blur of wings across the frame."),

    /** A creature the player knows, which isn't the case's. It's never drawn by [camCatch]: see [familiarOnCam]. */
    FAMILIAR(false, "Something you know, just passing through. Not the one you're after."),
    SHAPE(true, "Something at the edge of the frame, too quick for the shutter."),
    EYESHINE(true, "Two eyes in the dark, far higher off the ground than any deer's."),
}

/** What the recorder picks up. [real] ones are the creature. */
enum class TapeCatch(val real: Boolean, val text: String) {
    WIND(false, "Just wind on the tape, and your own breathing."),
    OWL(false, "An owl, somewhere off in the trees. Nothing else."),
    CALL(true, "Something's on the tape, faint under the hiss. It wasn't there when you listened."),
}

/** Whether the trail cam is set and still waiting to send its picture. */
fun camOut(case: ActiveCase): Boolean = case.camSetAtMeters != null

/** How much further the player has to walk before the cam sends its picture, or null if it isn't set. */
fun camMetersLeft(case: ActiveCase): Double? =
    case.camSetAtMeters?.let { (CAM_DEVELOP_METERS - (case.walkedMeters - it)).coerceAtLeast(0.0) }

/** Whether the cam has a picture ready to send. */
fun camDeveloped(case: ActiveCase): Boolean = camMetersLeft(case) == 0.0

/** How much further the player has to walk before the recorder can be used again: 0 when it's ready. */
fun recorderMetersLeft(case: ActiveCase): Double =
    case.recordedAtMeters?.let { (RECORDER_REST_METERS - (case.walkedMeters - it)).coerceAtLeast(0.0) } ?: 0.0

/** What the cam caught, at the case's [heat]. Each roll is a random number from 0 to 1. */
fun camCatch(heat: Double, realRoll: Double, pickRoll: Double): CamCatch = pick(
    CamCatch.entries.filter { it != CamCatch.FAMILIAR && it.real == (realRoll < realSignChance(heat)) },
    pickRoll,
)

/** What the recorder picked up, at the case's [heat]. Each roll is a random number from 0 to 1. */
fun tapeCatch(heat: Double, realRoll: Double, pickRoll: Double): TapeCatch =
    pick(TapeCatch.entries.filter { it.real == (realRoll < realSignChance(heat)) }, pickRoll)

private fun <T> pick(choices: List<T>, roll: Double): T =
    choices[(roll * choices.size).toInt().coerceIn(0, choices.size - 1)]

/** Sets the trail cam. It can't be set again until it's sent its picture. */
fun setCam(case: ActiveCase): ActiveCase = if (camOut(case)) case else case.copy(camSetAtMeters = case.walkedMeters)

/**
 * The cam's picture is in: the cam is back in the kit, and if [catch] was the creature, it's close
 * now. See [drawCloser].
 */
fun camSent(case: ActiveCase, catch: CamCatch, allCluesFound: Boolean, heat: Double): ActiveCase {
    val back = case.copy(camSetAtMeters = null)
    return if (catch.real) drawCloser(back, allCluesFound, heat) else back
}

/**
 * The recorder has been used: it rests until the player has walked on, and if [catch] was the
 * creature, it's close now. See [drawCloser].
 */
fun recorded(case: ActiveCase, catch: TapeCatch, allCluesFound: Boolean, heat: Double): ActiveCase {
    val used = case.copy(recordedAtMeters = case.walkedMeters)
    return if (catch.real) drawCloser(used, allCluesFound, heat) else used
}
