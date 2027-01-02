package app.unconfirmed.game

/**
 * Whether the music should keep off for something else that's playing, like a podcast for the walk.
 *
 * It keeps off only for what was already playing when the game came on screen. Once that has been
 * quiet for [quietMillis], the music may come back. The wait covers the gap between two songs.
 */
internal class OtherAudio(private val quietMillis: Long) {
    /** Whether the music should keep off. */
    @Volatile var playing = false
        private set
    private var lastHeard = 0L

    /** The game has come on screen, with something else [heard] or not. */
    @Synchronized
    fun arrive(heard: Boolean, now: Long) {
        playing = heard
        lastHeard = now
    }

    /** Listens again while the music is keeping off. */
    @Synchronized
    fun check(heard: Boolean, now: Long) {
        if (!playing) return
        if (heard) {
            lastHeard = now
        } else if (now - lastHeard >= quietMillis) {
            playing = false
        }
    }
}
