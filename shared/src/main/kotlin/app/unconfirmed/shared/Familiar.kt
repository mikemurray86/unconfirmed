package app.unconfirmed.shared

import kotlin.math.exp

/*
 * Familiars are creatures the player is a specialist in (see [specialistScore]), turning up on
 * cases they've nothing to do with: heard calling from far off, or caught on the trail cam. The
 * player knows them on sight, so they're named.
 *
 * Naming one says it isn't the answer, so a creature only turns up once a clue the player has
 * found already rules it out. That way it never says more than the clues do. It means nothing for
 * the case: it adds no heat and brings nothing closer.
 */

/** The specialist score from which the player knows a creature's call from far off. */
const val FAMILIAR_CALL_SCORE = 50

/** The specialist score from which a creature wanders past the player's trail cam. */
const val FAMILIAR_CAM_SCORE = 75

/** On average, how far the player walks before a familiar calls. Longer than most cases have left, so it's not on every one. */
const val FAMILIAR_CALL_METERS = 500.0

/** How often a trail cam picture that would have been a false alarm is a familiar instead, when there's one about. */
const val FAMILIAR_CAM_CHANCE = 1.0 / 3

/** The kinds of place each creature is reported in, anywhere. */
private val creatureScenes: Map<String, Set<Scene>> by lazy {
    ALL_CASES.groupBy({ it.answerId }, { it.scene }).mapValues { it.value.toSet() }
}

/**
 * The creatures that could turn up on [case] without giving anything away: ones in the state's field
 * guide that the player has a specialist score of [score] or more in, that are reported in this kind
 * of place, and that the clues found so far rule out. Never on a letter's case, as its reader has
 * already named a creature.
 */
fun familiarsAbout(
    journal: List<JournalEntry>,
    case: ActiveCase,
    definition: CaseDefinition,
    score: Int,
): List<Suspect> {
    if (definition.isLetter) return emptyList()
    return debriefOf(case, definition).findings.flatMap { it.ruledOut }.distinctBy { it.id }.filter { creature ->
        !creature.ordinary &&
            definition.scene in creatureScenes[creature.id].orEmpty() &&
            (specialistScore(journal, creature.id) ?: MIN_SPECIALIST) >= score
    }
}

/**
 * The familiar that calls out as the player covers [movedMeters] more, or null for none. It happens
 * once a case at most. One with no call of its own is never heard. Each roll is a random number from 0 to 1.
 */
fun familiarCalling(
    journal: List<JournalEntry>,
    case: ActiveCase,
    definition: CaseDefinition,
    movedMeters: Double,
    roll: Double,
    pickRoll: Double,
): Suspect? {
    if (case.familiarCalled || movedMeters <= 0.0) return null
    if (roll >= 1 - exp(-movedMeters / FAMILIAR_CALL_METERS)) return null
    return familiarsAbout(journal, case, definition, FAMILIAR_CALL_SCORE)
        .filter { familiarCallKind(it) != CALL_NONE }
        .pickAt(pickRoll)
}

/**
 * The familiar in a trail cam picture that caught nothing of the case's creature, or null for none.
 * It happens once a case at most. [onLand] says whether a creature can walk or fly past a cam
 * strapped to a tree. Each roll is a random number from 0 to 1.
 */
fun familiarOnCam(
    journal: List<JournalEntry>,
    case: ActiveCase,
    definition: CaseDefinition,
    roll: Double,
    pickRoll: Double,
    onLand: (Suspect) -> Boolean,
): Suspect? {
    if (case.familiarCaught || roll >= FAMILIAR_CAM_CHANCE) return null
    return familiarsAbout(journal, case, definition, FAMILIAR_CAM_SCORE).filter(onLand).pickAt(pickRoll)
}

private fun List<Suspect>.pickAt(roll: Double): Suspect? =
    if (isEmpty()) null else this[(roll * size).toInt().coerceIn(0, size - 1)]

/** [creature]'s call trait, for playing it. */
fun familiarCallKind(creature: Suspect): String = creature.traits[ClueType.AUDIO] ?: CALL_NONE

/** What the player is told as [creature] calls. */
fun familiarCallText(creature: Suspect): String =
    "You know that call: ${creature.name}, a long way off. Not the one you're after."

/** What the player is told with [creature]'s picture. */
fun familiarCamText(creature: Suspect): String =
    "${creature.name}, just passing through. You'd know it anywhere. Not the one you're after."
