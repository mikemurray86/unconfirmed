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
 * The [open] states (see [openStates]) whose papers have stories to send [home]'s player. Every
 * creature a state reports is sent, whether or not the player has met it there or anywhere else:
 * a creature in another state is another case, in that state's own setting. Nearest first, then by name.
 */
fun sendingStates(home: String?, open: List<String>, falseReports: Boolean = false): List<String> {
    val distance = bordersFrom(home)
    return open
        .filter { paperCases(it, falseReports).isNotEmpty() }
        .sortedWith(compareBy({ distance[it] ?: Int.MAX_VALUE }, { stateName(it) }))
}

/**
 * [state]'s own paper for [edition], as it comes over the wire. Stories the player followed up from
 * it on [day] go to the back, as they do at home (see [runToday]), and creatures in [skip] are left out.
 */
fun wireFrom(
    state: String,
    journal: List<JournalEntry>,
    edition: Long,
    day: Long,
    falseReports: Boolean = false,
    skip: Set<String> = emptySet(),
): List<CaseDefinition> = runToday(
    paperCases(state, falseReports),
    edition xor state.hashCode().toLong(),
    skip = skip,
    solved = solvedOn(journal, state, day),
)

/**
 * The stories from the [open] states' papers that reach [home]'s player, grouped by state with the
 * nearest states first. Each state's stories are its own paper's run for [edition] (see [wireFrom]),
 * so every creature it reports comes round in time, including ones the player has met. Among states
 * the same distance away, which come first changes with each [edition], so coming back another day
 * turns up different ones. At most [limit] states' papers are run. With [falseReports] on, each
 * paper can carry its state's false reports, as the player's own does.
 */
fun wireCases(
    home: String?,
    open: List<String>,
    journal: List<JournalEntry>,
    edition: Long,
    day: Long,
    limit: Int = MAX_WIRE_PAPERS,
    falseReports: Boolean = false,
    skip: Set<String> = emptySet(),
): List<CaseDefinition> {
    val distance = bordersFrom(home)
    val random = SeededRandom(edition xor 0x77697265L)
    return open
        .map { state -> Triple(state, distance[state] ?: Int.MAX_VALUE, random.nextLong()) }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { (state, _, _) -> wireFrom(state, journal, edition, day, falseReports, skip) }
        .filter { it.isNotEmpty() }
        .take(limit)
        .flatten()
}
