package app.unconfirmed.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.content.edit
import app.unconfirmed.shared.FieldCue
import app.unconfirmed.shared.Lure
import app.unconfirmed.shared.Soundscape

/**
 * Plays the game's [Soundscape] while the game is on screen. It's made on the fly, on an audio
 * thread of its own.
 *
 * It plays at the phone's media volume, like any other game, whatever the ringer is set to.
 *
 * It keeps out of the way:
 *  - nothing plays, or is even worked out, while the game is off screen
 *  - if something else is already playing, like a podcast for the walk, the music stays off and
 *    only the cues sound. The music comes back once that's over
 *  - the player can turn it all off, and that's remembered
 */
class SoundPlayer(private val context: Context) {
    private val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val soundscape = Soundscape(SAMPLE_RATE)
    private val lock = Any()
    private var thread: Thread? = null

    @Volatile private var wanted = false

    private val otherAudio = OtherAudio(QUIET_MILLIS)

    /** Whether the game makes any sound at all. The player sets it, and it's remembered. */
    var enabled by mutableStateOf(prefs.getBoolean(KEY_ENABLED, true))
        private set

    fun turnOn(on: Boolean) {
        enabled = on
        prefs.edit { putBoolean(KEY_ENABLED, on) }
        if (audible()) startThread() else updateLevels()
    }

    /** How tense the music is, from 0 to 1. See [Soundscape.tension]. */
    var tension: Float
        get() = soundscape.tension
        set(value) {
            soundscape.tension = value
        }

    /** Starts the sound, when the game comes on screen. */
    fun start() {
        otherAudio.arrive(hearsOtherAudio(), SystemClock.elapsedRealtime())
        wanted = true
        if (audible()) startThread()
    }

    /** Fades the sound out, when the game goes off screen. */
    fun stop() {
        wanted = false
        updateLevels()
    }

    /** The cue for a clue turning up. */
    fun chime() {
        if (enabled && wanted) soundscape.chime()
    }

    /** A creature's own call, as it shows itself. [kind] is its call trait. */
    fun call(kind: String) {
        if (enabled && wanted) soundscape.call(kind)
    }

    /** A creature's call from far off, at [level] from 0 to 1. [kind] is its call trait. */
    fun farCall(kind: String, level: Float) {
        if (enabled && wanted) soundscape.farCall(kind, level)
    }

    /** Whether a recorder's tape hiss runs under everything. See [Soundscape.hiss]. */
    var hiss: Boolean
        get() = soundscape.hiss
        set(value) {
            soundscape.hiss = value
        }

    /** The sound of the player setting out [lure]. */
    fun lure(lure: Lure) {
        if (enabled && wanted) soundscape.lure(lure)
    }

    /** One of the small sounds of the walk, like a twig snapping or an owl. */
    fun cue(cue: FieldCue) {
        if (enabled && wanted) soundscape.cue(cue)
    }

    /** A footstep, in a voice of its own. See [Soundscape.footstep]. */
    fun footstep(cue: FieldCue) {
        if (enabled && wanted) soundscape.footstep(cue)
    }

    /** On screen and switched on. */
    private fun audible() = enabled && wanted

    private fun updateLevels() {
        soundscape.volume = if (audible()) 1f else 0f
        soundscape.music = !otherAudio.playing
    }

    /**
     * Whether another app is playing music or speech. The game's own sound must never count: it's
     * still fading out when the player comes straight back, say from the share sheet.
     */
    private fun hearsOtherAudio(): Boolean = when {
        synchronized(lock) { thread == null } -> audio.isMusicActive
        // While our sound runs, older phones can't tell it from anyone else's, and no phone lists
        // what's playing with the volume at zero. The last answer stands.
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ->
            otherAudio.playing
        // Our own track is marked as a game's, so it isn't among these.
        else -> audio.activePlaybackConfigurations.any {
            it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA ||
                it.audioAttributes.usage == AudioAttributes.USAGE_UNKNOWN
        }
    }

    private fun startThread() = synchronized(lock) {
        updateLevels()
        if (thread?.isAlive == true) return@synchronized
        thread = Thread(::play, "soundscape").apply { start() }
    }

    private fun play() {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(
                AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT) *
                    2,
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        val buffer = FloatArray(CHUNK)
        try {
            track.play()
            var chunks = 0
            while (true) {
                if (otherAudio.playing && chunks % CHUNKS_PER_LISTEN == 0) {
                    otherAudio.check(hearsOtherAudio(), SystemClock.elapsedRealtime())
                }
                // The sound can be switched off, or the game leave the screen, at any moment.
                if (chunks++ % CHUNKS_PER_CHECK == 0) updateLevels()
                synchronized(lock) {
                    // Done once it has faded out and shouldn't be heard, so a game off screen
                    // isn't left working out sound nobody hears.
                    if (soundscape.silent && !audible()) {
                        thread = null
                        return
                    }
                }
                soundscape.render(buffer)
                track.write(buffer, 0, buffer.size, AudioTrack.WRITE_BLOCKING)
            }
        } finally {
            track.stop()
            track.release()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 22_050
        const val CHUNK = 1_024
        const val CHUNKS_PER_CHECK = 10

        /** How often to listen for other audio being over: about every two seconds. */
        const val CHUNKS_PER_LISTEN = 40

        /** How long other audio has to be quiet before the music comes back. */
        const val QUIET_MILLIS = 10_000L
        const val KEY_ENABLED = "sound_enabled"
    }
}

/** The game's sound, for any screen that needs to play a cue or set the mood. Null in previews. */
val LocalSound = staticCompositionLocalOf<SoundPlayer?> { null }
