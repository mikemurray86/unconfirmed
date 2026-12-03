package app.unconfirmed.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LandmarkTest {
    @Test
    fun everySceneHasLandmarks() {
        Scene.entries.forEach { assertTrue(landmarksFor(it).size >= 2, "$it") }
    }

    @Test
    fun theSameCasePassesTheSameLandmarks() {
        Scene.entries.forEach { scene ->
            val first = (0 until 10).map { landmarkAt(scene, 42L, it) }
            assertEquals(first, (0 until 10).map { landmarkAt(scene, 42L, it) })
        }
    }

    @Test
    fun neverTheSameKindTwiceRunning() {
        Scene.entries.forEach { scene ->
            for (seed in 0L until 20L) {
                val walk = (0 until 15).map { landmarkAt(scene, seed, it) }
                walk.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b, "$scene seed $seed") }
                walk.forEach { assertTrue(it in landmarksFor(scene)) }
            }
        }
    }

    @Test
    fun gapsStayInRange() {
        for (i in 0 until 50) {
            val gap = landmarkGap(7L, i)
            assertTrue(gap in LANDMARK_MIN_METERS..LANDMARK_MAX_METERS, "gap $gap")
        }
    }

    @Test
    fun everyLandmarkHasSomethingToSay() {
        Landmark.entries.forEach { mark ->
            assertTrue(mark.notes.isNotEmpty())
            assertEquals(mark.notes[0], mark.note(mark.notes.size))
        }
    }
}
