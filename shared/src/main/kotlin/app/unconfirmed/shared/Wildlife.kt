package app.unconfirmed.shared

import kotlin.math.ln

/*
 * Ordinary wildlife going about its business in the background while the player searches: a
 * coyote trotting across a far field, a heron flapping over the water, a turkey picking its way
 * through the trees. Nothing sets it off and it means nothing. It's there so the place feels lived
 * in, and so that not everything that moves out there is the creature. Each animal only turns up
 * in the states it really lives in, in the kinds of place it lives, at the times it's about, and
 * at its real size and speed.
 */

/** When an animal is about. Most are out at dawn and dusk as well as their own half of the day. */
enum class Active { DAY, NIGHT, ANY }

private val LOWER_48 = setOf(
    "AL", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA", "ID", "IL", "IN", "IA", "KS", "KY", "LA",
    "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ", "NM", "NY", "NC", "ND",
    "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY",
)
private val ARID_WEST = setOf("AZ", "NV", "UT", "NM")
private val GREAT_PLAINS = setOf("MT", "WY", "CO", "NM", "ND", "SD", "NE", "KS", "OK", "TX")
private val WEST = setOf("WA", "OR", "CA", "ID", "MT", "WY", "CO", "UT", "NV", "AZ", "NM")
private val WOODED = Scene.entries.toSet() - Scene.PASTURE
private val OPEN = setOf(Scene.PASTURE, Scene.RIDGE)
private val WET = setOf(Scene.LAKE_SHORE, Scene.RIVER_TOWN, Scene.PINE_BARRENS)

/**
 * An animal that can wander through the scene: the [states] it lives in, the [scenes] it turns up
 * in, when it's [active], and how often it turns up there compared with the others ([weight]).
 * A [swimmer] is only ever seen out on the water.
 */
enum class Critter(
    val title: String,
    val states: Set<String>,
    val scenes: Set<Scene>,
    val active: Active,
    val weight: Int = 2,
    val swimmer: Boolean = false,
) {
    // White-tailed deer bounding off, as in a false alarm. Mule deer are the West's, but a deer
    // glimpsed going away reads the same.
    DEER("deer", LOWER_48, Scene.entries.toSet(), Active.ANY, weight = 3),
    RACCOON("raccoon", LOWER_48 - ARID_WEST, Scene.entries.toSet(), Active.NIGHT),
    COYOTE("coyote", LOWER_48, Scene.entries.toSet(), Active.ANY, weight = 3),
    RED_FOX("red fox", LOWER_48 - ARID_WEST - setOf("FL", "LA") + "AK", Scene.entries.toSet(), Active.ANY),
    BLACK_BEAR(
        "black bear",
        setOf(
            "AK", "WA", "OR", "CA", "ID", "MT", "WY", "CO", "NM", "AZ", "UT", "MN", "WI", "MI", "NY",
            "PA", "VT", "NH", "ME", "MA", "CT", "NJ", "MD", "VA", "WV", "KY", "TN", "NC", "SC", "GA",
            "FL", "AL", "MS", "LA", "AR", "OK",
        ),
        WOODED - Scene.RIVER_TOWN,
        Active.ANY,
        weight = 1,
    ),
    ELK("elk", WEST - setOf("NV", "CA") + setOf("KY", "PA", "AR", "TN", "NC", "MI", "SD"), WOODED + OPEN, Active.ANY),
    MOOSE(
        "moose",
        setOf("AK", "ME", "NH", "VT", "NY", "MA", "MN", "MI", "WI", "ND", "MT", "ID", "WY", "WA", "CO", "UT"),
        WOODED + Scene.LAKE_SHORE,
        Active.ANY,
        weight = 1,
    ),
    CARIBOU("caribou", setOf("AK"), Scene.entries.toSet(), Active.ANY, weight = 3),
    PRONGHORN("pronghorn", GREAT_PLAINS + setOf("AZ", "UT", "NV", "ID", "OR", "CA"), OPEN, Active.DAY, weight = 3),
    JACKRABBIT("jackrabbit", WEST + GREAT_PLAINS - setOf("WA"), OPEN + Scene.PINE_BARRENS, Active.ANY),
    ARMADILLO(
        "armadillo",
        setOf("TX", "OK", "KS", "MO", "AR", "LA", "MS", "AL", "GA", "FL", "SC", "TN"),
        Scene.entries.toSet(),
        Active.NIGHT,
    ),
    WILD_TURKEY("wild turkey", LOWER_48 - setOf("NV"), Scene.entries.toSet() - Scene.LAKE_SHORE, Active.DAY),
    HERON("great blue heron", LOWER_48 + "AK", WET, Active.ANY, weight = 3),
    SANDHILL_CRANE(
        "sandhill crane",
        WEST + setOf("AK", "MI", "WI", "MN", "IN", "IL", "IA", "NE", "ND", "SD", "KS", "OK", "TX", "MS", "GA", "FL"),
        OPEN + WET,
        Active.DAY,
    ),
    RIVER_OTTERS(
        "river otters",
        LOWER_48 - ARID_WEST + "AK",
        setOf(Scene.LAKE_SHORE, Scene.RIVER_TOWN),
        Active.ANY,
        swimmer = true,
    ),
    MONGOOSE("mongoose", setOf("HI"), Scene.entries.toSet(), Active.DAY, weight = 3),
    NENE("nene", setOf("HI"), Scene.entries.toSet() - Scene.RIVER_TOWN, Active.DAY, weight = 2),
}

/** Whether an animal that's about at [active] is out at [time]. Dawn and dusk suit everything. */
fun isAbout(active: Active, time: TimeOfDay): Boolean = when (active) {
    Active.ANY -> true
    Active.DAY -> time != TimeOfDay.NIGHT
    Active.NIGHT -> time != TimeOfDay.DAY
}

/** The animals that can turn up in [scene] in [state] at [time]. */
fun crittersFor(state: String?, scene: Scene, time: TimeOfDay): List<Critter> =
    Critter.entries.filter { state in it.states && scene in it.scenes && isAbout(it.active, time) }

/** On average, how many seconds go by between animals wandering through. */
const val MEAN_WILDLIFE_SECONDS = 45.0

/** Never sooner than this after the last one, so they don't come in a crowd. */
const val MIN_WILDLIFE_SECONDS = 15.0

/**
 * How long to wait for the next animal, in seconds, from a [roll] between 0 and 1: random, like
 * the clues, but never under [MIN_WILDLIFE_SECONDS].
 */
fun wildlifeWait(roll: Double): Double =
    MIN_WILDLIFE_SECONDS - ln(1 - roll.coerceIn(0.0, 0.999)) * (MEAN_WILDLIFE_SECONDS - MIN_WILDLIFE_SECONDS)

/** Which of [choices] wanders through, by their weights, from a [roll] between 0 and 1. Null if there are none. */
fun pickCritter(choices: List<Critter>, roll: Double): Critter? {
    if (choices.isEmpty()) return null
    var left = roll.coerceIn(0.0, 0.999) * choices.sumOf { it.weight }
    for (critter in choices) {
        left -= critter.weight
        if (left < 0) return critter
    }
    return choices.last()
}
