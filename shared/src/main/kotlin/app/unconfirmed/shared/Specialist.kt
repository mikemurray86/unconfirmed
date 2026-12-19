package app.unconfirmed.shared

import kotlin.math.roundToInt

/*
 * A specialist score is how well the player knows one creature. Like fame, it's worked out from the
 * journal rather than saved. Only creatures the player has confirmed have one: confirming a creature
 * starts its count at 0, and only reports filed after that confirmation are in it. Confirming one
 * creature does nothing for the others.
 */

/** The lowest and highest a specialist score goes. */
const val MIN_SPECIALIST = -50
const val MAX_SPECIALIST = 100

/**
 * Photo points every score is weighed against, so one good report doesn't make a specialist. It's
 * one perfect photo's worth.
 */
private const val SPECIALIST_WEIGHT = 100.0

/** Whether [entry] confirmed a cryptid. Seeing through a false report doesn't, however good the photo. */
private fun confirms(entry: JournalEntry): Boolean =
    entry.rank == JournalRank.CONFIRMED && caseById(entry.caseId)?.isFalseReport != true

/** The cryptids the player has confirmed. */
fun confirmedCreatures(journal: List<JournalEntry>): Set<String> =
    journal.filter(::confirms).map { it.creatureId }.toSet()

/**
 * The reports filed since the player first confirmed [creatureId], not counting that one, or null if
 * they never have.
 */
private fun countedReports(journal: List<JournalEntry>, creatureId: String): List<JournalEntry>? {
    val filed = journal.sortedBy { it.finishedAtMillis }
    val first = filed.indexOfFirst { confirms(it) && it.creatureId == creatureId }
    return if (first < 0) null else filed.drop(first + 1)
}

/**
 * How much of a specialist in [creatureId] the player is, from [MIN_SPECIALIST] to [MAX_SPECIALIST],
 * or null if they haven't confirmed it. It's 0 until a report after the confirmation counts.
 *
 * It's the photo points from reports that named the creature right, less those from reports that got
 * it wrong, as a share of them all. A report gets it wrong by calling it something else, or by
 * calling something else it. Every report counts, so a second on the same day is worth as much.
 */
fun specialistScore(journal: List<JournalEntry>, creatureId: String): Int? {
    val reports = countedReports(journal, creatureId)
        ?.filter { it.creatureId == creatureId || it.namedId == creatureId }
        ?: return null
    val (right, wrong) = reports.partition { it.correct }
    val gained = right.sumOf { it.photoScore }
    val lost = wrong.sumOf { it.photoScore }
    return (100 * (gained - lost) / (gained + lost + SPECIALIST_WEIGHT)).roundToInt()
        .coerceIn(MIN_SPECIALIST, MAX_SPECIALIST)
}
