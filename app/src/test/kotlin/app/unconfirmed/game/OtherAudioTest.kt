package app.unconfirmed.game

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OtherAudioTest {
    private val other = OtherAudio(quietMillis = 10_000)

    @Test
    fun theMusicKeepsOffWhileAPodcastPlays() {
        other.arrive(heard = true, now = 0)
        for (now in 2_000L..60_000L step 2_000) other.check(heard = true, now = now)
        assertTrue(other.playing)
    }

    @Test
    fun theMusicComesBackOnceThePodcastIsOver() {
        other.arrive(heard = true, now = 0)
        other.check(heard = true, now = 30_000)
        other.check(heard = false, now = 32_000)
        assertTrue(other.playing)
        other.check(heard = false, now = 40_000)
        assertFalse(other.playing)
    }

    @Test
    fun aGapBetweenSongsIsNotTheEnd() {
        other.arrive(heard = true, now = 0)
        other.check(heard = false, now = 8_000)
        other.check(heard = true, now = 9_000)
        other.check(heard = false, now = 18_000)
        assertTrue(other.playing)
    }

    @Test
    fun somethingStartingMidGameLeavesTheMusicAlone() {
        other.arrive(heard = false, now = 0)
        other.check(heard = true, now = 2_000)
        assertFalse(other.playing)
    }
}
