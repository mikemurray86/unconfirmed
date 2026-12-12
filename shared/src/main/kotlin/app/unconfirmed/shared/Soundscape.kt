package app.unconfirmed.shared

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * The game's music, made up as it plays rather than read from recordings. It's built to sit
 * quietly under a walk without ever quite settling:
 *  - a low D drone that slowly beats against itself, with a sub-bass beneath
 *  - a pad of minor chords whose notes slide into one another, wandering at random through a
 *    pool of them rather than going round a loop
 *  - wind: filtered noise that gusts and drops away
 *  - stray music-box bells from a dark (Phrygian) scale, trailing off through an echo
 *  - with [tension] up, as the creature gets closer: the chords turn sour and change faster, the
 *    pad darkens and wavers, the wind picks up, and a plucked bass pulse comes in, keeping time
 *    with a heartbeat that quickens as it climbs. Up high, as in an encounter: a high tremolo
 *    rubbing a semitone apart, and a second drone a semitone above the first
 *
 * [chime] plays the cue for a clue turning up: three bright bells rising to a sour note, with the
 * music ducking under it. [call] plays a creature's own call when it shows itself, ducked the same way.
 * [farCall] plays it from far off: muffled, quieter, and trailing away in the echo. With [hiss] on,
 * a recorder's tape hiss runs under everything.
 *
 * Call [render] from one audio thread. The other controls may be set from any thread.
 */
class Soundscape(private val sampleRate: Int = 22_050, seed: Long = 1) {
    /** How tense the music is, from 0 (wandering) to 1 (it's right there). Changes ease in over a few seconds. */
    @Volatile var tension = 0f

    /** Whether the music plays. With it off, [chime] still sounds. */
    @Volatile var music = true

    /** Overall level, from 0 to 1. It's eased, so dropping it to 0 fades out. */
    @Volatile var volume = 1f

    @Volatile private var chimeRequested = false

    @Volatile private var callRequested: String? = null
    private var calling: CreatureCall? = null

    @Volatile private var lureRequested: Lure? = null
    private var luring: LureSound? = null

    @Volatile private var cueRequested: FieldCue? = null

    // Footsteps have a voice of their own, so a stride never cuts off a cue that matters.
    @Volatile private var footstepRequested: FieldCue? = null
    private var stepping: FieldCueSound? = null

    @Volatile private var farCallRequested: Pair<String, Float>? = null
    private var farCalling: CreatureCall? = null
    private var farLevel = 0f
    private var farLow = 0f
    private var farLower = 0f

    /** Whether a recorder's tape hiss is running. Eased in and out. */
    @Volatile var hiss = false
    private var hissNow = 0f
    private var hissLast = 0f
    private var cueing: FieldCueSound? = null
    private var calls = 0

    private val rate = sampleRate.toFloat()
    private val random = Random(seed)
    private var sample = 0L

    // Eased versions of the controls, so nothing ever jumps.
    private var tensionNow = 0f
    private var musicNow = 0f
    private var volumeNow = 0f
    private var duck = 0f
    private val duckRelease = exp(-1f / (rate * 1.2f))

    /** Plays the cue for a clue turning up. */
    fun chime() {
        chimeRequested = true
    }

    /** Plays the call of a creature showing itself. [kind] is its call trait, as its audio clue has it. */
    fun call(kind: String) {
        callRequested = kind
    }

    /** Plays the sound of the player setting out [lure]. */
    fun lure(lure: Lure) {
        lureRequested = lure
    }

    /**
     * Plays a creature's call from far off, muffled by the distance. [kind] is its call trait, and
     * [level] how loud, from 0 to 1.
     */
    fun farCall(kind: String, level: Float) {
        farCallRequested = kind to level.coerceIn(0f, 1f)
    }

    /** Plays one of the small sounds of the walk: see [FieldCue]. */
    fun cue(cue: FieldCue) {
        cueRequested = cue
    }

    /**
     * Plays a footstep, such as [FieldCue.SLOSH], which comes round every stride. It has a voice of
     * its own and doesn't duck the music, so it never cuts off a sign's cue or a fright's sting.
     */
    fun footstep(cue: FieldCue) {
        footstepRequested = cue
    }

    /** Fills [out] with the next samples, mono, from -1 to 1. */
    fun render(out: FloatArray, from: Int = 0, count: Int = out.size - from) {
        for (i in from until from + count) out[i] = next()
    }

    /** True once the level has faded all the way out. */
    val silent: Boolean get() = volumeNow < 0.0005f && volume == 0f

    // ---- Drone -------------------------------------------------------------------------------------

    private val droneA = Osc(rate)
    private val droneB = Osc(rate)
    private val droneFifth = Osc(rate)
    private val sub = Osc(rate)
    private val rub = Osc(rate)
    private val rubOvertone = Osc(rate)
    private val overtones = Array(3) { Osc(rate) }

    private fun drone(seconds: Float): Float {
        val breathe = 0.65f + 0.35f * sine(seconds * 0.05f)
        val body = droneA.next(D2) * 0.3f + droneB.next(D2 * 1.004f) * 0.3f +
            droneFifth.next(A2 * 0.998f) * 0.2f + sub.next(D2 / 2) * 0.12f
        // A phone speaker can't play much below 200 Hz, so the drone carries overtones the ear
        // hears the low note in. Each drifts in and out on its own, like a bowed string.
        var upper = 0f
        overtones.forEachIndexed { k, osc ->
            val drift = 0.5f + 0.5f * sine(seconds * (0.037f + k * 0.017f) + k * 0.4f)
            upper += osc.next(D2 * (k + 2) * (1f + k * 0.0011f)) * DRONE_OVERTONES[k] * drift
        }
        // A semitone above the root: the sound of something being wrong.
        val wrong = (rub.next(D2 * SEMITONE) * 0.3f + rubOvertone.next(D2 * SEMITONE * 3) * 0.22f) * tensionNow
        return ((body + upper) * breathe + wrong) * 0.22f
    }

    // ---- Pad ---------------------------------------------------------------------------------------

    private val padVoices = Array(4) { PadVoice(rate) }
    private var chord = CALM_CHORDS[0]
    private var nextChord = 0f

    /** For tests: how many times the chord has changed, and which chords have played. */
    internal var chordChanges = 0
        private set
    internal val chordsHeard = HashSet<List<Int>>()

    /** The next chord: never the same one again, and the tenser it is, the likelier a sour one. */
    private fun changeChord(seconds: Float) {
        val pool = if (random.nextFloat() < (tensionNow * 1.3f).coerceAtMost(0.9f)) TENSE_CHORDS else CALM_CHORDS
        var next = pool[random.nextInt(pool.size)]
        if (next === chord) next = pool[(pool.indexOf(next) + 1) % pool.size]
        chord = next
        chordChanges++
        chordsHeard += chord.toList()
        chord.forEachIndexed { v, note -> padVoices[v].target = midiHz(note) }
        // Long and slow while it's quiet, quicker as it closes in, never quite regular.
        val length = CHORD_SECONDS + (FAST_CHORD_SECONDS - CHORD_SECONDS) * tensionNow
        nextChord = seconds + length * (0.8f + 0.4f * random.nextFloat())
    }

    private fun pad(seconds: Float): Float {
        if (seconds >= nextChord) changeChord(seconds)
        // Tenser, the notes slide over faster, the sound darkens, and it starts to waver.
        val glide = 0.9f - 0.5f * tensionNow
        val tone = 0.25f - 0.15f * tensionNow
        val waver = 1f - 0.35f * tensionNow * (0.5f + 0.5f * sine(seconds * (1.5f + 5f * tensionNow)))
        var sum = 0f
        padVoices.forEachIndexed { v, voice ->
            // Each note swells on its own slow cycle, so the chord shimmers.
            val swell = 0.55f + 0.45f * sine(seconds * (0.06f + v * 0.023f) + v * 0.31f)
            sum += voice.next(glide, tone) * swell
        }
        return sum * 0.058f * waver
    }

    private class PadVoice(private val rate: Float) {
        var target = 0f
        var freq = 0f
        private val a = Osc(rate)
        private val b = Osc(rate)
        private val octave = Osc(rate)
        private var low = 0f

        /** [glide] is how many seconds it takes to slide most of the way to a new note; [tone] how bright it is. */
        fun next(glide: Float, tone: Float): Float {
            if (freq == 0f) freq = target
            // Glides to each new note, so the chords bend into one another.
            freq += (target - freq) * (1f / (rate * glide))
            val raw = a.next(freq) + b.next(freq * 1.0035f) + octave.next(freq * 2.001f) * 0.3f
            low += (raw - low) * tone
            return low
        }
    }

    // ---- Pulse -------------------------------------------------------------------------------------

    private val plucks = ArrayList<Pluck>()
    private var pulseStep = 0

    /** Plucks the next note of the bass pulse, from the chord that's playing. */
    private fun pluck() {
        val level = ((tensionNow - PULSE_FROM) / 0.3f).coerceIn(0f, 1f)
        if (level <= 0f) return
        val note = chord[PULSE_PATTERN[pulseStep % PULSE_PATTERN.size]]
        // Now and then, when it's tense, a note is pushed up a semitone.
        val sour = if (random.nextFloat() < tensionNow * 0.25f) 1 else 0
        plucks += Pluck(midiHz(note + 12 + sour), 0.1f * level * (if (pulseStep % 2 == 0) 1f else 0.65f), rate)
        pulseStep++
    }

    private fun plucks(): Float {
        var sum = 0f
        val each = plucks.iterator()
        while (each.hasNext()) {
            val pluck = each.next()
            sum += pluck.next()
            if (pluck.done) each.remove()
        }
        return sum
    }

    /** A soft, muted bass pluck with an octave above it, so a phone speaker can carry it. */
    private class Pluck(private val freq: Float, private val level: Float, private val rate: Float) {
        private val root = Osc(rate)
        private val upper = Osc(rate)
        private var age = 0
        private var low = 0f
        var done = false
            private set

        fun next(): Float {
            val t = age++ / rate
            val raw = root.next(freq) * exp(-t * 5f) + upper.next(freq * 2f) * 0.5f * exp(-t * 9f)
            low += (raw - low) * 0.3f
            if (t > 1f) done = true
            return low * (1f - exp(-t * 300f)) * level
        }
    }

    // ---- Wind --------------------------------------------------------------------------------------

    private var windLow = 0f
    private var windBand = 0f
    private var gust = 0f
    private var gustTarget = 0.4f
    private var nextGust = 0f

    private fun wind(seconds: Float): Float {
        if (seconds >= nextGust) {
            // Gustier the closer it feels.
            gustTarget = 0.15f + random.nextFloat() * random.nextFloat() * (1f + tensionNow) + 0.15f * tensionNow
            nextGust = seconds + 2f + random.nextFloat() * 6f
        }
        gust += (gustTarget - gust) * (1f / (rate * 1.6f))
        // A band-pass that wanders, so the wind seems to whistle round things.
        val centre = 280f + 260f * sine(seconds * 0.031f) + 180f * gust
        val f = 2f * sin(PI.toFloat() * centre / rate)
        val noise = random.nextFloat() * 2f - 1f
        windLow += f * windBand
        val high = noise - windLow - 0.35f * windBand
        windBand += f * high
        return windBand * gust * 0.12f
    }

    // ---- Bells -------------------------------------------------------------------------------------

    private val bells = ArrayList<Bell>()
    private var nextBell = 2.5f
    private val pendingBells = ArrayList<Pair<Float, Bell>>()

    private fun scheduleBells(seconds: Float) {
        if (seconds < nextBell) return
        val calm = tensionNow < 0.5f
        val scale = if (calm) PHRYGIAN else TRITONES
        val start = scale[random.nextInt(scale.size)]
        // Now and then a few notes falling away, like a music box winding down.
        val notes = if (random.nextFloat() < 0.35f) 3 else 1
        var step = start
        repeat(notes) { n ->
            val freq = D5 * SEMITONE.pow(step)
            pendingBells += seconds + n * 0.42f to Bell(freq, 0.11f, rate)
            step -= 1 + random.nextInt(3)
        }
        nextBell = seconds + if (calm) 3.5f + random.nextFloat() * 6f else 6f + random.nextFloat() * 8f
    }

    private fun bells(seconds: Float, loud: Boolean): Float {
        val it = pendingBells.iterator()
        while (it.hasNext()) {
            val (at, bell) = it.next()
            if (seconds >= at && bell.loud == loud) {
                bells += bell
                it.remove()
            }
        }
        var sum = 0f
        val each = bells.iterator()
        while (each.hasNext()) {
            val bell = each.next()
            if (bell.loud != loud) continue
            sum += bell.next()
            if (bell.done) each.remove()
        }
        return sum
    }

    /** A bell or music-box note: a few out-of-tune partials, each dying away at its own rate. */
    private class Bell(freq: Float, private val level: Float, private val rate: Float, val loud: Boolean = false) {
        private val oscs = BELL_PARTIALS.map { Osc(rate) }
        private val freqs = BELL_PARTIALS.map { freq * it.first }
        private val decay = BELL_PARTIALS.map { exp(-1f / (rate * it.third)) }
        private val amp = BELL_PARTIALS.map { it.second }.toFloatArray()
        private var age = 0
        var done = false
            private set

        fun next(): Float {
            age++
            val attack = (age / (rate * 0.004f)).coerceAtMost(1f)
            var sum = 0f
            for (k in oscs.indices) {
                sum += oscs[k].next(freqs[k]) * amp[k]
                amp[k] *= decay[k]
            }
            if (amp[0] < 0.0005f) done = true
            return sum * attack * level
        }
    }

    // ---- Echo --------------------------------------------------------------------------------------

    private val echo = FloatArray((sampleRate * 1.2f).toInt())
    private var echoAt = 0
    private var echoLow = 0f

    private fun echo(input: Float): Float {
        val tapA = echo[(echoAt - (rate * 0.42f).toInt() + echo.size) % echo.size]
        val tapB = echo[(echoAt - (rate * 0.71f).toInt() + echo.size) % echo.size]
        val wet = tapA * 0.6f + tapB * 0.4f
        // Each repeat comes back darker, as if from further off.
        echoLow += (wet - echoLow) * 0.35f
        echo[echoAt] = input + echoLow * 0.5f
        echoAt = (echoAt + 1) % echo.size
        return wet
    }

    // ---- Tension ---------------------------------------------------------------------------------

    private val tremoloA = Osc(rate)
    private val tremoloB = Osc(rate)
    private var beatPhase = 0f
    private var thumpAge = -1f
    private var thumpFreq = 0f
    private val thump = Osc(rate)
    private val thumpUpper = Osc(rate)

    private fun tense(seconds: Float): Float {
        if (tensionNow < 0.01f) return 0f
        // Lub-dub, quickening as the tension climbs.
        val bpm = 58f + 34f * tensionNow
        val before = beatPhase
        beatPhase = (beatPhase + bpm / 60f / rate) % 1f
        if (beatPhase < before || (before < 0.28f && beatPhase >= 0.28f)) {
            thumpAge = 0f
            thumpFreq = if (beatPhase < 0.28f) 62f else 52f
        }
        // The bass pulse plucks twice to each heartbeat, so it quickens along with it.
        if (beatPhase < before || (before < 0.5f && beatPhase >= 0.5f)) pluck()
        var heart = 0f
        if (thumpAge >= 0f) {
            val t = thumpAge / rate
            val bend = 0.7f + 0.3f * exp(-t * 18f)
            val attack = 1f - exp(-t * 400f)
            // The low thud, plus a shorter knock an octave and a fifth up that a phone speaker can play.
            heart =
                (
                    thump.next(thumpFreq * bend) * exp(-t * 9f) +
                        thumpUpper.next(thumpFreq * 3f * bend) * 0.6f * exp(-t * 22f)
                    ) *
                attack
            thumpAge++
            if (t > 0.6f) thumpAge = -1f
        }
        val shiver = 0.5f + 0.5f * sine(seconds * 6.5f)
        val swell = 0.6f + 0.4f * sine(seconds * 0.09f)
        val strings = (tremoloA.next(D6) + tremoloB.next(D6 * SEMITONE)) * shiver * swell
        return (heart * 0.55f + strings * 0.022f) * tensionNow
    }

    // ---- Mixing ------------------------------------------------------------------------------------

    private fun next(): Float {
        val seconds = sample / rate
        sample++
        if (chimeRequested) {
            chimeRequested = false
            CHIME.forEachIndexed { n, (step, level) ->
                pendingBells += seconds + n * 0.11f to Bell(D5 * SEMITONE.pow(step), level, rate, loud = true)
            }
            duck = 1f
        }
        callRequested?.let { kind ->
            callRequested = null
            calling = CreatureCall(kind, rate, seed = calls++)
            duck = 1f
        }
        lureRequested?.let { lure ->
            lureRequested = null
            luring = LureSound(lure, rate, seed = calls++)
            duck = 1f
        }
        cueRequested?.let { cue ->
            cueRequested = null
            cueing = FieldCueSound(cue, rate, seed = calls++)
            duck = maxOf(duck, 0.6f)
        }
        footstepRequested?.let { cue ->
            footstepRequested = null
            stepping = FieldCueSound(cue, rate, seed = calls++)
        }
        farCallRequested?.let { (kind, level) ->
            farCallRequested = null
            farCalling = CreatureCall(kind, rate, seed = calls++)
            farLevel = level
            duck = maxOf(duck, 0.2f)
        }
        // Two gentle low-passes take the edge off, the way distance and trees do.
        val far = farCalling?.let { voice ->
            val raw = voice.next()
            farLow += (raw - farLow) * 0.35f
            farLower += (farLow - farLower) * 0.35f
            if (voice.done) farCalling = null
            farLower * farLevel
        } ?: 0f
        hissNow += ((if (hiss) 1f else 0f) - hissNow) * (1f / (rate * 0.25f))
        val tape = if (hissNow > 0.001f) {
            val noise = random.nextFloat() * 2f - 1f
            // The difference of two samples keeps only the high fizz of the tape.
            val fizz = noise - hissLast
            hissLast = noise
            fizz * 0.025f * hissNow
        } else {
            0f
        }
        val call = (
            calling?.let { voice ->
                voice.next().also { if (voice.done) calling = null }
            } ?: 0f
            ) + (
            luring?.let { voice ->
                voice.next().also { if (voice.done) luring = null }
            } ?: 0f
            ) + (
            cueing?.let { voice ->
                voice.next().also { if (voice.done) cueing = null }
            } ?: 0f
            ) + (
            stepping?.let { voice ->
                voice.next().also { if (voice.done) stepping = null }
            } ?: 0f
            )
        val ease = 1f / (rate * 2.5f)
        tensionNow += (tension.coerceIn(0f, 1f) - tensionNow) * ease
        musicNow += ((if (music) 1f else 0f) - musicNow) * (1f / (rate * 1.5f))
        volumeNow += (volume.coerceIn(0f, 1f) - volumeNow) * (1f / (rate * 0.3f))
        duck *= duckRelease

        var musicMix = 0f
        var bell = 0f
        if (musicNow > 0.001f) {
            scheduleBells(seconds)
            bell = bells(seconds, loud = false) * musicNow
            musicMix = (drone(seconds) + pad(seconds) + wind(seconds) + tense(seconds) + plucks()) * musicNow
        }
        val cue = bells(seconds, loud = true) + call
        // Far calls go mostly into the echo, so they seem to come from across the valley.
        val wet = echo(bell + cue * 0.6f + far * 1.2f)
        // The music dips under the clue cue, then comes back up.
        val mixed = (musicMix + bell * 0.7f) * MUSIC_LEVEL * (1f - 0.55f * duck) + cue + far * 0.5f + tape + wet * 0.55f
        return softClip(mixed * volumeNow)
    }

    /** A slow sine for swells and drifts, [cycles] turns into its cycle. */
    private fun sine(cycles: Float): Float = sineAt(cycles - floor(cycles))

    private companion object {
        /** How long a chord lasts, on average, when all's quiet, and when it's right there. */
        const val CHORD_SECONDS = 13f
        const val FAST_CHORD_SECONDS = 5f

        /** How tense it has to be before the bass pulse comes in. */
        const val PULSE_FROM = 0.08f

        /** Which of the chord's notes the pulse plucks, in turn: root, third, fifth, third. */
        val PULSE_PATTERN = intArrayOf(0, 1, 2, 1)

        /** The drone's second, third and fourth harmonics. */
        val DRONE_OVERTONES = floatArrayOf(0.32f, 0.2f, 0.1f)

        /** How loud the music sits under the clue cue: well back, as a bed for the walk. */
        const val MUSIC_LEVEL = 0.6f
        val SEMITONE = 2f.pow(1f / 12f)
        const val D2 = 73.42f
        const val A2 = 110f
        const val D5 = 587.33f
        const val D6 = 1174.66f

        /**
         * The quiet chords, as MIDI notes, lowest first: sad and a little off, all round D minor.
         * Dm7, Dm add9, B-flat maj7, Gm9, F over C, A minor, C add9 over E, G minor over B-flat,
         * and E-flat maj7, the flat second that keeps it from ever feeling safe.
         */
        val CALM_CHORDS = arrayOf(
            intArrayOf(50, 53, 57, 60),
            intArrayOf(50, 53, 57, 64),
            intArrayOf(46, 53, 57, 62),
            intArrayOf(43, 46, 53, 57),
            intArrayOf(48, 53, 57, 60),
            intArrayOf(45, 48, 52, 57),
            intArrayOf(52, 55, 60, 62),
            intArrayOf(46, 50, 55, 58),
            intArrayOf(51, 55, 58, 62),
        )

        /**
         * The sour chords, for when it's close: D diminished, E-flat over D, B-flat augmented,
         * G-sharp diminished seventh a tritone off the root, D minor with a major seventh, and A7
         * with a flat ninth.
         */
        val TENSE_CHORDS = arrayOf(
            intArrayOf(50, 53, 56, 62),
            intArrayOf(50, 51, 55, 58),
            intArrayOf(46, 50, 54, 58),
            intArrayOf(44, 47, 50, 53),
            intArrayOf(50, 53, 57, 61),
            intArrayOf(45, 49, 52, 58),
        )

        fun midiHz(note: Int): Float = 440f * 2f.pow((note - 69) / 12f)

        /** Semitones above D for the stray bells: D Phrygian, dark but still tuneful. */
        val PHRYGIAN = intArrayOf(0, 1, 3, 5, 7, 8, 10, 12, 13, 15)

        /** For an encounter: only the most unsettling intervals. */
        val TRITONES = intArrayOf(0, 1, 6, 7, 12, 13)

        /** Bell partials: how far above the note, how loud, and how many seconds to die away. */
        val BELL_PARTIALS = listOf(
            Triple(1f, 1f, 0.75f),
            Triple(2.756f, 0.4f, 0.35f),
            Triple(5.404f, 0.2f, 0.18f),
            Triple(8.933f, 0.08f, 0.09f),
        )

        /** The clue cue, in semitones above D5 and level: up a fifth, up the octave, then a semitone too far. */
        val CHIME = listOf(0 to 0.28f, 7 to 0.28f, 13 to 0.32f)

        /** Rounds off anything too loud instead of clipping it harshly. */
        fun softClip(x: Float): Float {
            val c = x.coerceIn(-3f, 3f)
            return c * (27f + c * c) / (27f + 9f * c * c)
        }
    }
}

/** A sine oscillator that keeps its own phase. */
private class Osc(private val rate: Float) {
    private var phase = 0f

    fun next(freq: Float): Float {
        phase += freq / rate
        if (phase >= 1f) phase -= phase.toInt()
        return sineAt(phase)
    }
}

private val SINE_TABLE = FloatArray(4096) { sin(2 * PI * it / 4096).toFloat() }

private fun sineAt(phase: Float): Float = SINE_TABLE[(phase * 4096).toInt() and 4095]

/** How loud a stretch of sound is: its root mean square. */
fun rms(samples: FloatArray): Float {
    var sum = 0.0
    for (s in samples) sum += s * s
    return kotlin.math.sqrt(sum / samples.size).toFloat()
}

/** The loudest sample in a stretch of sound. */
fun peak(samples: FloatArray): Float = samples.maxOf { abs(it) }
