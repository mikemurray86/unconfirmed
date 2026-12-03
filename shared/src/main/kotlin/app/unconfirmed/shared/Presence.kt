package app.unconfirmed.shared

/*
 * Presence is the case's heat as the player feels it on the walk: the music tightening, the far-off
 * calls, the woods going quiet. It follows [heatOf], but only moves while the player walks, and
 * only so fast, so a guess or a lure never shows its effect the moment it's made. Like heat, it's
 * never shown as a number.
 */

/** How far presence moves towards the case's heat for each metre walked: all the way in about 200 m. */
const val PRESENCE_PER_METER = 0.5

/** Presence after walking [walked] more metres, easing from [felt] towards [heat]. */
fun feltHeatAfter(felt: Double, heat: Double, walked: Double): Double {
    if (walked <= 0.0) return felt
    val step = walked * PRESENCE_PER_METER
    return if (heat > felt) minOf(heat, felt + step) else maxOf(heat, felt - step)
}

/**
 * The points on the way to the creature that the player is told about, each once a case, as
 * presence first reaches [heat]. They only ever say how the place feels, never why.
 */
enum class PresenceStage(val heat: Double, val text: String) {
    QUIET(30.0, "The birds have gone quiet."),
    STILL(55.0, "The air's gone still. Something's out here with you."),
    WATCHED(80.0, "You can't shake the feeling you're being watched."),
}

/** How many of the [PresenceStage]s presence [felt] has reached. */
fun presenceStages(felt: Double): Int = PresenceStage.entries.count { felt >= it.heat }

/**
 * The stage to tell the player about now, if presence has moved from [shown] stages reached to
 * [felt], or null. Only ever the highest new one, so a big jump isn't three notices in a row.
 */
fun newPresenceStage(shown: Int, felt: Double): PresenceStage? {
    val reached = presenceStages(felt)
    return if (reached > shown) PresenceStage.entries[reached - 1] else null
}

/** How tense the music gets on the walk, from 0 to 1. Kept under an encounter's, so meeting it is still a step up. */
fun walkingTension(felt: Double): Float = (0.5 * (felt / MAX_HEAT).coerceIn(0.0, 1.0)).toFloat()

/** Below this presence nothing calls out: the case is too cold. */
const val FAR_CALL_MIN_HEAT = 20.0

/**
 * On average, how many seconds between the creature's calls from far off at presence [felt], or
 * null while it's too cold for any. About two and a half minutes at first, down to forty seconds.
 */
fun farCallSeconds(felt: Double): Double? {
    if (felt < FAR_CALL_MIN_HEAT) return null
    val f = ((felt - FAR_CALL_MIN_HEAT) / (MAX_HEAT - FAR_CALL_MIN_HEAT)).coerceIn(0.0, 1.0)
    return 150.0 + (40.0 - 150.0) * f
}

/** How loud a far-off call is, from 0 to 1: barely there at first, plainer as it closes in. */
fun farCallLevel(felt: Double): Float = (0.25 + 0.45 * (felt / MAX_HEAT).coerceIn(0.0, 1.0)).toFloat()

/** From this presence up, a far-off call comes with a heartbeat in the hand. */
const val HEARTBEAT_HEAT = 55.0
