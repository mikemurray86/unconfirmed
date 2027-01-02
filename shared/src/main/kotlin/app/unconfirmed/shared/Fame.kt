package app.unconfirmed.shared

/*
 * Fame is how far word of the player's work has spread, and it decides which other states' papers
 * send them reports. Like heat, it's worked out from what's already kept, here the journal, rather
 * than saved as a number of its own, so it's always in step with the reports that make it up.
 *
 * Each story, a creature in one state, earns fame once, from the best report that named it right:
 * a better photo earns more, but filing the same story again only adds what the new photo beats
 * the old one by. A creature reported in several states earns in full in the first state it was
 * named in, and half in each of the others. Every report that named the wrong creature takes fame
 * away, however good its photo, so guessing has a cost.
 */

/** What a story named correctly earns before its photo is counted. */
const val FAME_FOR_NAMING = 5

/** The most a story's photo adds: a photo scoring 100 adds all of it. */
const val FAME_FOR_PHOTO = 10

/** What each report that named the wrong creature takes away. */
const val WRONG_NAME_FAME = 4

/** The state whose paper ran [entry]'s case. Cases that no longer exist count where they were played. */
fun storyState(entry: JournalEntry): String = caseById(entry.caseId)?.state ?: entry.state

/** What a correctly named report with [photoScore] earns its story, if it's the story's best. */
fun storyFame(photoScore: Int): Int = FAME_FOR_NAMING + photoScore.coerceIn(0, 100) * FAME_FOR_PHOTO / 100

/** The player's fame, from everything in [journal]. Never below 0. */
fun fameOf(journal: List<JournalEntry>): Int {
    val (right, wrong) = journal.partition { it.correct }
    val earned = right.groupBy { it.creatureId }.values.sumOf { reports ->
        // The state it was first named in earns in full; every other state's story on it, half.
        val first = storyState(reports.minBy { it.finishedAtMillis })
        reports.groupBy(::storyState).entries.sumOf { (state, story) ->
            val best = storyFame(story.maxOf { it.photoScore })
            if (state == first) best else best / 2
        }
    }
    return (earned - wrong.size * WRONG_NAME_FAME).coerceAtLeast(0)
}

/**
 * How filing [entry] changed the player's fame: [change] is the difference it made, which is
 * negative for a wrong name. [atBest] is true when it was named right but added nothing, because
 * the story already had a photo as good.
 */
data class FameChange(val change: Int, val wrong: Boolean, val atBest: Boolean)

/** How the report [entryId] in [journal] changed the player's fame, or null if it isn't there. */
fun fameChangeFrom(journal: List<JournalEntry>, entryId: String): FameChange? {
    val entry = journal.firstOrNull { it.id == entryId } ?: return null
    val change = fameOf(journal) - fameOf(journal - entry)
    return FameChange(change, wrong = !entry.correct, atBest = entry.correct && change <= 0)
}

/** One step of fame: what the player is known as, the fame it takes, and how many states it opens. */
data class FameLevel(val number: Int, val fame: Int, val states: Int)

/** The highest level, where every state's paper sends the player its reports, without picking any. */
const val TOP_FAME_LEVEL = 6

/** Every state but the player's own: the most that can ever be open. */
private val EVERY_OTHER_STATE = STATE_NEIGHBORS.size - 1

/** The levels, from nothing to the top. */
private val LEVELS = listOf(
    FameLevel(0, 0, 0),
    FameLevel(1, 35, 2),
    FameLevel(2, 80, 4),
    FameLevel(3, 140, 7),
    FameLevel(4, 220, 11),
    FameLevel(5, 320, 16),
    FameLevel(TOP_FAME_LEVEL, 440, EVERY_OTHER_STATE),
)

/** Level [number], or the top level for any past it. */
fun fameLevel(number: Int): FameLevel = LEVELS[number.coerceIn(0, TOP_FAME_LEVEL)]

/** Halfway from level [number] to the next: fame that's plainly at that level, for trying it out. */
fun fameMidway(number: Int): Int {
    val level = fameLevel(number)
    // The top has no next level: as far past it as the last step was long, halved.
    if (level.number >= TOP_FAME_LEVEL) return level.fame + (level.fame - fameLevel(level.number - 1).fame) / 2
    return level.fame + (fameLevel(level.number + 1).fame - level.fame) / 2
}

/** The level [fame] has reached. */
fun levelFor(fame: Int): FameLevel {
    var level = 0
    while (level < TOP_FAME_LEVEL && fameLevel(level + 1).fame <= fame) level++
    return fameLevel(level)
}

/** What the player was known as once [entry] was filed, whatever they've filed in [journal] since. */
fun fameTitleAt(journal: List<JournalEntry>, entry: JournalEntry): String =
    fameTitle(levelFor(fameOf(journal.filter { it.finishedAtMillis <= entry.finishedAtMillis })).number)

/** How far [fame] has come from its level towards the next, from 0 to 1. Full at the top. */
fun progressToNext(fame: Int): Float {
    val level = levelFor(fame)
    if (level.number >= TOP_FAME_LEVEL) return 1f
    val next = fameLevel(level.number + 1)
    return ((fame - level.fame).toFloat() / (next.fame - level.fame)).coerceIn(0f, 1f)
}

/** What the player is known as at [level]: who the press takes them for, from crank to celebrity. */
fun fameTitle(level: Int): String = when (level) {
    0 -> "Local crank"
    1 -> "Podcaster"
    2 -> "Correspondent"
    3 -> "Columnist"
    4 -> "Syndicated"
    5 -> "Evening news anchor"
    else -> "National treasure"
}

/** How the paper credits the player under its masthead at [level], or null before it's heard of them. */
fun mastheadCredit(level: Int): String? = when (level) {
    0 -> null
    1 -> "As heard on a local cryptid podcast"
    2 -> "With field reports from our correspondent"
    3 -> "Featuring the cryptid column"
    4 -> "Featuring the syndicated cryptid column"
    5 -> "As seen on the evening news"
    else -> "Featuring a national treasure"
}

/** The caption under a reader's photo of a lead, which changes once readers send their tips to the player. */
fun photoCaption(level: Int): String = when (level) {
    0 -> "A reader’s photo. Blurry, as always."
    1 -> "A reader’s photo. They sent it to a podcast first."
    2 -> "Sent in to our correspondent. Blurry, as always."
    3, 4 -> "Readers send their photos to our columnist first."
    else -> "Readers send their photos to the evening news first."
}

/**
 * The states open to [home]'s player at [level]: the first ones they [picked], in the order they
 * picked them, up to as many as the level opens. A pick only counts if it borders [home] or an
 * earlier pick that counts, so word spreads outward one border at a time. At the top level every
 * state is open: their picks first, then the rest.
 */
fun openStates(home: String?, picked: List<String>, level: Int): List<String> {
    if (home == null || home !in STATE_NEIGHBORS) return emptyList()
    val open = mutableListOf<String>()
    val limit = fameLevel(level).states
    for (state in picked) {
        if (open.size >= limit) break
        if (state == home || state in open) continue
        val reached = (open + home).any { state in STATE_NEIGHBORS[it].orEmpty() }
        if (reached) open += state
    }
    if (level >= TOP_FAME_LEVEL) {
        open += STATE_NEIGHBORS.keys.filter { it != home && it !in open }.sortedBy(::stateName)
    }
    return open
}

/** The states word could spread to next: those bordering [home] or an [open] state, by name. */
fun frontier(home: String?, open: List<String>): List<String> {
    if (home == null || home !in STATE_NEIGHBORS) return emptyList()
    return (open + home)
        .flatMap { STATE_NEIGHBORS[it].orEmpty() }
        .filter { it != home && it !in open }
        .distinct()
        .sortedBy(::stateName)
}

/**
 * Where the player stands: their [fame] and [level], how far towards the next level they are
 * ([progress]), and whether one more wrong name would drop them a level ([nearDrop]). [open] are
 * the states sending them reports, [frontier] where word could spread next, and [toPick] how many
 * of those the level lets them open that they haven't picked yet.
 */
data class FameStanding(
    val fame: Int,
    val level: Int,
    val title: String,
    val progress: Float,
    val nearDrop: Boolean,
    val open: List<String>,
    val frontier: List<String>,
    val toPick: Int,
)

/**
 * Where [home]'s player stands, from their [journal] and the states they've [picked]. A [fameOverride]
 * stands in for the fame the journal earns, for trying out the levels in debug builds.
 */
fun fameStanding(
    home: String?,
    journal: List<JournalEntry>,
    picked: List<String>,
    fameOverride: Int? = null,
): FameStanding {
    val fame = fameOverride ?: fameOf(journal)
    val level = levelFor(fame)
    val open = openStates(home, picked, level.number)
    val frontier = frontier(home, open)
    return FameStanding(
        fame = fame,
        level = level.number,
        title = fameTitle(level.number),
        progress = progressToNext(fame),
        nearDrop = level.number > 0 && fame - level.fame < WRONG_NAME_FAME,
        open = open,
        frontier = frontier,
        toPick = (level.states - open.size).coerceIn(0, frontier.size),
    )
}

/** The states that closed when [home]'s player fell from level [from] to [to]. */
fun closedStates(home: String?, picked: List<String>, from: Int, to: Int): List<String> =
    openStates(home, picked, from) - openStates(home, picked, to).toSet()

/**
 * The player's picks once they've picked [state] to open next: straight after the [open] states, so
 * it opens now, with the rest of their earlier picks kept after it.
 */
fun withPick(picked: List<String>, open: List<String>, state: String): List<String> =
    open + state + picked.filter { it != state && it !in open }
