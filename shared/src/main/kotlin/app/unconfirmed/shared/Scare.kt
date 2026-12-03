package app.unconfirmed.shared

import kotlin.math.exp

/**
 * On average, how far the player walks before the creature gives them a fright: it lunges right
 * at them out of nowhere, and is gone. It's the rarest thing in the game, far rarer than signs,
 * clues or bait, so it stays a shock rather than something players learn to expect.
 */
const val MEAN_SCARE_METERS = 1_800.0

/** No fright before the player's gone this far on a case, so it never comes in the first minutes. */
const val SCARE_EARLIEST_METERS = 300.0

/**
 * Whether walking [movedMeters] more brings the creature's fright on [case]. [roll] is a random
 * number from 0 to 1. It only comes once there's a clue to go on, well into a case, and at most
 * once per case. Standing still never brings it.
 */
fun scareComes(case: ActiveCase, movedMeters: Double, roll: Double): Boolean = movedMeters > 0.0 &&
    !case.scared &&
    case.phase == CasePhase.INVESTIGATING &&
    case.cluesFound > 0 &&
    case.walkedMeters >= SCARE_EARLIEST_METERS &&
    roll < 1 - exp(-movedMeters / MEAN_SCARE_METERS)
