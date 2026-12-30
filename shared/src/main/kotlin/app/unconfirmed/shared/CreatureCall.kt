package app.unconfirmed.shared

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A creature's own call, for when it shows itself while the player searches. It's the same sound
 * its audio clue describes, so a player who heard the recording might know it. [kind] is the
 * creature's call trait. One with no call of its own rustles through the undergrowth instead.
 */
internal class CreatureCall(kind: String, private val rate: Float, seed: Int) {
    private val random = Random(seed)
    private val voice: (Float) -> Float = when (kind) {
        CALL_SHRILL -> ::shrill
        CALL_HOWL -> ::howl
        CALL_SPLASH -> ::splash
        CALL_VOICE -> ::singing
        CALL_KNOCK -> ::knock
        CALL_WEEP -> ::weeping
        CALL_BARK -> ::bark
        CALL_LAUGH -> ::laughing
        CALL_UNCLEAR -> ::unclear
        else -> ::rustle
    }
    private val length = when (kind) {
        CALL_SHRILL -> 1.4f
        CALL_HOWL -> 2.6f
        CALL_SPLASH -> 1.6f
        CALL_VOICE -> 2.4f
        CALL_KNOCK -> 1.6f
        CALL_WEEP -> 2.4f
        CALL_BARK -> 1.0f
        CALL_LAUGH -> 3.75f
        CALL_UNCLEAR -> 2.2f
        else -> 1.8f
    }
    private var sample = 0
    private var phase = 0f
    private var phase2 = 0f
    private var low = 0f
    private var high = 0f

    val done: Boolean get() = sample / rate >= length

    fun next(): Float {
        val t = sample / rate
        sample++
        if (t >= length) return 0f
        return voice(t) * CALL_LEVEL
    }

    /** Advances the main oscillator at [freq] and returns a sine with a little of its second harmonic. */
    private fun tone(freq: Float, second: Float = 0.25f): Float {
        phase = (phase + freq / rate) % 1f
        phase2 = (phase2 + 2 * freq / rate) % 1f
        return sin(2 * PI.toFloat() * phase) + second * sin(2 * PI.toFloat() * phase2)
    }

    private fun noise() = random.nextFloat() * 2 - 1

    /** Four quick shrieks, each dropping in pitch. */
    private fun shrill(t: Float): Float {
        val burst = 0.32f
        val k = (t / burst).toInt()
        val u = t - k * burst
        if (k >= 4 || u > 0.18f) {
            tone(0f)
            return 0f
        }
        val env = sin(PI.toFloat() * u / 0.18f)
        return tone(2_400f - 4_000f * u, second = 0.35f) * env * 1.6f
    }

    /** One long howl, rising and falling away, with a slow waver. */
    private fun howl(t: Float): Float {
        val rise = (t / 0.9f).coerceAtMost(1f)
        val fall = ((length - t) / 1.1f).coerceIn(0f, 1f)
        val pitch = 300f + 220f * rise - 120f * (1 - fall) + 9f * sin(2 * PI.toFloat() * 5f * t)
        return tone(pitch, second = 0.3f) * rise * fall
    }

    /** Something heavy going into the water, then drops pattering down. */
    private fun splash(t: Float): Float {
        // Noise that starts bright and darkens as it dies away.
        val cutoff = (0.6f * exp(-t * 2.5f)).coerceAtLeast(0.04f)
        low += (noise() - low) * cutoff
        val wash = low * exp(-t * 1.6f) * 4.5f
        val thump = tone(70f, second = 0f) * exp(-t * 9f) * 0.8f
        val drops = if (t > 0.35f && random.nextFloat() < 0.0009f) 0.5f else 0f
        high = high * 0.995f + drops
        val drip = sin(2 * PI.toFloat() * 1_800f * t) * high * 0.4f
        return wash + thump + drip
    }

    /** A few sung phrases, like a voice answering from across the field. */
    private fun singing(t: Float): Float {
        val phrase = 0.7f
        val k = (t / phrase).toInt()
        val u = t - k * phrase
        if (u > 0.5f) {
            tone(0f)
            return 0f
        }
        val note = floatArrayOf(330f, 294f, 349f, 262f)[k % 4]
        val env = sin(PI.toFloat() * u / 0.5f)
        val vibrato = 1f + 0.012f * sin(2 * PI.toFloat() * 5.5f * t)
        return tone(note * vibrato, second = 0.5f) * env * 1.1f
    }

    /** Three hard, even knocks, like stone on stone. */
    private fun knock(t: Float): Float {
        val gap = 0.45f
        val k = (t / gap).toInt()
        val u = t - k * gap
        if (k >= 3) return 0f
        val body = sin(2 * PI.toFloat() * 190f * u) * exp(-u * 16f) * 2.4f
        val click = noise() * exp(-u * 120f) * 1.2f
        return body + click
    }

    /** Soft sobs, each a breathy catch that falls in pitch, with a gasp of breath between them. */
    private fun weeping(t: Float): Float {
        val sob = 0.6f
        val k = (t / sob).toInt()
        val u = t - k * sob
        high += (noise() - high) * 0.5f
        if (k >= 4) return 0f
        if (u > 0.38f) {
            // The gasp: a short rush of breath.
            tone(0f)
            val gasp = sin(PI.toFloat() * ((u - 0.38f) / 0.22f)).coerceAtLeast(0f)
            return high * gasp * 0.5f
        }
        val env = sin(PI.toFloat() * u / 0.38f) * (1f - 0.15f * k)
        val pitch = 520f - 260f * u + 30f * sin(2 * PI.toFloat() * 7f * t)
        return (tone(pitch, second = 0.4f) * 0.8f + high * 0.35f) * env
    }

    /**
     * One short, gruff bark from down low, then a smaller one: a quick rasp that drops in pitch, buzzy
     * rather than clean, like a small dog clearing its throat.
     */
    private fun bark(t: Float): Float {
        val start = if (t < 0.42f) 0f else 0.42f
        val size = if (start == 0f) 1f else 0.55f
        val u = t - start
        val long = 0.17f * size + 0.05f
        high += (noise() - high) * 0.6f
        if (u > long) {
            tone(0f)
            return 0f
        }
        val env = (u / 0.012f).coerceAtMost(1f) * exp(-u * 9f) * sin(PI.toFloat() * u / long)
        val pitch = (240f - 300f * u) * (1.15f - 0.15f * size)
        val buzz = tone(pitch, second = 0.9f)
        val rasp = 1f + 0.5f * sin(2 * PI.toFloat() * 38f * u)
        return (buzz * 0.9f + high * 0.6f) * rasp * env * size * 2.2f
    }

    /**
     * A laugh from something too big to be laughing: nine deep "ha"s. They climb, then run down, getting lower and
     * further apart, and the last one trails off. Each is a held, open vowel with only a soft breath before it. A
     * hard breath and a steep drop in pitch made it a sneeze.
     */
    private fun laughing(t: Float): Float {
        var start = 0f
        var k = 0
        while (k < LAUGHS - 1 && t >= start + laughGap(k)) {
            start += laughGap(k)
            k++
        }
        val last = k == LAUGHS - 1
        val u = t - start
        low += (noise() - low) * 0.35f
        val breath = if (u < 0.1f) low * 0.2f * sin(PI.toFloat() * u / 0.1f) else 0f
        val held = u - 0.07f
        val long = if (last) 0.75f else laughGap(k) * 0.6f
        if (held < 0f || held > long) return breath
        val x = held / long
        val step = 1f + 0.1f * minOf(k, 2) - 0.055f * maxOf(0, k - 2)
        val bend = 1f + 0.06f * sin(PI.toFloat() * minOf(1f, x * 1.6f)) - (if (last) 0.28f else 0.1f) * x
        val pitch = 165f * step * bend * (1f + 0.01f * sin(2 * PI.toFloat() * 6.5f * t))
        // Two turns to the wrap, so the voice an octave under it stays in step.
        phase = (phase + pitch / rate) % 2f
        val turn = 2 * PI.toFloat() * phase
        var voice = 0.45f * (sin(turn / 2) + 0.6f * sin(turn * 1.5f))
        for (h in 1..14) voice += sin(turn * h) * openVowel(pitch * h)
        val fade = if (last) 0.35f else 0.06f
        val env = (held / 0.03f).coerceAtMost(1f) * ((long - held) / fade).coerceAtMost(1f)
        return breath + voice * env * (1f - 0.055f * k) * 0.56f
    }

    /** How loudly an open "ah" carries a sound at [freq]: strongest round the two pitches that make the vowel. */
    private fun openVowel(freq: Float): Float {
        fun peak(at: Float, width: Float) = ((freq - at) / width).let { exp(-it * it) }
        return peak(760f, 260f) + 0.7f * peak(1_180f, 260f) + 0.22f * peak(2_600f, 500f) + 0.25f * peak(0f, 420f)
    }

    /** From the start of laugh [k] to the start of the next. */
    private fun laughGap(k: Int) = 0.3f + 0.016f * k

    /** Something moving through the undergrowth: soft noise that swells and settles. */
    private fun rustle(t: Float): Float {
        high += (noise() - high) * 0.35f
        low += (high - low) * 0.08f
        val swell = sin(PI.toFloat() * t / length).coerceAtLeast(0f)
        val crackle = 0.6f + 0.4f * sin(2 * PI.toFloat() * 7f * t + sin(2 * PI.toFloat() * 3f * t))
        return (high - low) * swell * crackle * 3.6f
    }

    /**
     * Something calling from too far off to make out: a low, breathy swell, twice, with no pitch or
     * beat to it, so it sounds like nothing in particular and gives no creature away.
     */
    private fun unclear(t: Float): Float {
        low += (noise() - low) * 0.03f
        high += (low - high) * 0.2f
        val swells = sin(PI.toFloat() * (t / length) * 2).let { it * it }
        val fade = ((length - t) / 0.4f).coerceIn(0f, 1f)
        return high * swells * fade * 9f
    }

    private companion object {
        const val CALL_LEVEL = 0.32f

        /** How many "ha"s there are in a laugh. */
        const val LAUGHS = 9
    }
}
