package app.unconfirmed.shared

/**
 * The states that share a land border with each state. Alaska and Hawaii have none, so they're
 * linked to the states their flights and ferries run to: Alaska to Washington, Hawaii to California.
 */
val STATE_NEIGHBORS: Map<String, List<String>> = mapOf(
    "AL" to listOf("FL", "GA", "MS", "TN"),
    "AK" to listOf("WA"),
    "AZ" to listOf("CA", "CO", "NM", "NV", "UT"),
    "AR" to listOf("LA", "MO", "MS", "OK", "TN", "TX"),
    "CA" to listOf("AZ", "HI", "NV", "OR"),
    "CO" to listOf("AZ", "KS", "NE", "NM", "OK", "UT", "WY"),
    "CT" to listOf("MA", "NY", "RI"),
    "DE" to listOf("MD", "NJ", "PA"),
    "FL" to listOf("AL", "GA"),
    "GA" to listOf("AL", "FL", "NC", "SC", "TN"),
    "HI" to listOf("CA"),
    "ID" to listOf("MT", "NV", "OR", "UT", "WA", "WY"),
    "IL" to listOf("IA", "IN", "KY", "MO", "WI"),
    "IN" to listOf("IL", "KY", "MI", "OH"),
    "IA" to listOf("IL", "MN", "MO", "NE", "SD", "WI"),
    "KS" to listOf("CO", "MO", "NE", "OK"),
    "KY" to listOf("IL", "IN", "MO", "OH", "TN", "VA", "WV"),
    "LA" to listOf("AR", "MS", "TX"),
    "ME" to listOf("NH"),
    "MD" to listOf("DE", "PA", "VA", "WV"),
    "MA" to listOf("CT", "NH", "NY", "RI", "VT"),
    "MI" to listOf("IN", "OH", "WI"),
    "MN" to listOf("IA", "ND", "SD", "WI"),
    "MS" to listOf("AL", "AR", "LA", "TN"),
    "MO" to listOf("AR", "IA", "IL", "KS", "KY", "NE", "OK", "TN"),
    "MT" to listOf("ID", "ND", "SD", "WY"),
    "NE" to listOf("CO", "IA", "KS", "MO", "SD", "WY"),
    "NV" to listOf("AZ", "CA", "ID", "OR", "UT"),
    "NH" to listOf("MA", "ME", "VT"),
    "NJ" to listOf("DE", "NY", "PA"),
    "NM" to listOf("AZ", "CO", "OK", "TX", "UT"),
    "NY" to listOf("CT", "MA", "NJ", "PA", "VT"),
    "NC" to listOf("GA", "SC", "TN", "VA"),
    "ND" to listOf("MN", "MT", "SD"),
    "OH" to listOf("IN", "KY", "MI", "PA", "WV"),
    "OK" to listOf("AR", "CO", "KS", "MO", "NM", "TX"),
    "OR" to listOf("CA", "ID", "NV", "WA"),
    "PA" to listOf("DE", "MD", "NJ", "NY", "OH", "WV"),
    "RI" to listOf("CT", "MA"),
    "SC" to listOf("GA", "NC"),
    "SD" to listOf("IA", "MN", "MT", "ND", "NE", "WY"),
    "TN" to listOf("AL", "AR", "GA", "KY", "MO", "MS", "NC", "VA"),
    "TX" to listOf("AR", "LA", "NM", "OK"),
    "UT" to listOf("AZ", "CO", "ID", "NM", "NV", "WY"),
    "VT" to listOf("MA", "NH", "NY"),
    "VA" to listOf("KY", "MD", "NC", "TN", "WV"),
    "WA" to listOf("AK", "ID", "OR"),
    "WV" to listOf("KY", "MD", "OH", "PA", "VA"),
    "WI" to listOf("IA", "IL", "MI", "MN"),
    "WY" to listOf("CO", "ID", "MT", "NE", "SD", "UT"),
)

/** How many neighboring states' papers reach the player at once. */
const val MAX_WIRE_PAPERS = 4

/** The creatures the player has a journal entry for, however well they did. */
fun metCreatures(journal: List<JournalEntry>): Set<String> = journal.map { it.creatureId }.toSet()

/**
 * The creatures the player has an entry for from each state's own papers, by state. A case counts
 * for the state that reported it, not where the player was standing when they took it, so a story
 * that came in over the wire counts for the paper that ran it (see [storyState]).
 */
fun loggedByState(journal: List<JournalEntry>): Map<String, Set<String>> =
    journal.groupBy(::storyState, { it.creatureId }).mapValues { (_, creatures) -> creatures.toSet() }

/** How many borders each state is from [home], by land, or by the links to Alaska and Hawaii. */
fun bordersFrom(home: String?): Map<String, Int> {
    if (home == null || home !in STATE_NEIGHBORS) return emptyMap()
    val distance = linkedMapOf(home to 0)
    val queue = ArrayDeque(listOf(home))
    while (queue.isNotEmpty()) {
        val state = queue.removeFirst()
        for (next in STATE_NEIGHBORS[state].orEmpty()) {
            if (next !in distance) {
                distance[next] = distance.getValue(state) + 1
                queue.addLast(next)
            }
        }
    }
    return distance
}

/**
 * The stories [state]'s paper can run: its own cases, and its false reports too when the player
 * has [falseReports] on (see [falseReportsIn]).
 */
fun paperCases(state: String?, falseReports: Boolean): List<CaseDefinition> =
    casesIn(state) + if (falseReports) falseReportsIn(state) else emptyList()

/**
 * The [open] states (see [openStates]) that still have stories to send [home]'s player: creatures
 * they haven't followed up there yet. Nearest first, then by name.
 */
fun sendingStates(
    home: String?,
    open: List<String>,
    journal: List<JournalEntry>,
    falseReports: Boolean = false,
): List<String> {
    val logged = loggedByState(journal)
    val distance = bordersFrom(home)
    return open
        .filter { unsent(it, logged, falseReports).isNotEmpty() }
        .sortedWith(compareBy({ distance[it] ?: Int.MAX_VALUE }, { stateName(it) }))
}

/** [state]'s own paper for [edition], as it comes over the wire: what's left to follow up there. */
fun wireFrom(
    state: String,
    journal: List<JournalEntry>,
    edition: Long,
    falseReports: Boolean = false,
): List<CaseDefinition> = paperFrom(state, loggedByState(journal), edition, falseReports)

private fun unsent(state: String, logged: Map<String, Set<String>>, falseReports: Boolean): List<CaseDefinition> {
    val here = logged[state].orEmpty()
    return paperCases(state, falseReports).filter { it.answerId !in here }
}

/** [state]'s paper, less what's been followed up there, with the next in the draw filling in. */
private fun paperFrom(
    state: String,
    logged: Map<String, Set<String>>,
    edition: Long,
    falseReports: Boolean,
): List<CaseDefinition> =
    runToday(paperCases(state, falseReports), edition xor state.hashCode().toLong(), skip = logged[state].orEmpty())

/**
 * The stories from the [open] states' papers that reach [home]'s player: cases about creatures
 * they haven't yet followed up in that state, one per creature, grouped by state with the nearest
 * states first. A creature met elsewhere still runs in a state's paper, as that state's own story.
 * Each state's stories are its own paper's run for [edition] (see [runToday]), and among states the
 * same distance away, which come first changes with each [edition], so coming back another day
 * turns up different ones. At most [limit] states' papers are run. With [falseReports] on, each
 * paper can carry its state's false reports, as the player's own does.
 */
fun wireCases(
    home: String?,
    open: List<String>,
    journal: List<JournalEntry>,
    edition: Long,
    limit: Int = MAX_WIRE_PAPERS,
    falseReports: Boolean = false,
): List<CaseDefinition> {
    val logged = loggedByState(journal)
    val distance = bordersFrom(home)
    val random = SeededRandom(edition xor 0x77697265L)
    return open
        .map { state -> Triple(state, distance[state] ?: Int.MAX_VALUE, random.nextLong()) }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { (state, _, _) -> paperFrom(state, logged, edition, falseReports) }
        .filter { it.isNotEmpty() }
        .take(limit)
        .flatten()
}
