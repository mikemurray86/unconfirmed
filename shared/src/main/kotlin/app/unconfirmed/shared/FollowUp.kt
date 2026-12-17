package app.unconfirmed.shared

import java.util.TimeZone

/*
 * The paper follows up the player's own reports: the day after they file one, it's printed with
 * their photo, or with a correction if they named the wrong creature. Like fame, it's worked out
 * from the journal rather than saved. It's a page of its own on top of the day's stories (see
 * [runToday]), and never takes the place of one.
 */

/** How many days after it was filed a report can still be followed up, for a player who's been away. */
const val FOLLOW_UP_DAYS = 7L

private const val NO_PHOTO_CAPTION = "The photo did not come out. This is our artist’s best guess."

/** How the paper treats a report. */
enum class FollowUpKind { CONFIRMED, DOCUMENTED, NO_PROOF, DEBUNKED, CORRECTION }

/**
 * The page the paper runs on the player's work. [entry] is the report it's about, [photo] the best
 * photo from it, or null if nothing came out, and [briefs] the lines at the foot of the story.
 * [leads] says whether it goes on top of the day's stories rather than under them.
 */
data class FollowUp(
    val entry: JournalEntry,
    val kind: FollowUpKind,
    val headline: String,
    val teaser: String,
    val report: String,
    val caption: String,
    val photo: Photo?,
    val briefs: List<String>,
    val leads: Boolean,
)

/**
 * What the paper prints on [day] (see [dayWindow]) about the player's own reports, or null if
 * there's nothing to follow up. It covers the last day before this one that they filed any, up to
 * [FOLLOW_UP_DAYS] ago. The best photo of a creature named right gets the story, and the rest of
 * that day's reports are briefs under it. With none named right, the story is a correction.
 *
 * It's on top of the stories until the player files a report that day, then goes under them.
 * [fameLevel] is what the paper calls the player.
 */
fun followUpOn(
    journal: List<JournalEntry>,
    day: Long,
    fameLevel: Int,
    zone: TimeZone = TimeZone.getDefault(),
): FollowUp? {
    // A report whose case is no longer in the game can't have its photo drawn again.
    val byDay = journal.filter { caseById(it.caseId) != null }.groupBy { dayWindow(it.finishedAtMillis, zone) }
    val filedOn = byDay.keys.filter { it < day && day - it <= FOLLOW_UP_DAYS }.maxOrNull() ?: return null
    val filed = byDay.getValue(filedOn).sortedByDescending { it.finishedAtMillis }
    val entry = filed.filter { it.correct }.maxByOrNull { it.photoScore } ?: filed.first()
    val kind = followUpKind(entry)
    val words = FollowUpWords(entry, fameLevel)
    val random = SeededRandom(day xor entry.id.hashCode().toLong())
    val photo = bestPhoto(listOf(entry))?.second
    return FollowUp(
        entry = entry,
        kind = kind,
        headline = words.headlines(kind).let { it[random.nextInt(it.size)] },
        teaser = words.teasers(kind).let { it[random.nextInt(it.size)] },
        report = words.report(kind),
        caption = if (photo == null) NO_PHOTO_CAPTION else words.caption(kind),
        photo = photo,
        briefs =
        listOf(
            if (fromLetter(entry)) "It began with a reader’s letter." else "Our first story: ${entry.caseTitle}",
        ) +
            (filed - entry).map(::briefOn),
        leads = day !in byDay,
    )
}

private fun followUpKind(entry: JournalEntry): FollowUpKind = when {
    !entry.correct -> FollowUpKind.CORRECTION
    caseById(entry.caseId)?.isFalseReport == true -> FollowUpKind.DEBUNKED
    entry.rank == JournalRank.CONFIRMED -> FollowUpKind.CONFIRMED
    entry.rank == JournalRank.DOCUMENTED -> FollowUpKind.DOCUMENTED
    else -> FollowUpKind.NO_PROOF
}

/** Whether [entry] came of a reader's letter rather than one of the paper's own stories. */
private fun fromLetter(entry: JournalEntry): Boolean = caseById(entry.caseId)?.isLetter == true

private fun namedIn(entry: JournalEntry): String = entry.namedName ?: "something else"

/** One line on a report that didn't get the story. */
private fun briefOn(entry: JournalEntry): String {
    val state = stateName(storyState(entry))
    return when (followUpKind(entry)) {
        FollowUpKind.CORRECTION ->
            "Correction: a report from $state named ${namedIn(entry)}. The correct name is ${entry.creatureName}."
        FollowUpKind.DEBUNKED -> "Also solved in $state: ${entry.creatureName}."
        else -> "Also filed from $state: ${entry.creatureName}. ${entry.rank.label}."
    }
}

/** What the paper's headlines call the player at [level]. */
private fun headlineName(level: Int): String = when (level) {
    0 -> "Local Crank"
    1 -> "Local Podcaster"
    2 -> "Correspondent"
    3 -> "Columnist"
    4 -> "Syndicated Columnist"
    5 -> "News Anchor"
    else -> "National Treasure"
}

/** What the paper's stories call the player at [level]. */
private fun storyName(level: Int): String = when (level) {
    0 -> "a local crank"
    1 -> "a local podcaster"
    2 -> "our correspondent"
    3 -> "our columnist"
    4 -> "our syndicated columnist"
    5 -> "the evening news anchor"
    else -> "a national treasure"
}

/**
 * The words for a story on [entry]. Creatures' names are used without "the" or "a", as some take
 * one and some don't.
 */
private class FollowUpWords(private val entry: JournalEntry, level: Int) {
    private val name = entry.creatureName
    private val named = namedIn(entry)
    private val state = stateName(storyState(entry))
    private val title = headlineName(level)
    private val who = storyName(level)
    private val whoFirst = who.replaceFirstChar { it.uppercase() }
    private val source = if (fromLetter(entry)) "a reader’s letter" else "our story"
    private val clues = when (entry.cluesFound) {
        0 -> "not much to go on"
        1 -> "a single clue"
        2 -> "two clues"
        3 -> "three clues"
        else -> "${entry.cluesFound} clues"
    }

    fun headlines(kind: FollowUpKind): List<String> = when (kind) {
        FollowUpKind.CONFIRMED -> listOf(
            "$title Was Right: $name Seen in $state",
            "$name Caught on Camera by $title",
            "The Clearest Photo of $name Yet",
        )
        FollowUpKind.DOCUMENTED -> listOf(
            "$title Reports $name in $state",
            "Blurry Photo Said to Show $name",
            "$name Seen in $state, $title Says",
        )
        FollowUpKind.NO_PROOF -> listOf(
            "$title Saw $name, Has Little to Show for It",
            "$name Seen in $state. Camera Disagrees",
            "$title Names $name, Photo Names Nothing",
        )
        FollowUpKind.DEBUNKED -> listOf(
            "$state Mystery Solved: $name",
            "No Monster Here, Says $title",
            "Case Closed in $state: $name",
        )
        FollowUpKind.CORRECTION -> listOf(
            "Ledger Regrets the Error",
            "$title Names the Wrong Creature",
            "Correction: It Was Not $named",
        )
    }

    fun teasers(kind: FollowUpKind): List<String> = when (kind) {
        FollowUpKind.CONFIRMED -> listOf(
            "“I’ve shown it to my whole bowling team,” writes one reader.",
            "Three readers have canceled camping trips. Two have booked them.",
            "“I told everyone in 1987,” writes a reader in $state.",
        )
        FollowUpKind.DOCUMENTED -> listOf(
            "Half our readers see it. The other half see a tree.",
            "“Turn the page sideways and squint,” one reader suggests.",
            "Our picture desk is split, and no longer having lunch together.",
        )
        FollowUpKind.NO_PROOF -> listOf(
            "“That’s a thumb,” writes one reader.",
            "The Ledger believes it. The Ledger’s lawyers would like another photo.",
            "Readers are asked to stop sending in their own pictures of fog.",
        )
        FollowUpKind.DEBUNKED -> listOf(
            "Witnesses say it looked a lot bigger at the time.",
            "“I knew that,” write eleven readers who did not.",
            "The neighbors are relieved, and a little let down.",
        )
        FollowUpKind.CORRECTION -> listOf(
            "Readers noticed. Readers wrote in. Readers were not kind.",
            "“My eight-year-old could have told you,” writes one reader.",
            "The editor has asked for the field guide back.",
        )
    }

    fun report(kind: FollowUpKind): String {
        val followed = "$whoFirst followed up $source and came back with $clues and a name: $name."
        return when (kind) {
            FollowUpKind.CONFIRMED ->
                "$followed This time there’s a photo to go with it. It’s sharp, it’s in frame, and nobody in this " +
                    "newsroom has a better explanation. We’ve asked around. The Ledger considers it confirmed."
            FollowUpKind.DOCUMENTED ->
                "$followed The photo is soft at the edges, but there’s something in it, and our picture desk won’t " +
                    "say there isn’t. The Ledger is calling it documented, and would welcome a sharper one."
            FollowUpKind.NO_PROOF ->
                "$followed The photo is another matter. We’re printing it anyway, because the space was already " +
                    "set aside. The name stands, and the Ledger would like to see it again with the lens cap off."
            FollowUpKind.DEBUNKED ->
                "$followed No cryptid, then, and full marks for saying so. It takes a steady eye to look at " +
                    "something strange in the dark and see what’s really there."
            FollowUpKind.CORRECTION ->
                "A report filed with this paper by $who named the creature in $source as $named. The " +
                    "correct name is $name. The Ledger has gone back over the evidence and regrets the error. So, " +
                    "we’re told, does $who."
        }
    }

    fun caption(kind: FollowUpKind): String = when (kind) {
        FollowUpKind.CONFIRMED -> "The photo. Not blurry, for once."
        FollowUpKind.DOCUMENTED -> "The photo. Blurry, as always."
        FollowUpKind.NO_PROOF -> "Something, according to the photographer."
        FollowUpKind.DEBUNKED -> "$name, as photographed."
        FollowUpKind.CORRECTION -> "Not $named. $name, as it turns out."
    }
}
