package app.unconfirmed.shared

import kotlin.math.exp

/** On average a clue is somewhere close by after this much walking. */
private const val MEAN_SEARCH_METERS = 150.0

/** Nobody walks further than this without finding the next clue. */
const val MAX_SEARCH_METERS = 400.0

/**
 * How much further the player goes, once a clue is close by, before it turns up by itself. Until
 * then it's theirs to find, in a bush, at a landmark or behind a door: see [ClueSpot].
 */
const val CLUE_REACH_METERS = 45.0

/**
 * A clue is close by once a case's [ActiveCase.searchedMeters] gets this far, whether the player
 * walked it all or was lucky sooner. What's left of [MAX_SEARCH_METERS] is [CLUE_REACH_METERS].
 */
const val CLUE_NEAR_METERS = MAX_SEARCH_METERS - CLUE_REACH_METERS

/** After a clue, how far the player goes before looking somewhere can find another. */
const val LOOK_MIN_METERS = 40.0

/** How likely it is that looking somewhere finds the clue early, before it's known to be close by. */
const val LOOK_CHANCE = 0.35

/** With a clue close by, on average a bush with it inside shakes after this much walking. */
private const val MEAN_CLUE_BUSH_METERS = 12.0

/**
 * Where a clue is to be found. It depends only on the kind of clue and who has it, so it never says
 * anything about the creature the clue doesn't.
 */
enum class ClueSpot {
    /** Out in the scene: in a bush that shakes as an animal's would, or at a landmark. */
    SCENERY,

    /** With a witness at home, who has to be called on. */
    DOOR,

    /** With a witness who's out and about, and comes up to the player. */
    MET,
}

/** Whether they'd be found at home, rather than out on the trail like a hiker, a hunter or a ranger. */
private val WitnessFigure.atHome: Boolean
    get() = when (this) {
        WitnessFigure.HIKER, WitnessFigure.HUNTER, WitnessFigure.RANGER -> false
        else -> true
    }

/** Where [clue] is to be found in [scene]. Where there are no houses, every witness is out and about. */
fun clueSpot(clue: Clue, scene: Scene): ClueSpot = when {
    clue.witness == null -> ClueSpot.SCENERY
    clue.witness.figure.atHome && Landmark.HOUSE in landmarksFor(scene) -> ClueSpot.DOOR
    else -> ClueSpot.MET
}

/** Where the next clue is to be found, or null once they all have been. */
fun nextClueSpot(case: ActiveCase, definition: CaseDefinition): ClueSpot? =
    case.clues(definition).getOrNull(case.cluesFound)?.let { clueSpot(it, definition.scene) }

/** Whether the next clue is close by, so looking in the right sort of place is sure to find it. */
fun clueNear(case: ActiveCase, definition: CaseDefinition): Boolean =
    case.searchedMeters >= CLUE_NEAR_METERS && !case.allCluesFound(definition)

/**
 * Whether walking [movedMeters] more brings the next clue close by. [searchedMeters] is how far the
 * player has already walked without finding anything, and [roll] is a random number from 0 to 1.
 * Standing still never finds anything, so clues reward walking, in whatever direction.
 */
fun searchFindsClue(searchedMeters: Double, movedMeters: Double, roll: Double): Boolean = when {
    movedMeters <= 0.0 -> false
    searchedMeters + movedMeters >= CLUE_NEAR_METERS -> true
    else -> roll < 1 - exp(-movedMeters / MEAN_SEARCH_METERS)
}

/** What a stretch of walking does for the search. */
enum class SearchStep {
    NOTHING,

    /** The next clue is close by now, for the player to find. */
    NEAR,

    /** The next clue turns up by itself. */
    TURNS_UP,
}

/**
 * What walking [movedMeters] more does, for a clue to be found at [spot]. One that's close by turns
 * up by itself once the player has gone [CLUE_REACH_METERS] without finding it, so it's never lost.
 * A witness who's out and about just comes over. The rest is as for [searchFindsClue].
 */
fun searchStep(searchedMeters: Double, movedMeters: Double, spot: ClueSpot, roll: Double): SearchStep = when {
    movedMeters <= 0.0 -> SearchStep.NOTHING
    searchedMeters >= CLUE_NEAR_METERS ->
        if (searchedMeters + movedMeters >= MAX_SEARCH_METERS) SearchStep.TURNS_UP else SearchStep.NOTHING
    !searchFindsClue(searchedMeters, movedMeters, roll) -> SearchStep.NOTHING
    spot == ClueSpot.MET -> SearchStep.TURNS_UP
    else -> SearchStep.NEAR
}

/** Whether, with a clue close by in the scenery, walking [movedMeters] more sets the bush it's in shaking. */
fun clueBushShakes(movedMeters: Double, roll: Double): Boolean =
    movedMeters > 0.0 && roll < 1 - exp(-movedMeters / MEAN_CLUE_BUSH_METERS)

/**
 * Whether taking a look at [landmark], or knocking if it's a house, finds the next clue. It's sure to
 * if the clue is close by, and might get lucky before that. [roll] is a number from 0 to 1, fixed for
 * each landmark, so trying the same one over and over is no use.
 */
fun lookFindsClue(case: ActiveCase, definition: CaseDefinition, landmark: Landmark, roll: Double): Boolean {
    val wanted = if (landmark == Landmark.HOUSE) ClueSpot.DOOR else ClueSpot.SCENERY
    if (nextClueSpot(case, definition) != wanted) return false
    return clueNear(case, definition) || (case.searchedMeters >= LOOK_MIN_METERS && roll < LOOK_CHANCE)
}
