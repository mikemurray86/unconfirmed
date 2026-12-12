package app.unconfirmed.game.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * How much detail the scenery is drawn with. Full, unless the device has shown it can't keep up
 * (see [FrameWatch]); then light for the rest of the session, which leaves the outlines off things
 * in the haze and the ferns out of the far distance. A device that keeps up never sees the difference.
 */
object SceneDetail {
    /** True once the scene has been too slow for this device: see [FrameWatch]. Read it while drawing. */
    var light by mutableStateOf(false)
        internal set
}

/**
 * Watches how long the scene's frames take to draw, start to finish, and says when a device plainly
 * can't keep up: when, after [warmUp] frames to let the scene load, the middle one of the last
 * [window] took longer than [slowSeconds], three times what a 60 Hz screen allows. A middle value
 * rather than an average, so a single long frame, such as coming back to the game, doesn't count.
 */
class FrameWatch(private val window: Int = 60, private val warmUp: Int = 30, private val slowSeconds: Float = 0.05f) {
    private val gaps = FloatArray(window)
    private val sorted = FloatArray(window)
    private var ticks = 0

    /** Notes how long the latest frame took, in seconds. True once the device is too slow. */
    fun note(gapSeconds: Float): Boolean {
        ticks++
        if (ticks <= warmUp) return false
        val k = ticks - warmUp - 1
        gaps[k % window] = gapSeconds
        if (k + 1 < window) return false
        gaps.copyInto(sorted)
        sorted.sort()
        return sorted[window / 2] > slowSeconds
    }
}
