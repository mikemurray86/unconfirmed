package app.unconfirmed.shared

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** When, in seconds after it's set out, the knocking stick strikes the trunk. The animation keeps the same time. */
val LURE_KNOCK_SECONDS = floatArrayOf(0.3f, 0.75f, 1.2f)

/** When meat or fish set out lands on the ground, or at the water's edge. */
const val LURE_LAND_SECONDS = 0.35f

/** When the lantern's flame catches, after the match is struck. */
const val LURE_CATCH_SECONDS = 0.35f

/** When the whistle starts and stops. */
const val LURE_WHISTLE_FROM_SECONDS = 0.15f
const val LURE_WHISTLE_TO_SECONDS = 1.55f

/**
 * The sound of the player setting out bait, so they know it's out there working. It goes with
 * what [Lure.used] says they did: knocks on a trunk, meat set down, a fish in the shallows, a
 * lantern lit, or a long thin whistle. It never says whether the lure suits the creature.
 */
internal class LureSound(private val lure: Lure, private val rate: Float, seed: Int) {
    private val random = Random(seed)
    private val length = when (lure) {
        Lure.KNOCKING_STICK -> 1.6f
        Lure.RAW_MEAT -> 1.3f
        Lure.FISH -> 1.6f
        Lure.LANTERN -> 1.9f
        Lure.WHISTLE -> 1.8f
    }

    // The softer sounds are brought up so each one carries over the music on a phone speaker.
    private val gain = when (lure) {
        Lure.RAW_MEAT -> 1.9f
        Lure.FISH -> 1.5f
        Lure.LANTERN -> 1.4f
        else -> 1f
    }
    private var sample = 0
    private var phase = 0f
    private var low = 0f
    private var high = 0f
    private var drips = 0f

    val done: Boolean get() = sample / rate >= length

    fun next(): Float {
        val t = sample / rate
        sample++
        if (t >= length) return 0f
        val sound = when (lure) {
            Lure.KNOCKING_STICK -> knocks(t)
            Lure.RAW_MEAT -> meat(t)
            Lure.FISH -> fish(t)
            Lure.LANTERN -> lantern(t)
            Lure.WHISTLE -> whistle(t)
        }
        return sound * gain * LURE_LEVEL
    }

    private fun noise() = random.nextFloat() * 2 - 1

    private fun sine(freq: Float, t: Float) = sin(2 * PI.toFloat() * freq * t)

    /** Three hollow knocks of wood on wood, lower and rounder than a creature's stone knock. */
    private fun knocks(t: Float): Float {
        var out = 0f
        val click = noise()
        for (at in LURE_KNOCK_SECONDS) {
            val u = t - at
            if (u < 0f || u > 0.35f) continue
            out += sine(160f, u) * exp(-u * 14f) * 3f +
                sine(420f, u) * exp(-u * 28f) * 1.4f +
                click * exp(-u * 200f) * 1.2f
        }
        return out
    }

    /** Leaves shifting as it's set down, then a soft, wet thud. */
    private fun meat(t: Float): Float {
        high += (noise() - high) * 0.3f
        low += (high - low) * 0.1f
        val settle =
            (high - low) * 0.9f *
                (if (t < LURE_LAND_SECONDS) t / LURE_LAND_SECONDS else exp(-(t - LURE_LAND_SECONDS) * 4f))
        val u = t - LURE_LAND_SECONDS
        if (u < 0f) return settle
        val thud = sine(85f * (1f + 0.4f * exp(-u * 30f)), u) * exp(-u * 14f) * 1.8f
        val slap = low * exp(-u * 25f) * 5f
        return settle + thud + slap
    }

    /** A plop into the shallows: a rising bubble over a wash of water, and a drip or two after. */
    private fun fish(t: Float): Float {
        val u = t - LURE_LAND_SECONDS
        if (u < 0f) return 0f
        // A bubble's pitch climbs as it closes.
        phase = (phase + (380f + 2_800f * u.coerceAtMost(0.12f)) / rate) % 1f
        val plop = sin(2 * PI.toFloat() * phase) * exp(-u * 18f) * 1.5f
        val cutoff = (0.5f * exp(-u * 3f)).coerceAtLeast(0.04f)
        low += (noise() - low) * cutoff
        val wash = low * exp(-u * 3.5f) * 3f
        if (u > 0.3f && random.nextFloat() < 0.0007f) drips = 0.5f
        drips *= 0.996f
        return plop + wash + sine(1_500f, t) * drips * 0.5f
    }

    /** A clink of the lantern's handle, a match struck, then the flame catching with a soft rush. */
    private fun lantern(t: Float): Float {
        val clink = (sine(2_200f, t) + sine(3_150f, t) * 0.6f) * exp(-t * 25f) * 0.5f
        val n = noise()
        low += (n - low) * 0.08f
        val strike = t - 0.1f
        val scratch = if (strike in 0f..0.2f) (n - low) * exp(-strike * 25f) * 1.6f else 0f
        val u = t - LURE_CATCH_SECONDS
        if (u < 0f) return clink + scratch
        val rush = low * (1f - exp(-u * 30f)) * exp(-u * 2.5f) * 7f
        val body = sine(80f, u) * (1f - exp(-u * 40f)) * exp(-u * 4f) * 0.7f
        return clink + scratch + rush + body
    }

    /** One long, thin whistle that wavers a little, with breath in it. */
    private fun whistle(t: Float): Float {
        if (t < LURE_WHISTLE_FROM_SECONDS || t > LURE_WHISTLE_TO_SECONDS) return 0f
        val u = t - LURE_WHISTLE_FROM_SECONDS
        val left = LURE_WHISTLE_TO_SECONDS - t
        val env = (u / 0.06f).coerceAtMost(1f) * (left / 0.18f).coerceAtMost(1f)
        val pitch = 2_050f + 120f * (1f - exp(-u * 8f)) + 18f * sin(2 * PI.toFloat() * 6f * t)
        phase = (phase + pitch / rate) % 1f
        high += (noise() - high) * 0.5f
        return (sin(2 * PI.toFloat() * phase) * 0.9f + high * 0.12f) * env
    }

    private companion object {
        const val LURE_LEVEL = 0.32f
    }
}
