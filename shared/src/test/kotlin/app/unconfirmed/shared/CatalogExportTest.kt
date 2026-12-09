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
