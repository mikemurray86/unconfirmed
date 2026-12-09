package app.unconfirmed.game.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.res.painterResource
import app.unconfirmed.shared.Critter
import app.unconfirmed.shared.Scene
import app.unconfirmed.shared.TimeOfDay
import app.unconfirmed.shared.crittersFor
import app.unconfirmed.shared.pickCritter
import app.unconfirmed.shared.wildlifeWait
import kotlin.math.PI
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * How an animal looks and moves going by: its [frames] from tools/cryptid_frames.py, how it gets
 * about, how tall it stands ([heightMeters], the share of its box it fills from top to bottom being
 * [fill]), how far one cycle of its frames carries it ([strideMeters]) and how fast it goes, in
 * metres a second. Its stride is measured from its art, as for the creatures in EncounterScreen.kt,
 * so its feet stay put. [near] to [far] is how far off it goes by: small things closer, so they're
 * still more than a speck.
 */
private class Look(
    val frames: List<Int>,
    val motion: CreatureMotion,
    val heightMeters: Float,
    val fill: Float,
    val strideMeters: Double,
    val speed: Double,
    val near: Double,
    val far: Double,
    val footprint: Float = 0.35f,
)

/*
 * Each animal's numbers come from its art. A unit of the art is its height in metres over the units
 * it stands, and a stride is how far its feet travel in one cycle: for a four-legged rig, its step
 * over its duty. Speeds are an unhurried walk or trot, or a bird's steady flight.
 */
private fun lookOf(critter: Critter): Look = when (critter) {
    // The deer and raccoon from the false alarms, as they run off there. The deer's box is 2.7 m.
    Critter.DEER -> Look(CreatureFrames.deer, CreatureMotion.WALKS, 2.7f, 1f, 3.3, 7.0, 25.0, 45.0)
    Critter.RACCOON -> Look(CreatureFrames.raccoon, CreatureMotion.WALKS, 1.6f, 1f, 0.6, 1.2, 10.0, 18.0)
    // Ear tips 49 units up, 0.7 m; a trot of 15 units at a duty of 0.5: 30 units, 0.43 m.
    Critter.COYOTE -> Look(CreatureFrames.coyote, CreatureMotion.WALKS, 0.7f, 0.49f, 0.43, 1.6, 18.0, 40.0)
    // 46 units, 0.55 m; 13 units at 0.5: 26 units, 0.31 m.
    Critter.RED_FOX -> Look(CreatureFrames.redFox, CreatureMotion.WALKS, 0.55f, 0.46f, 0.31, 1.4, 15.0, 32.0)
    // Its back 45 units up, 0.95 m; 15 units at 0.66: 23 units, 0.48 m.
    Critter.BLACK_BEAR -> Look(
        CreatureFrames.blackBear,
        CreatureMotion.WALKS,
        0.95f,
        0.45f,
        0.48,
        1.0,
        25.0,
        50.0,
        0.4f,
    )
    // Withers 44.5 units up, 1.5 m, to the antler tips 82 units, 2.8 m; 17 units at 0.64: 0.9 m.
    Critter.ELK -> Look(CreatureFrames.elk, CreatureMotion.WALKS, 2.8f, 0.82f, 0.9, 1.3, 30.0, 60.0, 0.3f)
    // Withers 53 units, 1.9 m; antler tips 71 units, 2.55 m; 19 units at 0.64: 1.06 m.
    Critter.MOOSE -> Look(CreatureFrames.moose, CreatureMotion.WALKS, 2.55f, 0.71f, 1.06, 1.3, 30.0, 60.0, 0.35f)
    // Withers 39.5 units, 1.15 m; antler tips 79 units, 2.3 m; 15 units at 0.64: 0.68 m.
    Critter.CARIBOU -> Look(CreatureFrames.caribou, CreatureMotion.WALKS, 2.3f, 0.79f, 0.68, 1.3, 30.0, 60.0, 0.3f)
    // Withers 31.5 units, 0.9 m; horn tips 56 units, 1.6 m; 13 units at 0.64: 0.58 m.
    Critter.PRONGHORN -> Look(CreatureFrames.pronghorn, CreatureMotion.WALKS, 1.6f, 0.56f, 0.58, 1.6, 30.0, 60.0, 0.3f)
    // Ears 50 units up, 0.55 m. It bounds about a metre and a quarter a cycle.
    Critter.JACKRABBIT -> Look(
        CreatureFrames.jackrabbit,
        CreatureMotion.WALKS,
        0.55f,
        0.5f,
        1.25,
        3.0,
        12.0,
        25.0,
        0.25f,
    )
    // Ears 17 units up, 0.28 m; 7 units at 0.6: 12 units, 0.19 m.
    Critter.ARMADILLO -> Look(CreatureFrames.armadillo, CreatureMotion.WALKS, 0.28f, 0.17f, 0.19, 0.6, 7.0, 13.0, 0.4f)
    // 18 units, 0.2 m; 8 units at 0.5: 16 units, 0.18 m.
    Critter.MONGOOSE -> Look(CreatureFrames.mongoose, CreatureMotion.WALKS, 0.2f, 0.18f, 0.18, 1.0, 7.0, 13.0, 0.45f)
    // 52 units, 1.0 m; 12 units at 0.62: 19 units, 0.37 m.
    Critter.WILD_TURKEY -> Look(
        CreatureFrames.wildTurkey,
        CreatureMotion.WALKS,
        1.0f,
        0.52f,
        0.37,
        0.8,
        14.0,
        30.0,
        0.25f,
    )
    // 34 units, 0.42 m; 6 units at 0.62: 10 units, 0.12 m.
    Critter.NENE -> Look(CreatureFrames.nene, CreatureMotion.WALKS, 0.42f, 0.34f, 0.12, 0.45, 9.0, 18.0, 0.25f)
    // Side-on fliers, 67 and 73 units from bill to toes, about 1.25 m: a box of 1.9 and 1.8 m.
    // Two slow beats a second at 6 m/s is 3 m a beat.
    Critter.HERON -> Look(CreatureFrames.heron, CreatureMotion.FLIES, 1.9f, 1f, 3.0, 6.0, 25.0, 50.0, 0.3f)
    Critter.SANDHILL_CRANE -> Look(
        CreatureFrames.sandhillCrane,
        CreatureMotion.FLIES,
        1.8f,
        1f,
        2.6,
        6.5,
        30.0,
        60.0,
        0.3f,
    )
    // The waterline sits where the scene puts it for a fill of 0.375. About one roll a metre.
    Critter.RIVER_OTTERS -> Look(CreatureFrames.riverOtters, CreatureMotion.SWIMS, 2.1f, 0.375f, 1.2, 1.0, 18.0, 35.0)
}

/** The frames an animal is drawn with going by. */
internal fun wildlifeFrames(critter: Critter): List<Int> = lookOf(critter).frames

/** An animal on its way past: which, where it started, how far off, which way, and for how long. */
private class Passing(
    val critter: Critter,
    val start: Double,
    val distance: Double,
    val right: Boolean,
    val seconds: Double,
)

/** How long an animal takes to fade in out of cover, and back into it. */
private const val COVER_SECONDS = 1.2

/** It's seen fairly plainly, but it's night or dusk out there as much as the creature's. */
private const val WILDLIFE_CLARITY = 0.8

/**
 * Now and then, an ordinary animal that lives in [state] and in this kind of [scene], and is about
 * at this [time], goes by in the background at its own pace, then into cover again. Only while
 * [active], and never while [quiet]: when something that matters is on show. Null when there's
 * nothing going by.
 */
@Composable
fun rememberWildlife(
    state: String?,
    scene: Scene,
    time: TimeOfDay,
    heading: Double,
    active: Boolean,
    quiet: Boolean,
): SceneCreature? {
    val facing by rememberUpdatedState(heading)
    val hush by rememberUpdatedState(quiet)
    var passing by remember { mutableStateOf<Passing?>(null) }
    var elapsed by remember { mutableStateOf(0.0) }
    LaunchedEffect(active, state, scene, time) {
        passing = null
        if (!active) return@LaunchedEffect
        val choices = crittersFor(state, scene, time)
        if (choices.isEmpty()) return@LaunchedEffect
        while (isActive) {
            delay((wildlifeWait(Random.nextDouble()) * 1000).toLong())
            if (hush) continue
            val critter = pickCritter(choices, Random.nextDouble()) ?: continue
            val look = lookOf(critter)
            val distance = look.near + Random.nextDouble() * (look.far - look.near)
            val right = Random.nextBoolean()
            // It comes out a little to one side of the way the player faces and crosses towards the
            // other, at its own pace: further off, it seems to go by more slowly.
            val degreesPerSecond = look.speed / distance * 180 / PI
            val start = facing + (if (right) -1 else 1) * (8.0 + Random.nextDouble() * 22.0)
            val seconds = (40.0 / degreesPerSecond).coerceIn(5.0, 18.0)
            passing = Passing(critter, start, distance, right, seconds)
            val begin = withFrameNanos { it }
            while (isActive) {
                val t = (withFrameNanos { it } - begin) / 1e9
                if (t >= seconds) break
                elapsed = t
            }
            passing = null
        }
    }
    // If something that matters turns up while it's going by, it's gone, so the two aren't mixed up.
    if (quiet) return null
    val going = passing ?: return null
    val look = lookOf(going.critter)
    val t = elapsed.coerceAtMost(going.seconds)
    val travelled = look.speed * t
    val fade = (minOf(t, going.seconds - t) / COVER_SECONDS).coerceIn(0.0, 1.0)
    return SceneCreature(
        frames = look.frames.map { painterResource(it) },
        motion = look.motion,
        heightMeters = look.heightMeters,
        bearing = going.start + (if (going.right) 1 else -1) * travelled / going.distance * 180 / PI,
        distance = going.distance.toFloat(),
        visibility = (WILDLIFE_CLARITY * fade).toFloat(),
        movingRight = going.right,
        stride = (travelled / look.strideMeters).toFloat(),
        fill = look.fill,
        footprint = look.footprint,
    )
}
