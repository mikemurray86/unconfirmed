package app.unconfirmed.shared

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchTest {
    private fun caseFor(definition: CaseDefinition, type: ClueType, searched: Double = 0.0) = ActiveCase(
        caseId = definition.id,
        state = definition.state,
        slot = 0,
        bearings = emptyList(),
        phase = CasePhase.INVESTIGATING,
        searchedMeters = searched,
        clueTypes = listOf(type),
    )

    private fun definitionWith(spot: ClueSpot, type: ClueType): CaseDefinition = ALL_CASES.first { definition ->
        definition.clues.any { it.type == type && clueSpot(it, definition.scene) == spot }
    }

    private val inScenery = definitionWith(ClueSpot.SCENERY, ClueType.FOOTPRINTS)
    private val atHome = definitionWith(ClueSpot.DOOR, ClueType.WITNESS_SKETCH)

    @Test
    fun onlyWitnessesAtHomeAreKnockedFor() {
        for (definition in ALL_CASES + FALSE_REPORT_CASES) {
            for (clue in definition.clues) {
                val spot = clueSpot(clue, definition.scene)
                assertEquals(clue.witness == null, spot == ClueSpot.SCENERY, "${definition.id} ${clue.id}")
                if (spot == ClueSpot.DOOR) assertTrue(Landmark.HOUSE in landmarksFor(definition.scene))
            }
        }
    }

    @Test
    fun aClueComesCloseThenTurnsUpByItself() {
        assertEquals(SearchStep.NEAR, searchStep(0.0, 1.0, ClueSpot.SCENERY, roll = 0.0))
        assertEquals(SearchStep.NOTHING, searchStep(CLUE_NEAR_METERS, 1.0, ClueSpot.SCENERY, roll = 0.0))
        assertEquals(
            SearchStep.TURNS_UP,
            searchStep(CLUE_NEAR_METERS, CLUE_REACH_METERS, ClueSpot.DOOR, roll = 0.999),
        )
        assertEquals(SearchStep.NOTHING, searchStep(MAX_SEARCH_METERS, 0.0, ClueSpot.DOOR, roll = 0.0))
    }

    @Test
    fun aWitnessOutAndAboutJustComesOver() {
        assertEquals(SearchStep.TURNS_UP, searchStep(0.0, 1.0, ClueSpot.MET, roll = 0.0))
    }

    @Test
    fun lookingInTheRightSortOfPlaceFindsAClueCloseBy() {
        val prints = caseFor(inScenery, ClueType.FOOTPRINTS, CLUE_NEAR_METERS)
        assertTrue(lookFindsClue(prints, inScenery, Landmark.TRUCK, roll = 0.999))
        assertFalse(lookFindsClue(prints, inScenery, Landmark.HOUSE, roll = 0.0))
        val sketch = caseFor(atHome, ClueType.WITNESS_SKETCH, CLUE_NEAR_METERS)
        assertTrue(lookFindsClue(sketch, atHome, Landmark.HOUSE, roll = 0.999))
        assertFalse(lookFindsClue(sketch, atHome, Landmark.TRUCK, roll = 0.0))
    }

    @Test
    fun lookingEarlyOnlySometimesPaysOffAndNeverStraightAfterAClue() {
        val case = caseFor(inScenery, ClueType.FOOTPRINTS)
        assertFalse(lookFindsClue(case, inScenery, Landmark.CAIRN, roll = 0.0))
        val further = case.copy(searchedMeters = LOOK_MIN_METERS)
        assertTrue(lookFindsClue(further, inScenery, Landmark.CAIRN, roll = 0.0))
        assertFalse(lookFindsClue(further, inScenery, Landmark.CAIRN, roll = LOOK_CHANCE))
    }

    @Test
    fun thereIsNothingToFindOnceEveryClueIsFound() {
        val done = caseFor(inScenery, ClueType.FOOTPRINTS, CLUE_NEAR_METERS).copy(cluesFound = 1)
        assertNull(nextClueSpot(done, inScenery))
        assertFalse(clueNear(done, inScenery))
        assertFalse(lookFindsClue(done, inScenery, Landmark.CAIRN, roll = 0.0))
    }

    @Test
    fun theBushWithTheClueLooksLikeAnyOther() {
        assertEquals(SignKind.RUSTLE, clueSign().kind)
        assertFalse(clueBushShakes(0.0, 0.0))
        val rolls = (0..20).map { it / 20.0 }
        for (a in rolls) for (b in rolls) assertTrue(signAt(MAX_HEAT, 0.99, a, b, 0.0).finding != SignFinding.CLUE)
    }

    /** How far the player walks for one clue, tapping every bush and landmark or walking past them all. */
    private fun walkFor(random: Random, looks: Boolean): Double {
        var case = caseFor(inScenery, ClueType.FOOTPRINTS)
        var walked = 0.0
        var nextLandmark = random.nextDouble(LANDMARK_MAX_METERS)
        while (true) {
            walked += STEP
            if (looks && clueNear(case, inScenery) && clueBushShakes(STEP, random.nextDouble())) return walked
            if (looks && walked >= nextLandmark) {
                if (lookFindsClue(case, inScenery, Landmark.CAIRN, random.nextDouble())) return walked
                nextLandmark += random.nextDouble(LANDMARK_MIN_METERS, LANDMARK_MAX_METERS)
            }
            case = when (searchStep(case.searchedMeters, STEP, ClueSpot.SCENERY, random.nextDouble())) {
                SearchStep.TURNS_UP -> return walked
                SearchStep.NEAR -> case.copy(searchedMeters = CLUE_NEAR_METERS)
                SearchStep.NOTHING -> case.copy(searchedMeters = case.searchedMeters + STEP)
            }
        }
    }

    @Test
    fun everyoneFindsTheClueInTimeAndLookingFindsItSooner() {
        val random = Random(7)
        val looking = (0 until 3000).map { walkFor(random, looks = true) }
        val passing = (0 until 3000).map { walkFor(random, looks = false) }
        assertTrue(looking.average() in 100.0..160.0, "looking ${looking.average()}")
        assertTrue(passing.average() in 150.0..200.0, "passing ${passing.average()}")
        assertTrue((looking + passing).max() <= MAX_SEARCH_METERS + STEP)
    }

    private companion object {
        const val STEP = 2.0
    }
}
