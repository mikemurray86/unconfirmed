package app.unconfirmed.shared

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

class CatalogExportTest {
    /**
     * Not a check: writes every creature in the game, where it's reported, its cases and its lure to
     * shared/build/cryptid-catalog.json, for tools/cryptid_catalog.py. See `just cryptid-catalog`.
     */
    @Test
    fun writeCatalog() {
        val file = File("build/cryptid-catalog.json")
        file.parentFile.mkdirs()
        file.writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), catalog()))
        assertTrue(file.length() > 0)
    }

    /**
     * Not a check either: writes everything a case shows the player, for every creature, to
     * shared/build/cryptid-review.json, for the review panel `just preview` opens (tools/creature_page.py).
     * Each case carries its field guide and, for every set of clues a playthrough can hand out, the
     * suspects those clues leave standing.
     */
    @Test
    fun writeReview() {
        val file = File("build/cryptid-review.json")
        file.parentFile.mkdirs()
        file.writeText(Json.encodeToString(JsonObject.serializer(), review()))
        assertTrue(file.length() > 0)
    }

    private fun <T> choose(items: List<T>, size: Int): List<List<T>> = when {
        size == 0 -> listOf(emptyList())
        items.size < size -> emptyList()
        else -> choose(items.drop(1), size - 1).map { listOf(items.first()) + it } + choose(items.drop(1), size)
    }

    /** Whether [clues] leave [suspect] standing: no clue shows a trait it doesn't have. */
    private fun standing(suspect: Suspect, answer: Suspect, clues: List<ClueType>) = clues.all { type ->
        suspect.traits[type] == null || suspect.traits[type] == answer.traits[type]
    }

    private fun review(): JsonObject = buildJsonObject {
        putJsonObject("clueTypes") { ClueType.entries.forEach { put(it.name, it.title) } }
        putJsonObject("lures") { Lure.entries.forEach { put(it.name, it.title) } }
        putJsonObject("states") { STATE_NAMES.forEach { (code, name) -> put(code, name) } }
        put("cluesPerCase", CLUES_PER_CASE)
        val regional = REGIONAL_CREATURES.associateBy { it.suspect.id }
        val ids = (FIELD_GUIDES.values.flatten().map { it.id } + ALL_CASES.map { it.answerId }).toSortedSet()
        putJsonObject("creatures") {
            ids.forEach { id ->
                putJsonObject(id) {
                    regional[id]?.let { put("range", strings(it.range.sorted())) }
                    put("lures", strings(CREATURE_LURES[id].orEmpty().map { it.name }.sorted()))
                    put("lore", strings(CREATURE_LORE[id]?.paragraphs.orEmpty()))
                    // Each distinct field-guide entry, and the states whose guides carry it.
                    putJsonArray("entries") {
                        FIELD_GUIDES.flatMap { (state, guide) -> guide.filter { it.id == id }.map { it to state } }
                            .groupBy({ it.first }, { it.second })
                            .forEach { (suspect, states) ->
                                add(
                                    buildJsonObject {
                                        put("name", suspect.name)
                                        put("entry", suspect.entry)
                                        put("ordinary", suspect.ordinary)
                                        put("states", strings(states.sorted()))
                                        putJsonObject("traits") { suspect.traits.forEach { (t, v) -> put(t.name, v) } }
                                    },
                                )
                            }
                    }
                    putJsonArray("cases") {
                        ALL_CASES
                            .filter { it.answerId == id }
                            .sortedWith(compareBy<CaseDefinition> { it.story }.thenBy { it.state })
                            .forEach { add(caseJson(it)) }
                    }
                }
            }
        }
    }

    private fun caseJson(case: CaseDefinition): JsonObject = buildJsonObject {
        val answer = case.answer
        put("id", case.id)
        put("story", case.story)
        put("state", case.state)
        put("scene", case.scene.name)
        case.place?.let { put("place", it) }
        put("headlines", strings(case.headlines))
        put("teasers", strings(case.teasers))
        put("lead", case.lead)
        put("solvedNote", case.solvedNote)
        putJsonArray("clues") {
            case.clues.forEach { clue ->
                add(
                    buildJsonObject {
                        put("id", clue.id)
                        put("type", clue.type.name)
                        put("text", clue.text)
                        answer.traits[clue.type]?.let { put("trait", it) }
                        clue.witness?.let { put("witness", "${it.who} (${it.figure.name.lowercase()})") }
                    },
                )
            }
        }
        putJsonArray("guide") {
            case.suspects.forEach { s ->
                add(
                    buildJsonObject {
                        put("id", s.id)
                        put("name", s.name)
                        put("ordinary", s.ordinary)
                        putJsonObject("traits") { s.traits.forEach { (t, v) -> put(t.name, v) } }
                    },
                )
            }
        }
        // Every hand of clues a playthrough can deal, and who's left once they're all in.
        val types = case.clues.map { it.type }
        val hands = if (types.size <= CLUES_PER_CASE) listOf(types) else choose(types, CLUES_PER_CASE)
        putJsonArray("hands") {
            hands.forEach { hand ->
                add(
                    buildJsonObject {
                        put("clues", strings(hand.map { it.name }))
                        put("standing", strings(case.suspects.filter { standing(it, answer, hand) }.map { it.id }))
                    },
                )
            }
        }
    }

    private fun strings(values: Iterable<String>) = JsonArray(values.map(::JsonPrimitive))

    private fun catalog(): JsonObject {
        val regional = REGIONAL_CREATURES.associateBy { it.suspect.id }
        // Every entry a state's guide has for each creature, with whether it's the regional one.
        val listings = FIELD_GUIDES.flatMap { (state, guide) ->
            guide.map { suspect ->
                val wide = regional[suspect.id]
                Triple(suspect, state, wide != null && wide.suspect === suspect && state in wide.range)
            }
        }
        return buildJsonObject {
            put("minFieldGuide", MIN_FIELD_GUIDE)
            putJsonArray("lures") {
                Lure.entries.forEach { lure ->
                    add(
                        buildJsonObject {
                            put("id", lure.name)
                            put("title", lure.title)
                            put("note", lure.note)
                        },
                    )
                }
            }
            putJsonArray("states") {
                FIELD_GUIDES.keys.sorted().forEach { state ->
                    val cases = casesIn(state)
                    add(
                        buildJsonObject {
                            put("code", state)
                            put("name", stateName(state))
                            put("region", regionOf(state).name)
                            putJsonArray("guide") { FIELD_GUIDES.getValue(state).forEach { add(JsonPrimitive(it.id)) } }
                            putJsonArray("answers") {
                                cases.map { it.answerId }.distinct().forEach { add(JsonPrimitive(it)) }
                            }
                            put("cases", cases.size)
                        },
                    )
                }
            }
            putJsonArray("creatures") {
                listings.groupBy { it.first.id }.toSortedMap().forEach { (id, found) ->
                    val wide = regional[id]
                    add(
                        buildJsonObject {
                            put("id", id)
                            put("lures", strings(CREATURE_LURES[id].orEmpty().map { it.name }.sorted()))
                            if (wide != null) put("range", strings(wide.range.sorted()))
                            // Each distinct entry, and the states whose guides carry it.
                            putJsonArray("entries") {
                                found.groupBy { it.first }.forEach { (suspect, inStates) ->
                                    add(
                                        buildJsonObject {
                                            put("name", suspect.name)
                                            put("entry", suspect.entry)
                                            put("regional", inStates.any { it.third })
                                            put("states", strings(inStates.map { it.second }.sorted()))
                                            putJsonObject("traits") {
                                                suspect.traits.forEach { (type, trait) -> put(type.title, trait) }
                                            }
                                        },
                                    )
                                }
                            }
                            put(
                                "cases",
                                buildJsonArray {
                                    ALL_CASES.filter { it.answerId == id }.sortedBy { it.state }.forEach { case ->
                                        add(
                                            buildJsonObject {
                                                put("id", case.id)
                                                put("state", case.state)
                                                put("headline", case.headlines.first())
                                                put("scene", case.scene.name)
                                                put("story", case.story)
                                                put("regional", case.story != case.id)
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
