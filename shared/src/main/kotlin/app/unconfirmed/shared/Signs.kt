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
 * little closer: see [followSign]. The rest are false alarms, each with an animal to see off, or
 * [BAIT].
 */
enum class SignFinding(val real: Boolean, val text: String, val kinds: Set<SignKind>) {
    DEER(false, "Just a deer. It bounds off through the trees.", setOf(SignKind.RUSTLE, SignKind.BIRDS)),
    OWL(false, "An owl, blinking down at you. It drifts off on silent wings.", setOf(SignKind.EYES, SignKind.BIRDS)),
    RACCOON(false, "A raccoon, caught in the act. It waddles off, offended.", setOf(SignKind.RUSTLE, SignKind.EYES)),

    /** Bait lying in a bush, for the player to take along. Which one is the sign's [Sign.lure]. */
    BAIT(false, "Something useful in the bushes. You take it along.", setOf(SignKind.RUSTLE)),
    TRACKS(true, "Fresh tracks, still sharp at the edges. It came through here.", setOf(SignKind.RUSTLE)),
    SNAGGED(true, "Something snagged on a branch, higher than your head.", setOf(SignKind.RUSTLE, SignKind.BIRDS)),
    WATCHING(true, "The eyes are gone, but the feeling of being watched isn't.", setOf(SignKind.EYES)),
    SNAPPED(true, "Branches snapped well above your head. Something big went through.", setOf(SignKind.BIRDS)),

    /** The next clue itself. It's never drawn by chance: a bush only holds it once it's close by. See [clueSign]. */
    CLUE(true, "There's something in the bushes.", emptySet()),
}

/** A sign the player has come across: what it looks like, and what it is. [lure] is what's there if it's [SignFinding.BAIT]. */
data class Sign(val kind: SignKind, val finding: SignFinding, val lure: Lure? = null) {
    /** What to tell the player once they've looked. */
    val text: String get() = lure?.let { "${it.title} in the bushes. You take it along." } ?: finding.text
}

/** The bush the next clue is in, shaking just as it would for a deer or a raccoon. */
fun clueSign(): Sign = Sign(SignKind.RUSTLE, SignFinding.CLUE)

/** On average, how far the player goes between signs. About a minute's walk. */
const val MEAN_SIGN_METERS = 70.0

/** After a real sign, the next clue is close by, or the creature turns up, within this many metres. */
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
fun signAt(heat: Double, kindRoll: Double, realRoll: Double, findingRoll: Double, lureRoll: Double): Sign {
    val kind = SignKind.entries[(kindRoll * SignKind.entries.size).toInt().coerceIn(0, SignKind.entries.size - 1)]
    val real = realRoll < realSignChance(heat)
    val choices = SignFinding.entries.filter { it.real == real && kind in it.kinds }
    val finding = choices[(findingRoll * choices.size).toInt().coerceIn(0, choices.size - 1)]
    return Sign(kind, finding, lureAt(lureRoll).takeIf { finding == SignFinding.BAIT })
}

/**
 * The player took a look at [sign]. A real one means the next clue isn't far: it's close by within
 * [SIGN_LEAD_METERS]. Once every clue is found, it's the creature that's close instead, at the
 * case's [heat]. Bait goes in with the rest they're carrying. Any other false alarm changes nothing.
 */
fun followSign(case: ActiveCase, sign: Sign, allCluesFound: Boolean, heat: Double): ActiveCase = when {
    sign.finding.real -> drawCloser(case, allCluesFound, heat)
    sign.lure != null -> case.copy(bait = case.bait + sign.lure)
    else -> case
}

/**
 * Something of the creature's has turned up, so the next clue is close by within [SIGN_LEAD_METERS].
 * Once every clue is found, it's the creature that's close instead, at the case's [heat].
 */
fun drawCloser(case: ActiveCase, allCluesFound: Boolean, heat: Double): ActiveCase = when {
    allCluesFound -> case.copy(
        sightingMeters = maxOf(case.sightingMeters, meanSightingMeters(heat) * SIGHTING_GUARANTEE - SIGN_LEAD_METERS),
    )
    else -> case.copy(searchedMeters = maxOf(case.searchedMeters, CLUE_NEAR_METERS - SIGN_LEAD_METERS))
}
