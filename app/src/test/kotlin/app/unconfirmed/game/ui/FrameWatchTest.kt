package app.unconfirmed.game.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FrameWatchTest {
    private fun FrameWatch.run(gaps: List<Float>) = gaps.map { note(it) }.last()

    @Test
    fun aDeviceThatKeepsUpStaysAtFullDetail() {
        val watch = FrameWatch()
        // A steady 30 ticks a second, with a long pause now and then, as on coming back to the game.
        val gaps = List(600) { if (it % 40 == 0) 1.5f else 0.033f }
        assertFalse(watch.run(gaps))
    }

    @Test
    fun aSlowStartWhileTheSceneLoadsDoesNotCount() {
        val watch = FrameWatch()
        assertFalse(watch.run(List(30) { 0.2f } + List(200) { 0.033f }))
    }

    @Test
    fun aDeviceThatCantKeepUpIsNoticed() {
        val watch = FrameWatch()
        assertFalse(watch.run(List(60) { 0.065f }), "not before a full window after warming up")
        assertTrue(watch.run(List(30) { 0.065f }))
    }
}
