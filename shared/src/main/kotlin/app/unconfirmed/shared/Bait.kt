package app.unconfirmed.shared

import kotlin.math.exp
import kotlinx.serialization.Serializable

/**
 * Bait the player finds lying on the ground while they search, and can set out to draw the
 * creature in. A lure that suits the creature warms the case and one that doesn't cools it, by half
 * what a guess would: see [heatOf]. Like a guess, it never says which it was.
 */
@Serializable
enum class Lure(val title: String, val note: String, val used: String) {
    KNOCKING_STICK(
        "Knocking stick",
        "Rap it on a trunk. Some things knock back.",
        "You knock three times on a trunk, and listen.",
    ),
    RAW_MEAT(
        "Raw meat",
        "Leave it out for something that hunts.",
        "You leave the meat out and step back.",
    ),
    FISH(
        "Fish",
        "Leave it by the water.",
        "You leave the fish at the water's edge.",
    ),
    LANTERN(
        "Lantern",
        "Hang it up and let the light carry.",
        "You hang the lantern and let it burn.",
    ),
    WHISTLE(
        "Whistle",
        "A thin call that carries. Some odd things answer.",
        "You blow the whistle, long and thin.",
    ),
}

/** What each lure adds when it suits the creature, and takes away when it doesn't: half a guess. */
const val HEAT_PER_RIGHT_LURE = HEAT_PER_RIGHT_GUESS / 2
const val HEAT_PER_WRONG_LURE = HEAT_PER_WRONG_GUESS / 2

/** On average, how far the player goes before coming across bait. */
const val MEAN_BAIT_METERS = 220.0

/** Bait left lying is lost once the player has walked this far without picking it up, if it isn't already behind them. */
const val BAIT_LEFT_BEHIND_METERS = 40.0

/**
 * Second lures, each from the creature's own lore. Kept few, so a lure that works still says
 * something about what the creature is.
 */
private val SECOND_LURES: List<Pair<String, Lure>> = listOf(
    // Squid rise to lights at night, which is how they're fished for.
    "kraken" to Lure.LANTERN,
    // Seen as a lamp moving where no miner is.
    "tommyknocker" to Lure.LANTERN,
    // Left offerings of fish, and said to have built the fishponds.
    "menehune" to Lure.FISH,
    // Blamed for the livestock killed across the Pine Barrens in 1909.
    "jersey-devil" to Lure.RAW_MEAT,
    // Said to drag deer under.
    "ogua" to Lure.RAW_MEAT,
    // Ducks were put out for it in 1949, and people said they'd seen it come up for them.
    "beast-of-busco" to Lure.RAW_MEAT,
    // State crews kept a baited trap out for it for months, as for any crocodilian.
    "caiman" to Lure.RAW_MEAT,
    // Said to have taken farmers' mules and cows.
    "two-toed-tom" to Lure.RAW_MEAT,
    // Built like an alligator, and said to have come out of the lake at three men and carried one off.
    "lake-chelan-monster" to Lure.RAW_MEAT,
    // Blamed for a dog found dead off Fletchertown Road in 1971.
    "goatman" to Lure.RAW_MEAT,
    // Known on the Rim for whistling back at night.
    "mogollon-monster" to Lure.WHISTLE,
    // Bears fish the runs and raid any catch left by the water.
    "black-bear" to Lure.FISH,
)

/**
 * Which lures draw each creature in, by its id. Big upright walkers and knockers answer a stick,
 * hunters come to meat, anything in the water to fish, night fliers to a light, and the odd ones
 * out to a whistle. A creature whose lore gives it a second weakness answers that too: see
 * [SECOND_LURES].
 */
val CREATURE_LURES: Map<String, Set<Lure>> = buildMap<String, MutableSet<Lure>> {
    fun add(lure: Lure, vararg ids: String) = ids.forEach { getOrPut(it) { mutableSetOf() }.add(lure) }
    add(
        Lure.KNOCKING_STICK,
        "bigfoot",
        "mogollon-monster",
        "prairie-giant",
        "tommyknocker",
        "sheepsquatch",
        "menehune",
        "goatman",
        "lake-worth-monster",
        "billiwhack-monster",
        "skunk-ape",
        // It came to see who was cutting down trees, and stayed for twenty minutes.
        "derry-fairy",
        // A bull moose comes to antlers raked and rapped on a trunk, taking it for a rival.
        "specter-moose",
    )
    add(
        Lure.RAW_MEAT,
        "chupacabra",
        "dogman",
        "black-panther",
        "island-big-cat",
        "ringdocus",
        "gumberoo",
        "hoop-snake",
        "thunderbird",
        "snallygaster",
        "dwayyo",
        "rougarou",
        // The cave taken for its lair was said to be heaped with the bones of small animals.
        "northfield-pigman",
        // The old camps said it lived on white bulldogs.
        "hodag",
        // People who drove out to see it in 1964 threw it chickens.
        "selbyville-swamp-monster",
        // Blamed for the livestock that went missing round Glastonbury in 1939, a goat among them.
        "glawackus",
        // It came out of the woods for a picnic in 1971, and took the sandwiches.
        "momo",
        // Several of a farmer's hens, at the last count.
        "el-reno-chicken-man",
        // It scoops up its supper on the way down. It would rather have a tourist, but none are supplied.
        "slide-rock-bolter",
        // Said to have carried off a horse.
        "stansbury-island-monster",
        // The ordinary animals behind false reports: bears and coyotes come to food left out.
        "black-bear",
        "mangy-coyote",
    )
    add(
        Lure.FISH,
        "bear-lake-monster", "blacktail-monster", "cadborosaurus", "champ", "flathead-lake-monster",
        "iliamna-lake-monster", "kraken", "sea-serpent", "pacific-sea-serpent", "smetty", "south-bay-bessie",
        "tahoe-tessie", "lake-chelan-monster", "caiman", "wimpus", "ogua", "lizard-man", "loveland-frog",
        "lake-mazaska-serpent",
        // It took a fisherman's bait in 1895, and kept going.
        "devils-lake-monster",
        // It came in close for a picnic once, and the lunch was left behind.
        "lake-kampeska-monster",
        "beast-of-busco", "two-toed-tom", "pinky", "giant-penguin", "altamaha-ha", "white-river-monster",
        "carbuncle",
        "river-otters",
    )
    add(
        Lure.LANTERN,
        "batsquatch",
        "jersey-devil",
        "mothman",
        "winged-monster",
        "fresno-nightcrawler",
        "flatwoods-monster",
        "hopkinsville-goblin",
        "pukwudgie",
        // It carries a light of its own, and comes to look at another.
        "van-meter-visitor",
        // It came to a lit front door in 1973, and scratched to be let in.
        "enfield-monster",
        // Told of hanging over a steamboat as it came in to land.
        "flying-serpent",
    )
    add(
        Lure.WHISTLE,
        "jackalope", "dark-watchers", "red-ghost", "hidebehind", "grafton-monster", "snarly-yow", "squonk",
        "barking-spider",
        "dover-demon",
        // It stood its ground for three minutes to stare at two armed men, so it comes to see who's making the noise.
        "creature-of-the-cumberlands",
        // Told of for its scream more than its looks, and for following people without ever hurting one.
        "white-thang",
        // It lives on cactus sap, so meat is no use. It goes home screaming with delight, and answers anyone who joins in.
        "cactus-cat",
        // It ran at a passing car for making a noise in the night. A whistle will do.
        "devil-monkey",
        // It and Annie found each other in the hills by calling, so it comes to a call.
        "boojum",
        // It came off a circus train, and a ringmaster has a whistle.
        "chatawa-monster",
        // Declared a vegetarian in 1952, so meat and fish are no use. It's nosy enough to come and see who's whistling.
        "sinkhole-sam",
        // Cranes answer a call, and come to look at whoever made it.
        "sandhill-crane",
    )
    SECOND_LURES.forEach { (id, lure) -> add(lure, id) }
}

/** Whether covering [movedMeters] more turns up bait. [roll] is a random number from 0 to 1. */
fun baitTurnsUp(movedMeters: Double, roll: Double): Boolean =
    movedMeters > 0.0 && roll < 1 - exp(-movedMeters / MEAN_BAIT_METERS)

/** Which lure is lying there. Any of them can turn up, whatever the case. [roll] is from 0 to 1. */
fun lureAt(roll: Double): Lure = Lure.entries[(roll * Lure.entries.size).toInt().coerceIn(0, Lure.entries.size - 1)]
