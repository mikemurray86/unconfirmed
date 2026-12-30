package app.unconfirmed.shared

import java.util.TimeZone
import kotlinx.serialization.Serializable

enum class ClueType(val title: String) {
    FOOTPRINTS("Footprints"),
    AUDIO("Field recording"),
    TRAIL_CAM("Trail-cam still"),
    WITNESS_SKETCH("Witness sketch"),
    SAMPLE("Hair or feather sample"),
}

/** How many of a case's clues one playthrough hands out. */
const val CLUES_PER_CASE = 3

/** What a save made before clue types were drawn at random holds. */
val LEGACY_CLUE_TYPES = listOf(ClueType.FOOTPRINTS, ClueType.AUDIO, ClueType.TRAIL_CAM)

/** Which drawn figure stands in for a witness in the scene. Each is one real-looking person, reused. */
enum class WitnessFigure {
    /** A fair-haired girl of about seven in a lavender hoodie. */
    GIRL,

    /** A boy of eight or so: ball cap, green t-shirt over a long-sleeved one, jeans and sneakers. */
    BOY,

    /** Farmers, ranchers, drivers, foremen: a canvas chore coat, feed cap, jeans and work boots. */
    FARMER,

    /** Deckhands, skippers, captains and fishermen: heavyset and bearded, yellow slicker, knit cap. */
    DECKHAND,

    /** Rangers, lookouts and naturalists: uniform shirt and badge, campaign hat. */
    RANGER,

    /** Hunters, trappers and shooters: blaze-orange vest and cap over a canvas jacket. */
    HUNTER,

    /** A woman in a teal rain jacket, jeans and boots, dark shoulder-length hair. */
    WOMAN,

    /** A grandmother: grey hair in a bun, glasses, cardigan and long skirt. */
    GRANDMOTHER,

    /** A grandfather: flat cap, white hair, glasses, cardigan and a cane. */
    GRANDFATHER,

    /** Hikers, campers and guides: beanie, fleece and a backpack. */
    HIKER,
}

/**
 * Someone the player meets in the scene who hands over a clue, rather than it lying on the ground.
 * [who] is how they're named over the clue, such as "The girl who hooked it".
 */
data class Witness(val figure: WitnessFigure, val who: String)

/** A clue. With a [witness], it's handed over by them in person instead of being found lying about. */
data class Clue(val id: String, val type: ClueType, val text: String, val witness: Witness? = null)

/**
 * [traits] says what each clue type shows for this creature. Two suspects with the same trait for
 * a type can't be told apart by that clue. A suspect with no trait for a type can't be ruled out by it.
 * An [ordinary] suspect is an everyday animal, not a cryptid: the answer to a false report. See
 * FalseReports.kt.
 */
data class Suspect(
    val id: String,
    val name: String,
    val entry: String,
    val traits: Map<ClueType, String> = emptyMap(),
    val ordinary: Boolean = false,
)

/**
 * A case is only offered in [state], the US state its cryptid is reported in, so every creature a
 * player meets is local lore. [scene] is the kind of place the lead describes, drawn as the
 * first-person view while the player investigates. [headlines] and [teasers] are the ways the paper
 * can run the story, so a regular reader can't tell the creature from the front page alone. The
 * first headline is the one saves from before there was a choice get. [place] names where the story
 * is datelined, when the scene's usual name doesn't fit. [story] is shared by the copies of a
 * [RegionalStory] that run in different states, and is otherwise the case's own id.
 */
data class CaseDefinition(
    val id: String,
    val state: String,
    val scene: Scene,
    val place: String? = null,
    val headlines: List<String>,
    val teasers: List<String>,
    val lead: String,
    val clues: List<Clue>,
    val suspects: List<Suspect>,
    val answerId: String,
    val solvedNote: String,
    val story: String = id,
) {
    init {
        require(headlines.isNotEmpty()) { "$id needs at least one headline" }
        require(teasers.isNotEmpty()) { "$id needs at least one teaser" }
    }

    /** Headline number [index], wrapping round so an old save's number always finds one. */
    fun headline(index: Int): String = headlines[Math.floorMod(index, headlines.size)]

    /** Teaser number [index], wrapping round like [headline]. */
    fun teaser(index: Int): String = teasers[Math.floorMod(index, teasers.size)]

    val answer: Suspect get() = suspects.first { it.id == answerId }

    /** Where in the country the case is, which sets how its scenery looks. */
    val region: Region get() = regionOf(state)
    fun clue(id: String) = clues.first { it.id == id }
}

/**
 * Draws which of [definition]'s clue types a playthrough gets. Any set can come up, including one
 * that leaves more than one suspect standing: the player names the creature after the photo, and a
 * wrong name only caps that journal entry at Sighted. A case with no more clues than are handed out
 * gets all of them.
 */
fun pickClueTypes(definition: CaseDefinition, seed: Long): List<ClueType> {
    val available = definition.clues.map { it.type }
    if (available.size <= CLUES_PER_CASE) return available
    val options = combinations(available, CLUES_PER_CASE)
    val random = SeededRandom(seed xor definition.id.hashCode().toLong())
    return options[random.nextInt(options.size)]
}

/**
 * Which of [definition]'s headlines the paper runs. [seed] should change from day to day and with
 * each case the player takes, so the same story isn't always printed the same way.
 */
fun pickHeadline(definition: CaseDefinition, seed: Long): Int =
    SeededRandom(seed xor definition.id.hashCode().toLong() xor 0x68656164L).nextInt(definition.headlines.size)

/** Which of [definition]'s teasers runs under the headline, drawn apart from it so the pairs mix. */
fun pickTeaser(definition: CaseDefinition, seed: Long): Int =
    SeededRandom(seed xor definition.id.hashCode().toLong() xor 0x7465617365L).nextInt(definition.teasers.size)

/** How many stories a state's paper runs in a day, at most. */
const val PAPER_STORIES = 5

/**
 * The stories a paper runs from [cases]: one for each creature, and at most [limit] of them. [day]
 * (see [paperSeed]) draws which creatures make the paper, the order they're printed in, and which
 * story runs when a creature has more than one, so the paper holds steady all day and is new the
 * next. A creature in [skip] is left out altogether.
 *
 * [solved] are the ids of the stories the player has followed up from this paper today, oldest
 * first (see [solvedOn]). Their creatures go to the back of the day's draw, the most recently solved
 * last, so a creature that didn't make the paper fills the gap first. Once those run out the solved
 * ones come round again, so a state with few creatures keeps its paper full, and each comes back
 * with a story the player hasn't followed up today if it has one, or else the one followed up longest ago.
 */
fun runToday(
    cases: List<CaseDefinition>,
    day: Long,
    skip: Set<String> = emptySet(),
    limit: Int = PAPER_STORIES,
    solved: List<String> = emptyList(),
): List<CaseDefinition> {
    val drawn = cases.groupBy { it.answerId }.filterKeys { it !in skip }.map { (creature, stories) ->
        val random = SeededRandom(day xor creature.hashCode().toLong() xor 0x72756EL)
        val story = stories[random.nextInt(stories.size)]
        val order = random.nextLong()
        val fresh = stories.filter { it.id !in solved }
        val runs = when {
            story.id !in solved -> story
            fresh.isEmpty() -> stories.minBy { solved.lastIndexOf(it.id) }
            else -> fresh[SeededRandom(day xor creature.hashCode().toLong() xor 0x6E6577L).nextInt(fresh.size)]
        }
        runs to order
    }.sortedBy { it.second }.map { it.first }
    val byId = cases.associateBy { it.id }
    val backOrder = solved.mapNotNull { byId[it]?.answerId }.asReversed().distinct().asReversed()
    val back = backOrder.mapNotNull { creature -> drawn.firstOrNull { it.answerId == creature } }
    return (drawn - back.toSet() + back).take(limit)
}

/**
 * The ids of the stories [journal] shows were followed up from [state]'s paper on [day] (see
 * [dayWindow]), oldest first.
 */
fun solvedOn(
    journal: List<JournalEntry>,
    state: String?,
    day: Long,
    zone: TimeZone = TimeZone.getDefault(),
): List<String> = journal
    .filter { storyState(it) == state && dayWindow(it.finishedAtMillis, zone) == day }
    .sortedBy { it.finishedAtMillis }
    .map { it.caseId }

private fun <T> combinations(items: List<T>, size: Int): List<List<T>> = when {
    size == 0 -> listOf(emptyList())
    items.size < size -> emptyList()
    else -> combinations(items.drop(1), size - 1).map { listOf(items.first()) + it } +
        combinations(items.drop(1), size)
}

@Serializable
enum class JournalRank(val label: String) {
    RUMORED("Rumored"),
    SIGHTED("Sighted"),
    DOCUMENTED("Documented"),
    CONFIRMED("Confirmed"),
}

/** Naming the wrong creature caps the entry at Sighted, however good the photo is. */
fun journalRank(correctDeduction: Boolean, photoScore: Int): JournalRank = when {
    !correctDeduction -> JournalRank.SIGHTED
    photoScore >= 75 -> JournalRank.CONFIRMED
    photoScore >= 35 -> JournalRank.DOCUMENTED
    else -> JournalRank.SIGHTED
}

/**
 * A case runs from the lead, through the search, to the encounter once the player taps a sighting,
 * then naming what they saw, and done. Saves from before naming came after the photo go straight
 * from the encounter to done, as their creature was named first.
 */
@Serializable
enum class CasePhase { LEAD, INVESTIGATING, ENCOUNTER, NAMING, DONE }

/**
 * A player's progress through a case. Saved after every change, so a closed app loses nothing.
 * Clues turn up one at a time as the player walks, in the order of [clueTypes].
 */
@Serializable
data class ActiveCase(
    val caseId: String,
    /** The two-letter US state the case was opened in. */
    val state: String,
    val slot: Int,
    /** A suggested heading for each clue. Walking any other way finds it just as well. */
    val bearings: List<Double>,
    val cluesFound: Int = 0,
    val phase: CasePhase = CasePhase.LEAD,
    /** The creature the player named, after the photo. */
    val deductionId: String? = null,
    val photoScore: Int? = null,
    val walkedMeters: Double = 0.0,
    /** Metres walked since the last clue turned up. */
    val searchedMeters: Double = 0.0,
    val startedAtMillis: Long? = null,
    val finishedAtMillis: Long? = null,
    /** The clue types drawn for this playthrough, in the order they turn up. */
    val clueTypes: List<ClueType> = LEGACY_CLUE_TYPES,
    /** Every photo taken in the encounter, in the order they were taken. */
    val photos: List<Photo> = emptyList(),
    /** Which of the case's headlines the paper ran when the player took it. */
    val headline: Int = 0,
    /**
     * The region the player was in when they took the case, which sets its scenery. Null for saves
     * from before regions, which use the case's own.
     */
    val region: Region? = null,
    /**
     * The creatures the player guessed while searching, one for each clue at most, oldest first.
     * They're never told whether a guess was right. Right ones draw the creature out, and wrong
     * ones put it off: see [heatOf].
     */
    val guesses: List<String> = emptyList(),
    /** How many sightings the player let pass without tapping. */
    val missedSightings: Int = 0,
    /** How far the player has gone since the last chance of a sighting. */
    val sightingMeters: Double = 0.0,
    /** The bait the player has picked up on this case and is carrying, oldest first. */
    val bait: List<Lure> = emptyList(),
    /** The bait the player has set out on this case, oldest first. See [heatOf]. */
    val luresUsed: List<Lure> = emptyList(),
    /** Whether the creature has already given the player its one fright on this case. See [scareComes]. */
    val scared: Boolean = false,
    /** The case's heat as the player feels it on the walk. See [feltHeatAfter]. */
    val feltHeat: Double = 0.0,
    /**
     * Whether false reports were on when the player took the case, so ordinary animals are in its
     * field guide (see [fieldGuideFor]). Changing the option later doesn't change a case under way.
     */
    val falseReports: Boolean = false,
    /** How many [PresenceStage]s the player has been told about on this case. */
    val presenceShown: Int = 0,
    /** How far the player had walked when they set the trail cam, or null while it's in the kit. */
    val camSetAtMeters: Double? = null,
    /** How far the player had walked at their last recording, or null if they haven't made one. */
    val recordedAtMeters: Double? = null,
    /** Whether a creature the player is a specialist in has called on this case. See [familiarCalling]. */
    val familiarCalled: Boolean = false,
    /** Whether a creature the player is a specialist in has been on the trail cam on this case. See [familiarOnCam]. */
    val familiarCaught: Boolean = false,
    /** Whether the player has been shown the sketch this case earned. See [earnedSketch]. */
    val sketchShown: Boolean = false,
    /** What the player has pencilled beside each suspect, by the suspect's id. See [withMark]. */
    val suspectMarks: Map<String, SuspectMark> = emptyMap(),
    /** What the player has written down about the case. See [withNotes]. */
    val notes: String = "",
) {
    /** The headline the player took the case under, kept for the whole case and its journal entry. */
    fun title(definition: CaseDefinition): String = definition.headline(headline)

    /** The clues this playthrough hands out. Types the case has no clue for are skipped. */
    fun clues(definition: CaseDefinition): List<Clue> =
        clueTypes.mapNotNull { type -> definition.clues.firstOrNull { it.type == type } }

    fun allCluesFound(definition: CaseDefinition): Boolean = cluesFound >= clues(definition).size
}

/** How many investigations a player can set aside at once. */
const val MAX_PAUSED_CASES = 3

/**
 * Only an investigation under way can be paused: a lead can just be turned down, and once the
 * creature is named the case plays out. A case is never paused twice over.
 */
fun canPause(case: ActiveCase?, paused: List<ActiveCase>): Boolean = case != null &&
    case.phase == CasePhase.INVESTIGATING &&
    paused.size < MAX_PAUSED_CASES &&
    paused.none { it.caseId == case.caseId }

/** The clues the player has turned up so far, oldest first. */
fun foundClues(case: ActiveCase, definition: CaseDefinition): List<Clue> = case.clues(definition).take(case.cluesFound)
