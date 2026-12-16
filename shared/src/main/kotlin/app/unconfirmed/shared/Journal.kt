package app.unconfirmed.shared

import java.util.Calendar
import java.util.TimeZone
import kotlinx.serialization.Serializable

/**
 * One closed case, as the player's own record of it. Entries are kept on the phone for now. Each
 * has its own [id] and a [version], so they can move to the server later without a rewrite.
 *
 * Journal entries are proof of what the player walked and named, so they are never traded. Any
 * tradeable creature or egg should be a separate item that refers to an entry by [id].
 */
@Serializable
data class JournalEntry(
    val id: String,
    val caseId: String,
    val caseTitle: String,
    /** The creature that was really there, whatever the player named. */
    val creatureId: String,
    val creatureName: String,
    val namedId: String?,
    val namedName: String?,
    val rank: JournalRank,
    val photoScore: Int,
    val state: String,
    val cluesFound: Int,
    val cluesTotal: Int,
    val walkedMeters: Double,
    val startedAtMillis: Long?,
    val finishedAtMillis: Long,
    /** The photos taken in the encounter. Entries filed before photos were kept have none. */
    val photos: List<Photo> = emptyList(),
    val version: Int = CURRENT_VERSION,
    /** The region the case was played in, so its photos are redrawn in the same scenery. */
    val region: Region? = null,
    /**
     * The ids of the clues found, in [caseId]'s own clue list, in the order they turned up. Entries
     * filed before clues were kept have none, though [cluesFound] still counts them.
     */
    val clueIds: List<String> = emptyList(),
) {
    val correct: Boolean get() = namedId == creatureId

    companion object {
        const val CURRENT_VERSION = 1
    }
}

/** Builds the journal entry for a finished case, or null if it isn't finished. */
fun journalEntryFor(case: ActiveCase, definition: CaseDefinition, id: String): JournalEntry? {
    if (case.phase != CasePhase.DONE) return null
    val answer = definition.answer
    val named = suspectOn(definition, case.deductionId)
    val score = case.photoScore ?: 0
    return JournalEntry(
        id = id,
        caseId = definition.id,
        caseTitle = case.title(definition),
        creatureId = answer.id,
        creatureName = answer.name,
        namedId = named?.id,
        namedName = named?.name,
        rank = journalRank(named?.id == answer.id, score),
        photoScore = score,
        state = case.state,
        cluesFound = foundClues(case, definition).size,
        cluesTotal = case.clues(definition).size,
        walkedMeters = case.walkedMeters,
        startedAtMillis = case.startedAtMillis,
        finishedAtMillis = case.finishedAtMillis ?: 0L,
        photos = case.photos,
        region = case.region,
        clueIds = foundClues(case, definition).map { it.id },
    )
}

/**
 * Whether the report [id] is the one that earned its creature's finished sketch: the first in
 * [journal] to confirm it. Seeing through a false report confirms nothing, however good the photo.
 */
fun earnedSketch(journal: List<JournalEntry>, id: String): Boolean {
    val entry = journal.firstOrNull { it.id == id } ?: return false
    if (entry.rank != JournalRank.CONFIRMED || caseById(entry.caseId)?.answer?.ordinary == true) return false
    return journal.none { it.id != id && it.creatureId == entry.creatureId && it.rank == JournalRank.CONFIRMED }
}

/** A clue the player found on a case, with what it showed of the creature that was really there. */
data class Evidence(val caseId: String, val clue: Clue, val trait: String?)

/**
 * What the player has turned up about a creature across all their reports on it: one clue of each
 * type, from the newest report that found one. [entries] are newest first.
 */
fun evidenceIn(entries: List<JournalEntry>): List<Evidence> = entries
    .flatMap { entry ->
        val definition = caseById(entry.caseId) ?: return@flatMap emptyList()
        entry.clueIds.mapNotNull { id ->
            definition.clues.firstOrNull { it.id == id }?.let { Evidence(definition.id, it, definition.traitOf(it)) }
        }
    }
    .distinctBy { it.clue.type }
    .sortedBy { it.clue.type.ordinal }

/**
 * A creature's page in the journal. [best] is null for a creature still only rumored. [evidence]
 * is the clues found on it so far, and [clueTypes] every kind of clue its cases can turn up.
 */
data class CreaturePage(
    val creatureId: String,
    val name: String,
    val state: String,
    val fieldNotes: String,
    val best: JournalRank?,
    val entries: List<JournalEntry>,
    val evidence: List<Evidence> = emptyList(),
    val clueTypes: List<ClueType> = emptyList(),
    /** True for an ordinary animal from a false report, which has a page only once it's been met. */
    val ordinary: Boolean = false,
) {
    /**
     * The states the player has investigated it in, newest first. Only states with a report on
     * file, so the journal never gives away where else a creature is said to be.
     */
    val investigatedIn: List<String> get() = entries.map { it.state }.distinct()

    /** Whether the player has seen through a false report about it: named it right at least once. */
    val debunked: Boolean get() = ordinary && entries.any { it.correct }

    /** Whether the player has earned the creature's finished sketch, the prize for confirming it. */
    val sketched: Boolean get() = !ordinary && best == JournalRank.CONFIRMED
}

/**
 * One page per creature that the player has met or could meet: every case answer in [state] and
 * the [open] states whose reports reach the player (see [openStates]), plus anything already in the
 * journal from elsewhere. Pages with entries come first, newest
 * report first within each page. The ordinary animals behind [falseReports] only get a page once
 * the player has met one.
 */
fun journalPages(
    entries: List<JournalEntry>,
    state: String?,
    open: List<String> = emptyList(),
    cases: List<CaseDefinition> = ALL_CASES,
    falseReports: List<CaseDefinition> = FALSE_REPORT_CASES,
): List<CreaturePage> {
    val byCreature = entries.groupBy { it.creatureId }
    val met = metCreatures(entries)
    // The states the player's fame has opened up come after their own.
    val reached = listOfNotNull(state) + open
    val available = reached.flatMap { here -> cases.filter { it.state == here } }.map { it.answer to it.state }
    val elsewhere = cases.filter { it.answer.id in met && it.state != state }.map { it.answer to it.state }
    val animals = falseReports.filter { it.answer.id in met }.map { it.answer to it.state }
    val every = cases + falseReports
    return (available + elsewhere + animals)
        .distinctBy { (creature, _) -> creature.id }
        .map { (creature, creatureState) ->
            val own = byCreature[creature.id].orEmpty().sortedByDescending { it.finishedAtMillis }
            CreaturePage(
                creatureId = creature.id,
                name = creature.name,
                state = creatureState,
                fieldNotes = creature.entry,
                best = own.maxOfOrNull { it.rank },
                entries = own,
                evidence = evidenceIn(own),
                clueTypes = every
                    .filter { it.answerId == creature.id }
                    .flatMap { case -> case.clues.map { it.type } }
                    .distinct()
                    .sortedBy { it.ordinal },
                ordinary = creature.ordinary,
            )
        }
        .sortedWith(compareBy<CreaturePage> { it.best == null }.thenByDescending { it.best })
}

/** Which of the journal's creatures the contents show. */
enum class JournalFilter { ALL, SEEN, RUMORED, DEBUNKED }

private fun JournalFilter.keeps(page: CreaturePage): Boolean = when (this) {
    JournalFilter.ALL -> true
    JournalFilter.SEEN -> page.best != null
    JournalFilter.RUMORED -> page.best == null
    JournalFilter.DEBUNKED -> page.debunked
}

/** What a heading in the contents groups: one state's creatures, those met farther off, or animals. */
enum class SectionKind { STATE, ELSEWHERE, ORDINARY }

/** A heading in the journal's contents, with the creature pages under it. [state] is set for [SectionKind.STATE]. */
data class JournalSection(val kind: SectionKind, val state: String?, val pages: List<CreaturePage>)

/**
 * The contents of the journal, grouped: the [home] state's creatures, then each of the [open]
 * states' in the order fame reached them, then creatures met elsewhere, then the ordinary animals
 * from false reports. Only pages [filter] keeps are listed, and a heading left empty is dropped.
 */
fun journalSections(
    pages: List<CreaturePage>,
    home: String?,
    open: List<String> = emptyList(),
    filter: JournalFilter = JournalFilter.ALL,
): List<JournalSection> {
    val kept = pages.filter { filter.keeps(it) }
    val (animals, creatures) = kept.partition { it.ordinary }
    val reached = (listOfNotNull(home) + open).distinct()
    val byState = reached.map { state ->
        JournalSection(SectionKind.STATE, state, creatures.filter { it.state == state })
    }
    val elsewhere = JournalSection(SectionKind.ELSEWHERE, null, creatures.filter { it.state !in reached })
    val ordinary = JournalSection(SectionKind.ORDINARY, null, animals)
    return (byState + elsewhere + ordinary).filter { it.pages.isNotEmpty() }
}

/**
 * What a creature's page shows of its [CreatureLore]: the paragraphs its best rank has unlocked, and
 * how many are still to find.
 */
data class LoreView(val unlocked: List<String>, val locked: Int)

/**
 * The lore a page has earned. A rumour gets none, a sighting the first paragraph, a documented
 * creature all but the last, and a confirmed one all of it. An ordinary animal seen through is
 * written up in full. Null when no lore has been written for the creature.
 */
fun loreFor(page: CreaturePage, lore: Map<String, CreatureLore> = CREATURE_LORE): LoreView? {
    val all = lore[page.creatureId]?.paragraphs ?: return null
    val shown = when {
        page.debunked -> all.size
        else -> when (page.best) {
            null, JournalRank.RUMORED -> 0
            JournalRank.SIGHTED -> 1
            JournalRank.DOCUMENTED -> all.size - 1
            JournalRank.CONFIRMED -> all.size
        }
    }.coerceIn(0, all.size)
    return LoreView(all.take(shown), all.size - shown)
}

/** One month of the case log: [month] is 1 to 12. */
data class ReportMonth(val year: Int, val month: Int, val entries: List<JournalEntry>)

/**
 * Every report in the journal, or only those on [creatureId], newest first and grouped by the month
 * they were filed in [zone]. (Calendar rather than java.time, which older phones the app runs on lack.)
 */
fun reportLog(
    entries: List<JournalEntry>,
    creatureId: String? = null,
    zone: TimeZone = TimeZone.getDefault(),
): List<ReportMonth> {
    val calendar = Calendar.getInstance(zone)
    return entries
        .filter { creatureId == null || it.creatureId == creatureId }
        .sortedByDescending { it.finishedAtMillis }
        .groupBy {
            calendar.timeInMillis = it.finishedAtMillis
            calendar.get(Calendar.YEAR) to calendar.get(Calendar.MONTH) + 1
        }
        .map { (at, filed) -> ReportMonth(at.first, at.second, filed) }
}
