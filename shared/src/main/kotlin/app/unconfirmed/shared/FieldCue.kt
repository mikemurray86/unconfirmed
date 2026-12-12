package app.unconfirmed.shared

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * The small sounds of the walk: a sign catching the player's ear, and the ordinary animal behind
 * a false alarm making off. See [SignKind] and [SignFinding].
 */
enum class FieldCue {
    /** The undergrowth shaking. */
    RUSTLE,

    /** A twig snapping underfoot, out in the dark. */
    SNAP,

    /** A flock bursting up out of the trees. */
    WINGS,

    /** An owl. */
    HOOT,

    /** A deer bounding away. */
    HOOVES,

    /** A raccoon's grumbling chitter. */
    CHITTER,

    /** The creature lunging at the player: a hard hit and a clashing shriek, far louder than the rest. */
    SCARE,

    /** The player wading through a bog pool, a stride at a time. */
    SLOSH,
}

/** The cue a sign makes as it catches the player's ear. */
val SignKind.cue: FieldCue
    get() = when (this) {
        SignKind.BIRDS -> FieldCue.WINGS
        SignKind.EYES -> FieldCue.SNAP
        SignKind.RUSTLE -> FieldCue.RUSTLE
    }

/** The sound the animal behind a false alarm makes as it goes, or null for the creature's own signs, which are silent. */
val SignFinding.cue: FieldCue?
    get() = when (this) {
        SignFinding.DEER -> FieldCue.HOOVES
        SignFinding.OWL -> FieldCue.HOOT
        SignFinding.RACCOON -> FieldCue.CHITTER
        else -> null
    }

/** Plays one [FieldCue], made on the fly like the creature calls. */
internal class FieldCueSound(private val cue: FieldCue, private val rate: Float, seed: Int) {
    private val random = Random(seed)
    private val length = when (cue) {
        FieldCue.RUSTLE -> 1.6f
        FieldCue.SNAP -> 1.0f
        FieldCue.WINGS -> 1.5f
        FieldCue.HOOT -> 1.3f
        FieldCue.HOOVES -> 1.6f
        FieldCue.CHITTER -> 1.1f
        FieldCue.SCARE -> 1.6f
        FieldCue.SLOSH -> 0.9f
    }
    private var sample = 0
    private var phase = 0f
    private var low = 0f
    private var high = 0f
    private var deep = 0f

    val done: Boolean get() = sample / rate >= length

    fun next(): Float {
        val t = sample / rate
        sample++
        if (t >= length) return 0f
        val sound = when (cue) {
            FieldCue.RUSTLE -> rustle(t)
            FieldCue.SNAP -> snap(t)
            FieldCue.WINGS -> wings(t)
            FieldCue.HOOT -> hoot(t)
            FieldCue.HOOVES -> hooves(t)
            FieldCue.CHITTER -> chitter(t)
            FieldCue.SCARE -> scare(t)
            FieldCue.SLOSH -> slosh(t)
        }
        return sound * CUE_LEVEL
    }

    private fun noise() = random.nextFloat() * 2 - 1

    private fun sine(freq: Float, t: Float) = sin(2 * PI.toFloat() * freq * t)

    /** Leaves thrashing in two or three shoves, then settling. */
    private fun rustle(t: Float): Float {
        high += (noise() - high) * 0.4f
        low += (high - low) * 0.1f
        val shoves = 0.5f + 0.5f * sin(2 * PI.toFloat() * 3.2f * t + sin(2 * PI.toFloat() * 1.3f * t))
        val swell = sin(PI.toFloat() * t / length).coerceAtLeast(0f)
        return (high - low) * swell * shoves * 4.4f
    }

    /** A sharp crack of a twig, a softer one after, and something shifting its weight in the leaves. */
    private fun snap(t: Float): Float {
        var out = 0f
        val n = noise()
        for ((at, level) in listOf(0.05f to 1f, 0.38f to 0.6f)) {
            val u = t - at
            if (u < 0f || u > 0.3f) continue
            out += (n * exp(-u * 40f) * 3f + sine(900f, u) * exp(-u * 25f) * 1.3f) * level
        }
        high += (n - high) * 0.4f
        low += (high - low) * 0.1f
        val shift = (t - 0.45f).coerceAtLeast(0f)
        return out + (high - low) * sin(PI.toFloat() * (shift / 0.55f).coerceAtMost(1f)) * 2.5f
    }

    /** Dozens of wings beating at once: noise throbbing fast, fading as the flock gets away, with a few chirps. */
    private fun wings(t: Float): Float {
        high += (noise() - high) * 0.55f
        val beat = 0.5f + 0.5f * sin(2 * PI.toFloat() * 13f * t + 2f * sin(2 * PI.toFloat() * 3.7f * t))
        val away = exp(-t * 1.8f) * (t / 0.05f).coerceAtMost(1f)
        val chirp = if ((t * 7f).toInt() % 3 == 1) sine(3_200f + 600f * sin(40f * t), t) * 0.25f * away else 0f
        return high * beat * away * 3.6f + chirp
    }

    /** Hoo... hoo-hoo: low, soft, round notes. */
    private fun hoot(t: Float): Float {
        var out = 0f
        for ((at, len) in listOf(0.0f to 0.42f, 0.62f to 0.22f, 0.9f to 0.34f)) {
            val u = t - at
            if (u < 0f || u > len) continue
            val env = sin(PI.toFloat() * u / len)
            phase = (phase + (390f - 30f * u / len) / rate) % 1f
            out += (sin(2 * PI.toFloat() * phase) + noise() * 0.06f) * env * 1.5f
        }
        return out
    }

    /** Hooves thudding off into the distance, quickly, in pairs. */
    private fun hooves(t: Float): Float {
        var out = 0f
        var at = 0.05f
        var k = 0
        while (at < length) {
            val u = t - at
            if (u in 0f..0.12f) {
                val away = exp(-at * 1.3f)
                out += (sine(95f, u) * exp(-u * 35f) * 2.4f + noise() * exp(-u * 160f) * 0.6f) * away
            }
            at += if (k % 2 == 0) 0.09f else 0.24f
            k++
        }
        return out
    }

    /** A run of quick, scratchy little chirps, rising and falling. */
    private fun chitter(t: Float): Float {
        val k = (t / 0.075f).toInt()
        val u = t - k * 0.075f
        if (u > 0.05f || k % 6 == 5) {
            phase = 0f
            return 0f
        }
        val pitch = 1_800f + 500f * sin(k * 1.7f)
        phase = (phase + pitch / rate) % 1f
        val env = sin(PI.toFloat() * u / 0.05f)
        return (sin(2 * PI.toFloat() * phase) * 0.8f + noise() * 0.35f) * env * 1.6f
    }

    /**
     * One stride through shallow water, a foot at a time: each goes in with a wet slap, the water
     * washes round the leg as it pulls out, and a few bubbles plop up behind it.
     */
    private fun slosh(t: Float): Float {
        val n = noise()
        high += (n - high) * 0.5f
        low += (high - low) * 0.12f
        deep += (n - deep) * 0.05f
        var out = 0f
        // Plain indexed loops over arrays: this runs for every sample, so it mustn't allocate.
        for (step in SLOSH_STEP_AT.indices) {
            val level = SLOSH_STEP_LEVEL[step]
            val u = t - SLOSH_STEP_AT[step]
            if (u < 0f || u > SLOSH_STEP_LENGTH) continue
            val slap = (high - low) * (u / 0.012f).coerceAtMost(1f) * exp(-u * 11f) * 3.2f
            val wash = deep * sin(PI.toFloat() * u / SLOSH_STEP_LENGTH) * 2.4f
            var bubbles = 0f
            for (k in SLOSH_BUBBLES.indices) {
                val v = u - SLOSH_BUBBLES[k]
                if (v < 0f || v > 0.05f) continue
                // Each one's pitch rises as it bursts.
                val from = 280f + 90f * k
                bubbles += sin(2 * PI.toFloat() * from * (v + 15f * v * v)) * exp(-v * 70f) * 0.9f
            }
            out += (slap + wash + bubbles) * level
        }
        return out
    }

    /**
     * A sting: a heavy low thump and a burst of noise all at once, under two shrieks a little out
     * of tune with each other, swooping down as they die away.
     */
    private fun scare(t: Float): Float {
        val n = noise()
        high += (n - high) * 0.6f
        val thump = sine(55f * (1f + 1.5f * exp(-t * 25f)), t) * exp(-t * 6f) * 3f
        val burst = high * exp(-t * 9f) * 3f
        val swoop = 1f + 0.6f * exp(-t * 2.5f)
        phase = (phase + 1_320f * swoop / rate) % 1f
        low = (low + 1_410f * swoop / rate) % 1f
        val shriek = (sin(2 * PI.toFloat() * phase) + sin(2 * PI.toFloat() * low)) *
            (t / 0.02f).coerceAtMost(1f) * exp(-t * 2.2f) * 1.6f
        return (thump + burst + shriek) * SCARE_GAIN
    }

    private companion object {
        /** How much louder the scare is than the other cues. */
        const val SCARE_GAIN = 1.5f

        const val CUE_LEVEL = 0.32f

        /** When each foot of a wading stride goes in, in seconds, and how hard. */
        val SLOSH_STEP_AT = floatArrayOf(0.02f, 0.46f)
        val SLOSH_STEP_LEVEL = floatArrayOf(1f, 0.8f)

        /** When each bubble plops up after a foot goes in, in seconds. */
        val SLOSH_BUBBLES = floatArrayOf(0.07f, 0.15f, 0.24f)

        /** How long each foot's slosh lasts, in seconds. */
        const val SLOSH_STEP_LENGTH = 0.42f
    }
}
