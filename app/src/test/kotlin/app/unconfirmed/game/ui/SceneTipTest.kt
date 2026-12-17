package app.unconfirmed.game.ui

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SceneTipTest {
    private fun top(target: Rect) = tipTop(target, tip = 150f, height = 1_560f, gap = 30f, clear = 350f)

    @Test
    fun aTipGoesOverTheThingAndNeverOnIt() {
        val farOff = Rect(200f, 800f, 280f, 840f)
        assertEquals(620f, top(farOff))
        assertTrue(top(farOff) + 150f < farOff.top)
    }

    @Test
    fun aTipGoesUnderSomethingHighUp() {
        val flying = Rect(400f, 300f, 600f, 450f)
        assertEquals(480f, top(flying))
    }

    @Test
    fun aTipStaysClearOfTheReadoutWhenTheThingFillsTheScene() {
        assertEquals(350f, top(Rect(0f, 100f, 1_000f, 1_300f)))
    }

    @Test
    fun aFrameIsNeverTooSmallToSee() {
        val frame = frameRound(Rect(100f, 100f, 110f, 104f), least = 126f, room = 15f)
        assertEquals(126f, frame.width)
        assertEquals(126f, frame.height)
        assertEquals(105f, frame.center.x)
    }
}
