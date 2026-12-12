package app.unconfirmed.shared

import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CryptipediaTest {
    private fun finished(definition: CaseDefinition, named: String, score: Int, at: Long = 30 * 60_000L) = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = listOf(0.0, 120.0, 240.0),
        cluesFound = 3,
        phase = CasePhase.DONE,
        deductionId = named,
        photoScore = score,
        walkedMeters = 1200.0,
        startedAtMillis = 0L,
        finishedAtMillis = at,
    )

    private fun entry(definition: CaseDefinition, named: String, score: Int, id: String, at: Long = 30 * 60_000L) =
        journalEntryFor(finished(definition, named, score, at), definition, id)!!

    private fun millis(year: Int, month: Int, day: Int) =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private val utc = TimeZone.getTimeZone("UTC")

    private val animalCase = FALSE_REPORT_CASES.first()

    private fun pages(): List<CreaturePage> {
        val entries = listOf(
            entry(FLAT_WATER, "bigfoot", 90, "a"),
            entry(DUSK_CROSSING, "jersey-devil", 60, "b"),
            entry(animalCase, animalCase.answerId, 60, "c"),
        )
        return journalPages(entries, "MT", listOf("WY"))
    }

    @Test
    fun sectionsRunHomeThenOpenStatesThenElsewhereThenAnimals() {
        val sections = journalSections(pages(), "MT", listOf("WY"))
        assertEquals(
            listOf(
                SectionKind.STATE to "MT",
                SectionKind.STATE to "WY",
                SectionKind.ELSEWHERE to null,
                SectionKind.ORDINARY to null,
            ),
            sections.map { it.kind to it.state },
        )
        assertTrue(sections[0].pages.all { it.state == "MT" && !it.ordinary })
        assertEquals(listOf("jersey-devil"), sections[2].pages.map { it.creatureId })
        assertEquals(listOf(animalCase.answerId), sections[3].pages.map { it.creatureId })
    }

    @Test
    fun aFilterKeepsItsPagesAndDropsEmptyHeadings() {
        val all = pages()
        val seen = journalSections(all, "MT", listOf("WY"), JournalFilter.SEEN).flatMap { it.pages }
        assertEquals(
            setOf(FLAT_WATER.answerId, "jersey-devil", animalCase.answerId),
            seen.map {
                it.creatureId
            }.toSet(),
        )
        val seenKinds = journalSections(all, "MT", listOf("WY"), JournalFilter.SEEN).map { it.state }
        assertTrue("WY" !in seenKinds, "nothing seen in Wyoming yet, so no Wyoming heading")
        val rumored = journalSections(all, "MT", listOf("WY"), JournalFilter.RUMORED).flatMap { it.pages }
        assertTrue(rumored.isNotEmpty() && rumored.all { it.best == null })
        val debunked = journalSections(all, "MT", listOf("WY"), JournalFilter.DEBUNKED)
        assertEquals(listOf(SectionKind.ORDINARY), debunked.map { it.kind })
    }

    @Test
    fun loreUnlocksOneRankAtATime() {
        val lore = mapOf("x" to CreatureLore(listOf("one", "two", "three")))
        fun page(best: JournalRank?, ordinary: Boolean = false, entries: List<JournalEntry> = emptyList()) =
            CreaturePage("x", "X", "MT", "", best, entries, ordinary = ordinary)
        fun view(best: JournalRank?) = loreFor(page(best), lore)!!

        assertEquals(LoreView(emptyList(), 3), view(null))
        assertEquals(LoreView(emptyList(), 3), view(JournalRank.RUMORED))
        assertEquals(LoreView(listOf("one"), 2), view(JournalRank.SIGHTED))
        assertEquals(LoreView(listOf("one", "two"), 1), view(JournalRank.DOCUMENTED))
        assertEquals(LoreView(listOf("one", "two", "three"), 0), view(JournalRank.CONFIRMED))

        val named = entry(animalCase, animalCase.answerId, 10, "d")
        val debunked = page(JournalRank.SIGHTED, ordinary = true, entries = listOf(named))
        assertEquals(LoreView(listOf("one", "two", "three"), 0), loreFor(debunked, lore))
        assertNull(loreFor(page(JournalRank.CONFIRMED).copy(creatureId = "unwritten"), lore))
    }

    @Test
    fun theCaseLogGroupsByMonthNewestFirst() {
        val entries = listOf(
            entry(FLAT_WATER, "bigfoot", 90, "nov", millis(2026, 11, 3)),
            entry(FLAT_WATER, "flathead-lake-monster", 90, "dec1", millis(2026, 12, 1)),
            entry(KNOCKS_IN_THE_TIMBER, "bigfoot", 90, "dec9", millis(2026, 12, 9)),
        )
        val log = reportLog(entries, zone = utc)
        assertEquals(listOf(2026 to 12, 2026 to 11), log.map { it.year to it.month })
        assertEquals(listOf("dec9", "dec1"), log[0].entries.map { it.id })

        val bigfoot = reportLog(entries, FLAT_WATER.answerId, utc).flatMap { it.entries }
        assertTrue(bigfoot.all { it.creatureId == FLAT_WATER.answerId })
    }

    @Test
    fun aCreatureIsOnlyPlacedWhereItsBeenInvestigated() {
        val rumored = journalPages(emptyList(), "TX").first { it.creatureId == "chupacabra" }
        assertTrue(rumored.investigatedIn.isEmpty(), "a rumor gives away no states")
        val page = journalPages(listOf(entry(FLAT_WATER, "bigfoot", 90, "a")), "MT")
            .first { it.creatureId == FLAT_WATER.answerId }
        assertEquals(listOf("MT"), page.investigatedIn)
    }

    @Test
    fun everyCreatureHasLore() {
        val ids = (ALL_CASES + FALSE_REPORT_CASES).map { it.answerId }.distinct()
        val missing = ids.filter { id -> (CREATURE_LORE[id]?.paragraphs?.size ?: 0) < 2 }
        assertTrue(missing.isEmpty(), "no lore yet for ${missing.size} of ${ids.size}: $missing")
        assertTrue(CREATURE_LORE.keys.all { it in ids }, "lore for a creature not in the game")
    }
}
