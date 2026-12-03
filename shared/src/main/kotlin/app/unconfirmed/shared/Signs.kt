package app.unconfirmed.shared

import kotlin.math.exp

/**
 * Something that catches the player's eye or ear while they walk: birds bursting out of the trees,
 * eyes shining in the dark, or the undergrowth shaking. It might be the creature's doing, or just
 * an ordinary animal. The player can stop and take a look, or walk on.
 */
enum class SignKind { BIRDS, EYES, RUSTLE }

/**
 * What a sign turns out to be when the player looks. [real] ones are the creature's, and bring it a
 * little closer: see [followSign]. The rest are false alarms, each with an animal to see off.
 */
enum class SignFinding(val real: Boolean, val text: String, val kinds: Set<SignKind>) {
    DEER(false, "Just a deer. It bounds off through the trees.", setOf(SignKind.RUSTLE, SignKind.BIRDS)),
    OWL(false, "An owl, blinking down at you. It drifts off on silent wings.", setOf(SignKind.EYES, SignKind.BIRDS)),
    RACCOON(false, "A raccoon, caught in the act. It waddles off, offended.", setOf(SignKind.RUSTLE, SignKind.EYES)),
    TRACKS(true, "Fresh tracks, still sharp at the edges. It came through here.", setOf(SignKind.RUSTLE)),
    SNAGGED(true, "Something snagged on a branch, higher than your head.", setOf(SignKind.RUSTLE, SignKind.BIRDS)),
    WATCHING(true, "The eyes are gone, but the feeling of being watched isn't.", setOf(SignKind.EYES)),
    SNAPPED(true, "Branches snapped well above your head. Something big went through.", setOf(SignKind.BIRDS)),
}

/** A sign the player has come across: what it looks like, and what it is. */
data class Sign(val kind: SignKind, val finding: SignFinding)

/** On average, how far the player goes between signs. About a minute's walk. */
const val MEAN_SIGN_METERS = 70.0

/** After a real sign, the next clue, or the creature, turns up within this many metres. */
const val SIGN_LEAD_METERS = 60.0

/** Whether covering [movedMeters] more turns up a sign. [roll] is a random number from 0 to 1. */
fun signTurnsUp(movedMeters: Double, roll: Double): Boolean =
    movedMeters > 0.0 && roll < 1 - exp(-movedMeters / MEAN_SIGN_METERS)

/**
 * How likely a sign is to be the creature's, given the case's [heat]: a quarter of them at first,
 * rising to most of them once it's close.
 */
fun realSignChance(heat: Double): Double = 0.25 + 0.45 * (heat / MAX_HEAT).coerceIn(0.0, 1.0)

/** The sign the player comes across. Each roll is a random number from 0 to 1. */
fun signAt(heat: Double, kindRoll: Double, realRoll: Double, findingRoll: Double): Sign {
    val kind = SignKind.entries[(kindRoll * SignKind.entries.size).toInt().coerceIn(0, SignKind.entries.size - 1)]
    val real = realRoll < realSignChance(heat)
    val choices = SignFinding.entries.filter { it.real == real && kind in it.kinds }
    return Sign(kind, choices[(findingRoll * choices.size).toInt().coerceIn(0, choices.size - 1)])
}

/**
 * The player took a look at [sign]. A real one means the next clue is close: it turns up within
 * [SIGN_LEAD_METERS]. Once every clue is found, it's the creature that's close instead, at the
 * case's [heat]. A false alarm changes nothing.
 */
fun followSign(case: ActiveCase, sign: Sign, allCluesFound: Boolean, heat: Double): ActiveCase =
    if (sign.finding.real) drawCloser(case, allCluesFound, heat) else case

/**
 * Something of the creature's has turned up, so the next clue turns up within [SIGN_LEAD_METERS].
 * Once every clue is found, it's the creature that's close instead, at the case's [heat].
 */
fun drawCloser(case: ActiveCase, allCluesFound: Boolean, heat: Double): ActiveCase = when {
    allCluesFound -> case.copy(
        sightingMeters = maxOf(case.sightingMeters, meanSightingMeters(heat) * SIGHTING_GUARANTEE - SIGN_LEAD_METERS),
    )
    else -> case.copy(searchedMeters = maxOf(case.searchedMeters, MAX_SEARCH_METERS - SIGN_LEAD_METERS))
}
