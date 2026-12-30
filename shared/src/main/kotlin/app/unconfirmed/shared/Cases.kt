package app.unconfirmed.shared

/** Full names for the states cases are set in, for showing to players. */
val STATE_NAMES = mapOf(
    "AL" to "Alabama", "AK" to "Alaska", "AZ" to "Arizona", "AR" to "Arkansas", "CA" to "California",
    "CO" to "Colorado", "CT" to "Connecticut", "DE" to "Delaware", "FL" to "Florida", "GA" to "Georgia",
    "HI" to "Hawaii", "ID" to "Idaho", "IL" to "Illinois", "IN" to "Indiana", "IA" to "Iowa",
    "KS" to "Kansas", "KY" to "Kentucky", "LA" to "Louisiana", "ME" to "Maine", "MD" to "Maryland",
    "MA" to "Massachusetts", "MI" to "Michigan", "MN" to "Minnesota", "MS" to "Mississippi",
    "MO" to "Missouri", "MT" to "Montana", "NE" to "Nebraska", "NV" to "Nevada", "NH" to "New Hampshire",
    "NJ" to "New Jersey", "NM" to "New Mexico", "NY" to "New York", "NC" to "North Carolina",
    "ND" to "North Dakota", "OH" to "Ohio", "OK" to "Oklahoma", "OR" to "Oregon", "PA" to "Pennsylvania",
    "RI" to "Rhode Island", "SC" to "South Carolina", "SD" to "South Dakota", "TN" to "Tennessee",
    "TX" to "Texas", "UT" to "Utah", "VT" to "Vermont", "VA" to "Virginia", "WA" to "Washington",
    "WV" to "West Virginia", "WI" to "Wisconsin", "WY" to "Wyoming",
)

fun stateName(code: String?): String = code?.let { STATE_NAMES[it] ?: it } ?: "this area"

/*
 * Creatures that range over a whole region. Each joins the field guide of every state in its range:
 * see Regional.kt. They're declared before the states' guides, which take them in.
 */
private val SOUTHWEST = setOf("TX", "NM", "AZ")

private val CHUPACABRA = RegionalCreature(
    Suspect(
        "chupacabra",
        "Chupacabra",
        "The goat-sucker. First reported in Puerto Rico in 1995, then across Mexico and into Texas, New " +
            "Mexico and Arizona. Here it's a hairless, grey, hunched thing on four legs, with a ridge of " +
            "spines down its back and a long snout. Its prints are clawed, like a dog's. It screeches, and " +
            "the animals it kills are left with two neat punctures and hardly any blood.",
        traits(PRINTS_CLAWED, CALL_SHRILL, CAM_LOW, SKETCH_HUNCHED, SAMPLE_NOTHING),
    ),
    // Reports spread east along the Gulf too, and Florida had its own wave in 1996.
    SOUTHWEST + setOf("OK", "LA", "MS", "AL", "GA", "FL", "AR", "SC"),
)

private val WINGED_MONSTER = RegionalCreature(
    Suspect(
        "winged-monster",
        "Winged Monster",
        "In April 1890 the Tombstone Epitaph told of a \"winged monster\" killed in the desert: no " +
            "feathers, smooth skin and wings like a bat's. Southern New Mexico has reported scaly winged " +
            "things since the 1800s, the size of small planes. It doesn't come down, so it leaves no " +
            "tracks, only a shriek, a vast shadow and the odd shed scale.",
        traits(PRINTS_NONE, CALL_SHRILL, CAM_SHADOW, SKETCH_WINGED, SAMPLE_SCALE),
    ),
    SOUTHWEST,
)

private val MOGOLLON_MONSTER = RegionalCreature(
    Suspect(
        "mogollon-monster",
        "Mogollon Monster",
        "The Bigfoot of the Mogollon Rim, reported since 1903 and the terror of every scout camp up " +
            "there. Seven feet or more, upright and covered in long dark hair, with a strong smell. Deep, " +
            "five-toed prints, whistles and screams at night, and rocks thrown at campers.",
        traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
    ),
    setOf("AZ", "NM"),
)

/** The Southwest's, then those that range more widely, from RegionalCases.kt. */
internal val REGIONAL_CREATURES: List<RegionalCreature> =
    listOf(CHUPACABRA, WINGED_MONSTER, MOGOLLON_MONSTER) + WIDE_CREATURES

/*
 * Montana's field guide. Each clue type sorts the six entries into groups that the clue can't tell
 * apart:
 *   - Footprints: deep (Ringdocus, Bigfoot), none (lake monster, Blacktail), shallow and far apart
 *     (Prairie Giant, Thunderbird)
 *   - Field recording: a shrill cry (Ringdocus, Thunderbird), howls and knocks (Bigfoot), no voice
 *     (lake monster, Prairie Giant, Blacktail)
 *   - Trail cam: low and long (lake monster, Ringdocus), upright (Bigfoot, Prairie Giant), only a
 *     shadow (Blacktail, Thunderbird)
 *   - Witness sketch: humps and a neck (lake monster), a featureless smudge (Blacktail), hunched
 *     with the head low (Ringdocus, Thunderbird), man-shaped (Bigfoot, Prairie Giant)
 *   - Sample: hair (Ringdocus, Bigfoot), slime (lake monster), a feather (Thunderbird), nothing
 *     (Prairie Giant, Blacktail)
 * Two clues often leave a pair of suspects, and the rarer traits (the lake monster's sketch and
 * slime, the Blacktail's smudge, the Thunderbird's feather) settle it alone. The Jackalope joins
 * from RegionalCases.kt (shallow, a voice, low, horned, hair).
 */
private val FLATHEAD_MONSTER = Suspect(
    "flathead-lake-monster",
    "Flathead Lake Monster",
    "Northwest Montana's lake serpent, reported since a steamboat sighting in 1889. A long, dark, " +
        "humped back that rides low in the water, with a long neck at one end. Leaves no footprints, " +
        "only a slick of fishy slime where it has come ashore. Silent apart from splashing and a " +
        "slow, heavy breath.",
    traits(PRINTS_NONE, CALL_NONE, CAM_LOW, SKETCH_HUMPS, SAMPLE_SLIME),
)

private val RINGDOCUS = Suspect(
    "ringdocus",
    "Ringdocus",
    "The wolf-like beast shot near Ennis in 1886 after it got into the livestock. Its mount is " +
        "in the Madison Valley History Museum. Low-slung, with high, hunched shoulders, a sloping " +
        "back and its head carried low. Deep, clawed prints and coarse, bristly hair. Its yelping " +
        "cry sounds like laughter.",
    traits(PRINTS_DEEP, CALL_SHRILL, CAM_LOW, SKETCH_HUNCHED, SAMPLE_HAIR),
)

private val MONTANA_BIGFOOT = Suspect(
    "bigfoot",
    "Bigfoot",
    "The Pacific Northwest's forest giant, reported in Montana most in the mountains around " +
        "Missoula and the Bitterroot. Upright and man-shaped, heavy and covered in long dark hair. Deep, wide, " +
        "five-toed prints. Known for long howls and wood knocks.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
)

private val PRAIRIE_GIANT = Suspect(
    "prairie-giant",
    "Prairie Giant",
    "Reported in the ranch country around Great Falls during the 1975–76 cattle-mutilation " +
        "scare. Upright and man-shaped, but very tall and light on its feet: its prints are shallow " +
        "and far apart. Never heard to call, and leaves nothing behind, not even a hair. Witnesses " +
        "mention a low electrical hum.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_NOTHING),
)

private val BLACKTAIL_MONSTER = Suspect(
    "blacktail-monster",
    "Blacktail Monster",
    "Blacktail Pond near Dillon is better known for kids' fishing derbies, but locals talk of a " +
        "long, inky shape just below the surface that moves against the current. It never leaves " +
        "the water, so there are no tracks, and it makes no sound beyond sudden ripples. Nobody has " +
        "seen more than its shadow, and nets come back empty.",
    traits(PRINTS_NONE, CALL_NONE, CAM_SHADOW, SKETCH_SMUDGE, SAMPLE_NOTHING),
)

private val THUNDERBIRD = Suspect(
    "thunderbird",
    "Thunderbird",
    "Giant birds reported over Montana's mountains, with wingspans said to run ten to twenty " +
        "feet. Most often seen as a vast shadow sweeping the ground. It lands in long hops, so its " +
        "talon marks are shallow and far apart. Perched, it hunches with its head low between high " +
        "shoulders. A piercing, cackling screech, and feathers longer than any eagle's.",
    traits(PRINTS_SHALLOW, CALL_SHRILL, CAM_SHADOW, SKETCH_HUNCHED, SAMPLE_FEATHER),
)

private val MONTANA_SUSPECTS = fieldGuide(
    "MT",
    listOf(FLATHEAD_MONSTER, RINGDOCUS, MONTANA_BIGFOOT, PRAIRIE_GIANT, BLACKTAIL_MONSTER, THUNDERBIRD),
    REGIONAL_CREATURES,
)

val FLAT_WATER = CaseDefinition(
    id = "flat-water",
    state = "MT",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "The Flat Water",
        "Calm Morning, Big Wake",
        "Guide Swears It Was Bigger Than His Boat",
        "No Wind, But Something Moved",
        "What Rolled Past the Dock?",
    ),
    teasers = listOf(
        "Something bigger than a boat rolled through calm water.",
        "A retired fishing guide stopped dead on his morning walk.",
        "No wind, no boats out, and the water moved anyway.",
        "A man who's fished here forty years says he's never seen the like.",
        "Whatever it was, it didn't come up for long.",
    ),
    lead = "A retired fishing guide was out walking the shore when he stopped dead. Something rolled " +
        "through the water, he says, bigger than his old boat, on a morning with no wind.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Soft ground right down to the water's edge, and not one footprint in it. Whatever " +
                "was here never walked the bank.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Twelve minutes from a phone left recording overnight. Water moving, and something " +
                "large breathing out slowly. Nothing ever calls, howls or cries.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "One frame, taken low to the ground. A long, dark back, lower than a fence rail, " +
                "curving out of the frame. No head, and no legs you can make out.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The guide drew it on a napkin: a row of humps along the waterline, and at one end " +
                "something like a long neck rising out of the water.",
            Witness(WitnessFigure.GRANDFATHER, "The retired fishing guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "No hair and no feathers. Just a clear, fishy slime coating the reeds where " +
                "something heavy slid back into the lake.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = FLATHEAD_MONSTER.id,
    solvedNote = "A long low back, no voice and no footprints. Polson would be proud.",
)

val CARRIES_OFF_DOGS = CaseDefinition(
    id = "carries-off-dogs",
    state = "MT",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Carries Off Dogs",
        "Third Dog Gone This Month",
        "Porch Light Didn't Scare It",
        "Pet Owners on Edge",
        "Watcher at the End of the Road",
    ),
    teasers = listOf(
        "Three dogs missing in a month, and something that doesn't fear the porch light.",
        "Neighbors are keeping their dogs in after dark.",
        "One owner saw something at the end of the road, and it saw her.",
        "It watched from the dark, then left in its own time.",
        "Three families, three empty doghouses, no answers.",
    ),
    lead = "Three dogs have gone missing around here this month. One owner saw something at the end " +
        "of the gravel road after dark. It didn't run from the porch light. It just watched, then left.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep prints in the mud, broad and heavy-set. Something with real weight behind it " +
                "came through here more than once.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Dogs barking across the valley, then stopping all at once. A moment later, a high, " +
                "broken cry answers them. The witness's first thought was someone laughing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A long, dark shape, low to the ground, slipping under the bottom rail of a fence. " +
                "It's gone by the next frame.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the owner from the porch: hunched, high at the shoulders, with its head " +
                "held low and pushed forward.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, dark hairs snagged on the bottom wire of a fence, right where the dog " +
                "run meets the hayfield.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = RINGDOCUS.id,
    solvedNote = "Low to the ground, heavy and loud. The Madison Valley museum might want a word.",
)

val KNOCKS_IN_THE_TIMBER = CaseDefinition(
    id = "knocks-in-the-timber",
    state = "MT",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Knocks in the Timber",
        "Followed Back to the Truck",
        "Hikers Say Woods Weren't Empty",
        "Something Kept Pace",
        "Couple Cuts Walk Short",
    ),
    teasers = listOf(
        "Two hikers were followed all the way back to their truck.",
        "They never saw it. They're sure it saw them.",
        "A quiet hike turned into a long one back to the trailhead.",
        "Something matched them step for step, just out of sight.",
        "A couple who know these woods won't be back soon.",
    ),
    lead = "A couple walking these woods say something kept pace with them the whole way back to " +
        "the truck, always just out of sight. They didn't see it. They're sure it saw them.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "A line of deep impressions in the soft ground, pressed in hard and spaced like " +
                "something big that was in no hurry.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A long howl rolling down the slope, then two sharp knocks like wood on wood. On " +
                "the recording, the witness's dog can be heard whining to go inside.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A grainy figure standing upright between two trees, its head above the lowest " +
                "branches. It's facing away from the camera.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing, from memory: tall and upright, shaped like a man but bigger, with its arms " +
                "hanging at its sides.",
            Witness(WitnessFigure.GIRL, "The girl camped by the trailhead"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, dark hairs caught in the bark of a pine, higher up the trunk than " +
                "either hiker could reach.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = MONTANA_BIGFOOT.id,
    solvedNote = "Heavy, upright and not shy about calling. Western Montana's most reported visitor.",
)

val LIGHTS_OVER_THE_PASTURE = CaseDefinition(
    id = "lights-over-the-pasture",
    state = "MT",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Lights Over the Pasture",
        "Cattle Break Through Fence",
        "Sheriff Fields Calls About Night Sky",
        "Rancher's Herd Spooked",
        "Nobody Owns a Helicopter",
    ),
    teasers = listOf(
        "Spooked cattle, a broken fence and lights in the sky.",
        "A herd broke loose overnight, and two neighbors called the sheriff.",
        "Something got the cattle running, and it wasn't a coyote.",
        "Lights in the sky, a fence down, and nobody can explain either.",
        "A rancher spent the morning rounding up a frightened herd.",
    ),
    lead = "A rancher's cattle broke through a fence out this way last night. By morning, two " +
        "neighbors had called the sheriff about lights in the sky. Nobody owns a helicopter.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The ground should hold prints and barely does. A few shallow marks, much too far " +
                "apart to be a person walking.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Cattle bawling, then quiet. No call, no cry, nothing with a voice. Underneath it, " +
                "something steady that the witness can't place.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "An upright shape at the far edge of the frame, arms at its sides. There's nothing " +
                "nearby to judge its height against.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A neighbor drew it against the fence line: upright and shaped like a man, but its " +
                "head comes well above the posts.",
            Witness(WitnessFigure.FARMER, "A neighbor down the road"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The deputy bagged everything near the broken fence. No hair, no blood, no scat. " +
                "Nothing that came from an animal at all.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = PRAIRIE_GIANT.id,
    solvedNote = "Tall, silent and barely touching the ground. Cascade County has seen this before.",
)

val THE_WATCHED_SHORE = CaseDefinition(
    id = "the-watched-shore",
    state = "MT",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "The Watched Shore",
        "Dog Won't Go Near the Water",
        "Late-Night Walker Spooked",
        "Calm Water, Moving Shadow",
        "Something Swam Against the Current",
    ),
    teasers = listOf(
        "A dog walker swears the water was watching back.",
        "A late-night walk ended with a dog that won't go near the edge.",
        "The water went flat calm, then something moved under it.",
        "A local says what she saw was longer than a canoe.",
        "Her dog saw it first, and hasn't forgotten.",
    ),
    lead = "A late-night dog walker on this stretch of shore says the water went flat calm, then a shadow longer " +
        "than a canoe slid under the surface, against the current. Her dog won't go near the " +
        "edge now.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Mud along the bank, soft enough to hold anything, and not a single print in it. " +
                "Nothing came out of the water here.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Forty minutes of shoreline at dusk. Frogs, then nothing. A run of sudden ripples " +
                "lapping the bank, and no call of any kind.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A long, dark shadow across the bottom of the frame, blurred at the edges. " +
                "Whatever cast it isn't in the picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The witness tried three times and gave up on a shape. The page is a long, dark " +
                "smudge with no head, no fins and no legs.",
            Witness(WitnessFigure.WOMAN, "The dog walker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A dip net swept along the bank comes back clean every time. Not a scale, not a " +
                "hair, not a scrap of anything.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = BLACKTAIL_MONSTER.id,
    solvedNote = "All shadow, no sound and nothing left behind. Try leaving candy on the shore.",
)

val SHADOW_OVER_THE_RIDGE = CaseDefinition(
    id = "shadow-over-the-ridge",
    state = "MT",
    scene = Scene.RIDGE,
    headlines = listOf(
        "Shadow Over the Ridge",
        "Calf Vanishes in Broad Daylight",
        "Rancher Saw Only a Shadow",
        "Ranch Loses Calf, Finds No Trace",
        "Rancher Short One Calf",
    ),
    teasers = listOf(
        "A calf went missing, and the only witness was looking up.",
        "A rancher lost a calf yesterday and didn't see what took it.",
        "One moment the calf was there. The next, the pasture was empty.",
        "No tracks to follow and no carcass to find.",
        "A rancher says he saw something, just not the thing itself.",
    ),
    lead = "A rancher below the ridge lost a calf yesterday afternoon. He didn't see what took it. " +
        "He saw a shadow wider than his truck sweep across the pasture, and then the sky was empty.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "A few shallow marks pressed into the dirt, so far apart that whatever made them was " +
                "barely touching down.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A recording from a camp on the ridge: a piercing cry, broken up and rising, close " +
                "to a cackle. Then only wind.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera fired in full daylight and caught nothing solid, only a huge shadow " +
                "crossing the grass.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn from across the valley: something hunched on a rock, high at the shoulders, " +
                "its head held low and forward.",
            Witness(WitnessFigure.FARMER, "The rancher below the ridge"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A single feather caught on the barbed wire, longer than the rancher's forearm and " +
                "darker than any eagle's.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = THUNDERBIRD.id,
    solvedNote = "A shadow from the sky, a screech and a feather no eagle grew. Look up next time.",
)

/*
 * New Jersey's field guide: the Jersey Devil and the regional creatures that reach the state.
 *   - Footprints: hooves (Jersey Devil), deep (Bigfoot), padded (black panther), none (Hidebehind,
 *     sea serpent)
 *   - Field recording: a scream (Jersey Devil, panther), a howl (Bigfoot), a splash (sea serpent),
 *     nothing (Hidebehind)
 *   - Trail cam: upright (Jersey Devil, Bigfoot), low (panther, sea serpent), a shadow (Hidebehind)
 *   - Witness sketch: winged, man-shaped, a cat, a smudge, humps: one each
 *   - Sample: hair (Jersey Devil, Bigfoot, panther), nothing (Hidebehind), slime (sea serpent)
 */
private val JERSEY_DEVIL = Suspect(
    "jersey-devil",
    "Jersey Devil",
    "The Pine Barrens' own, said to be Mother Leeds's thirteenth child, born in 1735, and reported " +
        "well outside the Pines since. Hooves, leathery wings, a horse-like head and a forked tail. It " +
        "stands upright, screams, and leaves coarse hair where it has roosted.",
    traits(PRINTS_HOOVES, CALL_SHRILL, CAM_UPRIGHT, SKETCH_WINGED, SAMPLE_HAIR),
)

private val NEW_JERSEY_SUSPECTS = fieldGuide("NJ", listOf(JERSEY_DEVIL), REGIONAL_CREATURES)

/** The first case written. Its first three clues came before clue types were drawn at random. */
val DUSK_CROSSING = CaseDefinition(
    id = "dusk-crossing",
    state = "NJ",
    scene = Scene.PINE_BARRENS,
    headlines = listOf(
        "The Dusk Crossing",
        "Witnesses Can't Agree",
        "Something Crossed the Sand Road",
        "Sighting Runs on Page Nine",
        "Big, Fast and Gone",
    ),
    teasers = listOf(
        "Two witnesses agree on the size and nothing else.",
        "Something large crossed a sand road in the Pines at dusk.",
        "Two people saw it. They tell two different stories.",
        "It crossed the road and was gone before anyone could look twice.",
        "The local paper ran it on page nine. We're running it here.",
    ),
    lead = "Something large crossed the sand road out here at dusk. Two witnesses. They agree on " +
        "the size and nothing else. The local paper ran it on page nine.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Two-legged stride, far too long for a person. The prints are small and split down " +
                "the middle, like a hoof. They stop dead in open ground with nothing around them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Eleven seconds of wind. Then a scream that the witness's dog would not stay in the " +
                "room for, followed by slow, heavy, leathery wingbeats moving away.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "One frame, badly blurred. A long neck and a narrow, horse-like head. A thin tail " +
                "that splits at the tip. The infrared flash caught no shine from its eyes.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The second witness's drawing: standing upright, with great leathery wings half open " +
                "behind it and a long, horse-like head.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, dark hairs caught in the bark of a pitch pine beside the road, higher than a " +
                "man could reach.",
        ),
    ),
    suspects = NEW_JERSEY_SUSPECTS,
    answerId = JERSEY_DEVIL.id,
    solvedNote = "Hooves, wings, a horse's head and a forked tail. Mother Leeds's thirteenth child is still out there.",
)

/*
 * Washington's field guide.
 *   - Footprints: deep (Bigfoot, Batsquatch, Gumberoo), none (Caddy), clawed (Lake Chelan)
 *   - Field recording: howls and knocks (Bigfoot), a screech (Batsquatch), no voice (the rest)
 *   - Trail cam: upright (Bigfoot), a shadow overhead (Batsquatch), low (Caddy, Chelan, Gumberoo)
 *   - Witness sketch: man-shaped, winged, humps, a lizard, hunched: one each
 *   - Sample: hair (Bigfoot, Batsquatch), slime (Caddy), a scale (Chelan), nothing (Gumberoo)
 */
private val WASHINGTON_BIGFOOT = Suspect(
    "bigfoot",
    "Bigfoot",
    "The Cascades' forest giant. Skamania County made killing one illegal in 1969, and miners at " +
        "Ape Canyon said a band of them stoned their cabin in 1924. Upright and man-shaped, covered " +
        "in long dark hair. Deep, wide, five-toed prints. Whoops, howls and wood knocks.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
)

private val BATSQUATCH = Suspect(
    "batsquatch",
    "Batsquatch",
    "Reported in the foothills of Mount Rainier in 1994: a winged ape, nine feet tall, with " +
        "bluish fur and great leathery wings as well as arms. Heavy enough to leave deep prints " +
        "where it lands. A high screech, and from below only a vast shape passing over.",
    traits(PRINTS_DEEP, CALL_SHRILL, CAM_SHADOW, SKETCH_WINGED, SAMPLE_HAIR),
)

private val CADBOROSAURUS = Suspect(
    "cadborosaurus",
    "Cadborosaurus",
    "Caddy, the Salish Sea's serpent, named for Cadboro Bay near Victoria and reported in " +
        "Washington waters since the 1890s. A long body in humps, and a horse-like head on a long " +
        "neck. It never comes ashore, so there are no tracks. Silent apart from a blow at the " +
        "surface, and it leaves a fishy slime.",
    traits(PRINTS_NONE, CALL_NONE, CAM_LOW, SKETCH_HUMPS, SAMPLE_SLIME),
)

private val LAKE_CHELAN_MONSTER = Suspect(
    "lake-chelan-monster",
    "Lake Chelan Monster",
    "A dragon first written up in 1892, said to live in Lake Chelan's 1,500-foot depths. Built " +
        "like an alligator, with a serpent's head and a long scaly tail. It hauls out on the shore, " +
        "leaving clawed prints and shed scales. Never heard to make a sound.",
    traits(PRINTS_CLAWED, CALL_NONE, CAM_LOW, SKETCH_LIZARD, SAMPLE_SCALE),
)

private val GUMBEROO = Suspect(
    "gumberoo",
    "Gumberoo",
    "A terror of the old logging camps: bigger than a bear, coal-black and almost hairless, with " +
        "a hide that bullets bounce off. It goes on all fours and leaves deep, round prints. Silent, " +
        "and it sheds no hair at all, though it smells of smoke. Only fire is said to kill it.",
    traits(PRINTS_DEEP, CALL_NONE, CAM_LOW, SKETCH_HUNCHED, SAMPLE_NOTHING),
)

private val WASHINGTON_SUSPECTS = fieldGuide(
    "WA",
    listOf(WASHINGTON_BIGFOOT, BATSQUATCH, CADBOROSAURUS, LAKE_CHELAN_MONSTER, GUMBEROO),
    REGIONAL_CREATURES,
)

val ROCKS_ON_THE_ROOF = CaseDefinition(
    id = "rocks-on-the-roof",
    state = "WA",
    scene = Scene.RIDGE,
    headlines = listOf(
        "Rocks on the Roof",
        "Renters Pelted Through the Night",
        "Cabin Under Siege",
        "Porch Buried in Stones",
        "Who Threw the Rocks?",
    ),
    teasers = listOf(
        "Something pelted a cabin with stones all night.",
        "A couple's weekend away ended with a porch full of rocks.",
        "Thrown, not falling, say the renters, and it went on for hours.",
        "Nobody slept in the cabin below the ridge last night.",
        "Someone, or something, didn't want visitors.",
    ),
    lead = "A couple renting a cabin below the ridge say stones came down on the roof for hours " +
        "after dark. Thrown, not falling. By morning the porch was covered in them.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, wide prints in the cinders behind the cabin, five toes splayed, each one sunk " +
                "farther in than a person could press.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A phone left on the windowsill. Rocks thudding onto the roof, then a long, rising " +
                "whoop from up the slope, and another answering farther off.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A figure standing upright at the treeline, broad as a door, one long arm hanging " +
                "lower than its knee.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the renter: man-shaped but massive, no neck to speak of, its arms down past " +
                "its knees.",
            Witness(WitnessFigure.HIKER, "One of the renters"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, dark hairs snagged on the cabin's woodpile, well above head height.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = WASHINGTON_BIGFOOT.id,
    solvedNote = "Rocks at night and a whoop from the ridge. The miners at Ape Canyon had the same trouble in 1924.",
)

val SOMETHING_IN_THE_STRAIT = CaseDefinition(
    id = "something-in-the-strait",
    state = "WA",
    scene = Scene.LAKE_SHORE,
    place = "Ferry landing",
    headlines = listOf(
        "Something in the Strait",
        "Deckhand Sees Something Off the Bow",
        "Early Ferry, Strange Passenger",
        "It Was Watching the Boat",
        "Ferry Crew Member Shaken",
    ),
    teasers = listOf(
        "A ferry deckhand saw a head like a horse's, on a neck.",
        "The early ferry had company this morning, for a moment.",
        "A deckhand says something surfaced off the bow and watched the boat.",
        "It went under before anyone else turned around.",
        "One crew member saw it. The rest are still asking him about it.",
    ),
    lead = "A deckhand on the early ferry swears a head came up off the bow: long-necked, like a " +
        "horse's, watching the boat. It went under before anyone else turned around.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Smooth wet sand all the way to the tide line. Gull tracks and one dog. Nothing came " +
                "out of the water on foot.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A recording from the beach at dawn: waves, and twice a long breath blown out at the " +
                "surface, like a whale but closer. No voice at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a dock piling caught a long, low back between the swells, darker than " +
                "the water and longer than a kayak.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The deckhand's drawing: three humps in a row, and in front of them a long neck with " +
                "a head like a horse's.",
            Witness(WitnessFigure.DECKHAND, "The deckhand off the early ferry"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "No hair and no feathers. The kelp on the rocks is coated in a clear, fishy slime, " +
                "above where the tide reaches.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = CADBOROSAURUS.id,
    solvedNote = "Humps, a horse's head and a fishy slick. They'll want to hear about this in Cadboro Bay.",
)

val SOMETHING_LANDED_ON_THE_ROAD = CaseDefinition(
    id = "something-landed-on-the-road",
    state = "WA",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Something Landed on the Road",
        "Driver Brakes for Winged Thing",
        "It Came Down Out of the Trees",
        "Teen Driver Won't Take Back Road Again",
        "Wings Wider Than the Pickup",
    ),
    teasers = listOf(
        "A young driver says something with wings set down in his headlights.",
        "It stood in the road like a man, then it opened its wings.",
        "The back road home took a lot longer last night.",
        "He says its wings reached from ditch to ditch.",
        "Whatever it was, it went up, not into the trees.",
    ),
    lead = "A young driver coming home late on the back road through the timber says something came " +
        "down out of the trees and landed in his headlights. It stood up like a man, then spread wings " +
        "wider than his pickup and went straight up.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Two deep prints in the soft shoulder of the road, sunk in hard as if something heavy had " +
                "dropped onto them. No trail leads in or out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The truck's dashcam kept recording. Engine idling, then a high, ragged screech overhead " +
                "that drowns out the radio.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a gatepost caught no animal at all, only a huge shadow sweeping across the " +
                "gravel from above.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The driver's drawing: man-shaped and heavy, with arms, and behind them a great pair of " +
                "wings like a bat's.",
            Witness(WitnessFigure.FARMER, "The driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse hairs caught in a fir branch above the road, higher than the cab of the " +
                "truck.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = BATSQUATCH.id,
    solvedNote = "An ape with wings, landing on a back road. The foothills of Mount Rainier have heard " +
        "this one since 1994.",
)

val DRAG_MARKS_AT_THE_DOCK = CaseDefinition(
    id = "drag-marks-at-the-dock",
    state = "WA",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "Drag Marks at the Dock",
        "Kayaks Knocked Off Their Rack",
        "Something Came Up the Boat Ramp",
        "Campers Find a Trail Into the Lake",
        "Deep Water, Visitor on the Beach",
    ),
    teasers = listOf(
        "Something hauled itself out of the lake overnight and went back in.",
        "Campers woke to a trail across the beach, and claw marks along it.",
        "Whatever came up the ramp left the kayaks scattered.",
        "The lake is deep here. Something came up out of it anyway.",
        "One camper heard the kayaks go over and didn't look out.",
    ),
    lead = "Campers by the deep end of the lake woke to find their kayaks knocked off the rack and a " +
        "wide trail dragged across the beach, from the water up to the fire pit and back again.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Along both sides of the drag mark, prints with long claws dug into the sand, splayed " +
                "out to the side like a lizard's.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A phone left recording in a tent. The kayaks clatter over, something heavy drags across " +
                "the sand, then water. No growl, no call, nothing with a voice.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera by the boat ramp caught a long, low shape along the bottom of the frame, no " +
                "higher than the ramp's railing.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by a camper who did look out: built like an alligator, with short legs, a narrow " +
                "snake's head and a long tail.",
            Witness(WitnessFigure.HIKER, "A camper who looked out"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A scale as big as a playing card in the sand by the fire pit, hard and ridged, and pale " +
                "as bone.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = LAKE_CHELAN_MONSTER.id,
    solvedNote = "Claws, scales and fifteen hundred feet of water to go home to. The Spokane papers " +
        "wrote it up in 1892.",
)

val BULLETS_BOUNCED_OFF = CaseDefinition(
    id = "bullets-bounced-off",
    state = "WA",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Bullets Bounced Off",
        "Logging Camp Raided Overnight",
        "Night Watchman Swears He Hit It",
        "Cook Tent Torn Open, Coolers Emptied",
        "It Didn't Even Flinch",
    ),
    teasers = listOf(
        "The watchman fired three times and swears every shot hit.",
        "A logging crew's camp was cleaned out of food overnight.",
        "Something bigger than a bear tore through the cook tent.",
        "The crew boss says nothing he's heard of shrugs off a rifle.",
        "Every cooler empty, and the watchman's still shaking.",
    ),
    lead = "A logging crew's camp was raided last night. The cook tent was torn open and every cooler " +
        "emptied. The night watchman fired at it three times, swears he hit it every time, and says it " +
        "didn't even flinch.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep prints all round the cook tent, pressed in hard by something very heavy. The ground " +
                "is too churned to make out their shape.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The watchman's radio was keyed the whole time. Canvas ripping, three rifle shots, coolers " +
                "being tipped over. The animal never makes a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the skid road caught something long and low and black crossing in front of " +
                "the trucks, no higher than their bumpers.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The watchman's drawing: hunched and heavy, high at the shoulders, its head carried low " +
                "and forward.",
            Witness(WitnessFigure.HUNTER, "The camp's night watchman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "No hair, no blood, no scat anywhere in camp. Only a smell of smoke on the torn canvas, " +
                "though the fire was out.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = GUMBEROO.id,
    solvedNote = "A hide bullets bounce off and a whiff of smoke. The old lumberjacks would tell you to " +
        "keep it away from the fire.",
)

/*
 * California's field guide.
 *   - Footprints: deep (Bigfoot), none (Dark Watchers, Tessie), tiny (Nightcrawler), hooves (Billiwhack)
 *   - Field recording: howls and knocks (Bigfoot), a splash (Tessie), a scream (Billiwhack),
 *     nothing (Dark Watchers, Nightcrawler)
 *   - Trail cam: upright (Bigfoot, Dark Watchers, Billiwhack), a shadow (Tessie), a white glow (Nightcrawler)
 *   - Witness sketch: man-shaped (Bigfoot, Dark Watchers), a smudge (Tessie), all legs
 *     (Nightcrawler), horned (Billiwhack)
 *   - Sample: hair (Bigfoot, Billiwhack), nothing (the rest)
 */
private val CALIFORNIA_BIGFOOT = Suspect(
    "bigfoot",
    "Bigfoot",
    "Northern California's forest giant. The name itself was born at Bluff Creek in 1958, when " +
        "a road crew found sixteen-inch footprints around their bulldozer. Upright, man-shaped and " +
        "covered in dark hair. Deep, five-toed prints, whoops and wood knocks.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
)

private val DARK_WATCHERS = Suspect(
    "dark-watchers",
    "Dark Watchers",
    "Tall dark figures seen standing still on the ridgelines above Big Sur, watching. They're gone " +
        "when you get close. Steinbeck wrote of them in 1938. Upright and man-shaped, some say in a " +
        "hat. They leave no tracks and no trace, and never make a sound.",
    traits(PRINTS_NONE, CALL_NONE, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_NOTHING),
)

private val TAHOE_TESSIE = Suspect(
    "tahoe-tessie",
    "Tahoe Tessie",
    "Lake Tahoe's monster, reported since the 1860s. Witnesses see only a long, dark back under " +
        "the clear water, never a head. It never comes ashore. The only sound is a heavy slap on " +
        "the water as it rolls.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_SHADOW, SKETCH_SMUDGE, SAMPLE_NOTHING),
)

private val FRESNO_NIGHTCRAWLER = Suspect(
    "fresno-nightcrawler",
    "Fresno Nightcrawler",
    "Caught on a Fresno security camera in 2007: small, white and nearly all legs, gliding across " +
        "a lawn at night. Usually seen in pairs. Tiny, light prints, if any. Silent, it glows white " +
        "on infrared and leaves nothing behind.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_GLOW, SKETCH_LEGS, SAMPLE_NOTHING),
)

private val BILLIWHACK_MONSTER = Suspect(
    "billiwhack-monster",
    "Billiwhack Monster",
    "Said to haunt Aliso Canyon near Santa Paula since the 1940s, around an old dairy. Upright " +
        "like a man, with twisted horns and coarse gray-white hair. It walks on hooves and screams " +
        "like a goat.",
    traits(PRINTS_HOOVES, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HORNED, SAMPLE_HAIR),
)

private val CALIFORNIA_SUSPECTS = fieldGuide(
    "CA",
    listOf(CALIFORNIA_BIGFOOT, DARK_WATCHERS, TAHOE_TESSIE, FRESNO_NIGHTCRAWLER, BILLIWHACK_MONSTER),
    REGIONAL_CREATURES,
)

val TRACKS_ROUND_THE_DOZER = CaseDefinition(
    id = "tracks-round-the-dozer",
    state = "CA",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Tracks Around the Dozer",
        "Road Crew Finds Visitor's Calling Card",
        "Fuel Drum Tossed Down Bank",
        "Logging Road Vandal Leaves Big Prints",
        "Who Circled the Bulldozer?",
    ),
    teasers = listOf(
        "A road crew found giant footprints circling their bulldozer.",
        "A logging crew came back to find their machine had a visitor.",
        "Somebody tossed a full fuel drum down the bank overnight.",
        "The crew left the dozer at the end of the road. Something came by.",
        "The footprints go around twice, then into the trees.",
    ),
    lead = "A road crew left their bulldozer at the end of a new logging road last night. This " +
        "morning, giant footprints circle it, and a fuel drum has been tossed down the bank.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Sixteen inches long and five-toed, pressed deep into the freshly graded dirt. They go " +
                "around the dozer twice before heading into the trees.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A phone left in the cab overnight: a whooping call from down the creek, then knocks, " +
                "wood on wood, answering from across it.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A figure crossing the road upright, mid-stride, turning to look back over its shoulder " +
                "at the camera.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The foreman's drawing: man-shaped, huge in the chest, with its arms swinging down past " +
                "its knees.",
            Witness(WitnessFigure.FARMER, "The road crew's foreman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, dark hairs caught in the dozer's tracks, higher than a person's head.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = CALIFORNIA_BIGFOOT.id,
    solvedNote = "Big feet, a long stride and a look back over the shoulder. Bluff Creek has seen this before.",
)

val CLEAR_WATER = CaseDefinition(
    id = "clear-water",
    state = "CA",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "Clear Water",
        "Paddleboarder Shaken",
        "Longer Than a Bus",
        "Something Passed Underneath",
        "Thirty Feet Down, Something Moved",
    ),
    teasers = listOf(
        "A paddleboarder saw a shadow pass under her, longer than a bus.",
        "The water's clear thirty feet down, and something was down there.",
        "A morning paddle turned into a quick trip back to shore.",
        "She never saw a head, she says, and she was looking.",
        "Something big passed underneath and kept going.",
    ),
    lead = "The water off this shore is clear thirty feet down. A paddleboarder says something " +
        "passed underneath her this morning, longer than a bus, and she never saw a head.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Nothing on the shore but people. Whatever it is, it hasn't come out of the lake.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Wind and gulls, then a single huge slap on the water, like something heavy rolling " +
                "over. No call, no cry, just the waves it left.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a dock caught a dark shape under the surface, longer than the dock, " +
                "moving against the wind.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing is a long dark smear under the surface. No head, no tail, no fins she " +
                "could swear to.",
            Witness(WitnessFigure.WOMAN, "The paddleboarder"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Nothing. The water is too cold and clear to hold anything, and the nets come back " +
                "empty.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = TAHOE_TESSIE.id,
    solvedNote = "A long shadow in the clearest lake in the West. Tessie has kept people guessing since the 1860s.",
)

val FIGURE_ON_THE_NEXT_RIDGE = CaseDefinition(
    id = "figure-on-the-next-ridge",
    state = "CA",
    scene = Scene.RIDGE,
    headlines = listOf(
        "Figure on the Next Ridge",
        "Hikers Say They Were Being Watched",
        "Gone When They Got Close",
        "It Stood There Till Sundown",
        "Who Was on the Skyline?",
    ),
    teasers = listOf(
        "Two hikers watched a figure on the skyline watch them back.",
        "It didn't move for an hour, they say. Then it wasn't there.",
        "A sunset hike ended with a long look over the shoulder.",
        "They walked toward it. By the time they got there, nothing.",
        "Tall, dark and perfectly still, against the evening sky.",
    ),
    lead = "Two hikers on the ridge trail at dusk say a tall, dark figure stood on the next ridge over " +
        "for most of an hour, perfectly still, facing them. When they hiked over to it, there was " +
        "nobody there.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Dust and loose grit on the ridgetop where it stood, and not a single print in it. Not " +
                "even a scuff.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The hikers' video has sound. Wind, birdsong, then the birds stop all at once. Nothing " +
                "else. No call, no footsteps.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the fire road caught an upright figure on the skyline in frame after frame, " +
                "never moving. Then a frame with only the ridge.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "One hiker drew it: tall and man-shaped, a dark outline against the sky, with no face they " +
                "could make out.",
            Witness(WitnessFigure.HIKER, "One of the hikers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The ridgetop combed on hands and knees. No hair, no thread, no scat. Nothing was ever " +
                "standing there, by the look of it.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = DARK_WATCHERS.id,
    solvedNote = "Still, silent and gone when you get close. Steinbeck warned you not to look at them too long.",
)

val ACROSS_THE_LAWN = CaseDefinition(
    id = "across-the-lawn",
    state = "CA",
    scene = Scene.RIVER_TOWN,
    place = "Edge of town",
    headlines = listOf(
        "Across the Lawn",
        "Doorbell Camera Catches Late Visitors",
        "Homeowner Can't Explain 3 a.m. Footage",
        "Two of Them, Walking Together",
        "Neighbors Swap Security Video",
    ),
    teasers = listOf(
        "A doorbell camera caught two white shapes crossing the yard.",
        "A homeowner has watched the clip a hundred times and still can't say what it is.",
        "Small, white and walking together, at three in the morning.",
        "The neighbors' cameras are being checked tonight.",
        "They didn't run. They just walked out of frame.",
    ),
    lead = "A homeowner on the edge of town checked the doorbell camera this morning and found two " +
        "small white shapes walking across the front lawn at three a.m., side by side, smooth and " +
        "unhurried, then out of frame.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Faint marks in the wet grass, barely pressed in and much too far apart for something so " +
                "small.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The camera's microphone picked up sprinklers ticking and a dog two yards over. From the " +
                "lawn itself, nothing at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A neighbor's infrared camera: two shapes glowing white against the dark, much brighter " +
                "than the warm sidewalk around them.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn from the paused video: a small head and two long legs, and nothing else. No arms, " +
                "and hardly a body.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The lawn and the flower beds gone over with a flashlight. No hair, no droppings, not a " +
                "broken stem.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = FRESNO_NIGHTCRAWLER.id,
    solvedNote = "Two of them, all legs and glowing on camera. Fresno has had this footage since 2007.",
)

val SCREAMING_IN_THE_CANYON = CaseDefinition(
    id = "screaming-in-the-canyon",
    state = "CA",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Screaming in the Canyon",
        "Teens Say Something Beat on Their Car",
        "Dented Hood, No Explanation",
        "Parked Couple Flees Canyon Road",
        "What Was Standing in the Headlights?",
    ),
    teasers = listOf(
        "Two teenagers say something pounded on their car and screamed at them.",
        "A late drive up the canyon ended with a dented hood.",
        "It stood up in the headlights, they say, and it had horns.",
        "The scream sounded like a goat, only much bigger.",
        "Their parents want to know about the hood. So do we.",
    ),
    lead = "Two teenagers parked on the canyon road past the old dairy last night say something came " +
        "out of the dark, pounded on the hood of their car and screamed at them. It was standing up, " +
        "they say, and it had horns.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Cloven hoofprints in the dirt beside the car, but only two of them to a stride. Whatever " +
                "made them was walking upright.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them was filming. Fists on the hood, then a long, bleating scream right outside " +
                "the window, like a goat but far too big.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a ranch gate caught a figure walking upright along the fence line, broad " +
                "through the shoulders.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Both teenagers drew it. The drawings agree on one thing: a pair of twisted horns curling " +
                "back from its head.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse hairs caught in the dent in the hood, and more on the barbed wire across the " +
                "road.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = BILLIWHACK_MONSTER.id,
    solvedNote = "Hooves, horns and a goat's scream. Aliso Canyon has had this trouble since the 1940s.",
)

/*
 * Wyoming's field guide.
 *   - Footprints: shallow and far apart (Jackalope), deep (Bigfoot), none (Smetty, Wimpus)
 *   - Field recording: a voice singing back (Jackalope), a splash (Smetty), howls and knocks
 *     (Bigfoot), nothing (Wimpus)
 *   - Trail cam: low (Jackalope, Smetty), upright (Bigfoot), a shadow (Wimpus)
 *   - Witness sketch: horned (Jackalope, Wimpus), humps (Smetty), man-shaped (Bigfoot)
 *   - Sample: hair (Jackalope, Bigfoot), nothing (Smetty), slime (Wimpus)
 * The closest pairs are the Jackalope and Bigfoot (both leave hair) and the Jackalope and Wimpus
 * (both horned), and each still differs on four.
 */
private val JACKALOPE = Suspect(
    "jackalope",
    "Jackalope",
    "A jackrabbit with antlers, at home around Douglas since the Herrick brothers' taxidermy shop " +
        "in the 1930s. Said to be blinding fast and almost impossible to see unless it's standing " +
        "still. It bounds, so its prints are small and far apart, and it sheds soft fur. It mimics " +
        "voices, and sings back to cowboys around the fire at night.",
    traits(PRINTS_SHALLOW, CALL_VOICE, CAM_LOW, SKETCH_HORNED_BEAST, SAMPLE_HAIR),
)

private val SMETTY = Suspect(
    "smetty",
    "Smetty",
    "The serpent of Lake De Smet, near Buffalo, reported since 1892. Thirty or forty feet long, as " +
        "thick as a tree trunk, with a bony ridge down its back like a horse's mane. It never comes " +
        "ashore and leaves nothing behind, but it rolls with a heavy splash that sends waves across " +
        "a windless lake. In 1938 a Sheridan man swore he caught it, and that it exploded.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_LOW, SKETCH_HUMPS, SAMPLE_NOTHING),
)

private val WYOMING_BIGFOOT = Suspect(
    "bigfoot",
    "Bigfoot",
    "Reported from the Wind River Range to Park County. In 1972 a state biologist camped high in " +
        "the Wind Rivers spent two hours with something pressing down on his tent and pelting it " +
        "with pinecones. Upright, man-shaped and covered in dark hair. Deep, five-toed prints, " +
        "long calls and wood knocks.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
)

private val WIMPUS = Suspect(
    "wimpus",
    "Wimpus",
    "Pulled out of Lake De Smet by a carp fisherman in July 1915, and shown in a Sheridan saloon: " +
        "\"a bull head and three horns on each side\", as long as a short piece of rope and the color " +
        "of lead. Said to be deadly poisonous. It stays in the water, makes no sound, and leaves " +
        "slime on whatever it touches.",
    traits(PRINTS_NONE, CALL_NONE, CAM_SHADOW, SKETCH_HORNED_BEAST, SAMPLE_SLIME),
)

private val WYOMING_SUSPECTS = fieldGuide("WY", listOf(JACKALOPE, SMETTY, WYOMING_BIGFOOT, WIMPUS), REGIONAL_CREATURES)

val SINGING_IN_THE_SAGEBRUSH = CaseDefinition(
    id = "singing-in-the-sagebrush",
    state = "WY",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Singing in the Sagebrush",
        "Ranch Hand Hears His Song Sung Back",
        "Somebody Out There Knows the Words",
        "Nobody for Miles, and Still a Voice",
        "Fence Rider Spooked at Sundown",
    ),
    teasers = listOf(
        "A ranch hand whistled a tune at dusk, and something sang it back.",
        "There's nobody for miles out there. Somebody was singing anyway.",
        "It got the tune right and most of the words.",
        "He says the voice came from down low in the sage.",
        "The horse heard it first, and wanted to go home.",
    ),
    lead = "A ranch hand riding fence at sundown says he was whistling an old tune when a voice in " +
        "the sagebrush sang it back to him. There's nobody living for miles. When he rode over, " +
        "something shot off through the brush, too fast to see.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Small, light prints in the dust between the sage, barely pressed in and much too far " +
                "apart for something that size. It wasn't walking.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone was recording in his shirt pocket. His whistling stops, and a thin, " +
                "reedy voice picks up the tune, word after word, then breaks off.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a stock tank caught something low to the ground, a streak across three " +
                "frames and then gone.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: something small and low, with horns on its head. He says he only saw " +
                "the horns clearly.",
            Witness(WitnessFigure.FARMER, "The ranch hand"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A tuft of soft fur snagged on the bottom strand of the barbed wire.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = JACKALOPE.id,
    solvedNote = "Horns, a hop and a fine singing voice. Douglas will want you to buy a tag, good on June 31.",
)

val NO_WIND_ON_THE_LAKE = CaseDefinition(
    id = "no-wind-on-the-lake",
    state = "WY",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "No Wind on the Lake",
        "Anglers Row for Shore",
        "Boat Lifted Under Them",
        "Waves on a Glassy Morning",
        "Something Rose Beside the Boat",
    ),
    teasers = listOf(
        "Two anglers felt the water lift their boat on a dead-calm morning.",
        "Something rolled past them, taller than the gunwale.",
        "They didn't wait to see it twice.",
        "Waves hit the shore with no wind and no other boats out.",
        "One of them has fished this lake fifty years and says he's never rowed so fast.",
    ),
    lead = "Two men out fishing at dawn say the lake was glass until the water rose under their " +
        "boat. A long back rolled past, taller than the gunwale, with a ridge along the top. Then " +
        "waves hit the shore on a morning with no wind at all.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The bank is soft mud for a hundred yards, and there's not a print in it that a " +
                "person or a deer didn't make.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A camp on the far shore was recording birdsong. Then one enormous slap on the water, " +
                "and waves breaking for a long time after.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the boat ramp caught a long, low back out on the water, darker than the " +
                "lake and longer than the dock.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of a bait receipt: a row of humps along the waterline, with a ridge " +
                "running down them like a horse's mane.",
            Witness(WitnessFigure.DECKHAND, "One of the two fishermen"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Nothing on the bank and nothing on the boat. The nets come back holding only carp.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = SMETTY.id,
    solvedNote = "A long back, a heavy splash and nothing left behind. Smetty hasn't exploded yet, " +
        "whatever they said in 1938.",
)

val PINECONES_ON_THE_TENT = CaseDefinition(
    id = "pinecones-on-the-tent",
    state = "WY",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Pinecones on the Tent",
        "Field Worker's Long Night",
        "Something Leaned on the Tent",
        "Two Hours Till Daylight",
        "Survey Camp Gets a Visitor",
    ),
    teasers = listOf(
        "Something pressed down on a field worker's tent, and stayed.",
        "Pinecones rained on her camp for most of two hours.",
        "She says it was bigger than the tent, and it wasn't a bear.",
        "A wildlife survey camp had company last night.",
        "She stayed in her sleeping bag until the sky went gray.",
    ),
    lead = "A wildlife survey worker camped alone up high says she woke to something pressing down " +
        "on the roof of her tent, as if a huge hand were leaning on it. For nearly two hours after, " +
        "pinecones kept landing all around the camp.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep prints in the needles beside the tent, five toes splayed, sunk in farther than " +
                "her boots go.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her recorder caught pinecones hitting the fly, then a long, rising call from upslope " +
                "and two knocks, wood on wood, from across the draw.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the game trail caught a figure standing upright between the pines, its " +
                "head level with the lowest branches.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn the next morning: man-shaped and enormous, its arms hanging down past its " +
                "knees.",
            Witness(WitnessFigure.WOMAN, "The survey worker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse hairs stuck in the pitch on a lodgepole pine, higher than she can reach.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = WYOMING_BIGFOOT.id,
    solvedNote = "A hand on the tent and pinecones till dawn. The Wind Rivers have heard this one since 1972.",
)

val NOT_A_CARP = CaseDefinition(
    id = "not-a-carp",
    state = "WY",
    scene = Scene.LAKE_SHORE,
    place = "Fishing dock",
    headlines = listOf(
        "Not a Carp",
        "Girl Hooks Something With Horns",
        "Catch Gets Away, Story Doesn't",
        "What Came Up on the Line?",
        "Dock Fishing Turns Strange",
    ),
    teasers = listOf(
        "A girl fishing for carp hauled up something with horns.",
        "It was the color of lead, she says, and it slid off the hook.",
        "Nobody on the dock believed her until they saw the slime.",
        "It got back in the water before anyone took a picture.",
        "Her grandfather says he's heard of one before, a long time ago.",
    ),
    lead = "A girl fishing off the dock for carp hauled up something she couldn't name: grey as lead, " +
        "about as long as her arm, with horns down the sides of its head. It slid off the hook and " +
        "back into the lake before anyone else saw it.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Wet boards and soft mud under the dock. Nothing climbed out. Whatever it was went " +
                "straight back into the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her uncle was filming. The reel clicking, the girl shouting, and from the thing on " +
                "the line, nothing at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the dock post caught only a shadow in the shallows, moving in under the " +
                "boards.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The girl's drawing: a blunt head with horns coming off it, and not much else she can " +
                "swear to.",
            Witness(WitnessFigure.GIRL, "The girl who hooked it"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The line and hook are coated in a thick, clear slime that won't wipe off.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = WIMPUS.id,
    solvedNote = "Horns, slime and not a sound. Sheridan put one on show in 1915. Some say it's only a salamander.",
)

/*
 * Texas's and Arizona's own creatures. The regional ones above join them. Texas has its own entry for the winged monster, Big Bird, which wins over
 * the regional one there. The Cactus Cat shares its scream with the Chupacabra and the Winged Monster, and its low shape on
 * camera with the Chupacabra. Its prints, sketch and thorn are its own. Research notes are in research/cryptids/cactus-cat.md.
 */
private val LAKE_WORTH_MONSTER = Suspect(
    "lake-worth-monster",
    "Lake Worth Monster",
    "Seen around Lake Worth and Greer Island, on the edge of Fort Worth, in the summer of 1969: " +
        "upright and hairy, half man and half goat, with horns. It walked on hooves, screamed, and " +
        "once threw a tire at a crowd from a bluff. The Nature Center throws it a party every October.",
    traits(PRINTS_HOOVES, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HORNED, SAMPLE_HAIR),
)

private val TEXAS_BIGFOOT = Suspect(
    "bigfoot",
    "Bigfoot",
    "Reported in the East Texas river bottoms since the \"Wild Woman of the Navidad\" of 1837, who took " +
        "food from settlers' cabins. Upright, man-shaped and covered in dark hair. Deep, five-toed prints, " +
        "long calls and wood knocks.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_MAN, SAMPLE_HAIR),
)

private val BIG_BIRD = WINGED_MONSTER.suspect.copy(
    name = "Big Bird",
    entry = "The Rio Grande Valley's Big Bird, reported all over the Valley in January 1976, with rewards " +
        "offered for it: leathery wings like a bat's, a bald head, a strange, near-human face and red " +
        "eyes. It doesn't come down, so it leaves no tracks, only a shriek, a vast shadow and the odd " +
        "shed scale.",
)

private val RED_GHOST = Suspect(
    "red-ghost",
    "Red Ghost",
    "Eastern Arizona's terror of the 1880s: a huge red beast seen across the Salt River country, with " +
        "something strapped upright on its back like a rider long dead. It was a camel, one of the Army's, " +
        "turned loose after the Camel Corps. It left cloven tracks twice the size of a horse's and coarse " +
        "red hair on the brush, and never made a sound.",
    traits(PRINTS_HOOVES, CALL_NONE, CAM_UPRIGHT, SKETCH_HUMPS, SAMPLE_HAIR),
)

private val CACTUS_CAT = Suspect(
    "cactus-cat",
    "Cactus Cat",
    "The cat of the cactus country, said in 1910 to be commonest between Prescott and Tucson. It has " +
        "thorns for hair, longest on its ears, a branched tail and blades of bone on its forearms. At night " +
        "it slashes the giant cacti, comes back when the sap has fermented, and drinks until it's waltzing. " +
        "Round prints with no claw marks, a low shape in the dark, a scream of delight and the odd shed thorn.",
    traits(PRINTS_PADDED, CALL_SHRILL, CAM_LOW, SKETCH_CAT, SAMPLE_THORN),
)

private val TEXAS_SUSPECTS = fieldGuide("TX", listOf(LAKE_WORTH_MONSTER, TEXAS_BIGFOOT, BIG_BIRD), REGIONAL_CREATURES)

private val ARIZONA_SUSPECTS = fieldGuide("AZ", listOf(RED_GHOST, CACTUS_CAT), REGIONAL_CREATURES)

val THE_TIRE_CAME_FLYING = CaseDefinition(
    id = "the-tire-came-flying",
    state = "TX",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "The Tire Came Flying",
        "Something Threw a Tire",
        "Parked by the Lake, Then Pelted",
        "Couples Flee the Lake Road",
        "What Was Up on the Bluff?",
    ),
    teasers = listOf(
        "Somebody, or something, threw a tire at a crowd from the bluff.",
        "Three couples parked by the lake left in a hurry.",
        "They say it stood on two legs and had horns.",
        "The tire landed in the road. Nobody saw who could have thrown it.",
        "The sheriff found the tire. He didn't find anything else.",
    ),
    lead = "Three couples parked down by the lake last night say something stood up on the bluff " +
        "above them, on two legs, with horns. Then it picked up an old tire and threw it at them. " +
        "Nobody waited around to see what it did next.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Cloven hoofprints in the dirt on top of the bluff, but only two to a stride. Whatever made " +
                "them was walking upright.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A phone was recording in one of the cars. Doors slamming, someone yelling to go, and from " +
                "up the bluff a high, bleating scream.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the park gate caught a figure walking upright along the fence, broad through the " +
                "shoulders.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Two of them drew it, separately. Both drawings have the same thing on its head: a pair of " +
                "horns.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse hairs caught in the tread of the tire it threw.",
        ),
    ),
    suspects = TEXAS_SUSPECTS,
    answerId = LAKE_WORTH_MONSTER.id,
    solvedNote = "Hooves, horns and a good throwing arm. Fort Worth has been telling this one since 1969.",
)

val DOWN_IN_THE_RIVER_BOTTOM = CaseDefinition(
    id = "down-in-the-river-bottom",
    state = "TX",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Down in the River Bottom",
        "Deer Camp Pantry Raided",
        "Hunters Say the Woods Answered Back",
        "Whoever Took the Food Walked Upright",
        "Something Big in the Bottoms",
    ),
    teasers = listOf(
        "A deer camp's food went missing, and the tracks were bare feet.",
        "Hunters say a long call came back from down the river.",
        "The cooler was carried off, not dragged.",
        "Something in the bottoms is bigger than any hog.",
        "The camp dogs wouldn't go past the edge of the clearing.",
    ),
    lead = "Hunters at a deer camp down in the river bottom came back to find the cooler gone and the " +
        "food shed open. Not dragged off like a hog would. Carried. That night, something called from " +
        "down the river, long and low.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, five-toed prints in the mud by the shed, sunk in much farther than any of the hunters' " +
                "boots.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A trail camera with a microphone caught it: a long, rising call from down the river, and two " +
                "knocks, wood on wood, in answer.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A figure standing upright beside the shed, as tall as its door, the cooler held against its " +
                "chest.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "One hunter saw it at the tree line: man-shaped, but massive, its arms hanging down past its " +
                "knees.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, dark hairs snagged on the shed's door latch, well above a man's head.",
        ),
    ),
    suspects = TEXAS_SUSPECTS,
    answerId = TEXAS_BIGFOOT.id,
    solvedNote = "Bare feet, a long call and a stolen cooler. The Navidad's Wild Woman was taking food in 1837.",
)

val SOMETHING_RODE_THE_CAMEL = CaseDefinition(
    id = "something-rode-the-camel",
    state = "AZ",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Something Rode the Camel",
        "Rancher Swears It Had a Rider",
        "Red Beast Crosses the Wash",
        "Too Big for a Horse",
        "Who Was Strapped On Its Back?",
    ),
    teasers = listOf(
        "A rancher saw something huge and red cross the wash, with a rider.",
        "The rider never moved, she says. Not once.",
        "Its tracks are twice the size of a horse's.",
        "It went past the stock tank at dusk and didn't stop.",
        "Old-timers say they've heard of this before. A long time before.",
    ),
    lead = "A rancher out at the stock tank at dusk says something huge and red came up the wash, taller " +
        "than any horse, with a figure strapped upright on its back. The figure never moved. The beast " +
        "never made a sound.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Cloven tracks in the sand of the wash, each one twice the size of a horse's, in a long, even " +
                "stride.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her phone was recording at the tank. Cattle lowing, then quiet, and nothing else at all as " +
                "it went by.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera at the tank caught something tall and upright against the sky, taller than the " +
                "windmill's ladder.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: a long neck and a hump on its back, and on the hump, something sitting up.",
            Witness(WitnessFigure.WOMAN, "The rancher"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, reddish hair caught on the mesquite along the wash, higher than a horse's back.",
        ),
    ),
    suspects = ARIZONA_SUSPECTS,
    answerId = RED_GHOST.id,
    solvedNote = "A red camel with a rider who never moves. " +
        "The Army let its camels go in the 1860s, and one of them didn't go quietly.",
)

/*
 * West Virginia's field guide.
 *   - Footprints: none (Mothman, Grafton Monster), shallow (Flatwoods Monster), clawed (Sheepsquatch, Ogua)
 *   - Field recording: a screech (Mothman, Sheepsquatch), a splash (Ogua), no voice (Flatwoods, Grafton)
 *   - Trail cam: a glow (Mothman, Flatwoods), upright (Grafton, Sheepsquatch), low (Ogua)
 *   - Witness sketch: winged, man-shaped, a smudge, horned, a turtle: one each
 *   - Sample: nothing (Mothman, Grafton), slime (Flatwoods), hair (Sheepsquatch), a scale (Ogua)
 * The Grafton Monster shares two traits with Mothman, so two clues can leave both standing. All five
 * have cases of their own.
 */
private val MOTHMAN = Suspect(
    "mothman",
    "Mothman",
    "Seen around Point Pleasant for thirteen months in 1966 and 1967, most often near the old TNT " +
        "plant and the Silver Bridge. Man-shaped, taller than a man, with great wings folded at its " +
        "back and no neck to speak of. Its red eyes glow in headlights. Leaves no tracks and nothing " +
        "behind, and its cry is a high squeal, like a fan belt slipping. The first witnesses " +
        "described its wings as leathery, like a bat's or a great bird's; the moth's wings came " +
        "later, with the name.",
    traits(PRINTS_NONE, CALL_SHRILL, CAM_GLOW, SKETCH_WINGED, SAMPLE_NOTHING),
)

private val FLATWOODS_MONSTER = Suspect(
    "flatwoods-monster",
    "Flatwoods Monster",
    "Met by Kathleen May, her sons and a few neighbor boys on a Braxton County hilltop in 1952, after a " +
        "light fell from the sky. Ten feet tall and man-shaped, under a pointed hood like the ace of " +
        "spades, its face glowing. It glided more than walked, leaving only shallow skid marks, and " +
        "made no call beyond a hiss. An oily residue was found on the grass afterward.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_GLOW, SKETCH_MAN, SAMPLE_SLIME),
)

private val GRAFTON_MONSTER = Suspect(
    "grafton-monster",
    "Grafton Monster",
    "First seen by a Grafton Sentinel reporter driving River Road in 1964: seven to nine feet tall, " +
        "smooth and white like a seal's hide, and with no head at all. It stood upright at the " +
        "roadside, then was gone. Nobody found a track or a trace, and it never made a sound.",
    traits(PRINTS_NONE, CALL_NONE, CAM_UPRIGHT, SKETCH_SMUDGE, SAMPLE_NOTHING),
)

private val SHEEPSQUATCH = Suspect(
    "sheepsquatch",
    "Sheepsquatch",
    "Boone County's woolly beast, reported up the hollows since the 1990s. As big as a bear, covered " +
        "in dirty white wool, with a ram's curling horns. It stands upright to look at you and goes " +
        "on all fours to run, leaving clawed prints. It screams, and it leaves wool on the fences.",
    traits(PRINTS_CLAWED, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HORNED, SAMPLE_HAIR),
)

private val OGUA = Suspect(
    "ogua",
    "Ogua",
    "A giant turtle said to live in the Potomac and drag deer under, with a tail longer than its " +
        "body and, some say, two heads. It hauls out on the banks, low to the ground, leaving clawed " +
        "prints and shed scales. Never heard to call, only the heavy splash as it goes back in.",
    traits(PRINTS_CLAWED, CALL_SPLASH, CAM_LOW, SKETCH_TURTLE, SAMPLE_SCALE),
)

private val WEST_VIRGINIA_SUSPECTS =
    fieldGuide("WV", listOf(MOTHMAN, FLATWOODS_MONSTER, GRAFTON_MONSTER, SHEEPSQUATCH, OGUA), REGIONAL_CREATURES)

/*
 * Maryland: the Snallygaster, the Dwayyo and the Snarly Yow, with Bigfoot, the Goatman, the black
 * panther and the hoop snake from the regional lists. The Dwayyo is Frederick County's own Dogman.
 *   - Snallygaster: clawed, a shriek, a shadow overhead, winged, a scale
 *   - Dwayyo: clawed, a howl, eyeshine, a dog-headed man, hair
 *   - Snarly Yow: no tracks at all, a howl, a shadow, hunched, nothing left behind
 */
private val SNALLYGASTER = Suspect(
    "snallygaster",
    "Snallygaster",
    "Frederick County's flying terror, in the papers in 1909 and again in 1932. Huge wings, a long " +
        "pointed bill, claws like steel hooks and a single eye in the middle of its forehead. It " +
        "swoops down on livestock and screams like a locomotive whistle. Leaves clawed tracks where " +
        "it lands, and scales. Farmers once painted seven-pointed stars on their barns to keep it off.",
    traits(PRINTS_CLAWED, CALL_SHRILL, CAM_SHADOW, SKETCH_WINGED, SAMPLE_SCALE),
)

private val DWAYYO = Suspect(
    "dwayyo",
    "Dwayyo",
    "The wolf-like thing of the woods around Gambrill State Park and the Catoctins, in the papers " +
        "since a man said he fought one off in his backyard in 1965. It walks upright like a man, " +
        "with a wolf's head and long dark hair, and goes down on all fours to run. Clawed tracks, a " +
        "long howl at night, and eyes that shine back at a light.",
    traits(PRINTS_CLAWED, CALL_HOWL, CAM_GLOW, SKETCH_DOG, SAMPLE_HAIR),
)

private val SNARLY_YOW = Suspect(
    "snarly-yow",
    "Snarly Yow",
    "The phantom black dog of South Mountain, told of since the 1800s along the old National Pike. " +
        "Bigger than any breed, with a red, snarling mouth, and some say a chain hanging from its " +
        "neck. It stands in the road and won't move, and bullets go straight through it. It leaves " +
        "no tracks and nothing behind, only a howl down the mountain.",
    traits(PRINTS_NONE, CALL_HOWL, CAM_SHADOW, SKETCH_HUNCHED, SAMPLE_NOTHING),
)

private val MARYLAND_SUSPECTS =
    fieldGuide("MD", listOf(SNALLYGASTER, DWAYYO, SNARLY_YOW), REGIONAL_CREATURES)

/* South Carolina: the Lizard Man, with the Chupacabra, Bigfoot, the black panther and the hoop snake. */
private val LIZARD_MAN = Suspect(
    "lizard-man",
    "Lizard Man of Scape Ore Swamp",
    "Seen by a young man changing a tire on the road by Scape Ore Swamp, near Bishopville, in 1988, " +
        "and by others that summer. About seven feet tall and upright, covered in rough green " +
        "scales, with red eyes, three long clawed fingers on each hand and three toes on each foot. " +
        "It left fourteen-inch three-toed tracks, scratches down the side of his car, and no sound.",
    traits(PRINTS_CLAWED, CALL_NONE, CAM_UPRIGHT, SKETCH_LIZARD, SAMPLE_SCALE),
)

private val SOUTH_CAROLINA_SUSPECTS = fieldGuide("SC", listOf(LIZARD_MAN), REGIONAL_CREATURES)

/* Pennsylvania: the Squonk, with Bigfoot, the Thunderbird, South Bay Bessie, the black panther and the Hidebehind. */
private val SQUONK = Suspect(
    "squonk",
    "Squonk",
    "A small, shy beast of Pennsylvania's hemlock forests, written up by Cox in 1910. Its skin is " +
        "much too big for it and covered in warts and moles, and it's so ashamed of its looks that " +
        "it weeps all the time. Hunters follow its trail of tears on cold, moonlit nights. Cornered, " +
        "it dissolves into a puddle of tears, so nothing of it has ever been kept.",
    traits(PRINTS_SHALLOW, CALL_WEEP, CAM_LOW, SKETCH_HUNCHED, SAMPLE_NOTHING),
)

private val PENNSYLVANIA_SUSPECTS = fieldGuide("PA", listOf(SQUONK), REGIONAL_CREATURES)

/*
 * Wisconsin: the Hodag, with Bigfoot, the Thunderbird, Dogman, the black panther, the Hidebehind and the
 * barking spider. Research notes are in research/cryptids/hodag.md. It's the only one in the guide drawn with
 * horns or that sheds a spike. It shares clawed prints with Dogman, a carrying call with Dogman and Bigfoot,
 * and going low on all fours with the panther and the spider.
 */
private val HODAG = Suspect(
    "hodag",
    "Hodag",
    "The terror of Wisconsin's northwoods logging camps, first written up in a Rhinelander paper in 1893. Low " +
        "and heavy as a bull, black, with a frog's wide head, a grin full of teeth and a pair of horns. It goes " +
        "on four short, thick legs with huge claws, and drags a long tail with hooks on the end. A row of " +
        "spikes runs down its back, and it leaves one behind now and then. Its roar carries for miles.",
    traits(PRINTS_CLAWED, CALL_HOWL, CAM_LOW, SKETCH_HORNED_BEAST, SAMPLE_QUILL),
)

private val WISCONSIN_SUSPECTS = fieldGuide("WI", listOf(HODAG), REGIONAL_CREATURES)

/*
 * Indiana: the Beast of Busco, with Bigfoot, the Thunderbird, Dogman, the black panther, the hoop snake and the
 * barking spider. Research notes are in research/cryptids/beast-of-busco.md. It's the only one in the guide that
 * splashes or has a shell. It shares clawed prints with Dogman, going low with the panther, the hoop snake and
 * the spider, and shed scales with the hoop snake.
 */
private val BEAST_OF_BUSCO = Suspect(
    "beast-of-busco",
    "Beast of Busco",
    "Oscar to his friends: a giant snapping turtle, reported in a small lake near Churubusco since 1898. " +
        "Fishermen in 1948 put it at 500 pounds, with a shell the size of a dining table. It walks low to the " +
        "ground on clawed feet, and sheds a plate off its shell now and then. It makes no sound but the " +
        "splash when it goes back in.",
    traits(PRINTS_CLAWED, CALL_SPLASH, CAM_LOW, SKETCH_TURTLE, SAMPLE_SCALE),
)

private val INDIANA_SUSPECTS = fieldGuide("IN", listOf(BEAST_OF_BUSCO), REGIONAL_CREATURES)

/*
 * Tennessee: the Creature of the Cumberlands, with Bigfoot, the black panther, the hoop snake, the Hidebehind
 * and the barking spider. Research notes are in research/cryptids/creature-of-the-cumberlands.md. It's the only
 * one in the guide with a bird's prints or a tuft. It shares standing upright with Bigfoot, making no sound with
 * the hoop snake and the Hidebehind, and shed scales with the hoop snake.
 */
private val CREATURE_OF_THE_CUMBERLANDS = Suspect(
    "creature-of-the-cumberlands",
    "Creature of the Cumberlands",
    "Met once, by two scouts in the Cumberland Mountains in 1794, and written up in the Knoxville Gazette. About " +
        "four feet high and nearly upright on two legs, it's covered in scales of black, brown and light " +
        "yellow, in spots like rings, with a white tuft on its head and large, fiery red eyes. Its prints are " +
        "like a goose's, but larger. It makes no sound. It just stands there and looks at you.",
    traits(PRINTS_BIRD, CALL_NONE, CAM_UPRIGHT, SKETCH_TUFT, SAMPLE_SCALE),
)

private val TENNESSEE_SUSPECTS = fieldGuide("TN", listOf(CREATURE_OF_THE_CUMBERLANDS), REGIONAL_CREATURES)

/*
 * Alabama: the White Thang, with Bigfoot, the Chupacabra, the black panther, the hoop snake and the barking
 * spider. Research notes are in research/cryptids/white-thang.md. It's the only one in the guide drawn as a
 * scribble of hair. It shares its scream and going low with the panther and the Chupacabra, clawed prints with
 * the Chupacabra, and hair with the panther and Bigfoot.
 */
private val WHITE_THANG = Suspect(
    "white-thang",
    "White Thang",
    "North Alabama's screaming white creature, told of round Etowah, Morgan and Winston counties since the " +
        "1930s or so. Nobody agrees on its shape, but often it's something between a dog and a big cat, on all " +
        "fours, with long white hair, red eyes and a bush of hair on the end of its tail. It's far too fast for " +
        "its size, and leaves big clawed prints. Its scream is like a woman's. It has never hurt anybody.",
    traits(PRINTS_CLAWED, CALL_SHRILL, CAM_LOW, SKETCH_MANE, SAMPLE_HAIR),
)

private val ALABAMA_SUSPECTS = fieldGuide("AL", listOf(WHITE_THANG), REGIONAL_CREATURES)

/*
 * Colorado: the Slide-Rock Bolter, with Bigfoot, the Thunderbird, the Jackalope, the Hidebehind, the
 * Tommyknocker and the barking spider. Research notes are in research/cryptids/slide-rock-bolter.md. It's the
 * only one in the guide drawn as a mouth or that leaves slime. It shares leaving no prints and making no sound
 * with the Hidebehind, and lying low with the Jackalope and the spider.
 */
private val SLIDE_ROCK_BOLTER = Suspect(
    "slide-rock-bolter",
    "Slide-Rock Bolter",
    "A beast of the San Juan Mountains, written up by a forester in 1910. It has an immense head, small eyes and " +
        "a mouth that runs back past its ears. It hangs by its hooked tail from a ridge, low against the rock, " +
        "and can stay there for days without a move or a sound, watching the gulch for tourists. Then it lets go " +
        "and slides. It never sets foot to ground, having none, but it drools skid grease all the way down.",
    traits(PRINTS_NONE, CALL_NONE, CAM_LOW, SKETCH_MOUTH, SAMPLE_SLIME),
)

private val COLORADO_SUSPECTS = fieldGuide("CO", listOf(SLIDE_ROCK_BOLTER), REGIONAL_CREATURES)

/*
 * Connecticut: the Glawackus, with Bigfoot, the Atlantic sea serpent, the black panther, the Hidebehind and the
 * barking spider. Research notes are in research/cryptids/glawackus.md. It's the only one in the guide with
 * clawed prints or drawn hunched on all fours. It shares its scream, going low and hair with the panther, which
 * is what plenty of people in 1939 said it was.
 */
private val GLAWACKUS = Suspect(
    "glawackus",
    "Glawackus",
    "The terror of Glastonbury in January 1939. People who saw it called it part bear, part panther and part lion, " +
        "and one paper said it looked like a dog but somewhat like a cat. It's dark and shaggy, with a cat's " +
        "face, a hunched back and a long bushy tail, and goes on all fours. It leaves big clawed tracks and gives " +
        "blood-curdling yells at night.",
    traits(PRINTS_CLAWED, CALL_SHRILL, CAM_LOW, SKETCH_HUNCHED, SAMPLE_HAIR),
)

private val CONNECTICUT_SUSPECTS = fieldGuide("CT", listOf(GLAWACKUS), REGIONAL_CREATURES)

/*
 * Delaware: the Selbyville Swamp Monster, with the regional creatures. Research notes are in
 * research/cryptids/selbyville-swamp-monster.md. It shares its heavy prints, upright walk and hair with Bigfoot, which
 * is what most later sightings made of it. Its scream and its stoop are what tell them apart.
 */
private val SELBYVILLE_SWAMP_MONSTER = Suspect(
    "selbyville-swamp-monster",
    "Selbyville Swamp Monster",
    "Heard screaming in the Great Cypress Swamp since at least the 1920s, and followed two hunters out of it. It's " +
        "big, hairy and stooped, and walks on two legs. In 1964 a local man played it for the newspaper in his " +
        "aunt's raccoon coat, a mask and a spiked club. He gave it up that year. Somebody still seems to be wearing the coat.",
    traits(PRINTS_DEEP, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HUNCHED, SAMPLE_HAIR),
)

private val DELAWARE_SUSPECTS = fieldGuide("DE", listOf(SELBYVILLE_SWAMP_MONSTER), REGIONAL_CREATURES)

/*
 * Illinois: the Enfield Monster, with the regional creatures. Research notes are in
 * research/cryptids/enfield-monster.md. Its six-toed prints and its three legs are its own. It shares a scream with the winged ones and the panther, and
 * eyeshine with Dogman and the goblins.
 */
private val ENFIELD_MONSTER = Suspect(
    "enfield-monster",
    "Enfield Monster",
    "It scratched at a front door in Enfield in April 1973. It was gray and four and a half feet tall, with a short " +
        "body, two little arms, two pink eyes as big as flashlights, and three legs. It went off in jumps that " +
        "covered fifty feet in three. It leaves prints like a dog's with six toes, and has been recorded crying out in the night.",
    traits(PRINTS_SIX_TOED, CALL_SHRILL, CAM_GLOW, SKETCH_THREE_LEGS, SAMPLE_NOTHING),
)

private val ILLINOIS_SUSPECTS = fieldGuide("IL", listOf(ENFIELD_MONSTER), REGIONAL_CREATURES)

/*
 * Kansas: Sinkhole Sam, with the regional creatures. Research notes are in research/cryptids/sinkhole-sam.md.
 * Sam is the only one in the guide that splashes, and the only worm. The hoop snake leaves no prints
 * either, and shows as something long and low. No report mentions slime, or anything else left behind.
 */
private val SINKHOLE_SAM = Suspect(
    "sinkhole-sam",
    "Sinkhole Sam",
    "A great fat worm that turned up in a sinkhole pond outside Inman in 1952. It's fifteen feet long or more and as " +
        "big around as a tire, with a long fin, a fluted tail and a wide grin. It never leaves the water, so there " +
        "are no tracks. There's only a splash and a long, low back going by, and it has never left so much as a scale.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_LOW, SKETCH_WORM, SAMPLE_NOTHING),
)

private val KANSAS_SUSPECTS = fieldGuide("KS", listOf(SINKHOLE_SAM), REGIONAL_CREATURES)

/*
 * Minnesota: the Lake Mazaska Serpent, with the regional creatures. Research notes are in
 * research/cryptids/lake-mazaska-serpent.md. It's the only one in the guide with a splash or horns. It
 * shares clawed prints with Dogman, an upright shape on camera with Bigfoot, and scales with the hoop snake.
 */
private val LAKE_MAZASKA_SERPENT = Suspect(
    "lake-mazaska-serpent",
    "Lake Mazaska Serpent",
    "The pride of Shieldsville, in the papers from 1875. Most people saw something thirty feet long go by in the " +
        "water. In 1886 it was said to have got up on its hind feet and walked out into the road, with two straight " +
        "horns, a great many teeth and its tail over its shoulder. A splash, clawed prints up the bank, and bright scales.",
    traits(PRINTS_CLAWED, CALL_SPLASH, CAM_UPRIGHT, SKETCH_HORNED, SAMPLE_SCALE),
)

private val MINNESOTA_SUSPECTS = fieldGuide("MN", listOf(LAKE_MAZASKA_SERPENT), REGIONAL_CREATURES)

/*
 * Missouri: Momo, with the regional creatures. Research notes are in research/cryptids/momo.md. It's the only one
 * in the guide with three toes or drawn as a haystack. It shares an upright shape on camera and hair with Bigfoot,
 * but Bigfoot has five toes, howls, and has a face.
 */
private val MOMO = Suspect(
    "momo",
    "Momo",
    "The Missouri Monster, seen round the river town of Louisiana in July 1972. Seven feet tall and upright, with a " +
        "head like a pumpkin, no neck, and black hair hanging right over its face. It left deep, three-toed prints, " +
        "and a low roar that climbed to a shrill whistle. Above all, people remembered the smell.",
    traits(PRINTS_THREE_TOED, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HAYSTACK, SAMPLE_HAIR),
)

private val MISSOURI_SUSPECTS = fieldGuide("MO", listOf(MOMO), REGIONAL_CREATURES)

/*
 * Mississippi: the Chatawa Monster, with the regional creatures. Research notes are in
 * research/cryptids/chatawa-monster.md. Only its sketch is its own. It shares clawed prints and a scream with the
 * Chupacabra, and an upright shape on camera and hair with Bigfoot.
 */
private val CHATAWA_MONSTER = Suspect(
    "chatawa-monster",
    "Chatawa Monster",
    "An ape that got out of its iron cage when a circus train left the rails in the Tangipahoa River swamps. Seven " +
        "feet tall, upright and shaggy, with arms that hang down lower than a man's. It screams at night, and has " +
        "been blamed for clawed trees, missing chickens and hair on the fence.",
    traits(PRINTS_CLAWED, CALL_SHRILL, CAM_UPRIGHT, SKETCH_LONG_ARMS, SAMPLE_HAIR),
)

private val MISSISSIPPI_SUSPECTS = fieldGuide("MS", listOf(CHATAWA_MONSTER), REGIONAL_CREATURES)

/*
 * North Carolina: the Boojum, with the regional creatures. Research notes are in research/cryptids/boojum.md. Its
 * prints, call and shape on camera are Bigfoot's too. The stones and the jug are what tell them apart.
 */
private val BOOJUM = Suspect(
    "boojum",
    "Boojum",
    "Not quite a man and not quite an animal, from the Balsam Mountains. Eight feet tall and covered in shaggy gray " +
        "hair, but with a sad, human face. It digs up rubies and emeralds, and hides them in old liquor jugs. Hikers " +
        "hear it moaning deep in the woods, or calling across the hills like an owl with something wrong.",
    traits(PRINTS_DEEP, CALL_HOWL, CAM_UPRIGHT, SKETCH_JUG, SAMPLE_GEM),
)

private val NORTH_CAROLINA_SUSPECTS = fieldGuide("NC", listOf(BOOJUM), REGIONAL_CREATURES)

/*
 * North Dakota: the Devils Lake Monster, with the regional creatures. Research notes are in
 * research/cryptids/devils-lake-monster.md. It's the one in the newspapers. The lake is sacred to the Dakota, and their
 * own tradition about it stays out of the game.
 */
private val DEVILS_LAKE_MONSTER = Suspect(
    "devils-lake-monster",
    "Devils Lake Monster",
    "A sea serpent a very long way from any sea. The papers of 1894 gave it an alligator's jaws set with horny " +
        "growths, glaring red eyes, slimy green scales and ragged fins along its sides. It lashes the water to foam, " +
        "leaves a shining wake, and has never been known to come ashore. It turns up in summer, when the hotels are " +
        "open.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_LOW, SKETCH_JAWS, SAMPLE_SCALE),
)

private val NORTH_DAKOTA_SUSPECTS = fieldGuide("ND", listOf(DEVILS_LAKE_MONSTER), REGIONAL_CREATURES)

/*
 * New Hampshire: the Derry Fairy, with the regional creatures. Research notes are in research/cryptids/derry-fairy.md.
 * Its toeless prints and its ears are its own. It shares its scream with the black panther, and leaving nothing behind
 * with the Hidebehind.
 */
private val DERRY_FAIRY = Suspect(
    "derry-fairy",
    "Derry Fairy",
    "Met by a man cutting Christmas trees in the woods of Derry, in December 1956. Two feet tall and bright green, " +
        "with skin as wrinkled as an elephant's, a big domed head and ears that hang down like a basset hound's. It " +
        "stands upright on stumpy legs with no toes. It stared at him for twenty minutes. When he tried to grab it, " +
        "it screamed.",
    traits(PRINTS_TOELESS, CALL_SHRILL, CAM_UPRIGHT, SKETCH_EARS, SAMPLE_NOTHING),
)

private val NEW_HAMPSHIRE_SUSPECTS = fieldGuide("NH", listOf(DERRY_FAIRY), REGIONAL_CREATURES)

/*
 * Oklahoma: the El Reno Chicken Man, with the creatures that range over the state. Research notes are in
 * research/cryptids/el-reno-chicken-man.md. It's the only one that leaves handprints. People hear the name and look for
 * a giant chicken, so its feather is there to be misread: it's the hen's.
 */
private val EL_RENO_CHICKEN_MAN = Suspect(
    "el-reno-chicken-man",
    "El Reno Chicken Man",
    "In December 1970 something tore the door off a chicken coop near El Reno and left with several hens. On the " +
        "door was a handprint, seven inches by five, with a crooked thumb. The zoo called it a primate's, and " +
        "thought it went on all fours. Not a chicken, then, but after one. Nobody saw it or heard it, and any " +
        "feathers are its dinner's.",
    traits(PRINTS_HAND, CALL_NONE, CAM_LOW, SKETCH_HUNCHED, SAMPLE_FEATHER),
)

private val OKLAHOMA_SUSPECTS = fieldGuide("OK", listOf(EL_RENO_CHICKEN_MAN), REGIONAL_CREATURES)

/*
 * South Dakota: the Lake Kampeska Monster, with the creatures that range over the state. Research notes are in
 * research/cryptids/lake-kampeska-monster.md. It's the only one that laughs.
 */
private val LAKE_KAMPESKA_MONSTER = Suspect(
    "lake-kampeska-monster",
    "Lake Kampeska Monster",
    "Reported from the lake at Watertown in 1886 by men building a steamer, and then by four businessmen. In 1888 it " +
        "broke up a picnic. A scaly thing like a lizard, with a crested head as big as a yearling calf and a fluked " +
        "tail. It opened its jaws and let out a most unearthly laugh. It keeps to the water, and sheds a scale now " +
        "and then.",
    traits(PRINTS_NONE, CALL_LAUGH, CAM_LOW, SKETCH_HUMPS, SAMPLE_SCALE),
)

private val SOUTH_DAKOTA_SUSPECTS = fieldGuide("SD", listOf(LAKE_KAMPESKA_MONSTER), REGIONAL_CREATURES)

/*
 * Virginia: the Devil Monkey, with the creatures that range over the state. Research notes are in
 * research/cryptids/devil-monkey.md. It's the only one with long-footed prints. The black panther has its scream, its
 * low shape and its hair, so those three clues can't tell them apart.
 */
private val DEVIL_MONKEY = Suspect(
    "devil-monkey",
    "Devil Monkey",
    "Reported from the mountains around Saltville since 1959. Shaggy and taffy-colored, with a white blaze down its " +
        "throat and belly, a long muzzle and small pointed ears. It goes on all fours, head low, on great hind legs " +
        "with long clawed feet like a kangaroo's. It has a terrible scream and a worse temper, and leaves hair on " +
        "whatever it's been fighting with.",
    traits(PRINTS_LONG_FOOTED, CALL_SHRILL, CAM_LOW, SKETCH_HUNCHED, SAMPLE_HAIR),
)

private val VIRGINIA_SUSPECTS = fieldGuide("VA", listOf(DEVIL_MONKEY), REGIONAL_CREATURES)

/* Ohio: the Loveland Frog, with Bigfoot, the Thunderbird, South Bay Bessie, Dogman, the black panther and the hoop snake. */
private val LOVELAND_FROG = Suspect(
    "loveland-frog",
    "Loveland Frog",
    "Seen by the Little Miami River at Loveland in 1955, and twice by police on Riverside Drive in " +
        "1972. Three or four feet tall and standing upright, with a wide, flat frog's head, leathery " +
        "skin and webbed feet. It went over the guardrail and into the river. Faint webbed tracks, " +
        "a splash, and a slick of slime on the bank.",
    traits(PRINTS_SHALLOW, CALL_SPLASH, CAM_UPRIGHT, SKETCH_FROG, SAMPLE_SLIME),
)

private val OHIO_SUSPECTS = fieldGuide("OH", listOf(LOVELAND_FROG), REGIONAL_CREATURES)

/* Kentucky: the Hopkinsville Goblins, with Bigfoot, the Goatman, the black panther, the hoop snake and the Hidebehind. */
private val HOPKINSVILLE_GOBLIN = Suspect(
    "hopkinsville-goblin",
    "Hopkinsville Goblins",
    "Little silver figures that came up to a farmhouse near Kelly, outside Hopkinsville, all through " +
        "the night of August 21, 1955. About three feet tall, with big round heads, huge pointed " +
        "ears, glowing yellow eyes and long arms ending in claws. They seemed to float more than " +
        "walk, left barely a mark, never made a sound, and left nothing behind.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_GLOW, SKETCH_MAN, SAMPLE_NOTHING),
)

private val KENTUCKY_SUSPECTS = fieldGuide("KY", listOf(HOPKINSVILLE_GOBLIN), REGIONAL_CREATURES)

/*
 * Massachusetts: the Pukwudgie and the Dover Demon, with Bigfoot, the Atlantic sea serpent, the black
 * panther and the Hidebehind. Research notes and sources are in research/cryptids/. The
 * Pukwudgie is the only one that glows on camera or leaves a quill. The Dover Demon is the only one
 * drawn with a melon of a head. It shares shallow prints and silence with the Pukwudgie, and silence
 * and leaving nothing with the Hidebehind, and glows on camera like the Pukwudgie, so a hand of
 * clues can leave either of them standing with it. Its sketch, a melon of a head, is its own.
 */
private val PUKWUDGIE = Suspect(
    "pukwudgie",
    "Pukwudgie",
    "The little people of southeastern Massachusetts, told of around Hockomock Swamp and the " +
        "Freetown-Fall River State Forest. Two or three feet tall and grey, with a big nose, big ears " +
        "and long fingers, and seen from behind, more like a porcupine than a man. They lead walkers " +
        "astray with lights in the woods, and come and go without a sound. Small, light prints, and " +
        "now and then a long grey quill.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_GLOW, SKETCH_MAN, SAMPLE_QUILL),
)

private val DOVER_DEMON = Suspect(
    "dover-demon",
    "Dover Demon",
    "Seen by four teenagers in Dover, Massachusetts, over two nights in April 1977, and never again " +
        "since. About four feet tall and thin as a stick, hairless, with rough, peach-coloured skin. " +
        "Its head is as big as its body and shaped like a melon, with no nose, mouth or ears, only two " +
        "big round eyes that glowed orange. Long, thin fingers and toes. It made no sound, and left " +
        "only the lightest of prints and nothing else behind.",
    traits(PRINTS_SHALLOW, CALL_NONE, CAM_GLOW, SKETCH_MELON, SAMPLE_NOTHING),
)

private val MASSACHUSETTS_SUSPECTS = fieldGuide("MA", listOf(PUKWUDGIE, DOVER_DEMON), REGIONAL_CREATURES)

/*
 * Maine: the Specter Moose, with Bigfoot, the Atlantic sea serpent, the black panther and the
 * Hidebehind. Research notes are in research/cryptids/specter-moose.md. It's the only one in the guide
 * that leaves hoofprints, glows on camera or is drawn with antlers. It shares silence with the
 * Hidebehind, and leaving hair with Bigfoot and the panther.
 */
private val SPECTER_MOOSE = Suspect(
    "specter-moose",
    "Specter Moose",
    "The ghost of Lobster Lake, in Maine's North Woods, reported by guides and lumbermen since 1891 " +
        "and in the national papers by 1899. A bull moose far bigger than any living one, grey-white " +
        "from nose to hoof, with a rack said to span ten feet. Hunters swear their bullets went straight " +
        "through it. It walks without a sound and seems to give off a light of its own. Huge split " +
        "hoofprints, and long pale hair left on the spruce.",
    traits(PRINTS_HOOVES, CALL_NONE, CAM_GLOW, SKETCH_HORNED_BEAST, SAMPLE_HAIR),
)

private val MAINE_SUSPECTS = fieldGuide("ME", listOf(SPECTER_MOOSE), REGIONAL_CREATURES)

/*
 * Vermont: the Northfield Pigman, with Bigfoot, Champ, the black panther, the Hidebehind and the barking
 * spider. Research notes are in research/cryptids/northfield-pigman.md. It's the only one in the guide that leaves
 * hoofprints or is drawn with a pig's head. It shares an upright shape with Bigfoot, a scream with the
 * panther, and leaving hair with both. Only its sketch would tell it from the Goatman, so they must never share a state.
 */
private val NORTHFIELD_PIGMAN = Suspect(
    "northfield-pigman",
    "Northfield Pigman",
    "Half man and half pig, seen round Northfield since 1971: behind the high school, in a farmer's trash, and " +
        "in the headlights on the road by the Devil's Washbowl. As tall as a man and covered in thin white " +
        "hair, with a pig's face and long claws on its hands. It walks upright on cloven feet, screeches in the " +
        "dark, and leaves coarse hair behind it.",
    traits(PRINTS_HOOVES, CALL_SHRILL, CAM_UPRIGHT, SKETCH_PIG, SAMPLE_HAIR),
)

private val VERMONT_SUSPECTS = fieldGuide("VT", listOf(NORTHFIELD_PIGMAN), REGIONAL_CREATURES)

/*
 * Louisiana: the Rougarou, with Bigfoot, the Chupacabra, the black panther and the hoop snake.
 * Research notes are in research/cryptids/rougarou.md. It's the only one in the guide that leaves
 * dog prints, glows on camera or is drawn with a dog's head. It shares a howl with Bigfoot, and
 * leaving hair with Bigfoot and the panther. Its traits are close to Dogman's and the Dwayyo's, so
 * it must never share a state with either.
 */
private val ROUGAROU = Suspect(
    "rougarou",
    "Rougarou",
    "The werewolf of south Louisiana, told of on the bayous and in the cane fields since French and " +
        "Acadian settlers brought the loup-garou with them. A big, heavy-shouldered man with a wolf's " +
        "head and eyes that shine red, and parents along the bayous still warn children in after dark " +
        "with it. Big dog prints, a howl that carries over the water, and coarse, dark hair.",
    traits(PRINTS_CANINE, CALL_HOWL, CAM_GLOW, SKETCH_DOG, SAMPLE_HAIR),
)

private val LOUISIANA_SUSPECTS = fieldGuide("LA", listOf(ROUGAROU), REGIONAL_CREATURES)

/*
 * Georgia: the Altamaha-ha, with Bigfoot, the Chupacabra, the black panther, the hoop snake and the
 * barking spider. Research notes are in research/cryptids/altamaha-ha.md. It's a river serpent of the
 * same kind as Montana's Flathead monster, so it shares that art. It's the only one in the guide that
 * splashes, shows as a shadow, is drawn in humps or leaves slime. Its closest are the hoop snake and
 * the barking spider, which also leave no tracks, and it differs from each on the other four.
 */
private val ALTAMAHA_HA = Suspect(
    "altamaha-ha",
    "Altamaha-ha",
    "The river serpent of the Altamaha's mouth and the marshes around Darien, on the Georgia coast. A " +
        "schooner captain told a Darien paper about a serpent in the sounds in 1830, and shrimpers and " +
        "fishermen have seen it since, most of all from the late 1960s on. Long and eel-like, in humps, " +
        "with a head like a porpoise's and two front flippers. It keeps to the water, so it leaves no " +
        "tracks, only a heavy splash, a dark shape under the surface and slime on the hulls.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_SHADOW, SKETCH_HUMPS, SAMPLE_SLIME),
)

private val GEORGIA_SUSPECTS = fieldGuide("GA", listOf(ALTAMAHA_HA), REGIONAL_CREATURES)

/*
 * Arkansas: the White River Monster, with Bigfoot, the Chupacabra, the black panther, the hoop snake
 * and the barking spider. Research notes are in research/cryptids/white-river-monster.md. A river
 * monster in humps, with its own rig for the 1971 horn and spiny ridge. Its prints are clawed like the
 * Chupacabra's, its bellow is a howl like Bigfoot's (and Two-Toed Tom's), and it sheds scales like the
 * hoop snake, but it differs from each of them on the other four. It's the only one in the guide drawn
 * in humps.
 */
private val WHITE_RIVER_MONSTER = Suspect(
    "white-river-monster",
    "White River Monster",
    "The monster of the White River near Newport, reported since 1915. In 1937 a planter saw a grey " +
        "thing \"as wide as a car and three cars long\" surface in an eddy, and crowds lined the bank. " +
        "In 1971 it was back, some said with a horn on its forehead and a spiny ridge down its back. It " +
        "comes ashore on the sandbars, leaving big three-toed, clawed prints, shows as a great grey shadow " +
        "under the water, bellows like a cow and a horse at once, and sheds flakes of crusty grey hide.",
    traits(PRINTS_CLAWED, CALL_HOWL, CAM_SHADOW, SKETCH_HUMPS, SAMPLE_SCALE),
)

private val ARKANSAS_SUSPECTS = fieldGuide("AR", listOf(WHITE_RIVER_MONSTER), REGIONAL_CREATURES)

/*
 * Rhode Island: the Carbuncle, with Bigfoot, the black panther, the Hidebehind, the Atlantic sea
 * serpent and the barking spider. Research notes are in research/cryptids/carbuncle.md. It's the only
 * one in the guide that glows on camera. It's drawn in humps like the sea serpent but is silent and
 * sheds scales where the serpent splashes and leaves slime, and it's silent and leaves no tracks like
 * the Hidebehind but glows, is drawn and sheds scales. Each pair still differs on three.
 */
private val CARBUNCLE = Suspect(
    "carbuncle",
    "Carbuncle",
    "A great serpent of the wild country round Coventry, near the Connecticut line, with a red gem in " +
        "the middle of its forehead that shines bright enough to light the dark woods. Told since at least " +
        "the 1890s, and Carbuncle Hill and Carbuncle Pond are named for it. It slides rather than walks, so " +
        "it leaves no tracks, it makes no sound, and it sheds its scales. A camera catches only the glow of " +
        "the stone.",
    traits(PRINTS_NONE, CALL_NONE, CAM_GLOW, SKETCH_HUMPS, SAMPLE_SCALE),
)

private val RHODE_ISLAND_SUSPECTS = fieldGuide("RI", listOf(CARBUNCLE), REGIONAL_CREATURES)

/*
 * Iowa: the Van Meter Visitor and the Flying Serpent, with Bigfoot, the thunderbird, the black panther,
 * the hoop snake and the barking spider. Research notes are in research/cryptids/van-meter-visitor.md and
 * research/cryptids/flying-serpent.md. The Van Meter Visitor is the only cryptid in
 * the guide that leaves a bird's prints, glows on camera, is drawn with wings or leaves nothing behind,
 * and it shares having no call with the hoop snake and the Flying Serpent. With false reports on, the sandhill crane shares its
 * prints and its wings, and the other three clues tell them apart. The 1903 papers give no call, only a
 * noise down a mine, so it has none here.
 */
private val VAN_METER_VISITOR = Suspect(
    "van-meter-visitor",
    "Van Meter Visitor",
    "Van Meter, west of Des Moines, had a visitor over a few nights in the autumn of 1903: half human " +
        "and half animal, the papers said, with great wings like a bat's, a huge beak and a blunt horn on " +
        "its forehead that shone a dazzling light. Gunfire did nothing to it. It left three-toed tracks " +
        "and a stupefying smell, but nothing you could pick up, and nobody reported a cry.",
    traits(PRINTS_BIRD, CALL_NONE, CAM_GLOW, SKETCH_WINGED, SAMPLE_NOTHING),
)

/*
 * Iowa and Nebraska: the Flying Serpent. It leaves no prints, a scale and no sound, as the hoop snake does
 * in both states, so only the trail cam and the sketch tell those two apart. It shares the shadow with the
 * thunderbird, which has a call, prints and feathers. No report gives it a sound, so it has none here.
 */
private val FLYING_SERPENT = Suspect(
    "flying-serpent",
    "Flying Serpent",
    "A great snake that swims through the air with no wings at all. Near Bedford, Iowa, in the summer of " +
        "1887, a man watched what he took for a buzzard come down as a writhing serpent, as much as a " +
        "foot wide, with glistening scales, bulging eyes and a forked tongue. Nebraska has a story of " +
        "one hanging over a Missouri River steamboat. It leaves no tracks, makes no sound, and shows as " +
        "a shadow going over. Now and then it drops a scale.",
    traits(PRINTS_NONE, CALL_NONE, CAM_SHADOW, SKETCH_SERPENT, SAMPLE_SCALE),
)

private val IOWA_SUSPECTS = fieldGuide("IA", listOf(VAN_METER_VISITOR, FLYING_SERPENT), REGIONAL_CREATURES)

private val NEBRASKA_SUSPECTS = fieldGuide("NE", listOf(FLYING_SERPENT), REGIONAL_CREATURES)

/*
 * Utah: the Stansbury Island Monster, with Bigfoot, the Jackalope, the Bear Lake Monster, the Tommyknocker
 * and the barking spider. Research notes are in research/cryptids/stansbury-island-monster.md. It shares its
 * glow on camera with the Tommyknocker, and the other four clues are its own. With false reports on, the
 * sandhill crane shares its wings, and the black bear is as quiet. The 1903 report gives no cry, only the sound
 * of its wings, so it has no call here.
 */
private val STANSBURY_MONSTER = Suspect(
    "stansbury-island-monster",
    "Stansbury Island Monster",
    "\"A combination of fish, alligator and bat\", as a newspaper put it in 1903, after two hunters said " +
        "they had watched it for three days on an island in the Great Salt Lake. It has an alligator's " +
        "head with glowing eyes and teeth like a saw, huge bat's wings and a short fish's tail, and it's " +
        "as happy in the air as under the water. Diving has crusted it with salt, so it glitters like a " +
        "rainbow and sheds flakes of it. Clawed tracks, and nobody has told of it making a call.",
    traits(PRINTS_CLAWED, CALL_NONE, CAM_GLOW, SKETCH_WINGED, SAMPLE_SALT),
)

private val UTAH_SUSPECTS = fieldGuide("UT", listOf(STANSBURY_MONSTER), REGIONAL_CREATURES)

/*
 * Florida: the Skunk Ape, Two-Toed Tom, Pinky and the giant penguin, with the Chupacabra, the black
 * panther, the hoop snake and the barking spider. Bigfoot is reported there too (see WIDE_BIGFOOT
 * in RegionalCases.kt). The Skunk Ape isn't Bigfoot, and its call and sketch tell the two apart.
 *   - Footprints: deep (Skunk Ape), clawed (Tom, Chupacabra), bird (penguin), padded (panther),
 *     none (Pinky, hoop snake, spider)
 *   - Field recording: a scream (Skunk Ape, Chupacabra, panther), a bellow (Tom), a splash (Pinky,
 *     penguin), a bark (spider), nothing (hoop snake)
 *   - Trail cam: upright (Skunk Ape, penguin), low (the rest)
 *   - Witness sketch: hunched (Skunk Ape, Chupacabra), a lizard (Tom), humps (Pinky), a penguin,
 *     a cat, a hoop, a spider
 *   - Sample: hair (Skunk Ape, panther), a scale (Tom, hoop snake), slime (Pinky), a feather
 *     (penguin), silk (spider), nothing (Chupacabra)
 */
private val SKUNK_APE = Suspect(
    "skunk-ape",
    "Skunk Ape",
    "Florida's swamp ape, reported from the Everglades to the Panhandle, and most of all around " +
        "Dade County in the 1970s. It isn't much like Bigfoot: shorter and stooped, with a high, " +
        "domed head and arms that hang nearly to the ground, under shaggy reddish hair that hangs " +
        "off it in ropes, more orangutan than man. Deep prints, a scream in the night, and a stink " +
        "like a skunk rolled in rotten eggs.",
    traits(PRINTS_DEEP, CALL_SHRILL, CAM_UPRIGHT, SKETCH_HUNCHED, SAMPLE_HAIR),
)

private val TWO_TOED_TOM = Suspect(
    "two-toed-tom",
    "Two-Toed Tom",
    "A giant alligator of the Florida–Alabama line, told of since at least the 1920s: fourteen feet " +
        "long or more, with only two toes left on one front foot after a steel trap took the rest. " +
        "It's said to have taken mules and cows, and to have shrugged off bullets and dynamite. " +
        "Clawed prints either side of a tail drag, a bellow that shakes the water, and scales as big " +
        "as a hand.",
    traits(PRINTS_CLAWED, CALL_HOWL, CAM_LOW, SKETCH_LIZARD, SAMPLE_SCALE),
)

private val PINKY = Suspect(
    "pinky",
    "Pinky",
    "The St. Johns River monster. In May 1975 five people fishing near Jacksonville saw something " +
        "rear up out of the river: a long neck, a head as big as a man's, and skin as pink as a " +
        "boiled shrimp. Others have told of something huge in the river around Astor since 1953. It " +
        "never comes ashore, so it leaves no tracks, only a heavy splash and a slick on the water.",
    traits(PRINTS_NONE, CALL_SPLASH, CAM_LOW, SKETCH_HUMPS, SAMPLE_SLIME),
)

private val GIANT_PENGUIN = Suspect(
    "giant-penguin",
    "Giant Penguin",
    "Clearwater's \"Three Toes\". In February 1948 huge three-toed prints, fourteen inches long, " +
        "came up out of the Gulf onto Clearwater Beach and went back in, and they kept turning up on " +
        "beaches and riverbanks for ten years. The naturalist Ivan Sanderson decided they were a " +
        "penguin's, fifteen feet tall. Upright and waddling, silent apart from the splash as it goes " +
        "back in, and it sheds a stiff feather now and then.",
    traits(PRINTS_BIRD, CALL_SPLASH, CAM_UPRIGHT, SKETCH_PENGUIN, SAMPLE_FEATHER),
)

private val FLORIDA_SUSPECTS =
    fieldGuide("FL", listOf(SKUNK_APE, TWO_TOED_TOM, PINKY, GIANT_PENGUIN), REGIONAL_CREATURES)

val ON_THE_BRIDGE = CaseDefinition(
    id = "on-the-bridge",
    state = "WV",
    scene = Scene.RIVER_TOWN,
    headlines = listOf(
        "Something on the Bridge",
        "Late-Night Drivers Report Figure Over River",
        "Night Shift Won't Take the Bridge Road",
        "Couple Turns Car Around Mid-Span",
        "Who's Up on the Girders?",
    ),
    teasers = listOf(
        "Two drivers saw the same thing on the same bridge, an hour apart.",
        "A couple on their way home say something stood up in their headlights.",
        "It was taller than a man, they say, and it didn't move like one.",
        "A nurse coming off the night shift now drives the long way around.",
        "Nobody on the bridge, then somebody, then nobody again.",
    ),
    lead = "Two drivers called it in last night, an hour apart. Both say something was standing on " +
        "the old bridge over the river, taller than a man, and that when their headlights hit it, " +
        "it rose straight up into the dark.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Grit and dust along the walkway where it stood, and not one print in it. Whatever was " +
                "here didn't walk away.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Audio from the second car's dashcam. Tires on the bridge deck, then a high, squealing " +
                "screech from somewhere overhead, like a fan belt slipping.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the riverbank caught two red points of light high on the bridge, a hand's " +
                "width apart, shining back at the infrared flash.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The first driver's drawing: man-shaped, with no neck, its head sunk between its " +
                "shoulders, and great wings folded behind it.",
            Witness(WitnessFigure.FARMER, "The first driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The railings swabbed, the walkway swept. No hair, no feathers, no blood. Nothing that " +
                "came from an animal at all.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = MOTHMAN.id,
    solvedNote = "Red eyes, great wings and a bridge over the river. Point Pleasant knows this story.",
)

/**
 * Each state's field guide, by its two-letter code: the states with their own creatures, and any
 * that only regional creatures reach.
 */
val FIELD_GUIDES: Map<String, List<Suspect>> = allFieldGuides(
    mapOf(
        "MT" to MONTANA_SUSPECTS,
        "WA" to WASHINGTON_SUSPECTS,
        "CA" to CALIFORNIA_SUSPECTS,
        "WY" to WYOMING_SUSPECTS,
        "TX" to TEXAS_SUSPECTS,
        "AZ" to ARIZONA_SUSPECTS,
        "WV" to WEST_VIRGINIA_SUSPECTS,
        "MD" to MARYLAND_SUSPECTS,
        "SC" to SOUTH_CAROLINA_SUSPECTS,
        "PA" to PENNSYLVANIA_SUSPECTS,
        "OH" to OHIO_SUSPECTS,
        "KY" to KENTUCKY_SUSPECTS,
        "MA" to MASSACHUSETTS_SUSPECTS,
        "ME" to MAINE_SUSPECTS,
        "VT" to VERMONT_SUSPECTS,
        "LA" to LOUISIANA_SUSPECTS,
        "GA" to GEORGIA_SUSPECTS,
        "AR" to ARKANSAS_SUSPECTS,
        "RI" to RHODE_ISLAND_SUSPECTS,
        "WI" to WISCONSIN_SUSPECTS,
        "IN" to INDIANA_SUSPECTS,
        "TN" to TENNESSEE_SUSPECTS,
        "AL" to ALABAMA_SUSPECTS,
        "CO" to COLORADO_SUSPECTS,
        "CT" to CONNECTICUT_SUSPECTS,
        "DE" to DELAWARE_SUSPECTS,
        "IL" to ILLINOIS_SUSPECTS,
        "KS" to KANSAS_SUSPECTS,
        "MN" to MINNESOTA_SUSPECTS,
        "MO" to MISSOURI_SUSPECTS,
        "MS" to MISSISSIPPI_SUSPECTS,
        "NC" to NORTH_CAROLINA_SUSPECTS,
        "ND" to NORTH_DAKOTA_SUSPECTS,
        "NH" to NEW_HAMPSHIRE_SUSPECTS,
        "OK" to OKLAHOMA_SUSPECTS,
        "SD" to SOUTH_DAKOTA_SUSPECTS,
        "VA" to VIRGINIA_SUSPECTS,
        "IA" to IOWA_SUSPECTS,
        "NE" to NEBRASKA_SUSPECTS,
        "UT" to UTAH_SUSPECTS,
        "FL" to FLORIDA_SUSPECTS,
        "NJ" to NEW_JERSEY_SUSPECTS,
        "AK" to ALASKA_SUSPECTS,
        "HI" to HAWAII_SUSPECTS,
    ),
    REGIONAL_CREATURES,
)

/** Stories that run in every state their creature ranges over. Their words name no place. */
private val BLED_DRY = RegionalStory(
    id = "bled-dry",
    creature = CHUPACABRA,
    scene = Scene.PASTURE,
    headlines = listOf(
        "Bled Dry",
        "Goats Found Dead in the Pen",
        "Two Small Wounds, No Blood",
        "Rancher Loses Half Her Herd Overnight",
        "What Got Into the Goat Pen?",
    ),
    teasers = listOf(
        "Six goats dead overnight, each with two small wounds in the neck.",
        "The dogs barked once and then hid under the porch.",
        "No tracks to the fence, and hardly a drop of blood.",
        "Her neighbor says the same thing happened to his chickens.",
        "Something came in over the fence and left the same way.",
    ),
    lead = "A rancher went out to the goat pen this morning and found six of her goats dead, each with " +
        "two small, neat wounds in the neck and hardly any blood. The dogs barked once in the night, she " +
        "says, then went quiet and hid under the porch.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Prints in the dust around the pen like a dog's, but with long claws dug in deep at the front " +
                "of every toe.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A baby monitor in the barn caught the goats crying out, then a high, rasping screech, and then " +
                "nothing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the pen caught something low to the ground going under the bottom rail, grey and " +
                "bare.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her neighbor saw it in his headlights and drew it: hunched, high at the shoulders, its head " +
                "held low.",
            Witness(WitnessFigure.FARMER, "The rancher's neighbor"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The pen swept and the fence swabbed. No hair, no blood trail, nothing. Even the goats have " +
                "hardly bled.",
        ),
    ),
    solvedNote = "Two neat punctures and an empty pen. " +
        "The goat-sucker came up from Puerto Rico in 1995 and never went home.",
)

private val WINGS_OVER_THE_WASH = RegionalStory(
    id = "wings-over-the-wash",
    creature = WINGED_MONSTER,
    scene = Scene.RIDGE,
    headlines = listOf(
        "Wings Over the Wash",
        "Hiker Ducks as Shadow Passes",
        "Too Big for a Buzzard",
        "Something Glided Off the Cliffs",
        "No Feathers, Says Witness",
    ),
    teasers = listOf(
        "A hiker swears something the size of a small plane glided off the cliffs.",
        "It had no feathers, he says. The wings were skin.",
        "Its shadow went right over him, and he hit the dirt.",
        "It shrieked once and was gone over the ridge.",
        "He's seen condors. This wasn't a condor.",
    ),
    lead = "A hiker up on the ridge this morning says two things glided off the cliffs above the wash, " +
        "wider than a small plane, and one of them passed right over him. No feathers, he says. The wings " +
        "were skin, like a bat's.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The ledge it took off from is soft with sand and droppings, and there isn't a single track. " +
                "Nothing walked here.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His video has sound: wind, his own breathing, then a long, piercing shriek from overhead.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera by a stock tank caught nothing solid, only a huge shadow sweeping across the ground.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: great wings stretched out wide, and a long narrow head out in front.",
            Witness(WitnessFigure.HIKER, "The hiker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Not a feather. A single hard, grey scale on the ledge where they took off, the size of a " +
                "thumbnail.",
        ),
    ),
    solvedNote = "Leathery wings, a shriek and a shed scale. " +
        "Tombstone wrote one up in 1890, and the reports never stopped.",
)

private val UP_ON_THE_RIM = RegionalStory(
    id = "up-on-the-rim",
    creature = MOGOLLON_MONSTER,
    scene = Scene.TIMBER,
    headlines = listOf(
        "Up on the Rim",
        "Scout Troop Cuts Campout Short",
        "Rocks Came Out of the Dark",
        "Leaders Smell Something Awful",
        "Whistles in the Pines",
    ),
    teasers = listOf(
        "A scout troop packed up at midnight after rocks came out of the trees.",
        "Something whistled back at the scouts. Then it screamed.",
        "The leaders say the smell came first.",
        "Thirty kids, four adults, and nobody slept.",
        "The rocks were thrown, not rolled, says one leader.",
    ),
    lead = "A scout troop camped up on the rim packed up at midnight. First came a smell like something " +
        "dead, the leaders say, then whistles from the pines, then rocks thrown into camp from the dark. " +
        "Then a scream.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, five-toed prints at the edge of the camp, far bigger than any adult's boot, and pressed " +
                "in hard.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A scout's phone caught the whistles, then a long, rising howl from up the slope that the " +
                "whole troop went silent for.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the trail caught a figure standing upright between the pines, a head taller than " +
                "the lowest branches.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A leader drew it the next morning: man-shaped and enormous, with long arms and no neck to " +
                "speak of.",
            Witness(WitnessFigure.HIKER, "One of the troop leaders"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, dark, coarse hairs on the bark of a ponderosa, higher than anyone in the troop can reach.",
        ),
    ),
    solvedNote = "Whistles, a smell and rocks out of the dark. " +
        "Every scout who's camped on the Rim has heard about this one.",
)

private val THE_RABBIT_HUTCHES = RegionalStory(
    id = "the-rabbit-hutches",
    creature = CHUPACABRA,
    scene = Scene.PASTURE,
    headlines = listOf(
        "4-H Rabbits Found Drained in Their Hutches",
        "Girl's Show Rabbits Killed Days Before the Fair",
        "Hutch Latch Untouched, Rabbits Dead",
        "Neighbor's Headlights Catch Something Bare and Grey",
        "\"It Went Over the Fence Like a Dog\"",
    ),
    teasers = listOf(
        "A girl's show rabbits were found dead, each with two neat holes in the neck.",
        "The fair is on Saturday. She has nothing left to show.",
        "The hutches were still latched. Whatever did it reached in through the wire.",
        "A neighbor's headlights caught something grey and hairless going over the fence.",
        "There's hardly a drop of blood in the hutches.",
    ),
    lead = "A girl raising rabbits for the county fair went out to feed them this morning and found eight of " +
        "them dead in their hutches, each with two neat punctures in the neck and almost no blood. The hutches " +
        "were still latched. A neighbor driving home late saw something grey and hairless go over the fence.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dirt below the hutches: prints like a dog's, with long, sharp claws dug in at every toe.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The family's barn camera has sound: rabbits thumping, then a high, rasping screech, then quiet.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the hutches caught something low and grey, bare of hair, pressed against the wire.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The neighbor's drawing: hunched on four legs, high at the shoulders, with spines down its back.",
            Witness(WitnessFigure.WOMAN, "The neighbor"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The wire and the ground swept and swabbed. No hair, no blood trail. Nothing left behind at all.",
        ),
    ),
    solvedNote = "Clawed prints, a screech and two neat holes. " +
        "The goat-sucker isn't fussy about what it drains.",
)

private val THE_TOWER_CLIMBER = RegionalStory(
    id = "the-tower-climber",
    creature = WINGED_MONSTER,
    scene = Scene.RIDGE,
    headlines = listOf(
        "Tower Climber Says Something Circled Him",
        "Five Hundred Feet Up, and Not Alone",
        "\"It Had Wings Like a Bat's, Only Bigger Than a Plane's\"",
        "Radio Tower Repair Postponed",
        "Shriek Heard Over the Mesa",
    ),
    teasers = listOf(
        "A radio tower climber says something with leathery wings circled him three times.",
        "No feathers, he says. The wings were skin stretched over long bones.",
        "Its shadow went over his crew on the ground like a cloud.",
        "He clipped in and stayed put until it was gone.",
        "It shrieked once, and the ground crew heard it half a mile off.",
    ),
    lead = "A climber repairing a radio tower on the mesa says something circled him three times at five " +
        "hundred feet: wider than a small plane, with no feathers, its wings smooth skin like a bat's. He " +
        "clipped himself to the tower and waited. His ground crew saw its shadow cross the whole site.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The ground under the tower and the ledge it seemed to come from, searched. Not a single track.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His helmet radio: wind, the climber breathing hard, then a long, piercing shriek close by.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A security camera at the tower gate caught nothing solid, only a vast shadow crossing the yard.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: huge wings spread wide, and a long, narrow head stretched out in front.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A hard grey scale wedged in a tower bolt at the height where it passed closest.",
        ),
    ),
    solvedNote = "Bat's wings, a shriek and a scale in the bolt. " +
        "The winged monster has been circling the desert since 1890.",
)

private val ELK_CAMP = RegionalStory(
    id = "elk-camp",
    creature = MOGOLLON_MONSTER,
    scene = Scene.TIMBER,
    headlines = listOf(
        "Elk Hunters Pelted With Rocks After Dark",
        "Whistling Circled the Elk Camp All Night",
        "Hunters Break Camp a Day Early",
        "\"The Smell Hit First, Then the Rocks\"",
        "Elk Tag Unfilled, and Nobody Cares",
    ),
    teasers = listOf(
        "Elk hunters say rocks landed in camp from the dark, one after another.",
        "Something whistled from the pines, and moved round them as it did.",
        "A stink like something dead came through the camp before the rocks did.",
        "They left a day early with their tags unfilled.",
        "One hunter put his spotlight on it. He wishes he hadn't.",
    ),
    lead = "Elk hunters camped in the pines say a smell like something dead rolled through their camp after " +
        "dark, then whistles started up in the trees, circling them. Then rocks came flying into camp. One of " +
        "them put a spotlight on the tree line and saw something standing upright, far taller than a man.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, five-toed prints along the tree line, much longer than any of their boots, pressed in hard.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A hunter's phone: whistles from three sides, then a long, rising howl that silenced the camp.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Their camera on the game trail caught a figure walking upright, head above the lowest branches.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The hunter with the spotlight drew it: man-shaped and huge, long arms, no neck to speak of.",
            Witness(WitnessFigure.HUNTER, "The hunter with the spotlight"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, dark, coarse hairs caught on the bark of a pine, higher than any of them could reach.",
        ),
    ),
    solvedNote = "Whistles, a stink and rocks out of the trees. " +
        "The Mogollon Monster doesn't share its elk.",
)

// ---- Second stories for the single-state cases ------------------------------------------------------
// Each state's paper rotates between these and the first ones: see runToday.

private val CHERRY_PICKERS = CaseDefinition(
    id = "cherry-pickers",
    state = "MT",
    scene = Scene.LAKE_SHORE,
    place = "The east shore orchards",
    headlines = listOf(
        "Cherry Pickers Stop Work to Watch the Lake",
        "Orchard Crew Counts Seven Humps",
        "Ladders Empty Along the East Shore",
        "\"Longer Than the Whole Row of Trees\"",
        "Harvest Pauses for Something in the Water",
    ),
    teasers = listOf(
        "A whole crew of cherry pickers came down their ladders to watch the lake.",
        "Seven humps, says the foreman, and he counted twice.",
        "It made no sound at all, they say. It just breathed.",
        "The orchard runs right to the water. So, it seems, does the monster.",
        "The cherries can wait, says the grower. This can't.",
    ),
    lead = "A crew picking cherries in an orchard above the east shore of Flathead Lake came down off their " +
        "ladders yesterday afternoon to watch something in the water below: a long, dark back in humps, longer " +
        "than a row of trees, with a neck raised at one end. It sank without a splash.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The orchard's beach and the rocks either side, walked end to end. Pickers' boot prints, deer, and " +
                "nothing that came out of the lake.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A picker's video from the ladder: wind in the trees, someone counting humps out loud, and from the " +
                "water a long, slow breath. No call, no cry, not even a splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The orchard's frost camera on the shore caught a long, dark back riding low in the water, no higher " +
                "than the dock.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The foreman drew it on a picking ticket: seven humps along the waterline and a long neck at the " +
                "front.",
            Witness(WitnessFigure.FARMER, "The orchard foreman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A smear of clear, fishy slime on the rocks below the orchard, where something heavy rubbed along the " +
                "shore.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = FLATHEAD_MONSTER.id,
    solvedNote = "A long low back, no voice and slime on the rocks. The Flathead monster has been watching the " +
        "cherry harvest since the steamboat days.",
)

private val LAUGHING_IN_THE_CALVING_BARN = CaseDefinition(
    id = "laughing-in-the-calving-barn",
    state = "MT",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Laughter Outside the Calving Barn",
        "Rancher Loses a Newborn Calf",
        "\"It Sounded Like Somebody Laughing at Me\"",
        "Something Got Under the Calving Pen",
        "Madison Valley Rancher Sits Up With a Rifle",
    ),
    teasers = listOf(
        "Calving season, three in the morning, and something outside was laughing.",
        "A newborn calf was dragged under the pen rails and gone by dawn.",
        "It ran low and fast, she says, its back sloping like a hyena's.",
        "The old mount in the museum has the same look, says her neighbor.",
        "She's sitting up in the barn every night now, rifle across her knees.",
    ),
    lead = "A rancher checking on her heifers in the calving barn at three in the morning heard yelping outside " +
        "that sounded like a man laughing. By the time she got the light on, a newborn calf had been dragged under " +
        "the pen rails. She saw something low and hunch-shouldered loping off into the dark with it.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, broad prints in the straw and mud under the pen rails, pressed in hard where it pulled the calf " +
                "through.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The barn's calving camera has sound: heifers bawling, then a high, broken yelping, rising and falling " +
                "like laughter.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The yard camera caught something long and low crossing under the yard light, its back sloping down " +
                "from its shoulders.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: hunched, high at the shoulders, its head held low and pushed out in front.",
            Witness(WitnessFigure.WOMAN, "The rancher"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, bristly hairs on the bottom pen rail, too stiff and dark for a coyote's.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = RINGDOCUS.id,
    solvedNote = "Deep prints, a laughing yelp and bristly hair on the rail. The Ringdocus was shot in 1886, but " +
        "something like it is still around.",
)

private val LOOKOUT_TOWER = CaseDefinition(
    id = "lookout-tower",
    state = "MT",
    scene = Scene.RIDGE,
    headlines = listOf(
        "Fire Lookout Watches Figure Cross the Burn",
        "\"It Walked Like a Man, But Bigger\"",
        "Lookout Logs a Sighting Instead of a Smoke",
        "Bitterroot Lookout Hears Howls All Night",
        "Something Walked the Ridge Below the Tower",
    ),
    teasers = listOf(
        "A fire lookout spotted something walking the burn below her tower. It wasn't a smoke.",
        "Through the binoculars, she says, it was upright, dark, and far too big.",
        "She logged it in the same book she logs the lightning strikes.",
        "Howls came up the ridge after dark, and knocks answered them.",
        "She's had the tower for six summers. She's never closed the shutters before.",
    ),
    lead = "A fire lookout in a tower above the Bitterroot was scanning the old burn below her at dusk when " +
        "something walked out of the snags: upright, dark all over, and taller than the scorched stumps it passed. " +
        "It crossed the burn without hurrying. After dark, she says, the howling started.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the burn below the tower: deep, wide, five-toed prints in the ash, nearly twice the length of her " +
                "boot.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The lookout's radio was open to dispatch all night. Between calls, a long howl rolling up the ridge, " +
                "and two knocks of wood on wood.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A Forest Service camera on the access trail caught a figure walking upright between the snags, head " +
                "above the stumps.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her sketch in the logbook margin: man-shaped and huge, broad shoulders, arms hanging long.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, dark, coarse hairs on a charred snag, higher than she could reach.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = MONTANA_BIGFOOT.id,
    solvedNote = "Deep prints, a howl and hair on a snag. The Bitterroot's big man is still walking the burns.",
)

private val THE_HUM_ON_THE_SECTION_ROAD = CaseDefinition(
    id = "the-hum-on-the-section-road",
    state = "MT",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Combine Driver Sees Giant at the Field Edge",
        "The Hum on the Section Road",
        "Radio Went to Static, Then It Was There",
        "\"Taller Than the Grain Truck\"",
        "Wheat Harvest Crew Won't Work Nights",
    ),
    teasers = listOf(
        "A combine driver working nights saw a figure taller than the grain truck at the edge of the field.",
        "His radio filled with static, and then he heard the hum.",
        "It stood still, arms at its sides, and then it simply wasn't there.",
        "The crew is cutting in daylight only, for now.",
        "It's the same thing the ranchers saw in '75, his father says.",
    ),
    lead = "A combine driver cutting wheat at night outside Great Falls says his radio dissolved into static and a " +
        "low hum came through the cab. In the headlights at the end of the row stood a figure shaped like a man, " +
        "taller than the grain truck, with its arms at its sides. He looked away to shut off the header, and it " +
        "was gone.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "At the field edge where it stood: a few shallow marks in the stubble, barely pressed in, impossibly " +
                "far apart.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The combine's dashcam audio: the engine, the header, a steady low hum, and no other sound. Nothing " +
                "with a voice.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The grain truck's backup camera caught an upright shape at the edge of the lights, arms at its sides, " +
                "very tall.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing on the yield sheet: shaped like a man, standing straight, its head far above the wheat.",
            Witness(WitnessFigure.FARMER, "The combine driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The stubble and the fence line gone over with a flashlight at dawn. No hair, no scat, nothing from an " +
                "animal.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = PRAIRIE_GIANT.id,
    solvedNote = "Shallow prints, a hum and nothing left behind. The Prairie Giant is back out in the wheat.",
)

private val KIDS_FISHING_DERBY = CaseDefinition(
    id = "kids-fishing-derby",
    state = "MT",
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "Kids' Fishing Derby Ends Early",
        "Something Took the Bobber Against the Current",
        "Derby Winner Won't Say What She Saw",
        "Shadow Under the Pond, Longer Than the Dock",
        "Every Line in the Pond Went Slack",
    ),
    teasers = listOf(
        "A ten-year-old's bobber went under and moved upstream, fast.",
        "Every line at the derby went slack at once.",
        "A shadow longer than the dock slid under the kids' feet.",
        "The organizers called it early. Nobody objected.",
        "No fish, no sound, and no sign of what took the line.",
    ),
    lead = "The kids' fishing derby at Blacktail Pond was called early on Saturday after a girl's bobber went " +
        "under and moved upstream against the current, faster than any trout swims. Parents on the dock say a " +
        "long, inky shadow slid under the boards, and every line in the pond went slack at once.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The muddy bank where the kids stood, and the reeds either side. Sneakers and dogs, and nothing from " +
                "the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A parent's video: kids shouting, a reel screaming, then silence. No splash, no call, only ripples " +
                "lapping the bank.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The derby's camera on the dock caught a long shadow under the water, blurred, with nothing you could " +
                "call a shape.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The girl tried to draw it and ended up with a dark smudge under the water.",
            Witness(WitnessFigure.GIRL, "The girl whose bobber went under"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The girl's line came back with the hook gone, and nothing on it at all. The nets came up clean.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = BLACKTAIL_MONSTER.id,
    solvedNote = "A shadow, no sound and nothing on the line. Blacktail's monster doesn't like to be caught.",
)

private val THE_PARAGLIDER = CaseDefinition(
    id = "the-paraglider",
    state = "MT",
    scene = Scene.RIDGE,
    headlines = listOf(
        "Paraglider Shares a Thermal With Something Bigger",
        "\"It Was Wider Than My Wing\"",
        "Pilot Lands Early Above the Valley",
        "Shadow Crossed the Launch Site",
        "Bird Watched Him From the Ridge",
    ),
    teasers = listOf(
        "A paraglider says a bird wider than his wing rode the same thermal beside him.",
        "It screeched once, and he decided to land.",
        "Friends at the launch saw its shadow go over before they saw the bird.",
        "It sat on the ridge afterwards, hunched, watching him pack up.",
        "He's flown with eagles before. This was not an eagle.",
    ),
    lead = "A paraglider circling in a thermal over the ridge says a bird came up beside him in the same column of " +
        "air, its wings wider than his own canopy. It screeched, and he spiraled down. From the landing field he " +
        "watched it perch on the rocks above, hunched, its head low between its shoulders.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the rocks where it perched: talon marks scratched lightly into the lichen, far apart, as if it " +
                "landed in hops.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His flight camera has sound: wind roaring, his variometer beeping, then a piercing, cackling screech " +
                "right beside him.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera at the launch caught nothing solid, only a huge shadow sweeping over the grass and the " +
                "parked cars.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His sketch from the landing field: hunched on the rock, shoulders high, head sunk low.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A dark feather in the launch-site grass, longer than his forearm, stiff as a ruler.",
        ),
    ),
    suspects = MONTANA_SUSPECTS,
    answerId = THUNDERBIRD.id,
    solvedNote = "Shallow hops, a screech and a feather at the launch. Montana's Thunderbird shares the sky when " +
        "it feels like it.",
)

private val HOOFPRINTS_ON_THE_ROOFS = CaseDefinition(
    id = "hoofprints-on-the-roofs",
    state = "NJ",
    scene = Scene.PINE_BARRENS,
    headlines = listOf(
        "Hoofprints on the Rooftops",
        "Snow Shows Tracks That Go Up the Wall",
        "Pines Town Wakes to a Trail Across the Roofs",
        "\"Just Like 1909,\" Says Historian",
        "Something Walked the Rooftops in the Snow",
    ),
    teasers = listOf(
        "Fresh snow, and a line of hoofprints going right across the rooftops.",
        "The tracks start in a yard, go up a wall, and stop on a chimney.",
        "Two to a stride, cloven, and too far apart for any goat.",
        "A local historian says the same thing happened in January 1909.",
        "A scream woke the street at four in the morning.",
    ),
    lead = "A town at the edge of the Pines woke after a night of snow to find a line of cloven hoofprints across " +
        "three rooftops: up from a back yard, over the shingles, and stopping dead at a chimney. At four in the " +
        "morning, the whole street had been woken by a scream.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the snow on the roofs: small, split hoofprints, two to a stride, far too long a stride for " +
                "anything on two legs.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A doorbell camera across the street: a scream that sets every dog barking, then slow, heavy wingbeats " +
                "overhead.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A neighbor's camera caught a figure standing upright on the roof ridge, with something like wings " +
                "half open.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A boy who looked out drew it: upright, a long horse's head, and great leathery wings behind.",
            Witness(WitnessFigure.BOY, "A boy who looked out"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, dark hairs caught in the chimney flashing where the tracks stop.",
        ),
    ),
    suspects = NEW_JERSEY_SUSPECTS,
    answerId = JERSEY_DEVIL.id,
    solvedNote = "Hoofprints on the roofs, wings and a scream. Mother Leeds's thirteenth is still walking the " +
        "Pines in winter.",
)

private val CHANTERELLE_PICKERS = CaseDefinition(
    id = "chanterelle-pickers",
    state = "WA",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Mushroom Pickers Driven Out of Their Patch",
        "Something Big Was Already Foraging",
        "Whoops in the Fog, Then Rocks",
        "\"It Stood Up Out of the Salal\"",
        "Pickers Abandon a Full Day's Harvest",
    ),
    teasers = listOf(
        "Two chanterelle pickers found their secret patch was somebody else's.",
        "It stood up out of the salal, they say, taller than either of them.",
        "A whoop in the fog, then rocks landing round them.",
        "They left two full baskets behind and didn't go back.",
        "The Cascades have always had a foraging season. Now they know who else forages.",
    ),
    lead = "Two mushroom pickers working a chanterelle patch in the Cascade foothills say something stood up out " +
        "of the salal thirty yards off: upright, dark, and far taller than either of them. It whooped. Then rocks " +
        "began landing among the trees around them, and they left their baskets where they were.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the moss of the patch: deep, wide, five-toed prints, toes splayed, sunk in far deeper than their " +
                "boots.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One picker's phone: rain, a long, rising whoop from up the slope, another answering, and knocks of " +
                "wood on wood.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A hunter's camera on the logging spur caught a figure walking upright through the fog, head above the " +
                "vine maple.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: man-shaped but massive, no neck, its arms hanging past its knees.",
            Witness(WitnessFigure.WOMAN, "One of the mushroom pickers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, dark hairs on a cedar's bark beside the patch, well above head height.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = WASHINGTON_BIGFOOT.id,
    solvedNote = "Deep prints, whoops and thrown rocks. The Cascades' big forager doesn't like sharing its patch.",
)

private val ORCA_TOUR = CaseDefinition(
    id = "orca-tour",
    state = "WA",
    scene = Scene.LAKE_SHORE,
    place = "The San Juans",
    headlines = listOf(
        "Orca Tour Sees Something That Isn't an Orca",
        "Kayakers Hear a Blow Behind Them",
        "Horse-Headed Thing Rises Off the Islands",
        "Guide: \"I Know Every Pod. That Wasn't One\"",
        "Humps in the Channel at Slack Tide",
    ),
    teasers = listOf(
        "A kayak tour out looking for orcas heard a blow behind them. It wasn't an orca.",
        "A head like a horse's rose up on a long neck and looked at the group.",
        "The guide knows every whale in the pod by name. She has no name for this.",
        "Three humps in a row, then a breath, then gone.",
        "Caddy, the old-timers call it. The kayakers call it a reason to paddle back.",
    ),
    lead = "A guided kayak tour looking for orcas among the San Juan Islands heard a heavy breath blown out behind " +
        "them. When they turned, a long neck with a head like a horse's was standing out of the water, with three " +
        "dark humps behind it. It looked at them, breathed again, and sank.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The beach where the tour pulled out, and the coves either side. Kayak hulls and paddlers, and no " +
                "tracks from the sea.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The guide's helmet camera: paddles dipping, then a long breath blown out at the surface, close. No " +
                "voice at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the tour company's dock caught a long, low back between the swells, darker than the " +
                "water.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The guide's sketch: humps in a row and a long neck with a horse's head at the front.",
            Witness(WitnessFigure.HIKER, "The kayak guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Clear, fishy slime on the bow of the rearmost kayak, where it surfaced closest.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = CADBOROSAURUS.id,
    solvedNote = "Humps, a horse's head and a breath at the surface. Caddy has been surprising boaters in these " +
        "waters since the 1890s.",
)

private val NIGHT_GROOMER = CaseDefinition(
    id = "night-groomer",
    state = "WA",
    scene = Scene.TIMBER,
    place = "The ski area",
    headlines = listOf(
        "Night Groomer Sees Something on the Chairlift",
        "It Dropped Off the Lift Tower and Flew",
        "\"It Had Fur, and Wings Like a Bat's\"",
        "Ski Patrol Finds Tracks That Start From Nowhere",
        "Grooming Crew Works in Pairs Now",
    ),
    teasers = listOf(
        "A snowcat driver says something was sitting on top of a lift tower at two in the morning.",
        "It dropped off, spread wings wider than the cat, and went up into the dark.",
        "Bluish fur, he says, and arms as well as wings.",
        "Ski patrol found two deep prints in the snow, and no tracks leading to them.",
        "A screech over the mountain, and then nothing.",
    ),
    lead = "A snowcat driver grooming runs at a ski area under Mount Rainier says his lights picked out something " +
        "sitting on top of a lift tower: ape-like, furred, as big as a man. It dropped off, spread great leathery " +
        "wings and went straight up past his lights. Ski patrol found where it had landed the night before.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the corduroy under the tower: two deep prints sunk into the packed snow, with no tracks in or out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The snowcat's radio was keyed. The engine, his shouting, then a high, ragged screech from overhead.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The lift's camera caught no animal, only a huge shadow sweeping over the snow under the lights.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His sketch: man-shaped and heavy, with arms, and a pair of bat's wings behind.",
            Witness(WitnessFigure.HIKER, "The snowcat driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, bluish hairs caught in the lift tower's ladder rungs, high above the snow.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = BATSQUATCH.id,
    solvedNote = "Deep prints, a screech and wings with arms. Batsquatch has been coming down off Rainier since " +
        "1994.",
)

private val ORCHARD_SPRINKLERS = CaseDefinition(
    id = "orchard-sprinklers",
    state = "WA",
    scene = Scene.LAKE_SHORE,
    place = "Lakeside orchard",
    headlines = listOf(
        "Something Hauled Out Into the Apple Orchard",
        "Irrigation Lines Torn Up by the Lake",
        "Orchardist Finds a Scale the Size of His Palm",
        "Drag Trail Runs From the Water to the Trees",
        "\"Built Like a Gator,\" Says Night Watchman",
    ),
    teasers = listOf(
        "Something came up out of Lake Chelan and into the apple trees.",
        "Sixty feet of irrigation line ripped up and dragged to the water.",
        "The night watchman saw it: built like an alligator, with a snake's head.",
        "A scale the size of his palm, pale as bone, in the grass.",
        "It never made a sound, he says, even when the sprinklers hit it.",
    ),
    lead = "An orchardist on the shore of Lake Chelan found a wide drag trail this morning running from the water " +
        "up between his apple trees and back, with sixty feet of irrigation line torn up along it. His night " +
        "watchman saw it in the sprinklers: long and low, built like an alligator, with a long, scaly tail.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Along both sides of the drag trail: clawed prints splayed out sideways, like a lizard's, dug deep " +
                "into the wet ground.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The pump-house camera has sound: sprinklers ticking, something heavy dragging, pipe snapping, and no " +
                "voice at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The orchard's frost camera caught a long, low shape along the bottom of the frame, no higher than the " +
                "drip lines.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The watchman's drawing: alligator-built on short legs, with a narrow snake's head and a long tail.",
            Witness(WitnessFigure.FARMER, "The orchard's night watchman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A hard, ridged scale as big as his palm in the grass, pale as bone.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = LAKE_CHELAN_MONSTER.id,
    solvedNote = "Clawed prints, a dragged pipe and a scale. Lake Chelan's dragon has been coming ashore since " +
        "1892.",
)

private val THE_WOODSHED = CaseDefinition(
    id = "the-woodshed",
    state = "WA",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Woodshed Flattened, Firewood Untouched",
        "Homesteader's Buckshot Didn't Slow It",
        "\"It Smelled Like the Woodstove\"",
        "Something Black and Bare Pushed Down the Shed",
        "Old Logging Story Turns Up in a Back Yard",
    ),
    teasers = listOf(
        "A woodshed was pushed flat overnight. The firewood is still stacked.",
        "He fired buckshot from the porch. It didn't even look round.",
        "Bigger than a bear, black and almost hairless, he says.",
        "The whole yard smelled of smoke. His stove was out.",
        "His grandfather logged these hills and told him about this. He never believed it.",
    ),
    lead = "A man living at the end of a logging road in the Cascades woke to a crash and saw something black and " +
        "nearly hairless, bigger than a bear, leaning its weight on his woodshed until it fell flat. He fired " +
        "buckshot from the porch. It didn't flinch, and walked off on all fours. The yard smelled of smoke.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Round, deep prints around the flattened shed, wide as a skillet and sunk into the hard-packed yard.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone was recording from the porch: timber cracking, two shotgun blasts, and not one sound from " +
                "the animal.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the driveway caught something long, low and glossy black crossing the gravel on all " +
                "fours.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: hunched and massive, its head low between big shoulders.",
            Witness(WitnessFigure.HUNTER, "The man at the end of the road"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The shed boards and the yard searched with a lamp. No hair, no blood, only a smell of smoke on " +
                "everything.",
        ),
    ),
    suspects = WASHINGTON_SUSPECTS,
    answerId = GUMBEROO.id,
    solvedNote = "Deep prints, no hair and buckshot that bounced. The Gumberoo hasn't left the logging country.",
)

private val SALMON_RUN = CaseDefinition(
    id = "salmon-run",
    state = "CA",
    scene = Scene.TIMBER,
    place = "The Klamath",
    headlines = listOf(
        "Fly Fisherman Shares the River With Something Big",
        "\"It Was Taking Salmon With Its Hands\"",
        "Klamath Angler Leaves His Rod on the Bank",
        "Whoops Across the River at First Light",
        "Something Waded the Riffle on Two Legs",
    ),
    teasers = listOf(
        "A fly fisherman says something downriver was catching salmon with its hands.",
        "It stood up in the riffle, he says, taller than he could believe.",
        "He left his rod on the bank and walked out backwards.",
        "A whoop from across the river, and knocks answering it.",
        "Bluff Creek isn't far, the old guides like to say.",
    ),
    lead = "A fly fisherman wading the Klamath at first light says something was standing in the riffle downstream " +
        "from him, upright and covered in dark hair, scooping salmon out of the water with its hands. It looked up " +
        "at him. He left his rod on the bank and backed out of the river.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the gravel bar: sixteen-inch, five-toed prints pressed deep into the wet sand, going into the " +
                "water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone in his wader pocket recorded it: river noise, a whooping call from the far bank, then wood " +
                "knocking on wood.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera a fisheries crew left on the bank caught a figure standing upright in the riffle, mid-river.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His sketch: man-shaped, enormous in the chest, arms swinging down past its knees.",
            Witness(WitnessFigure.HIKER, "The fly fisherman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, dark hairs on a willow by the gravel bar, higher than his head.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = CALIFORNIA_BIGFOOT.id,
    solvedNote = "Deep prints, whoops and hair on the willow. Bigfoot got its name not far from here, and it still " +
        "fishes the river.",
)

private val THE_PADDLEWHEELER = CaseDefinition(
    id = "the-paddlewheeler",
    state = "CA",
    scene = Scene.LAKE_SHORE,
    place = "Lake Tahoe",
    headlines = listOf(
        "Paddlewheel Tour Passes Over a Long Shadow",
        "Sonar Shows Something Bigger Than the Boat",
        "Tour Captain Slows Down for a Second Look",
        "\"It Rolled, and Everyone on Deck Heard It\"",
        "Tourists Photograph a Dark Shape in Clear Water",
    ),
    teasers = listOf(
        "A paddlewheel tour boat's sonar showed something longer than the boat, just under them.",
        "Passengers at the rail saw a long, dark back under the clear water.",
        "There was no head, they all agree. Just the back, and then the slap.",
        "The captain slowed and circled. It didn't come up again.",
        "The water's clear for seventy feet. It still couldn't be seen properly.",
    ),
    lead = "Passengers on a paddlewheel tour across Lake Tahoe crowded the rail when the captain announced " +
        "something on the sonar longer than the boat. Under the clear water they saw a long, dark back sliding " +
        "past, with no head they could make out. Then it rolled, and the slap on the water carried across the " +
        "whole lake.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The beaches nearest where it was seen, walked at sunset. Tourists' footprints and dogs, and nothing " +
                "from the lake.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A passenger's video: the paddlewheel churning, someone gasping, then one huge slap on the water.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the tour dock caught a dark shadow under the surface, longer than the dock, moving into " +
                "deep water.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A passenger tried to draw it: a long dark smear under the water, no head, no fins, nothing certain.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The hull and the paddlewheel checked when the boat docked. Nothing on them at all.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = TAHOE_TESSIE.id,
    solvedNote = "A dark back, a slap and no head. Tessie's been rolling under Tahoe's boats since the 1860s.",
)

private val THE_PAINTER = CaseDefinition(
    id = "the-painter",
    state = "CA",
    scene = Scene.RIDGE,
    place = "Big Sur",
    headlines = listOf(
        "Painter Finds Figure in Her Canvas She Didn't See",
        "Tall Man in a Hat on the Ridge",
        "\"I Painted It Before I Saw It\"",
        "Plein-Air Painter Packs Up at Dusk",
        "Somebody Was Watching the Coast",
    ),
    teasers = listOf(
        "A painter working the coast at sunset noticed she'd painted a figure on the ridge.",
        "It was there when she looked up. Then it wasn't.",
        "Tall, dark, and wearing something like a hat, she says.",
        "Steinbeck wrote about them. She'd never read the story.",
        "She went up the ridge the next day. There was nothing there.",
    ),
    lead = "A painter working above the Big Sur coast at sunset stepped back from her canvas and saw she'd painted " +
        "a tall, dark figure on the ridge above the sea. She looked up, and it was there: still, man-shaped, " +
        "perhaps in a hat, facing her. She looked down at her brushes, and when she looked up again it was gone.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "She hiked up to the ridgetop the next morning. Loose dust and grit, and not one footprint where it " +
                "stood.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "She'd been recording the surf for the mood. Waves, then the birds stopping all at once. Nothing else " +
                "at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the fire road caught an upright figure on the skyline, frame after frame, then only the " +
                "ridge.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her painting itself: a tall, man-shaped outline against the sky, with no face.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The ridgetop combed on hands and knees. No thread, no hair, nothing. Nobody was ever standing there.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = DARK_WATCHERS.id,
    solvedNote = "No tracks, no sound and a figure on the skyline. The Dark Watchers still keep an eye on the " +
        "coast.",
)

private val VINEYARD_FROST_WATCH = CaseDefinition(
    id = "vineyard-frost-watch",
    state = "CA",
    scene = Scene.PASTURE,
    place = "Valley vineyard",
    headlines = listOf(
        "Frost Watch Sees Two White Shapes in the Vines",
        "Infrared Camera Catches Walkers in the Rows",
        "\"All Legs, and Glowing\"",
        "Vineyard Worker Won't Do Nights Alone",
        "Something Strolled Through the Grapes",
    ),
    teasers = listOf(
        "A worker on frost watch saw two small white shapes walking between the vines.",
        "On infrared they glowed brighter than anything else in the field.",
        "No arms, she says. Just a head and two long legs.",
        "They walked side by side, in no hurry, and out of the rows.",
        "Fresno's had these before. Now the vineyards have them too.",
    ),
    lead = "A vineyard worker sitting up on frost watch in the valley outside Fresno says two small white shapes " +
        "came walking down a row of vines at three in the morning, side by side, smooth and unhurried. They seemed " +
        "to be nothing but a head and two long legs. On the infrared camera they glowed.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft dirt between the vines: faint marks, barely pressed in, and much too far apart for " +
                "something so small.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The frost fan's camera has sound: the fan, frogs in the ditch, and from the row itself, nothing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The vineyard's infrared camera: two shapes glowing white against the cold vines.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: a small head on top of two long, thin legs, and nothing else.",
            Witness(WitnessFigure.WOMAN, "The vineyard worker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The row walked with a flashlight at dawn. No hair, no droppings, not a leaf knocked off a vine.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = FRESNO_NIGHTCRAWLER.id,
    solvedNote = "Faint prints, no sound and two white glowing walkers. The Nightcrawlers have taken up wine " +
        "country.",
)

private val PACKING_HOUSE = CaseDefinition(
    id = "packing-house",
    state = "CA",
    scene = Scene.PASTURE,
    place = "Santa Paula",
    headlines = listOf(
        "Orange Pickers Run From the Canyon Grove",
        "Something With Horns in the Citrus",
        "\"It Screamed Like a Goat, But Bigger\"",
        "Packing House Night Shift Hears Hoofbeats",
        "Grove Ladders Knocked Down in the Night",
    ),
    teasers = listOf(
        "Orange pickers say something stood up in the grove at the head of the canyon.",
        "It had twisted horns and walked like a man.",
        "The night shift at the packing house heard hooves on the loading dock.",
        "Ladders knocked over all down one row, and a scream from the trees.",
        "The old dairy's just up the road. Everyone knows the story.",
    ),
    lead = "Pickers in an orange grove at the mouth of Aliso Canyon say something stood up between the trees at " +
        "dusk: upright, with coarse grey-white hair and twisted horns. It screamed at them like a goat and came " +
        "down the row, knocking ladders over. That night the packing house crew heard hooves on the loading dock.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dirt between the trees: cloven hoofprints, but only two to a stride, walking upright down the " +
                "row.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A picker's phone video: ladders falling, people shouting, and a long, bleating scream from the trees.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The packing house camera caught a figure walking upright past the loading dock, broad in the " +
                "shoulders.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A picker's drawing: a man's shape with a pair of twisted horns curling back from its head.",
            Witness(WitnessFigure.FARMER, "One of the pickers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse grey-white hairs caught in the bark of an orange tree, and more on the ladder rungs.",
        ),
    ),
    suspects = CALIFORNIA_SUSPECTS,
    answerId = BILLIWHACK_MONSTER.id,
    solvedNote = "Hooves on two legs, horns and a goat's scream. The Billiwhack still haunts the canyon.",
)

private val SHEEP_WAGON = CaseDefinition(
    id = "sheep-wagon",
    state = "WY",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Sheepherder's Harmonica Gets an Answer",
        "Something Out in the Sage Knows His Song",
        "\"It Played It Back Better Than I Did\"",
        "Herder Sees Antlers by the Wagon",
        "Converse County Herder Swears by It",
    ),
    teasers = listOf(
        "A sheepherder played his harmonica outside his wagon. Something sang the tune back.",
        "It knew the second verse, he says, and he never played it.",
        "In the morning: tiny prints round the wagon and antlers in the sage.",
        "He's herded alone for twenty summers. He's never had company before.",
        "The dogs wouldn't go after it. They just sat and listened.",
    ),
    lead = "A sheepherder camped alone in his wagon outside Douglas says he was playing his harmonica after dark " +
        "when a thin voice out in the sagebrush began singing the tune back to him, verse after verse. At first " +
        "light he saw something small sitting up by the wagon wheel, with a rack of antlers, before it shot off " +
        "too fast to follow.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Round the wagon: small, light prints in the dust, in pairs, with long jumps between them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His recorder caught it: the harmonica, then out of the dark a thin, reedy voice singing the same " +
                "tune.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the stock tank caught something low to the ground, a blur across two frames.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a jackrabbit on all fours, with antlers on its head.",
            Witness(WitnessFigure.FARMER, "The sheepherder"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Soft grey-brown fur on the wagon's step, where it sat.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = JACKALOPE.id,
    solvedNote = "Bounding prints, antlers and a voice that sings back. Douglas has always known its jackalopes " +
        "are musical.",
)

private val TRUCKERS_PULL_OVER = CaseDefinition(
    id = "truckers-pull-over",
    state = "WY",
    scene = Scene.LAKE_SHORE,
    place = "Lake De Smet",
    headlines = listOf(
        "Truckers Pull Over to Watch the Lake",
        "Humps Beside the Interstate",
        "\"A Mane Down Its Back, Like a Horse's\"",
        "Waves Hit the Shore With No Wind",
        "Highway Patrol Gets Three Calls About the Lake",
    ),
    teasers = listOf(
        "Three truckers pulled onto the shoulder to watch something in the lake.",
        "A row of humps with a ridge down the back like a horse's mane.",
        "The lake was glass. Then waves came in on a windless day.",
        "Highway patrol took three calls in ten minutes.",
        "Buffalo's had this story since 1892. Now the interstate has it.",
    ),
    lead = "Three truckers on the interstate pulled onto the shoulder above Lake De Smet this morning to watch " +
        "something rolling in the water: a row of dark humps, thick as a tree trunk, with a bony ridge along the " +
        "top like a horse's mane. It went under with a slap, and waves rolled into a shore with no wind.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The muddy bank below the highway, walked end to end. Deer and people, and not a print from the lake.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A trucker's dashcam: traffic noise, then a single enormous slap on the water and waves breaking " +
                "after.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the boat ramp caught a long, low back on the water, longer than the dock.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "One trucker drew it on his log book: humps in a row, with a mane-like ridge down them.",
            Witness(WitnessFigure.FARMER, "One of the truckers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The bank and the boat ramp checked. Nothing on them. The nets came back with carp.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = SMETTY.id,
    solvedNote = "Humps, a mane and waves with no wind. Smetty has been rolling in De Smet since the 1890s.",
)

private val THE_SNOWCAT = CaseDefinition(
    id = "the-snowcat",
    state = "WY",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Snowmobile Guide Finds Tracks Bigger Than His Boots",
        "Something Walked the Pass in the Night",
        "\"It Was Standing in the Trail When the Lights Came On\"",
        "Wind River Guide Turns His Group Around",
        "Pinecones Rained on the Warming Hut",
    ),
    teasers = listOf(
        "A snowmobile guide's headlight came on, and something was standing in the trail.",
        "Upright, dark, and taller than the trail marker.",
        "By morning there were tracks down the trail, deep and five-toed.",
        "Pinecones rained on the warming hut half the night.",
        "He turned his group around and nobody asked why.",
    ),
    lead = "A snowmobile guide warming up the sleds outside a hut in the Wind River Range before dawn switched on " +
        "his headlight, and something was standing in the trail: upright, dark, and taller than the trail marker " +
        "beside it. It walked into the trees. All the night before, pinecones had been landing on the hut's roof.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Down the trail: deep, five-toed prints in the snow, longer than his boots and sunk in to the knee.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A guest's phone from the hut: pinecones on the roof, then a long, rising call and two knocks from " +
                "across the draw.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the hut caught a figure walking upright between the lodgepoles, head at the lowest " +
                "branches.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: man-shaped and huge, arms hanging past its knees.",
            Witness(WitnessFigure.HIKER, "The snowmobile guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse hairs stuck in the pitch of a lodgepole by the trail, well over his head.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = WYOMING_BIGFOOT.id,
    solvedNote = "Deep prints, pinecones and hair in the pitch. The Wind Rivers' big one hasn't moved on.",
)

private val THE_MINNOW_TRAP = CaseDefinition(
    id = "the-minnow-trap",
    state = "WY",
    scene = Scene.LAKE_SHORE,
    place = "Fishing dock",
    headlines = listOf(
        "Minnow Trap Comes Up With Horns in It",
        "Girl's Trap Holds Something Grey as Lead",
        "\"Three Horns on Each Side\"",
        "It Slipped Out Through the Mesh",
        "Uncle Says Don't Touch It, Too Late",
    ),
    teasers = listOf(
        "A girl's minnow trap came up holding something grey, with horns down its sides.",
        "It slid out through the mesh like it was greased.",
        "Her uncle told her not to touch it. Her hands are still slimy.",
        "Three horns on each side, the girl says, and a head like a bull's.",
        "A Sheridan saloon showed one off in 1915. Nobody's seen one since.",
    ),
    lead = "A girl checking her minnow trap off the dock at Lake De Smet pulled it up to find something wedged " +
        "inside that wasn't a minnow: grey as lead, as long as her arm, with a blunt bull's head and horns down " +
        "both sides. It slid out through the mesh, slick with slime, and was gone under the boards.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The dock boards and the mud below it. Nothing climbed out. It went straight back into the lake.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her brother was filming: the girl shouting, the trap rattling, and from the thing inside, not a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the dock post caught only a shadow in the shallows, sliding under the boards.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The girl's drawing: a blunt head with horns sticking out of it, and not much else she can swear to.",
            Witness(WitnessFigure.GIRL, "The girl whose trap it was"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The trap's mesh coated in thick, clear slime that won't wash off.",
        ),
    ),
    suspects = WYOMING_SUSPECTS,
    answerId = WIMPUS.id,
    solvedNote = "No sound, horns and slime that won't wash off. The Wimpus wasn't the only one in the lake.",
)

private val THE_ISLAND_TRAIL = CaseDefinition(
    id = "the-island-trail",
    state = "TX",
    scene = Scene.LAKE_SHORE,
    place = "Greer Island",
    headlines = listOf(
        "Birders Flee the Island Trail",
        "Horned Figure on the Bluff Again",
        "\"It Threw a Log at Us\"",
        "Nature Center Closes Island Path",
        "The Goat-Man of Lake Worth Is Back",
    ),
    teasers = listOf(
        "A group of birders on the island trail say something on the bluff threw a log at them.",
        "Upright, hairy, and horned, they say, just like in 1969.",
        "It screamed, and the herons all went up at once.",
        "The nature center has closed the island path for a week.",
        "Every October they throw the monster a party. Maybe it came early.",
    ),
    lead = "A birdwatching group on the Greer Island trail at Lake Worth say something stood up on the bluff above " +
        "them: upright, shaggy, with horns. It screamed, picked up a driftwood log and threw it down at them. The " +
        "nature center has closed the island path while staff take a look.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On top of the bluff: cloven hoofprints in the dirt, but only two to a stride. Something walked " +
                "upright.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A birder's video: herons going up, someone yelling, and from the bluff a high, bleating scream.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the nature center gate caught a figure walking upright along the fence, broad through the " +
                "shoulders.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Two birders drew it separately. Both drawings have the same pair of horns.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse hairs stuck in the bark of the log it threw.",
        ),
    ),
    suspects = TEXAS_SUSPECTS,
    answerId = LAKE_WORTH_MONSTER.id,
    solvedNote = "Hooves on two legs, horns and a thrown log. The Lake Worth Monster is still throwing things " +
        "after fifty years.",
)

private val THE_HOG_TRAP = CaseDefinition(
    id = "the-hog-trap",
    state = "TX",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Hog Trap Torn Open in the River Bottom",
        "Steel Panels Bent Back by Hand",
        "\"Something Carried Off Three Hogs\"",
        "Trapper Hears Calls Down the River All Night",
        "Feral Hogs Gone, and Nobody's Complaining",
    ),
    teasers = listOf(
        "A hog trap's steel panels were bent back like they were cardboard.",
        "Three hogs gone, and no drag marks. Carried.",
        "A long, low call came up the river bottom after dark.",
        "The trapper's camera caught something standing in the trap. Upright.",
        "The Wild Woman of the Navidad took food from cabins. This took hogs.",
    ),
    lead = "A hog trapper in the East Texas river bottom found his corral trap torn open this morning: steel " +
        "panels bent back by hand, and three feral hogs gone. Not dragged off. Carried. All night, he says, " +
        "something was calling down the river, long and low, and something knocked back.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Deep, five-toed prints in the mud inside the trap, sunk much farther than his boots.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The trap camera's microphone: hogs squealing, steel groaning, then a long, rising call and two " +
                "knocks.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The trap camera's picture: a figure standing upright inside the corral, taller than the panels.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His sketch: man-shaped and massive, arms hanging past its knees.",
            Witness(WitnessFigure.HUNTER, "The hog trapper"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, coarse, dark hairs caught on a bent panel, well above his head.",
        ),
    ),
    suspects = TEXAS_SUSPECTS,
    answerId = TEXAS_BIGFOOT.id,
    solvedNote = "Deep prints, bent steel and hair on the panel. The river bottoms' big one likes pork.",
)

private val GHOST_RIDER_ON_THE_HIGHWAY = CaseDefinition(
    id = "ghost-rider-on-the-highway",
    state = "AZ",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Trucker Swears He Saw a Camel With a Rider",
        "The Red Ghost on Route 60",
        "\"The Rider Never Moved\"",
        "Huge Red Beast Crosses Highway at Night",
        "Old Camel Corps Story Comes Back to Life",
    ),
    teasers = listOf(
        "A trucker says a red beast taller than his cab crossed the highway in his lights.",
        "Something was strapped upright on its back. It never moved.",
        "Not a sound from it, he says, not even hoofbeats.",
        "The Army's camels were turned loose in the 1860s. One of them may still be out there.",
        "He's driven the Salt River route for years. He'll take the interstate now.",
    ),
    lead = "A trucker driving the highway through the Salt River country at night says a huge red beast walked " +
        "into his headlights, taller than his cab, with a long neck and a hump. On the hump, strapped upright, was " +
        "something like a rider, slumped and still. It crossed without a sound and went down into the wash.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the sand of the wash: cloven tracks twice the size of a horse's, in a long, even stride.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His dashcam audio: the engine, his brakes, his swearing, and nothing at all from the animal.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A highway camera at the next turnout caught something tall and upright against the stars, taller than " +
                "the sign.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a long neck, a hump, and on the hump something sitting up.",
            Witness(WitnessFigure.FARMER, "The trucker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse red hair caught on the mesquite beside the road, higher than a horse's back.",
        ),
    ),
    suspects = ARIZONA_SUSPECTS,
    answerId = RED_GHOST.id,
    solvedNote = "Huge cloven tracks, no sound and red hair on the mesquite. The Red Ghost is still riding the " +
        "Salt River country.",
)

private val THE_IGLOOS = CaseDefinition(
    id = "the-igloos",
    state = "WV",
    scene = Scene.RIVER_TOWN,
    place = "The TNT area",
    headlines = listOf(
        "Red Eyes Over the Old TNT Bunkers",
        "Couple Chased by Something With Wings",
        "\"It Kept Up With the Car at Sixty\"",
        "Point Pleasant Hears the Squeal Again",
        "Something Rose Off the Igloos",
    ),
    teasers = listOf(
        "A couple parked by the old TNT bunkers saw two red eyes rise off the top of one.",
        "It followed their car down the road, they say, at sixty miles an hour.",
        "Man-shaped, wings folded, and no neck at all.",
        "The squeal sounded like a fan belt slipping, right over the roof.",
        "Point Pleasant has a statue of it. Some people think that's tempting fate.",
    ),
    lead = "A couple parked near the old TNT plant outside Point Pleasant last night say two glowing red eyes rose " +
        "off the top of one of the concrete bunkers: something man-shaped, taller than a man, with great wings. " +
        "When they drove off, it followed above the car at sixty miles an hour, squealing.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The dirt and grit on top of the bunker where it rose. Not a single print.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Their dashcam audio: the engine racing, and over it a high, squealing screech like a fan belt " +
                "slipping.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the gate caught two red points of light high above the road, shining back at the flash.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: man-shaped, its head sunk between its shoulders, with great wings behind.",
            Witness(WitnessFigure.WOMAN, "The woman from the parked car"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The bunker roof and the car swabbed. No hair, no feathers, nothing from an animal at all.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = MOTHMAN.id,
    solvedNote = "No tracks, a squeal and red eyes in the dark. The Mothman hasn't left Point Pleasant.",
)

private val DRAGGED_INTO_THE_POTOMAC = CaseDefinition(
    id = "dragged-into-the-potomac",
    state = "WV",
    scene = Scene.LAKE_SHORE,
    place = "The Potomac",
    headlines = listOf(
        "Something Took the Deer Into the River",
        "Bow Hunter Loses His Buck to the Potomac",
        "\"It Had a Shell Like an Overturned Boat\"",
        "Drag Marks Lead Down the Riverbank",
        "What's Living Under the South Branch?",
    ),
    teasers = listOf(
        "A hunter tracked his deer to the water's edge, and watched something pull it under.",
        "The trail through the mud was as wide as a pickup, and it ended at the river.",
        "Old-timers along the Potomac have a name for it. They don't say it loudly.",
        "A long tail, a ridged back and, the hunter swears, more than one head.",
        "Whatever it was went back into the river without a sound, except the splash.",
    ),
    lead = "A bow hunter tracked a wounded buck down to the Potomac at dusk last night, and says something " +
        "came up out of the shallows, low and broad, with a shell like an overturned boat. It took the deer " +
        "by the neck and dragged it into the river. He's been fishing that bank for thirty years.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Down the mudbank, a wide trough where something heavy was dragged, and either side of it, " +
                "broad prints with long claw marks gouged deep at the front.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A recorder left running on the bank overnight. Frogs, the river, and once, close in, a heavy " +
                "splash like a log rolling in. Nothing that called.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera strapped to a sycamore at the waterline caught something long and low hauled out on " +
                "the mud, barely higher than the grass, its back a dark hump.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The hunter's drawing: a big round hump on four short legs. He says it was getting dark, and he " +
                "was leaving.",
            Witness(WitnessFigure.HUNTER, "The bow hunter"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on a root where it hauled out: a hard, ridged plate as wide as a hand, like a scale off " +
                "something very old.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = OGUA.id,
    solvedNote = "Clawed tracks, a splash and a scale the size of a hand. The Ogua still hunts the Potomac.",
)

private val THE_TROTLINE = CaseDefinition(
    id = "the-trotline",
    state = "WV",
    scene = Scene.LAKE_SHORE,
    place = "The South Branch",
    headlines = listOf(
        "Catfish Trotline Pulled Clean Off the Bank",
        "Fisherman Watches His Stakes Go Under",
        "Something Big Is Raiding the Lines",
        "\"It Hauled Out Right Where I'd Been Sitting\"",
        "The Snapper Nobody Wants to Catch",
    ),
    teasers = listOf(
        "A catfisherman came back at dawn to find his whole trotline gone, stakes and all.",
        "The mud where he'd been sitting was churned up by something wide and heavy.",
        "He's heard the stories about the river. He'd always laughed at them.",
        "His grandfather called it the Ogua, and said to stay out of the water after dark.",
        "Whatever took the line left the fish on it alone. It wanted the bait.",
    ),
    lead = "A catfisherman ran a trotline across a deep bend of the South Branch of the Potomac last night " +
        "and came back at first light to find it gone, stakes and all, torn out of the bank. The mud where " +
        "he'd sat was flattened in a swath as wide as a door, leading straight down into the river.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Wide, splayed prints either side of the flattened mud, each toe ending in a long claw that " +
                "dug in as it dragged itself up the bank.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone, left recording in the truck with the window down. Crickets, the river, then one " +
                "great slap of water and a long wash of ripples. No cry, no grunt.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A deer camera on the bank caught a broad, low shape on the mud at three in the morning, " +
                "lying flat and barely clearing the reeds.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A neighbor who saw it from the bridge drew a great round hump, like an upturned bowl, on four " +
                "short legs.",
            Witness(WitnessFigure.FARMER, "A neighbor who was on the bridge"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Wedged in the bent stake: a thick, ridged plate, dark green and as tough as horn, like " +
                "something off a very old turtle.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = OGUA.id,
    solvedNote = "Claws in the mud, one great splash and a plate of shell. The Ogua came for the bait.",
)

private val LIGHT_ON_THE_HILLTOP = CaseDefinition(
    id = "light-on-the-hilltop",
    state = "WV",
    scene = Scene.PASTURE,
    place = "Braxton County",
    headlines = listOf(
        "Light Comes Down on the Hilltop Farm",
        "Boys Chase a Fallen Star Up the Hill",
        "\"Its Face Was Lit From the Inside\"",
        "Hilltop Visitors Come Down Sick",
        "Something Under the Hood Was Ten Feet Tall",
    ),
    teasers = listOf(
        "A group of boys saw a light come down on the hill and went up to find it.",
        "At the top was something taller than a barn door, with a glowing face.",
        "It didn't walk toward them. It slid.",
        "Two of the boys were sick all night, and the grass smelled of hot metal.",
        "Braxton County has seen this before, back in 1952.",
    ),
    lead = "A group of boys playing outside at dusk saw a light streak down and land on the hill behind the " +
        "farm. They ran up with a flashlight, and at the top, by the fence, something ten feet tall stood " +
        "under a tall, pointed hood, its face glowing, and slid toward them across the grass.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Two long, shallow skids across the wet grass, as if something heavy had glided over it " +
                "rather than walked. No footprints anywhere.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The video one of the boys took: their shouting, the wind, a dog barking far off. Nothing " +
                "on the hilltop made a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A game camera on the fence line caught a tall, pale glow where the light came down, too " +
                "bright to make out any shape inside it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The oldest boy's drawing: man-shaped and very tall, under a hood that rises to a point " +
                "like the ace of spades, with a round, glowing face.",
            Witness(WitnessFigure.BOY, "The oldest of the boys"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Swabs from the grass by the fence: a greasy, oily film that won't wipe off, and smells " +
                "faintly of hot metal.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = FLATWOODS_MONSTER.id,
    solvedNote = "A light from the sky, a hooded giant and oil on the grass. The Flatwoods Monster came back.",
)

private val THE_HAY_FIELD = CaseDefinition(
    id = "the-hay-field",
    state = "WV",
    scene = Scene.PASTURE,
    headlines = listOf(
        "Farmer Finds His Hay Field Scorched in Stripes",
        "Cows Won't Go Near the Top Pasture",
        "Something Glowing Stood by the Round Bales",
        "\"It Had a Hood Like a Church Steeple\"",
        "Night Light Leaves an Oily Mess",
    ),
    teasers = listOf(
        "A farmer checking his cows at night saw something glowing out among the bales.",
        "In the morning the grass was flattened in two long stripes, and slick with oil.",
        "The herd has stood bunched at the far gate ever since.",
        "He says it was taller than his tractor, and it never made a sound.",
        "His wife saw a light come down over the ridge an hour before.",
    ),
    lead = "A farmer out checking his herd after dark saw something standing among the round bales in his top " +
        "pasture: taller than his tractor, under a pointed hood, with a face that glowed. He shone his light " +
        "on it, and it drifted away from him over the grass, then the glow went out.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Two shallow, flattened stripes through the cut hay, side by side, running from the bales " +
                "toward the ridge. No hoof, no foot, no claw.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A baby monitor left on in the barn picked up the cows shifting and lowing, and the farmer " +
                "calling out. From whatever stood in the field, nothing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the feed bunk caught a tall greenish glow between the bales, washing out " +
                "everything around it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The farmer's drawing: a man-shaped figure far taller than a man, its head under a tall, " +
                "pointed hood, and a round face shining out of it.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The stripes in the hay are slick with a dark, oily residue that beads on the stalks and " +
                "makes the eyes water.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = FLATWOODS_MONSTER.id,
    solvedNote = "Shallow skids, a glow and an oily residue. The Flatwoods Monster never did leave the hills.",
)

private val RIVER_ROAD = CaseDefinition(
    id = "river-road",
    state = "WV",
    scene = Scene.RIVER_TOWN,
    place = "River Road",
    headlines = listOf(
        "Something White Stands on River Road",
        "Driver Brakes for a Figure With No Head",
        "\"It Was Just Standing There, Watching\"",
        "Grafton's Roadside Visitor Is Back",
        "Late Shift Won't Drive the River Road",
    ),
    teasers = listOf(
        "A driver coming home late says something tall and white was standing at the roadside.",
        "It was seven feet tall at least, and smooth, and it had no head.",
        "She stopped the car. It didn't move. Then it wasn't there.",
        "The Sentinel ran this story in 1964. Nobody has explained it since.",
        "Not a sound, not a track, and not a single thing left behind.",
    ),
    lead = "A nurse driving home along River Road after a late shift says her headlights picked out something " +
        "standing on the shoulder: seven feet tall, smooth and pale as a seal, and with no head at all. She " +
        "stopped the car twenty yards off. It stood there, then it was simply gone.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The gravel on the shoulder where it stood, raked smooth by the road crew last week, and " +
                "not a mark in it.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her dashcam's audio: the engine idling, the river, her own breathing. Not a sound from " +
                "the roadside.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the boat ramp gate caught a tall, pale, upright figure at the edge of the road, " +
                "standing perfectly still.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing is hardly a drawing: a tall, pale shape with sloping shoulders and nothing on " +
                "top. She says she couldn't make out anything more.",
            Witness(WitnessFigure.WOMAN, "The nurse"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The shoulder and the guardrail swabbed and searched. No hair, no blood, nothing that came " +
                "from an animal at all.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = GRAFTON_MONSTER.id,
    solvedNote = "No head, no sound and no trace. The Grafton Monster still keeps to River Road.",
)

private val THE_FLOODWALL = CaseDefinition(
    id = "the-floodwall",
    state = "WV",
    scene = Scene.RIVER_TOWN,
    place = "The floodwall",
    headlines = listOf(
        "Pale Figure on the Floodwall",
        "Joggers Report Headless Shape by the River",
        "\"I Thought It Was a Sheet on a Post\"",
        "Something Watches the Tracks at Night",
        "No One Can Find What Stood on the Wall",
    ),
    teasers = listOf(
        "Two joggers on the river path saw something tall and white standing on the floodwall.",
        "From a distance they thought it was a sheet hung on a post. Then it turned.",
        "It had shoulders, they say. It didn't have a head.",
        "The police walked the whole wall with flashlights and found nothing.",
        "Grafton has a story like this one. Its people don't tell it to outsiders.",
    ),
    lead = "Two joggers on the river path at dusk saw something standing on top of the floodwall by the old " +
        "rail yard: tall, smooth and white, with shoulders but no head. They took it for a sheet on a post " +
        "until it turned toward them. By the time they reached the steps, it was gone.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The top of the wall is coated in grime and pigeon mess, and where it stood there isn't " +
                "a single print.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A busker's recorder down by the steps: guitar, traffic, a train horn far off. Nothing " +
                "from the wall.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The rail yard's security camera caught it: a tall, pale figure standing upright on the " +
                "wall, as still as a post.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The joggers' drawing is a pale blur, wide at the shoulders and with nothing above them. " +
                "Neither of them could say what its face was like, because it didn't have one.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The wall and the steps swabbed. Rust, moss and grime, and nothing from any animal at all.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = GRAFTON_MONSTER.id,
    solvedNote = "Upright, headless and silent, and gone without a trace. That's the Grafton Monster.",
)

private val UP_THE_HOLLOW = CaseDefinition(
    id = "up-the-hollow",
    state = "WV",
    scene = Scene.TIMBER,
    place = "Boone County",
    headlines = listOf(
        "Something Woolly Up the Hollow",
        "Hunter Meets a Beast With a Ram's Horns",
        "\"It Stood Up Like a Man and Screamed\"",
        "Scream in the Hollow Clears the Deer Stands",
        "Dirty White Wool on the Fence Wire",
    ),
    teasers = listOf(
        "A hunter in his stand watched something big and white come up the creek bed.",
        "It was the size of a bear, covered in wool, with horns curled like a ram's.",
        "It stood up on its hind legs to look at him. Then it screamed.",
        "The fence by the creek is hung with tufts of dirty white wool.",
        "Folks up the hollows have talked about this one since the nineties.",
    ),
    lead = "A deer hunter in his stand at first light watched something come up the creek bed below him: as " +
        "big as a bear, covered in dirty white wool, with horns that curled like a ram's. It rose up on its " +
        "hind legs to look straight at him, screamed, and dropped back to all fours and ran.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the creek mud, heavy prints with long claws at the tips, too big for any dog and set " +
                "too far apart for a bear.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone was recording when it screamed: a high, ragged shriek that rises and breaks, " +
                "and echoes up the hollow.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera over a salt lick caught something big and pale standing up on two legs, taller " +
                "than the hunter's stand ladder.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The hunter's drawing: a bulky, shaggy thing standing upright, with two thick horns curling " +
                "back and round from the top of its head.",
            Witness(WitnessFigure.HUNTER, "The deer hunter"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Tufts caught on the barbed wire: coarse, dirty white wool, matted and smelling of sulfur.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = SHEEPSQUATCH.id,
    solvedNote = "Claws, a scream, horns and wool on the wire. The Sheepsquatch is still up the hollows.",
)

private val THE_STRIP_MINE = CaseDefinition(
    id = "the-strip-mine",
    state = "WV",
    scene = Scene.TIMBER,
    headlines = listOf(
        "Night Watchman Spooked at the Old Strip Mine",
        "Something Horned Crossed the Haul Road",
        "\"Bigger Than a Bear, and White\"",
        "Screams on the Mountain Keep the Crew Away",
        "The Watchman Quit. He Won't Say Why.",
    ),
    teasers = listOf(
        "The night watchman at an old strip mine says something walked out of the trees onto the haul road.",
        "It was white and shaggy, and it had horns.",
        "It stood up when his headlights hit it, and it was taller than his truck.",
        "The screaming went on half the night, up and down the ridge.",
        "He handed in his keys the next morning.",
    ),
    lead = "The night watchman at an old strip mine says something walked out of the trees onto the haul road " +
        "around midnight: shaggy and white, with curled horns, on all fours. When his headlights hit it, it " +
        "stood up on its hind legs, taller than his truck. It screamed at him, then went back into the woods.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dust of the haul road, big four-toed prints with deep claw marks, front and back, " +
                "heading into the trees.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The watchman's radio was keyed when it screamed: a piercing, wavering shriek that sets " +
                "the dispatcher's dog barking.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The gate camera caught something big and shaggy standing upright in the headlights, the " +
                "light catching its pale fur.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a huge woolly body, a long face, and a pair of ram's horns curling down past " +
                "its ears.",
            Witness(WitnessFigure.FARMER, "The mine's night watchman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on the gate chain: a hank of thick, greasy white wool, far coarser than any sheep's.",
        ),
    ),
    suspects = WEST_VIRGINIA_SUSPECTS,
    answerId = SHEEPSQUATCH.id,
    solvedNote = "Claws, horns, a scream and wool on the chain. The Sheepsquatch has come down off the ridge.",
)

private val REGIONAL_STORIES: List<RegionalStory> =
    listOf(BLED_DRY, WINGS_OVER_THE_WASH, UP_ON_THE_RIM, THE_RABBIT_HUTCHES, THE_TOWER_CLIMBER, ELK_CAMP) +
        WIDE_STORIES + MORE_WIDE_STORIES + BARKING_SPIDER_STORIES

private val HOOKED_FROM_ABOVE = CaseDefinition(
    id = "hooked-from-above",
    state = "MD",
    scene = Scene.PASTURE,
    place = "A dairy farm in the Middletown Valley",
    headlines = listOf(
        "Hooked From Above",
        "Calf Found With Gashes Down Its Back",
        "\"It Screamed Like a Train Whistle\"",
        "Something Came Down on the Middletown Herd",
        "Farmer Paints a Star on the Barn",
    ),
    teasers = listOf(
        "A Middletown Valley dairy farmer found a calf in the far pasture with long gashes down its back.",
        "Whatever did it came from above. There was no trail in, and no trail out.",
        "His neighbor heard a scream in the night like a locomotive whistle, with no train for miles.",
        "The farmer's grandfather had a word for it. The farmer won't say it out loud.",
        "He's painted a seven-pointed star on the barn door, the way the old farms did.",
    ),
    lead = "A dairy farmer in the Middletown Valley found one of his calves in the far pasture at dawn, alive " +
        "but with three long gashes down its back, like hooks dragged through the hide. The herd had " +
        "bunched in the corner of the field. A neighbor heard a scream in the night like a train whistle.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Two deep, hooked claw marks gouged into the mud where something landed by the calf, and a " +
                "long drag mark behind them. No trail leads in or out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The neighbor's phone caught the end of it: a shriek, rising and cutting off, like a " +
                "locomotive's whistle. There's no railroad in the valley.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the feed bunk caught a huge shadow sweeping across the ground. Whatever " +
                "threw it was above the frame.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The farmer's son saw it lift off the field: great wings, a long pointed bill, and claws " +
                "hanging down like steel hooks. He drew one eye, in the middle of its forehead.",
            Witness(WitnessFigure.BOY, "The farmer's son"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the calf's hide: a hard, dark scale the size of a thumbnail.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = SNALLYGASTER.id,
    solvedNote = "A single eye, a pointed bill and hooks for claws. The Snallygaster is back over Frederick County.",
)

private val THE_LOOKOUT_ON_THE_RIDGE = CaseDefinition(
    id = "the-lookout-on-the-ridge",
    state = "MD",
    scene = Scene.RIDGE,
    place = "An overlook on Catoctin Mountain",
    headlines = listOf(
        "Hikers Ducked as It Passed",
        "Huge Wings Over Catoctin Mountain",
        "\"It Had One Eye, I Swear It\"",
        "Something Is Nesting on the Ridge",
        "Not a Vulture, Say Shaken Hikers",
    ),
    teasers = listOf(
        "Three hikers on a Catoctin overlook threw themselves flat as something huge swept over the rocks.",
        "They say it was bigger than any vulture, and it screamed as it went.",
        "On the rocks where it landed, there were claw marks in the lichen.",
        "One of them got a look at its face, and she keeps saying it only had one eye.",
        "The park says it's looking into it. The papers of 1909 said much the same.",
    ),
    lead = "Three hikers eating lunch on an overlook on Catoctin Mountain threw themselves flat when something " +
        "huge swept low over the rocks, screaming. It landed further along the ridge, folded its wings " +
        "and was gone over the edge before anyone could stand up.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Where it landed, in the dirt between the rocks: big, hooked claw marks and the drag of " +
                "something heavy behind them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A video one of them was taking of the view: the wind, then a piercing shriek that " +
                "makes all three of them yell.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The same video, tipped toward the sky: a vast shadow sliding over the rocks and the " +
                "hikers, and no clear look at what made it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The one who saw its face drew it: wide wings, a long bill like a heron's, hooked claws, " +
                "and a single eye in the middle of its forehead.",
            Witness(WitnessFigure.HIKER, "The hiker who saw its face"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Wedged in a crack in the rock where it landed: a dark, hard scale, curved like a fingernail.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = SNALLYGASTER.id,
    solvedNote = "Wings, a bill and one eye: the Snallygaster still keeps to the ridges above the valley.",
)

private val THE_BACKYARD_AT_GAMBRILL = CaseDefinition(
    id = "the-backyard-at-gambrill",
    state = "MD",
    scene = Scene.TIMBER,
    place = "A cabin by Gambrill State Park",
    headlines = listOf(
        "Something Stood Up at the Tree Line",
        "Cabin Owner Chased Indoors by Upright Beast",
        "\"It Got Up on Its Hind Legs\"",
        "Howling Again Near Gambrill",
        "Old Frederick Story Comes Back",
    ),
    teasers = listOf(
        "A man taking out his trash at a cabin near Gambrill State Park saw something at the tree line.",
        "He took it for a big dog until it stood up on its hind legs.",
        "It was taller than he is, he says, with a wolf's head and long dark hair.",
        "It howled once, and went back into the woods on all fours.",
        "The old-timers in Frederick have a name for it. They've had one since the sixties.",
    ),
    lead = "A man taking his trash out at a cabin on the edge of Gambrill State Park saw a dark shape at the " +
        "tree line, its eyes shining in his porch light. He took it for a big dog until it rose up on " +
        "its hind legs, taller than him, and looked at him. Then it howled and went back into the woods.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground by the trash cans: long prints with claws at the toes, too big for any " +
                "dog, some of them with the heel down like a man's.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His doorbell camera's microphone caught it: one long howl, rising and falling away into " +
                "the trees.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "His doorbell camera, at the tree line: two eyes shining back at the porch light, much " +
                "higher off the ground than a dog's.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a man's body, stooped, under a wolf's head with tall pointed ears.",
            Witness(WitnessFigure.FARMER, "The man from the cabin"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on the fence wire where it went over: a tuft of long, coarse, dark hair.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = DWAYYO.id,
    solvedNote = "Upright, wolf-headed and howling. The Dwayyo is still in the woods around Gambrill.",
)

private val THE_HORSE_BARN = CaseDefinition(
    id = "the-horse-barn",
    state = "MD",
    scene = Scene.PASTURE,
    place = "A horse farm on the edge of the Frederick Watershed",
    headlines = listOf(
        "Horses Kicked Their Stalls Apart",
        "Barn Manager: \"It Walked Like a Man\"",
        "Something Circled the Paddock All Night",
        "Eyes in the Watershed Woods",
        "Stable Owners Keep the Lights On",
    ),
    teasers = listOf(
        "The horses at a farm on the edge of the Frederick Watershed kicked their stalls to pieces one night.",
        "The barn manager went out with a flashlight and saw eyes at the paddock fence, high up.",
        "Whatever it was walked off upright, then dropped down and ran.",
        "It howled from the woods for an hour after.",
        "The stable's owners now leave every light on all night.",
    ),
    lead = "The horses at a farm on the edge of the Frederick Watershed went wild one night, kicking their " +
        "stalls apart. The barn manager went out with a flashlight and caught two shining eyes at the " +
        "paddock fence, as high as her own. The shape walked off upright, then dropped to all fours.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Along the paddock fence: big clawed prints, some in pairs like a man walking, some in " +
                "fours where it ran.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The barn's baby monitor: horses screaming and kicking, and then, from further off, a long, " +
                "falling howl.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the paddock gate: nothing but two eyes, shining green, at a height no " +
                "dog's eyes would be.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The barn manager's drawing: an upright figure with a dog's long muzzle and pointed ears.",
            Witness(WitnessFigure.WOMAN, "The barn manager"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on the paddock's top rail: long, coarse dark hairs, not from any of the horses.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = DWAYYO.id,
    solvedNote = "Upright one moment and on all fours the next. Frederick County's Dwayyo came to the barn.",
)

private val THE_OLD_NATIONAL_PIKE = CaseDefinition(
    id = "the-old-national-pike",
    state = "MD",
    scene = Scene.RIDGE,
    place = "The old National Pike over South Mountain",
    headlines = listOf(
        "Black Dog Blocks Mountain Road",
        "\"I Drove Right Through It\"",
        "Driver Shaken on Old National Pike",
        "Something in the Road at Turner's Gap",
        "No Dog, No Dent, No Answers",
    ),
    teasers = listOf(
        "A driver coming over South Mountain at night stopped for a black dog standing in the road.",
        "It was bigger than any dog he'd seen, and its mouth was red and snarling.",
        "It wouldn't move. He leaned on the horn. In the end he drove at it, and through it.",
        "There's no dent in his bumper, and no dog in the ditch.",
        "People on the mountain have told stories like this for a hundred and fifty years.",
    ),
    lead = "A driver coming over South Mountain on the old National Pike late at night braked hard for a black " +
        "dog standing in the road. It was the size of a calf, its mouth open and snarling. It wouldn't " +
        "move for his horn, and when he finally crept forward, his headlights went straight through it.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The shoulder of the road is soft dirt, and where it stood and where it went there's not " +
                "a single print.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His dash camera's sound: the engine, the horn, and then a long howl that seems to come " +
                "from all down the mountain at once.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "His dash camera: a huge black shadow across the road in the headlights, with nothing " +
                "solid to throw it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a great black dog, head hung low and lips drawn back, with something like " +
                "a chain hanging from its neck.",
            Witness(WitnessFigure.FARMER, "The driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The road and the bumper swabbed. Road grime, bugs and nothing else at all.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = SNARLY_YOW.id,
    solvedNote = "No tracks, no trace, and a howl down the mountain. The Snarly Yow still keeps the old pike.",
)

private val THE_TRAIL_AT_FOXS_GAP = CaseDefinition(
    id = "the-trail-at-foxs-gap",
    state = "MD",
    scene = Scene.TIMBER,
    place = "The Appalachian Trail at Fox's Gap",
    headlines = listOf(
        "Thru-Hikers Followed by Black Dog",
        "\"It Was Never Any Closer, or Any Further\"",
        "Big Dog Trails Hikers Through the Gap",
        "Shelter Visitors Hear Howling",
        "The Dog That Wasn't There",
    ),
    teasers = listOf(
        "Two thru-hikers at Fox's Gap say a huge black dog followed them down the trail at dusk.",
        "It stayed the same distance behind them for a mile, never closer and never further.",
        "When they turned their headlamps on it, the light seemed to go right through.",
        "At the shelter that night, everyone heard it howling.",
        "The trail log has entries like theirs going back years.",
    ),
    lead = "Two thru-hikers coming down the Appalachian Trail through Fox's Gap at dusk noticed a huge black " +
        "dog on the trail behind them. For a mile it kept the same distance, head low, never closer and " +
        "never further. When they shone their headlamps at it, they could see the trees through it.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The trail behind them is muddy all the way, and the only prints in it are their own.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A voice memo from the shelter: hikers talking low, then a long, deep howl from up the " +
                "mountain, and silence.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A trail-counter camera at the gap: a huge dark shadow falling across the path after " +
                "the hikers pass, with nothing there to throw it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Their drawing: a great black dog with its head hung low, the hackles up along its back.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The trail and the brush along it searched. Not a hair, not a drop: nothing.",
        ),
    ),
    suspects = MARYLAND_SUSPECTS,
    answerId = SNARLY_YOW.id,
    solvedNote = "Seen through, heard howling, and gone without a trace. That's South Mountain's Snarly Yow.",
)

private val THE_FLAT_TIRE = CaseDefinition(
    id = "the-flat-tire",
    state = "SC",
    scene = Scene.PINE_BARRENS,
    place = "The road by Scape Ore Swamp",
    headlines = listOf(
        "Claw Marks Down the Driver's Door",
        "Night-Shift Worker Flees Swamp Road",
        "\"It Had Three Fingers\"",
        "Scape Ore Swamp's Old Visitor Returns",
        "Deputies Cast Huge Three-Toed Tracks",
    ),
    teasers = listOf(
        "A night-shift worker changing a flat tire by Scape Ore Swamp says something ran at her out of the trees.",
        "It was taller than a man, green and scaly, and it ran upright.",
        "She got in the car with the jack still under it and drove.",
        "Her driver's door has three long scratches down it.",
        "Bishopville has been here before. It was 1988 last time.",
    ),
    lead = "A woman driving home from the night shift had a flat on the road by Scape Ore Swamp. She was " +
        "tightening the last nut when something came out of the trees at a run: upright, seven feet " +
        "tall, green and scaled, with red eyes. She made it into the car. Something raked the door.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the sand at the road's edge: huge three-toed prints, fourteen inches long, with a claw " +
                "mark at the end of every toe.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her phone was recording a voice message when it came. You can hear her scream and the " +
                "door slam, and nothing at all from whatever it was.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Her dash camera, as she pulled away: a tall upright figure in the red of the taillights, " +
                "standing in the road.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: a scaly, reptile's head, rough skin like an alligator's, three fingers on " +
                "each hand.",
            Witness(WitnessFigure.WOMAN, "The woman with the flat"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the rubber seal of her door: a small, hard green scale.",
        ),
    ),
    suspects = SOUTH_CAROLINA_SUSPECTS,
    answerId = LIZARD_MAN.id,
    solvedNote = "Upright, scaled and three-toed. The Lizard Man of Scape Ore Swamp is still out by the road.",
)

private val THE_CHEWED_BUMPERS = CaseDefinition(
    id = "the-chewed-bumpers",
    state = "SC",
    scene = Scene.RIVER_TOWN,
    place = "A car lot on the edge of Bishopville",
    headlines = listOf(
        "Something Chewed the Cars",
        "Car Lot Owner Finds Bumpers Torn Off",
        "Scales in the Grille",
        "Big Tracks Lead Back Toward the Swamp",
        "Bishopville Sheriff: \"We've Seen This Before\"",
    ),
    teasers = listOf(
        "The owner of a car lot on the edge of Bishopville came in to find three cars mauled overnight.",
        "Bumpers were torn loose and the paint was scored in long, three-pronged scratches.",
        "There was blood on one of them, though nothing was hurt that anyone knows of.",
        "The tracks across the lot led back toward Scape Ore Swamp.",
        "The sheriff says the department has a file on this. It's from 1988.",
    ),
    lead = "The owner of a used-car lot on the edge of Bishopville found three cars mauled overnight: bumpers " +
        "torn loose, wheel wells bitten, the paint scored in long three-pronged scratches. A row of " +
        "huge tracks crossed the lot and went off across the field, toward the swamp.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Across the gravel and into the field: three-toed prints with a claw at the end of each " +
                "toe, much too big for any bird and much too far apart for any lizard.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The lot's security camera records sound. Metal bending, a bumper hitting the gravel, and " +
                "not a growl or a grunt from whatever did it.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The lot's camera, at the far end: a tall figure walking upright between the cars, dark " +
                "against the streetlight.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A man walking his dog drew what he saw cross the field: rough scales, a long reptile's " +
                "head, three-fingered hands.",
            Witness(WitnessFigure.GRANDFATHER, "A man out walking his dog"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in a torn grille: two small, hard green scales.",
        ),
    ),
    suspects = SOUTH_CAROLINA_SUSPECTS,
    answerId = LIZARD_MAN.id,
    solvedNote = "Three toes, green scales and not a sound. The Lizard Man came to town.",
)

private val THE_EMPTY_TRAP = CaseDefinition(
    id = "the-empty-trap",
    state = "PA",
    scene = Scene.TIMBER,
    place = "A hemlock hollow in the northern tier",
    headlines = listOf(
        "Trapper Finds Only a Puddle",
        "Crying in the Hemlocks",
        "\"It Sounded Like a Child Sobbing\"",
        "Something Shy in the Northern Woods",
        "The Trap Was Shut. It Was Empty.",
    ),
    teasers = listOf(
        "A trapper in the northern tier heard crying in the hemlocks one moonlit night.",
        "He followed a trail of wet drops through the snow to his own box trap.",
        "The trap was sprung and shut, and something heavy shifted inside it.",
        "When he opened it at home, there was nothing in it but a puddle.",
        "His grandfather, he says, used to tell him about this. He thought it was a joke.",
    ),
    lead = "A trapper checking his lines in a hemlock hollow on a cold, moonlit night heard sobbing in the " +
        "trees. He followed a trail of wet drops in the snow to one of his own box traps. It was sprung, " +
        "and something inside it shifted and wept. He carried it home. When he opened it, it held only water.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the snow by the trap: small, faint, shuffling prints, so light they barely break the " +
                "crust, with wet drops between them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "He recorded the box on his phone on the way home: soft, broken sobbing, with little " +
                "gasps of breath between.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "His camera on the trap line: something small and low, shuffling along under the hemlocks " +
                "with its head hung down.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing of what he glimpsed in the trap: hunched, head hung low, in a wrinkled skin " +
                "far too big for it.",
            Witness(WitnessFigure.HUNTER, "The trapper"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The puddle in the box, sent off to be tested: a little salt in the water, and nothing else " +
                "at all.",
        ),
    ),
    suspects = PENNSYLVANIA_SUSPECTS,
    answerId = SQUONK.id,
    solvedNote = "It wept, and it dissolved. Pennsylvania's Squonk got away the only way it can.",
)

private val CRYING_ON_THE_OVERLOOK = CaseDefinition(
    id = "crying-on-the-overlook",
    state = "PA",
    scene = Scene.RIDGE,
    place = "A rocky overlook on Laurel Ridge",
    headlines = listOf(
        "Campers Hear Weeping on the Ridge",
        "Search Finds No Lost Child",
        "\"Someone Was Crying All Night\"",
        "Rangers Puzzled by Trail of Wet Drops",
        "Laurel Ridge's Sad Visitor",
    ),
    teasers = listOf(
        "Campers on Laurel Ridge called the rangers at midnight. They could hear someone crying.",
        "Rangers searched the rocks for two hours for a lost child, and found nobody.",
        "One ranger glimpsed something small and low scuttle off between the boulders.",
        "All they found was a trail of wet spots on the dry rock, leading nowhere.",
        "The rangers have filed it as a false alarm. The campers haven't.",
    ),
    lead = "Campers on a rocky overlook on Laurel Ridge called the rangers at midnight: someone was crying out " +
        "on the rocks and wouldn't answer. The rangers searched for two hours and found no one. One of " +
        "them glimpsed something small, low and lumpy shuffle off between the boulders, still weeping.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the moss between the boulders: little faint prints, light and shuffling, with damp " +
                "spots all along beside them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A camper's recording: soft, uneven sobs from the rocks, with a catch of breath between " +
                "each one.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera on the ridge trail: something low and lumpy, moving slowly, head down.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The ranger's sketch: a hunched little thing with its head hung low, its skin hanging off " +
                "it in folds.",
            Witness(WitnessFigure.RANGER, "The ranger"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The wet spots on the rock, swabbed before they dried: salt water, and nothing else.",
        ),
    ),
    suspects = PENNSYLVANIA_SUSPECTS,
    answerId = SQUONK.id,
    solvedNote = "Weeping, shy and gone in a puddle. It was a Squonk on the ridge.",
)

private val OVER_THE_GUARDRAIL = CaseDefinition(
    id = "over-the-guardrail",
    state = "OH",
    scene = Scene.RIVER_TOWN,
    place = "Riverside Drive in Loveland",
    headlines = listOf(
        "It Stood Up in the Headlights",
        "Driver Sees Frog-Faced Figure on Riverside Drive",
        "\"It Went Over the Rail Into the River\"",
        "Loveland's Old Story, on Camera",
        "Something Is Living in the Little Miami",
    ),
    teasers = listOf(
        "A delivery driver on Riverside Drive in Loveland saw something crouched by the road late at night.",
        "When the headlights hit it, it stood up on its hind legs.",
        "It was about four feet tall, she says, with the face of a frog.",
        "It climbed over the guardrail and dropped into the Little Miami.",
        "Two Loveland police officers saw the same thing in 1972. Nobody believed them, either.",
    ),
    lead = "A delivery driver on Riverside Drive in Loveland late at night saw something crouched at the edge " +
        "of the road. When her headlights hit it, it stood up on its hind legs, about four feet tall, " +
        "with a wide, flat frog's face. It looked at her, then climbed over the guardrail into the river.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud on the river side of the guardrail: faint, shallow, webbed prints, the toes " +
                "spread wide.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her dash camera's sound: the engine idling, her own gasp, and then one heavy splash from " +
                "below the rail.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Her dash camera: a small figure standing upright in the headlights, then turning to the " +
                "rail.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: an upright figure with a wide, flat frog's head right on its shoulders and " +
                "two eyes bulging up on top.",
            Witness(WitnessFigure.WOMAN, "The delivery driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Smeared along the guardrail where it climbed over: a clear, slick slime.",
        ),
    ),
    suspects = OHIO_SUSPECTS,
    answerId = LOVELAND_FROG.id,
    solvedNote = "Webbed feet, a flat frog's face, and a splash. The Loveland Frog is still in the Little Miami.",
)

private val THE_FISHING_PIER = CaseDefinition(
    id = "the-fishing-pier",
    state = "OH",
    scene = Scene.LAKE_SHORE,
    place = "A fishing pier on Lake Isabella",
    headlines = listOf(
        "Night Anglers Spot Frog-Man on the Pier",
        "\"It Waddled Like a Person\"",
        "Something Climbed Out of Lake Isabella",
        "Teens' Video Shows Upright Shape",
        "Loveland Frog Seen Again, Say Anglers",
    ),
    teasers = listOf(
        "Two teenagers fishing at night on Lake Isabella saw something climb up onto the end of the pier.",
        "It stood up and waddled toward them, upright, about the height of a kid.",
        "They say it had a frog's face and its eyes shone in their lantern.",
        "When they yelled, it went back into the water with a splash.",
        "Their video is dark and shaky. The slime on the pier is real enough.",
    ),
    lead = "Two teenagers night-fishing on Lake Isabella saw something haul itself up onto the end of the pier. " +
        "It stood up and waddled toward their lantern on its hind legs, about the height of a child, " +
        "with a wide frog's face. When they yelled, it dropped back into the water.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the wet boards of the pier: faint, shallow, wide-toed prints, webbed between the toes.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The end of their video: the two of them yelling, and one heavy splash off the pier.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Their video, before it shakes: a short figure standing upright at the end of the pier, " +
                "rocking side to side as it comes.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Their drawing: a figure standing like a person, with a frog's wide, flat head and big " +
                "bulging eyes.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the end of the pier: a slick of clear slime over the boards.",
        ),
    ),
    suspects = OHIO_SUSPECTS,
    answerId = LOVELAND_FROG.id,
    solvedNote = "Upright, webbed and slimy. The Loveland Frog has moved over to the lake.",
)

private val AT_THE_WINDOWS = CaseDefinition(
    id = "at-the-windows",
    state = "KY",
    scene = Scene.PASTURE,
    place = "A farmhouse outside Hopkinsville",
    headlines = listOf(
        "Family Holed Up All Night",
        "Small Silver Figures at the Windows",
        "\"They Came Up With Their Hands Raised\"",
        "Light in the Sky, Then Visitors",
        "Kelly's Old Story, Told Again",
    ),
    teasers = listOf(
        "A family on a farm outside Hopkinsville say little figures came up to their house all night.",
        "They were about three feet tall and silver, with huge pointed ears.",
        "They came up to the windows with their hands raised, their eyes glowing yellow.",
        "The family stayed up till dawn with every light on.",
        "Not far from here, in 1955, another family told the same story.",
    ),
    lead = "A family on a farm outside Hopkinsville saw a light come down beyond the tree line after supper. " +
        "An hour later something came up to the house: a small silver figure with huge pointed ears and " +
        "glowing yellow eyes, its long arms raised. Then another. They came and went until dawn.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Under the windows, in the flower bed: small, shallow marks, barely pressed in, as if " +
                "whatever made them hardly weighed anything.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The family recorded on their phones for hours. Their own voices, the dog going mad, and " +
                "not a sound from the things at the windows.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the barn: a pale, glowing shape in the yard, two yellow eyes brighter " +
                "than the rest of it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The family's drawing: a small figure shaped like a man, with a huge round head, great " +
                "pointed ears and long arms raised.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The windowsills and the yard searched in daylight. Not a hair, not a mark: nothing.",
        ),
    ),
    suspects = KENTUCKY_SUSPECTS,
    answerId = HOPKINSVILLE_GOBLIN.id,
    solvedNote = "Little, silver, glowing and silent. The Hopkinsville Goblins came back to the farm.",
)

private val THE_CAMPGROUND_AT_PENNYRILE = CaseDefinition(
    id = "the-campground-at-pennyrile",
    state = "KY",
    scene = Scene.TIMBER,
    place = "A campground in Pennyrile Forest",
    headlines = listOf(
        "Campers Report Little Glowing Visitors",
        "\"Its Ears Were Bigger Than Its Head\"",
        "Figures Float Between the Tents",
        "Scout Troop Packs Up Early",
        "Silver Shapes in Pennyrile Forest",
    ),
    teasers = listOf(
        "A scout troop camping in Pennyrile Forest packed up and left in the middle of the night.",
        "The leaders say small silver figures came drifting between the tents.",
        "They had glowing yellow eyes and ears like a bat's, and they never made a sound.",
        "When the leaders shone flashlights at them, they floated back into the trees.",
        "This is barely twenty miles from Kelly. People there remember 1955.",
    ),
    lead = "A scout troop camping in Pennyrile Forest packed up and left in the middle of the night. Their " +
        "leaders say small silver figures with huge pointed ears came drifting between the tents, eyes " +
        "glowing yellow, long arms raised. They made no sound, and they floated off when lights hit them.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Between the tents, in the dust of the campsite: a few small, faint marks, far lighter " +
                "than any of the scouts'.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A leader's phone, recording from the tent: kids whispering and a zip opening, and from " +
                "the figures themselves, nothing at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera by the campsite: a pale shape glowing between the trees, with two " +
                "brighter yellow eyes.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A scout's drawing: a little man-shaped figure with a round head, enormous pointed ears " +
                "and arms down to its knees.",
            Witness(WitnessFigure.BOY, "One of the scouts"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The campsite searched at first light. No hair, no slime, nothing that came from anything.",
        ),
    ),
    suspects = KENTUCKY_SUSPECTS,
    answerId = HOPKINSVILLE_GOBLIN.id,
    solvedNote = "Small, silver and silent, with eyes that glowed. Hopkinsville's goblins came to the forest.",
)

private val LIGHTS_IN_THE_HOCKOMOCK = CaseDefinition(
    id = "lights-in-the-hockomock",
    state = "MA",
    scene = Scene.PINE_BARRENS,
    place = "The edge of Hockomock Swamp",
    headlines = listOf(
        "Lights Lead Birder Off the Boardwalk",
        "Something Small in the Swamp",
        "\"The Lights Were Knee-High\"",
        "Lost an Hour in Hockomock",
        "The Triangle Has a New Story",
    ),
    teasers = listOf(
        "A birder out at dusk saw small lights bobbing in the swamp, low to the ground.",
        "She followed them off the boardwalk. She says she only meant to go a few steps.",
        "When she looked up, the lights were gone, and so was the path.",
        "It took her an hour to find her way out of a swamp she's walked for twenty years.",
        "The old-timers around Bridgewater weren't surprised.",
    ),
    lead = "A birder waiting for owls at the edge of Hockomock Swamp saw small lights bobbing between the " +
        "trees, no higher than her knee. She followed them off the boardwalk, and when they went out she " +
        "was somewhere she didn't know. For a moment, she says, something small stood watching her, then " +
        "it simply wasn't there.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft mud off the boardwalk: small, shallow prints, too light to sink in, leading " +
                "off between the hummocks.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "She had her recorder running for owls. Peepers, a far-off train, her own steps in the " +
                "muck, and from whatever she followed, not a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera on the boardwalk rail: small pale lights hanging low over the water, " +
                "glowing brighter than anything around them.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing of what watched her: a little figure shaped like a man, knee-high, with a " +
                "big nose, big ears and long thin fingers.",
            Witness(WitnessFigure.WOMAN, "The birder"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the boardwalk planks where it stood: a long grey quill, longer and stiffer " +
                "than any porcupine's.",
        ),
    ),
    suspects = MASSACHUSETTS_SUSPECTS,
    answerId = PUKWUDGIE.id,
    solvedNote = "Knee-high, silent, and a quill left behind. The Pukwudgies of Hockomock led one more " +
        "walker astray.",
)

private val PUKWUDGIE_CROSSING = CaseDefinition(
    id = "pukwudgie-crossing",
    state = "MA",
    scene = Scene.TIMBER,
    place = "A fire road in Freetown-Fall River State Forest",
    headlines = listOf(
        "Campers Report Little Grey Visitor",
        "Something Crossed the Fire Road",
        "\"It Looked Like a Porcupine, Then It Stood Up\"",
        "Freetown Forest Keeps Its Reputation",
        "Police Sign Was a Joke. Campers Aren't Laughing.",
    ),
    teasers = listOf(
        "Two campers in the Freetown-Fall River State Forest saw something small cross the fire road.",
        "From behind they took it for a porcupine. Then it stood up on two legs.",
        "It turned and looked at them, and then it was gone.",
        "Later that night, small lights moved round the edge of their campsite.",
        "In 2017 the Freetown police put up a \"Pukwudgie Xing\" sign. It was April Fools' Day.",
    ),
    lead = "Two campers walking back to their site at dusk saw something small and grey cross the fire road " +
        "ahead of them. From behind it looked like a porcupine, until it stood up on two legs and turned " +
        "to look at them. Then it was gone. After dark, small lights moved round the edge of the campsite.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the sand of the fire road: a short line of small, shallow prints, barely pressed in, " +
                "that stop in the middle of the road.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them left a phone recording in the tent all night. Wind, an owl and a car on the " +
                "highway, and nothing from whatever walked round the campsite.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the trail into the site: small pale lights glowing low in the brush, " +
                "close to the ground.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Their drawing of it standing up: small and shaped like a man, with a big nose, big ears " +
                "and long fingers.",
            Witness(WitnessFigure.WOMAN, "One of the campers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the fire road where it stood up: a long grey quill, far too long for a porcupine's.",
        ),
    ),
    suspects = MASSACHUSETTS_SUSPECTS,
    answerId = PUKWUDGIE.id,
    solvedNote = "A porcupine that stood up and walked off. Freetown's sign was a joke. The Pukwudgie isn't.",
)

private val THE_WALL_ON_FARM_STREET = CaseDefinition(
    id = "the-wall-on-farm-street",
    state = "MA",
    scene = Scene.PASTURE,
    place = "A fieldstone wall along a back road in Dover",
    headlines = listOf(
        "Driver Reports Something on the Stone Wall",
        "\"Its Eyes Caught the Light\"",
        "Headlights Catch Orange Eyes in Dover",
        "Dover's Old Story Back on Farm Street",
        "Something Small Walked Off Into the Field",
    ),
    teasers = listOf(
        "A student driving home late saw something creeping along a fieldstone wall in her headlights.",
        "Its fingers were wrapped round the stones, she says, long and thin.",
        "It turned towards the light, and two big eyes shone orange.",
        "By the time she'd stopped and backed up, it was walking off across the field.",
        "In April 1977 a Dover teenager saw something on a wall just like it.",
    ),
    lead = "A student driving home along a back road in Dover saw something creeping along the fieldstone " +
        "wall beside it, caught in her headlights. It was small and thin, she says, with long fingers " +
        "curled round the stones, and when it turned to the light two big eyes shone back at her. " +
        "She stopped and backed up, and it climbed down and walked off into the field.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground below the wall: a line of shallow prints, barely pressed in, as if " +
                "whatever made them weighed almost nothing.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Her dashcam records sound. The engine, the radio turned down, her own breathing, and from " +
                "whatever was on the wall, nothing at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera a farmer keeps on the field gate: a pale shape out in the grass, glowing " +
                "brighter than anything around it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing of what she saw on the wall: a thin little figure under a huge head shaped like " +
                "a melon, with two big round eyes.",
            Witness(WitnessFigure.WOMAN, "The driver"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Along the top of the wall where it crept: nothing caught on the stones. Not a hair, not a " +
                "thread.",
        ),
    ),
    suspects = MASSACHUSETTS_SUSPECTS,
    answerId = DOVER_DEMON.id,
    solvedNote = "A head like a melon, and not a sound. The Dover Demon is back on the walls where it was " +
        "first seen in 1977.",
)

private val THE_BRIDGE_ON_SPRINGDALE_AVENUE = CaseDefinition(
    id = "the-bridge-on-springdale-avenue",
    state = "MA",
    scene = Scene.TIMBER,
    place = "The woods by a brook bridge in Dover",
    headlines = listOf(
        "Walkers See Something Crouched by the Brook",
        "\"It Stood Up, and It Kept Standing Up\"",
        "Small Figure Watches Couple From the Trees",
        "Dover Bridge Has a Visitor Again",
        "\"It Just Stood There Looking at Us\"",
    ),
    teasers = listOf(
        "A couple walking their dog over a brook bridge in Dover saw something crouched on the bank.",
        "The dog wouldn't go a step further.",
        "It stood up on long, thin legs and looked straight at them.",
        "Then it walked off into the trees, and they turned round and went home.",
        "In 1977 two teenagers saw something by a bridge in Dover, the night after the first sighting.",
    ),
    lead = "A couple walking their dog over a brook bridge in Dover saw something crouched on the bank " +
        "below, pale against the dark water. The dog stopped dead. It stood up on long, thin legs and " +
        "turned to look at them for a long moment. Then it walked off into the trees.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud of the bank where it crouched: shallow prints, so light they barely mark the " +
                "mud, going off towards the trees.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them was recording a voice memo. The brook, the dog whining, a whispered \"what is " +
                "that\", and from the bank, no sound at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera the town put up by the footpath: a pale shape between the trees, glowing " +
                "in the dark.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Their drawing of it once it stood: thin as a stick, with a head as big as its body, shaped " +
                "like a melon, and two big round eyes.",
            Witness(WitnessFigure.HIKER, "One of the walkers"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the bank where it crouched, and on the brambles it walked through: nothing. No hair, no " +
                "fur, no thread.",
        ),
    ),
    suspects = MASSACHUSETTS_SUSPECTS,
    answerId = DOVER_DEMON.id,
    solvedNote = "No face but the eyes, and a head as big as its body. The Dover Demon still keeps to the " +
        "brooks and walls of Dover.",
)

private val THE_GUIDE_AT_LOBSTER_LAKE = CaseDefinition(
    id = "the-guide-at-lobster-lake",
    state = "ME",
    scene = Scene.LAKE_SHORE,
    place = "The shore of Lobster Lake",
    headlines = listOf(
        "Guide Reports Something Pale in the Shallows",
        "\"It Was Standing in the Water Watching Us\"",
        "Two Shots, No Blood",
        "Lobster Lake Keeps Its Old Story",
        "Something Big Walked Off Without a Sound",
    ),
    teasers = listOf(
        "A fishing guide paddling in at dusk saw something huge standing in the shallows of Lobster Lake.",
        "His client reached for the rifle in the canoe. The guide told him not to.",
        "The client fired twice anyway. Nothing fell, and nothing ran.",
        "It turned and walked into the spruce, and the guide says he never heard a branch break.",
        "Guides on the lake have told a story like it since the 1890s.",
    ),
    lead = "A fishing guide bringing a client in at dusk saw something huge standing in the shallows at the " +
        "far end of Lobster Lake, pale against the dark of the spruce. His client fired twice from the " +
        "canoe. Nothing fell and nothing ran. It turned, walked up the bank and into the trees, and the " +
        "guide says he never heard it go.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud of the bank where it climbed out: split hoofprints, wider than a man's two " +
                "hands, sunk deep and far apart.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The client's camera was recording when he fired. Two shots, a loon, the paddles, and from " +
                "whatever stood in the water, no sound at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the portage trail: a pale shape among the trees, glowing brighter than the " +
                "night around it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The guide's drawing of it, standing in the shallows: a huge head crowned with a wide spread " +
                "of antlers.",
            Witness(WitnessFigure.DECKHAND, "The guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on a spruce branch above the bank, higher than a man can reach: long, coarse, pale " +
                "hairs.",
        ),
    ),
    suspects = MAINE_SUSPECTS,
    answerId = SPECTER_MOOSE.id,
    solvedNote = "Hooves, antlers and a light of its own. The Specter Moose is still walking the shore of " +
        "Lobster Lake.",
)

private val THE_TOTE_ROAD = CaseDefinition(
    id = "the-tote-road",
    state = "ME",
    scene = Scene.TIMBER,
    place = "An old tote road in the woods north of Moosehead Lake",
    headlines = listOf(
        "Logging Crew Waits Out Something on the Road",
        "\"It Was Taller Than the Skidder\"",
        "Truck Lights Went Right Through It, Driver Says",
        "North Woods Crew Won't Work Late",
        "The Old Lumbermen's Story Comes Back",
    ),
    teasers = listOf(
        "A logging crew walking out at dusk found the tote road blocked by something standing in it.",
        "They took it for a moose at first. Then they saw how big it was.",
        "One of them swears the light from his headlamp went straight through it.",
        "They waited ten minutes. When they looked again, it wasn't there.",
        "The camp's old-timers say lumbermen saw the same thing in the 1890s.",
    ),
    lead = "A logging crew walking out to their trucks at dusk found the old tote road blocked by something " +
        "standing in it, pale and very tall. They took it for a moose until they saw how far it stood above " +
        "the alders. One of them says his headlamp shone right through it. They waited it out, and when " +
        "they looked again the road was empty.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft gravel where it stood: split hoofprints, bigger than any the crew had seen, " +
                "that go into the alders and stop.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A crewman's phone was recording a video. Wind, a chainsaw far off, someone whispering, and " +
                "from whatever stood in the road, nothing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera the landowner keeps on the gate: a pale shape on the road, glowing, with the " +
                "trees dark all round it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The crew boss's drawing of what blocked the road: a great head with antlers spread wider than " +
                "the road was.",
            Witness(WitnessFigure.FARMER, "The crew boss"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Snagged on the alders beside the road, well above head height: long, coarse, pale hairs.",
        ),
    ),
    suspects = MAINE_SUSPECTS,
    answerId = SPECTER_MOOSE.id,
    solvedNote = "Too tall for the road, silent and glowing. Whatever the lumbermen saw in the 1890s is " +
        "still out there.",
)

private val GRINDING_SEASON = CaseDefinition(
    id = "grinding-season",
    state = "LA",
    scene = Scene.PASTURE,
    place = "A cane field outside Thibodaux",
    headlines = listOf(
        "Cane Hauler Stops for Something in the Rows",
        "\"It Stood Up in My Headlights\"",
        "Long Night at the End of Harvest",
        "Driver Won't Run the Back Field After Dark",
        "Something Walked Out of the Cane",
    ),
    teasers = listOf(
        "A driver hauling cane after dark saw something step out of the rows onto the headland.",
        "He took it for a big dog until it stood up.",
        "It was taller than he is, he says, and its eyes shone back in his lights.",
        "It walked back into the cane without hurrying.",
        "He finished the field the next morning, in daylight.",
    ),
    lead = "Late in the grinding season, a driver hauling cane out of a back field after dark saw something " +
        "come out of the rows onto the headland ahead of him. He slowed for what he took to be a big dog. " +
        "Then it stood up, taller than he is, and looked back at his lights with two eyes that shone, " +
        "before it walked back into the cane.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft dirt of the headland: a neat line of dog prints, four toes and a pad with " +
                "claw marks ahead of them, bigger than any dog on the place could make.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The mill's night watchman had his phone out for the frogs. Under them, from out over the " +
                "fields, one long howl that rises and goes on.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A deer camera on the tree line at the end of the rows: two eyes glowing back out of the " +
                "dark, brighter than anything else in the picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The driver's drawing of what stood up in his lights: a big, heavy-shouldered figure on two " +
                "legs, with a dog's head and pointed ears.",
            Witness(WitnessFigure.FARMER, "The cane hauler"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on a cane stalk at the edge of the rows: a tuft of coarse, dark hair.",
        ),
    ),
    suspects = LOUISIANA_SUSPECTS,
    answerId = ROUGAROU.id,
    solvedNote = "A dog that stood up and looked back. The cane fields still have their Rougarou.",
)

private val THE_CAMP_ON_THE_BAYOU = CaseDefinition(
    id = "the-camp-on-the-bayou",
    state = "LA",
    scene = Scene.PINE_BARRENS,
    place = "A fishing camp on a bayou below Houma",
    headlines = listOf(
        "Grandmother's Story Comes Up the Bayou",
        "Kids Sneak Out, Run Back In",
        "\"Something Was Standing on the Far Bank\"",
        "Red Eyes Across the Water",
        "Family Camp Keeps the Porch Light On",
    ),
    teasers = listOf(
        "A grandmother at the family's fishing camp told the children a story to keep them in after dark.",
        "Two of them took a flashlight down to the dock anyway.",
        "Across the bayou, two eyes shone back at them, red in the beam.",
        "Then whatever it was stood up on two legs and walked off into the trees.",
        "Nobody at the camp has gone down to the dock after dark since.",
    ),
    lead = "At a family fishing camp down the bayou from Houma, a grandmother told the children the old " +
        "story the old people told her, to keep them in after dark. Two of them crept down to the dock " +
        "with a flashlight anyway. Across the water two eyes shone red in the beam. Whatever it was stood " +
        "up on two legs, taller than their father, and walked off into the trees.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud of the far bank, where it stood: big dog prints, four toes round a pad and the " +
                "marks of claws ahead of each one.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The children's uncle was recording the bullfrogs from the porch. Partway through, every frog " +
                "goes quiet, and a long howl comes over the water.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the camp's boat shed: two eyes glowing out of the dark across the bayou, " +
                "brighter than anything around them.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The older boy's drawing of what stood up on the bank: shaped like a big man, with a dog's " +
                "head and tall, pointed ears. His grandmother says that's how it looked when she was a girl.",
            Witness(WitnessFigure.BOY, "The boy with the flashlight"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Snagged on the palmettos on the far bank: coarse, dark hair, too long for a dog's.",
        ),
    ),
    suspects = LOUISIANA_SUSPECTS,
    answerId = ROUGAROU.id,
    solvedNote = "A dog's head, a man's height and eyes that shine red. The old story on the bayou was true.",
)

private val DOBOY_SOUND = CaseDefinition(
    id = "doboy-sound",
    state = "GA",
    scene = Scene.RIVER_TOWN,
    place = "The waterfront at Darien",
    headlines = listOf(
        "Shrimper Sees Humps in Doboy Sound",
        "Altie Back off the Darien Waterfront?",
        "Something Followed the Boat Home",
        "\"It Had Flippers,\" Says Shrimp Boat Crew",
        "Long Shape Passes the Shrimp Docks",
    ),
    teasers = listOf(
        "A shrimp boat coming in through Doboy Sound says something followed it up the river.",
        "Three humps, the crew says, keeping pace off the stern.",
        "The striker swears he saw a flipper come up and go down.",
        "It turned off into the marsh at the mouth of the Altamaha.",
        "A schooner captain told a Darien paper about the same thing in 1830.",
    ),
    lead = "A shrimp boat coming home through Doboy Sound at the end of the day says something long followed it " +
        "up the river toward the Darien docks: three humps in a line off the stern, keeping pace, and once " +
        "a flipper that came up and went down. Off the mouth of the Altamaha it turned away into the marsh.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The mudbanks along the waterfront walked at low tide. Fiddler crabs and a heron, and nothing " +
                "else: whatever it was never came out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The deckhand's phone, filming the gulls behind the boat: the engine, the gulls, then a splash " +
                "so heavy that every gull lifts at once.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the shrimp dock: a long, dark shadow under the brown water, sliding past the " +
                "pilings and gone.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The captain's drawing on the back of a fuel receipt: three humps in a row on the water.",
            Witness(WitnessFigure.DECKHAND, "The shrimp boat's captain"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Down the hull where it came alongside: a smear of thick, fishy slime.",
        ),
    ),
    suspects = GEORGIA_SUSPECTS,
    answerId = ALTAMAHA_HA.id,
    solvedNote = "Humps in the sound, a splash and slime on the hull. Altie still follows the boats home.",
)

private val THE_RICE_CANALS = CaseDefinition(
    id = "the-rice-canals",
    state = "GA",
    scene = Scene.PINE_BARRENS,
    place = "The old rice fields on the Altamaha delta",
    headlines = listOf(
        "Kayakers Turn Back in the Old Rice Canals",
        "\"Something Rolled Under Us\"",
        "Birders See More Than Birds on the Delta",
        "Marsh Paddle Ends in a Hurry",
        "What Swims in the Rice Canals?",
    ),
    teasers = listOf(
        "Two kayakers birding the old rice canals on the delta say something passed under them.",
        "The water bulged, they say, and both boats rocked in a flat calm.",
        "Then a row of humps came up between them and the bank.",
        "They paddled for the landing without a word.",
        "Darien has had stories like this since the 1830s.",
    ),
    lead = "Two kayakers birding the old rice canals on the Altamaha delta, below Darien, say the water bulged " +
        "under them in a flat calm and rocked both boats. Then a row of humps came up between them and the " +
        "bank, long and dark, and went down again.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The canal banks and dikes walked for a mile. Not one mark in the mud bigger than an otter's.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One kayaker's camera was recording the rails calling. Under them: a deep, heavy splash, and " +
                "the water slapping the boats.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera on a dike above the canal: a dark shadow sliding along under the surface, " +
                "as long as the canal is wide.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing from the landing: a row of humps standing up out of the canal, dark and smooth.",
            Witness(WitnessFigure.WOMAN, "The kayaker in front"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On her paddle blade, where it touched something: a film of slime that smells of fish.",
        ),
    ),
    suspects = GEORGIA_SUSPECTS,
    answerId = ALTAMAHA_HA.id,
    solvedNote = "Humps in the canal and slime on the paddle. The Altamaha-ha keeps to its marshes.",
)

private val THE_EDDY_BELOW_NEWPORT = CaseDefinition(
    id = "the-eddy-below-newport",
    state = "AR",
    scene = Scene.RIVER_TOWN,
    place = "The White River at Newport",
    headlines = listOf(
        "\"As Wide as a Car\"",
        "Grey Back Rises in the Eddy Again",
        "Newport Crowds Line the Riverbank",
        "Bridge Walkers Hear Something Bellow",
        "Whitey Is Back, Say Fishermen",
    ),
    teasers = listOf(
        "Two men fishing the big eddy below the Newport bridge say something grey came up beside their boat.",
        "As wide as a car, they say, and more of it kept coming up.",
        "It rolled, and went down with a sound they still can't describe.",
        "By evening there were cars parked all along the levee.",
        "A planter saw the same thing in this eddy in 1937.",
    ),
    lead = "Two men fishing the big eddy below the Newport bridge say the water swelled beside their boat and " +
        "something grey came up: a back as wide as a car, with more of it behind. It rolled, made a sound " +
        "like nothing they'd heard, and went down.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the sandbar across from the eddy: three-toed prints longer than a man's foot, claws dug in " +
                "at the front of each, going down into the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A man on the bridge was filming. Over the traffic: a long, low bellow, somewhere between a " +
                "cow's moo and a horse's neigh.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a boat ramp downstream: a huge grey shadow under the water, longer than the ramp, " +
                "moving upstream.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The older fisherman's drawing: a long back in humps, the water piling up in front of it.",
            Witness(WitnessFigure.DECKHAND, "The older fisherman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the boat's bow line: a flake of thick, grey hide, hard as a scale.",
        ),
    ),
    suspects = ARKANSAS_SUSPECTS,
    answerId = WHITE_RIVER_MONSTER.id,
    solvedNote = "A grey back, a bellow and three-toed prints. Whitey still comes up in the eddy below Newport.",
)

private val TOWHEAD_ISLAND = CaseDefinition(
    id = "towhead-island",
    state = "AR",
    scene = Scene.LAKE_SHORE,
    place = "A sandbar by Towhead Island, on the White River",
    headlines = listOf(
        "Something Came Ashore by Towhead Island",
        "Brush Flattened, Tracks Lead to the River",
        "Three Toes and Fourteen Inches",
        "Deputy Takes Plaster Casts on the Sandbar",
        "Campers Pack Up Before Dark",
    ),
    teasers = listOf(
        "Campers on a White River sandbar woke to something heavy pushing through the willows.",
        "In the morning the brush was flattened in a path down to the water.",
        "The tracks had three toes and were longer than a boot.",
        "A deputy came out with plaster to cast them.",
        "A sheriff found tracks like them on Towhead Island in July 1971.",
    ),
    lead = "Campers on a sandbar near Towhead Island, on the White River, woke in the night to something heavy " +
        "pushing through the willows. By morning the brush was flattened in a path wide enough for a truck, " +
        "running from the willows down into the river.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Pressed into the wet sand along the flattened path: three-toed prints fourteen inches long, " +
                "each with deep claw marks at the toes.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One camper left a phone recording to catch the owls. At three in the morning: a bellow from " +
                "the water, half a cow's moo and half a horse's neigh.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A hunter's camera across the channel: a great grey shadow under the water off the sandbar, " +
                "longer than the boat tied there.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The camper who saw it go in drew three humps, going down into the river one after another.",
            Witness(WitnessFigure.HIKER, "The camper who saw it go"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Snagged in the flattened willows: flakes of grey, crusty hide, hard as fish scales.",
        ),
    ),
    suspects = ARKANSAS_SUSPECTS,
    answerId = WHITE_RIVER_MONSTER.id,
    solvedNote = "Three toes, a bellow and grey hide on the willows. The White River Monster came ashore again.",
)

private val CARBUNCLE_POND = CaseDefinition(
    id = "carbuncle-pond",
    state = "RI",
    scene = Scene.LAKE_SHORE,
    place = "Carbuncle Pond, in Coventry",
    headlines = listOf(
        "Red Light on Carbuncle Pond",
        "\"Like a Coal Floating on the Water\"",
        "Night Anglers Leave Their Rods Behind",
        "Something Rose Out of the Kettle Pond",
        "The Old Coventry Story, Back Again",
    ),
    teasers = listOf(
        "Two night anglers on Carbuncle Pond say a red light came up out of the middle of the water.",
        "It rose higher than a man, on something long and dark.",
        "Then it turned toward them, and they saw the light was set in a head.",
        "They left their rods on the bank and went back for them in daylight.",
        "The pond is named for a story like this one, told since the 1890s.",
    ),
    lead = "Two friends fishing Carbuncle Pond after dark saw a red light come up out of the middle of the water " +
        "and rise higher than a man on something long and dark. It turned toward them, and the light, they " +
        "say, was set in a head. They left their rods on the bank.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The muddy shore walked all the way round the pond. Not one footprint, though the sedge is " +
                "pressed flat in a wide, smooth band down to the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them left a phone recording the frogs. When the light came up the frogs stopped, and " +
                "after that there's nothing at all: no splash, no sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A trail camera on the path in from the road: the trees lit red from off to one side, and one " +
                "bright point of light at the heart of it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The angler's drawing: a row of long, dark humps lying on the water.",
            Witness(WitnessFigure.DECKHAND, "The angler who saw it turn"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the sedge where it was pressed flat: a shed scale, dark green and as big as a " +
                "thumbnail.",
        ),
    ),
    suspects = RHODE_ISLAND_SUSPECTS,
    answerId = CARBUNCLE.id,
    solvedNote = "A red light, no sound and a shed scale. The Carbuncle still keeps its pond.",
)

private val CARBUNCLE_HILL = CaseDefinition(
    id = "carbuncle-hill",
    state = "RI",
    scene = Scene.TIMBER,
    place = "The woods under Carbuncle Hill",
    headlines = listOf(
        "Hiker Sees Red Glow Moving Through the Woods",
        "Something Lit Up the Trees on Carbuncle Hill",
        "\"It Was Low to the Ground, and It Was Moving\"",
        "Hiker Takes the Long Way Back to Her Car",
        "Coventry's Oldest Story Comes Out of the Woods",
    ),
    teasers = listOf(
        "A hiker coming down Carbuncle Hill at dusk saw a red glow among the trees.",
        "It lit the trunks around it as it moved, low to the ground.",
        "She took it for someone's lantern until it went over a stone wall without a sound.",
        "She went the other way, fast.",
        "The hill is named for a serpent with a glowing stone in its head.",
    ),
    lead = "A hiker coming down off Carbuncle Hill at dusk saw a red glow among the trees below the trail, " +
        "lighting the trunks around it. It moved low to the ground, slow and steady, and went over an old " +
        "stone wall without a sound. She took the long way back to her car.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The ground below the trail searched where the glow went: dead leaves pushed aside in a long, " +
                "curving swath, and not one footprint.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "She was recording a voice note when she saw it. Behind her breathing the woods are perfectly " +
                "quiet: not a step, not a rustle.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A hunter's camera on a stone wall below the hill: one frame, almost black, with a bright red " +
                "glow in the middle of it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing of what went over the wall: a long body bent into humps, low over the stones.",
            Witness(WitnessFigure.WOMAN, "The hiker on the hill"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Wedged in a crack in the wall where it crossed: a shed scale, dark and glossy.",
        ),
    ),
    suspects = RHODE_ISLAND_SUSPECTS,
    answerId = CARBUNCLE.id,
    solvedNote = "A glow, no tracks and a shed scale. Whatever named Carbuncle Hill is still on it.",
)

private val LIGHT_OVER_MAIN_STREET = CaseDefinition(
    id = "light-over-main-street",
    state = "IA",
    scene = Scene.RIVER_TOWN,
    place = "Downtown Van Meter",
    headlines = listOf(
        "Light Seen Crossing the Roofs at 1 A.M.",
        "Baker Sees Something on the Telephone Pole",
        "\"It Wasn't a Drone, It Climbed Down\"",
        "Main Street Loses a Night's Sleep",
        "Who's Up on the Rooftops?",
    ),
    teasers = listOf(
        "A baker opening up for the night saw a light going from roof to roof.",
        "She thought of burglars, and then it crossed the whole street in one go.",
        "It settled at the top of a telephone pole, she says, and the light swung round to her.",
        "It left a smell in the street that made her head swim.",
        "The oldest family in town says this has happened before.",
    ),
    lead = "A baker starting work at one in the morning saw a bright light moving along the roofs across " +
        "the street. She took it for a burglar with a flashlight until it crossed the street in one leap " +
        "and settled on top of a telephone pole. Something big was behind the light. It climbed down the " +
        "far side, and left a smell that made her head swim.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the flower bed at the foot of the pole: two tracks side by side, each with three " +
                "long toes pointing forward, like a bird's, but longer than a man's hand.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The bakery's doorbell camera was recording sound. Something heavy shifts on the roof across the " +
                "street, and a gutter creaks. Whatever it is never makes a call.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera somebody keeps on the alley for raccoons: a pale shape between the buildings, " +
                "glowing, far brighter than the streetlight behind it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The baker's drawing, on the back of a flour sack: a figure something like a man's, with great " +
                "wings opening out behind it.",
            Witness(WitnessFigure.WOMAN, "The baker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The pole and the roof edge gone over by daylight. No hair, no feathers, not a scrape of " +
                "anything, only a bad smell that was gone by noon.",
        ),
    ),
    suspects = IOWA_SUSPECTS,
    answerId = VAN_METER_VISITOR.id,
    solvedNote = "Three toes, great wings and a light of its own. " +
        "Van Meter had a visitor in 1903, and it seems to remember the way.",
)

private val THE_CAPPED_SHAFT = CaseDefinition(
    id = "the-capped-shaft",
    state = "IA",
    scene = Scene.PASTURE,
    place = "A farm by the old coal workings, outside Van Meter",
    headlines = listOf(
        "Farmer Hears Noise Under the Back Pasture",
        "Light Comes Up Out of the Ground",
        "\"There Were Two of Them, One Smaller\"",
        "Cattle Won't Graze Near the Old Mine",
        "Something Came Home Before Dawn",
    ),
    teasers = listOf(
        "The mine under his pasture closed generations ago. Something's moving in it.",
        "He went out to check the cattle and saw a light where there's no road.",
        "Two of them, he says, and the second was smaller.",
        "They went up over the trees as if the ground had let go of them.",
        "He's counted his cattle. They're all there, and all at the far fence.",
    ),
    lead = "A farmer whose back pasture runs over an old coal mine heard something moving underground, and " +
        "went out before dawn to see to the cattle. A bright light was standing in the grass where there's " +
        "no road and no lamp. Then there were two lights, one smaller than the other. They went up over the " +
        "trees in great leaps, and came back down just before sunrise.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud by the stock tank: big three-toed tracks, the toes long and spread forward from a " +
                "narrow heel. Beside them runs a second line, the same shape and half the size.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The farmer held his phone to the ground. Something shuffles and knocks loose stone a long way " +
                "down. In ten minutes there isn't one cry, call or growl.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "His deer camera on the fence line: a pale shape standing in the pasture, glowing so bright " +
                "that the grass around it is washed out.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The farmer's drawing of the bigger one as it rose: a body like a man's, hung between two great " +
                "wings.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The fence wire and the flattened grass, searched by hand. Cattle hair in plenty, and nothing " +
                "at all from whatever stood there.",
        ),
    ),
    suspects = IOWA_SUSPECTS,
    answerId = VAN_METER_VISITOR.id,
    solvedNote = "Two lights, two sets of three-toed tracks. " +
        "The town boarded up a mine on a pair of them in 1903. The boards haven't held.",
)

private val THUD_IN_THE_CORN = CaseDefinition(
    id = "thud-in-the-corn",
    state = "IA",
    scene = Scene.PASTURE,
    place = "A farm outside Bedford, Taylor County",
    headlines = listOf(
        "Something Comes Down in the Corn",
        "\"I Took It for a Buzzard\"",
        "Thud Heard Across Two Farms",
        "Nobody Wants to Walk the Back Forty",
        "What Landed Outside Bedford?",
    ),
    teasers = listOf(
        "A farmer watched a buzzard come down over his corn. It kept getting bigger.",
        "It never flapped once, he says, the whole way down.",
        "His wife heard the thud from the kitchen.",
        "The neighbors came to look, and stopped at the fence.",
        "The combine is still parked where he left it.",
    ),
    lead = "A farmer outside Bedford was watching what he took for a buzzard, high up over his corn. It " +
        "came down without flapping once, and it was a good deal bigger than a buzzard by the time it " +
        "reached the field. It landed with a thud that his wife heard from the kitchen. Nobody has cared " +
        "to go in and look.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The soft ground between the rows, walked from end to end. Broken stalks where something " +
                "heavy came down, and not one track leading in or out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The farmer left his phone recording on the fence post for an hour. Dry leaves, crickets, " +
                "the wind in the corn. Nothing calls, near or far.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the grain bin: a dark shadow crossing the tops of the corn, with nothing in the " +
                "frame to cast it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The farmer's drawing, on the back of a seed invoice: a great snake up in the sky, its body " +
                "bent in waves, with the corn a long way below it.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in a broken stalk: one hard, glossy scale as big as a thumbnail.",
        ),
    ),
    suspects = IOWA_SUSPECTS,
    answerId = FLYING_SERPENT.id,
    solvedNote = "No tracks, no sound and a scale in the corn. Bedford saw something like it come down in " +
        "1887, and nobody went to look then either.",
)

private val OVER_THREE_FIRES = CaseDefinition(
    id = "over-three-fires",
    state = "IA",
    scene = Scene.LAKE_SHORE,
    place = "Lake of Three Fires, near Bedford",
    headlines = listOf(
        "Campers Watch the Stars Go Out",
        "Something Long Passes Over the Lake",
        "\"It Took a Whole Minute to Go By\"",
        "Campground Empties by Midnight",
        "Who Turned Off the Stars?",
    ),
    teasers = listOf(
        "Two campers on the shore were counting stars when some of them went out.",
        "Whatever it was went over the water, low and in no hurry.",
        "Every frog on the lake stopped at once.",
        "They slept in the car, with the doors locked.",
        "The old-timers at the cafe in Bedford only nodded.",
    ),
    lead = "Two campers lying out on the shore of Lake of Three Fires saw the stars go dark in a line, " +
        "one after another, and come back again. Something was passing over, low above the water, and it " +
        "took its time. The frogs went quiet until it was gone.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The mud right round the swimming beach, checked at first light. Raccoons, a heron and the " +
                "campers themselves, and nothing else.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One camper was recording the frogs. They stop all at once, and for two minutes there is no " +
                "wingbeat, no cry and no splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The park's camera at the boat ramp: a dark shadow sliding over the moonlit water from one " +
                "bank to the other.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing by flashlight: a long snake in the air over the trees, bent in one curve after " +
                "another, its head held out in front.",
            Witness(WitnessFigure.HIKER, "The camper"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the picnic table in the morning, among the acorns: a single scale, hard and shiny, too " +
                "big for any fish in the lake.",
        ),
    ),
    suspects = IOWA_SUSPECTS,
    answerId = FLYING_SERPENT.id,
    solvedNote = "A shadow on the water and a scale on the table. It came down in the corn in 1887, and " +
        "it still goes over Taylor County.",
)

private val THE_EVENING_BOAT = CaseDefinition(
    id = "the-evening-boat",
    state = "NE",
    scene = Scene.RIVER_TOWN,
    place = "The old steamboat landing at Brownville",
    headlines = listOf(
        "Dinner Boat Has Company Coming In",
        "Something in the Clouds Over the Landing",
        "\"It Kept Pace With Us to the Dock\"",
        "River Cruise Ends With the Lights Off",
        "What Followed the Boat to Brownville?",
    ),
    teasers = listOf(
        "The evening boat was coming in to the landing when the crew looked up.",
        "It went into the low cloud and came out again, twice.",
        "The captain put out the deck lights, and it moved off.",
        "Half the passengers thought it was part of the cruise.",
        "River people told a story like this in steamboat days.",
    ),
    lead = "A dinner boat coming in to the old steamboat landing at Brownville had something over it for " +
        "the last half mile. It hung above the deck lights, slid up into the low cloud and came out again " +
        "on the other side. When the captain put the lights out, it drifted off across the Missouri.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The landing and the sandbar below it, searched at low water. Deer, a dog and the deckhands' " +
                "boots. Nothing else has touched the ground.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A passenger's video, with the sound turned up: the engine, the band, people asking each " +
                "other what it is. The thing itself never makes a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The landing's security camera: a dark shadow passing over the dock, the gangway and the " +
                "parked cars, and gone.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The deckhand's drawing on a dinner menu: a great snake up among the clouds, its body " +
                "rolling in waves, and the boat small underneath.",
            Witness(WitnessFigure.DECKHAND, "The deckhand"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the top deck, stuck in the wet paint of the rail: one large scale that flashes when it " +
                "is turned to the light.",
        ),
    ),
    suspects = NEBRASKA_SUSPECTS,
    answerId = FLYING_SERPENT.id,
    solvedNote = "A shadow on the dock and a scale on the rail. They told it on the Missouri in steamboat " +
        "days, and it still likes a lighted boat.",
)

private val THE_NIGHT_FREIGHT = CaseDefinition(
    id = "the-night-freight",
    state = "NE",
    scene = Scene.PASTURE,
    place = "The rail line through the Platte valley",
    headlines = listOf(
        "Night Freight Stops for Something Overhead",
        "\"It Was Longer Than My Truck\"",
        "Track Crew Sent Home Early",
        "Something Keeps Pace With the Grain Train",
        "What Flies the Platte Valley Line?",
    ),
    teasers = listOf(
        "A freight train stopped dead in open country, and not for a signal.",
        "The crew says something was keeping up with the engine.",
        "It crossed over the cab from one side to the other.",
        "The track foreman walked the line himself, and wrote it down.",
        "The railroad says it was a cloud.",
    ),
    lead = "The crew of a night freight in the Platte valley stopped their train in open country because " +
        "something was flying alongside the engine. It kept level with the cab for a mile or more, they " +
        "say, then crossed over the top to the other side. It was longer than a pickup truck, and it had " +
        "gone by the time the track foreman got there.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The ballast and the soft ditch on both sides, walked with a lantern for half a mile. Cattle " +
                "and a coyote, both old. Nothing fresh at all.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The cab recorder, after the engine is shut down: hot metal ticking, the wind in the fence, " +
                "the crew whispering. No cry of any kind from above.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The engine's forward camera: the rails in the headlight, and a dark shadow pouring across " +
                "them from left to right.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The foreman took it down from the engineer, and drew it in his track log: a long snake in " +
                "the air beside the train, all loops and bends.",
            Witness(WitnessFigure.FARMER, "The track foreman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the roof of the cab, wedged under a bolt: a hard, shiny scale, bigger than a thumbnail.",
        ),
    ),
    suspects = NEBRASKA_SUSPECTS,
    answerId = FLYING_SERPENT.id,
    solvedNote = "Nothing on the ground, and a scale on the roof. The men who built this line are said to " +
        "have sung about something like it.",
)

private val THE_BRINE_BOAT = CaseDefinition(
    id = "the-brine-boat",
    state = "UT",
    scene = Scene.LAKE_SHORE,
    place = "The south shore of the Great Salt Lake",
    headlines = listOf(
        "Brine Shrimp Crew Comes In Early",
        "Something Surfaced off the South Shore",
        "\"It Went From the Water to the Sky\"",
        "Skipper Leaves His Boom Behind",
        "What Lit Up the Lake at Sunrise?",
    ),
    teasers = listOf(
        "A shrimp boat came home at sunrise with nothing in the hold.",
        "It went under twice, the crew says, and the third time it took off.",
        "The skipper has worked this lake for twenty years. He left his gear out there.",
        "It was so bright in the sun that nobody could look straight at it.",
        "There are no fish in that lake. Nobody on the boat is calling it a fish.",
    ),
    lead = "A brine shrimp boat came in to the south shore at sunrise with its boom still out on the " +
        "lake, floating round a streak of eggs. Something came up beside it, the crew says, shining " +
        "so brightly that they had to look away. It dived twice. The third time it came up, it kept " +
        "going, into the air and off toward the islands.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Where the mud meets the salt: big prints with a claw at the end of every toe, in two rows, " +
                "with a wide drag mark down the middle.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The boat's radio was left open on the way in. An idling engine, small waves on the hull, the " +
                "crew talking low. Nothing out there calls.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera that counts birds on the shore: one frame with a pale, glowing shape in it, too " +
                "bright to make out an edge.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The skipper's drawing, in the back of the logbook: something in the air over the boat, with " +
                "great wings held out wide.",
            Witness(WitnessFigure.DECKHAND, "The skipper"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the one length of boom they hauled in: a thick flake of salt crust, curved like a " +
                "piece of bowl, with every color in it when it is turned to the light.",
        ),
    ),
    suspects = UTAH_SUSPECTS,
    answerId = STANSBURY_MONSTER.id,
    solvedNote = "At home in the water and in the air, and crusted with salt from the one to the other. Two " +
        "hunters watched it here for three days in 1903.",
)

private val THE_SWITCHBACKS = CaseDefinition(
    id = "the-switchbacks",
    state = "UT",
    scene = Scene.RIDGE,
    place = "The trail on Stansbury Island, Tooele County",
    headlines = listOf(
        "Riders Turn Back on the Island Trail",
        "\"The Whole Hillside Lit Up\"",
        "Something Is Sunning Itself on the Rocks",
        "Trail Register Has a Strange New Entry",
        "Who Left Salt on the High Trail?",
    ),
    teasers = listOf(
        "Two mountain bikers took it for a sheet of metal, until it moved.",
        "It was lying on the rocks in the sun, they say, and it got up.",
        "Its shadow crossed the trail ahead of them, and they turned around.",
        "The register at the trailhead has a page nobody wants to sign under.",
        "The old lake line runs along that slope. Something has been sitting on it.",
    ),
    lead = "Two mountain bikers on the Stansbury Island trail saw something flash on the slope above " +
        "them and took it for a sheet of metal. Then it stood up. They say it ran a few steps along " +
        "the rocks, dropped off the edge and was in the air before they had their bikes turned " +
        "around.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dust of the trail where it ran: clawed prints, far bigger than any dog's, on either " +
                "side of a long scrape.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One rider's helmet camera, with the sound turned up: tires on gravel, hard breathing, the " +
                "wind. Whatever is above them never makes a cry.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera set out for bighorn sheep: a pale shape on the rocks before dawn, glowing " +
                "as if it had its own light.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of a trail map: something dropping off the ridge with a pair of huge wings " +
                "opening over it.",
            Witness(WitnessFigure.HIKER, "The first rider"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the rock where it had been lying: a flake of salt as thick as a thumb, with a rainbow " +
                "sheen, a long way above the water.",
        ),
    ),
    suspects = UTAH_SUSPECTS,
    answerId = STANSBURY_MONSTER.id,
    solvedNote = "Claws, wings and a crust of salt, up on the rocks of its own island. The two men who saw it " +
        "in 1903 measured the tracks, too.",
)

private val THE_STOCK_TANK = CaseDefinition(
    id = "the-stock-tank",
    state = "UT",
    scene = Scene.PASTURE,
    place = "A ranch outside Grantsville",
    headlines = listOf(
        "Grantsville Rancher Is One Calf Short",
        "Horses Won't Go Near the Stock Tank",
        "Something Drank the Tank Dry",
        "\"The Yard Light Was Off. It Was Still Bright\"",
        "What Came In off the Lake?",
    ),
    teasers = listOf(
        "The stock tank was full at supper and empty by morning.",
        "Every horse on the place was packed into the far corner.",
        "She counted the calves three times. There's one missing.",
        "The gate was shut, and the fence isn't down anywhere.",
        "There was white grit all round the tank, and the cattle were licking it up.",
    ),
    lead = "A rancher outside Grantsville got up in the night because the horses were kicking at the " +
        "fence. Something big and pale was at the stock tank, she says, drinking. It lifted off over " +
        "the barn toward the lake before she could get her boots on. In the morning the tank was " +
        "empty and she was one calf short.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud round the stock tank: two rows of deep clawed prints, with something heavy " +
                "dragged along between them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The baby monitor in the calving shed ran all night. Hooves, a loose gate chain, the horses " +
                "blowing. No howl, no scream, no voice of any kind.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the barn, at ten past three: a pale glow beside the tank, with the yard light " +
                "off and no moon.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The rancher's drawing, on a feed store calendar: something going up over the barn roof, its " +
                "wings wider than the barn.",
            Witness(WitnessFigure.WOMAN, "The rancher"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the rim of the tank: a piece of hard white salt crust that shines pink, green and " +
                "blue. The rancher puts out no salt that looks like it.",
        ),
    ),
    suspects = UTAH_SUSPECTS,
    answerId = STANSBURY_MONSTER.id,
    solvedNote = "A missing calf and salt on the rim of the tank. In 1903 it was said to have carried off a " +
        "horse.",
)

private val THE_COOKOUT = CaseDefinition(
    id = "the-cookout",
    state = "AZ",
    scene = Scene.PASTURE,
    place = "A guest ranch outside Wickenburg",
    headlines = listOf(
        "Screams Break Up Guest Ranch Cookout",
        "\"The Horses Heard It Before We Did\"",
        "Wranglers Find the Corral Gate Kicked Down",
        "Guests Ask to Sleep in the Main House",
        "What's Out Past the Corral?",
    ),
    teasers = listOf(
        "The singing had just started when something out in the dark joined in.",
        "Eleven horses went through one gate, and not one would go back.",
        "The cook has been there thirty years. He banked the fire and went inside.",
        "It was going round the ranch, a guest says, not coming toward it.",
        "Three nights running now, and always after moonrise.",
    ),
    lead = "A guest ranch outside Wickenburg was having its Saturday cookout when something began to " +
        "scream out past the corral. The horses broke the gate down. A wrangler rode out with a lamp and saw " +
        "something slip away through the brush, and the next night it was back, on the other side of the ranch.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft dirt by the broken gate, on top of the hoofprints: round prints, four toes and a " +
                "broad pad, and no claw marks.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A guest was filming the singing. Two verses in, there's a scream from the dark, high and long, " +
                "and then another, and then the horses.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the feed shed: something low and long going by behind the water trough, no " +
                "higher than the second rail.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The wrangler's drawing, on the back of a trail map: a cat, low to the ground, with a long tail.",
            Witness(WitnessFigure.FARMER, "The wrangler"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck in the gatepost: a stiff, pale thorn as long as a finger. At the thick end it has a " +
                "soft little root, like a hair's.",
        ),
    ),
    suspects = ARIZONA_SUSPECTS,
    answerId = CACTUS_CAT.id,
    solvedNote = "Out past the corral, every big cactus has a fresh slash at its foot, and the oldest have been " +
        "licked clean. It was doing its rounds, and it was having a lovely time.",
)

private val THE_STAR_PARTY = CaseDefinition(
    id = "the-star-party",
    state = "AZ",
    scene = Scene.RIDGE,
    place = "The foothills north of Tucson",
    headlines = listOf(
        "Astronomy Club Packs Up Early",
        "\"It Wasn't Coming From the Sky\"",
        "Stargazers Leave a Telescope Behind",
        "Something Is Crossing the Foothills at Night",
        "Who Screamed at the Star Party?",
    ),
    teasers = listOf(
        "Fourteen people were looking up. The trouble was lower down.",
        "They had their lights off, for the stars. They put them on again.",
        "The club's president went back for the telescope in daylight, with a friend.",
        "It went right between the tripods, one member says.",
        "The club has met up there for nine years and never heard a thing.",
    ),
    lead = "An astronomy club was up in the foothills north of Tucson with its lights off when something " +
        "screamed from the rocks below. It came up the slope, they say, passed between the telescopes in " +
        "the dark and went off along the ridge, still screaming. Nobody stayed for Saturn.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dust between the tripod marks: a line of round prints, each with four toes and a wide " +
                "pad. No claws show in any of them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One member was dictating notes on Jupiter. Behind her voice, a shrill scream goes up, stops, " +
                "and goes up again farther along the ridge.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera left taking pictures of the stars caught the foot of one frame too: something low and " +
                "long, blurred, going past the tripod legs.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by red flashlight, beside a chart of Saturn's moons: a cat with a long back and a long tail.",
            Witness(WitnessFigure.WOMAN, "The club's president"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the padding of a telescope case: one long, stiff thorn, pale as straw, with a hair's " +
                "root at the end of it.",
        ),
    ),
    suspects = ARIZONA_SUSPECTS,
    answerId = CACTUS_CAT.id,
    solvedNote = "It was on its way home from a long night, and the telescopes were in the road. The cactus below " +
        "the ridge has been cut at the base, as neatly as with a knife.",
)

private val THE_NIGHT_WATERING = CaseDefinition(
    id = "the-night-watering",
    state = "AZ",
    scene = Scene.RIVER_TOWN,
    place = "A garden street in Florence",
    headlines = listOf(
        "Florence Gardeners Keep Their Doors Shut",
        "Something Was in the Yard at Two in the Morning",
        "\"I Thought It Was the Neighbors\"",
        "Every Dog on the Street Is Under a Bed",
        "Who's Going Over the Garden Walls?",
    ),
    teasers = listOf(
        "He waters at night to beat the heat. He's going to let the garden go dry.",
        "It went along the top of the wall as if it did so every night.",
        "Three neighbors called to complain about the noise. It wasn't him.",
        "The dogs didn't bark. They went under the beds.",
        "It has been seen at one end of the street, then the other, a few nights apart.",
    ),
    lead = "A retired mail carrier in Florence was watering the garden at two in the morning when something " +
        "screamed on the other side of the wall. It came over the top, crossed the yard, and went out over the far " +
        "wall into the next one. The neighbors heard it go down the whole street, one garden at a time.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Across the wet flowerbed, clear as a stamp: round prints, four toes set round a broad pad, with " +
                "no claw marks in front.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A neighbor's doorbell recorded it: the hose running, a gate, and a piercing scream that slides up " +
                "at the end.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera over a carport, two doors down: something long and low crossing the drive, under the " +
                "bumper of the parked car.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The gardener drew it on a seed packet: a long, low cat, with its tail out behind it.",
            Witness(WitnessFigure.GRANDFATHER, "The gardener"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "In the cuff of his gardening glove: a hard, pale thorn with a needle's point. The other end is a " +
                "root, like a plucked hair.",
        ),
    ),
    suspects = ARIZONA_SUSPECTS,
    answerId = CACTUS_CAT.id,
    solvedNote = "The old cactus at the end of the street was slashed four nights ago, and by now it had turned to " +
        "something stronger. The cat had come back for its drink.",
)

private val BEHIND_THE_GYM = CaseDefinition(
    id = "behind-the-gym",
    state = "VT",
    scene = Scene.TIMBER,
    place = "The old sandpit, Northfield",
    headlines = listOf(
        "School Dance Ends in a Stampede for the Gym",
        "\"We Thought It Was a Teacher\"",
        "Something Came Out of the Trees at the Sandpit",
        "Northfield Students Won't Go Back for Their Coats",
        "Who Was at the Sandpit on Friday?",
    ),
    teasers = listOf(
        "Six students slipped out of the dance. They came back in much faster.",
        "The band stopped playing. Nobody had asked it to.",
        "It walked up to them, they say, as if it had been invited.",
        "Four coats and a guitar are still out there.",
        "Their parents heard a story like it, at the same school.",
    ),
    lead = "Six students slipped out of a dance in Northfield and went down to the old sandpit in the trees. " +
        "They were back inside within the quarter hour, white as paper. Something had come out of the woods and " +
        "walked right up to them, they say, and it was no one they knew.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the loose sand, going in and coming out: a line of cloven prints, each one split down the " +
                "middle.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them was recording the guitar. Halfway through the song there's a long, high screech from " +
                "the trees, and then a lot of running.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The school's camera over the back field: well behind the last of the students, a blurred figure, " +
                "standing upright at the edge of the trees.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of a dance ticket: a person's shape, but with a pig's ears and a flat, round snout.",
            Witness(WitnessFigure.HIKER, "One of the students"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Snagged on the zipper of a coat they left behind: a tuft of coarse hair. None of the six has hair " +
                "like it.",
        ),
    ),
    suspects = VERMONT_SUSPECTS,
    answerId = NORTHFIELD_PIGMAN.id,
    solvedNote = "The grass round the sandpit was trampled flat, the same as in 1971. The Pigman never could stay " +
        "away from a dance.",
)

private val THE_WASHBOWL_ROAD = CaseDefinition(
    id = "the-washbowl-road",
    state = "VT",
    scene = Scene.RIDGE,
    place = "The road by the Devil's Washbowl",
    headlines = listOf(
        "Driver Brakes Hard by the Devil's Washbowl",
        "\"It Looked at Me Over the Hood\"",
        "Third Near Miss on the Same Bend",
        "Plumber Takes the Long Way Home Now",
        "What's Crossing the Washbowl Road?",
    ),
    teasers = listOf(
        "She was doing twenty. She says that's the only reason she missed it.",
        "It put a hand on the hood, she says, and then it was gone.",
        "The last driver to see it took it for a hitchhiker, for a second or so.",
        "There's one bend where the headlights don't reach the bottom of the hollow.",
        "The tow truck driver asked to be paid in advance.",
    ),
    lead = "A plumber driving home late past the Devil's Washbowl braked for something in the road. It stood in " +
        "the headlights, she says, put a hand on the hood of her van as if to steady it, and went off down the " +
        "bank into the rocks. She's the third driver to stop on that bend this fall.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Down the soft bank below the bend: cloven hoofprints, one in front of the other, sunk deep at " +
                "the toes.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "She left her phone recording on the dash. A shrill screech starts up in the hollow, and seems to go " +
                "right round the van.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A hunter's camera by the brook, the same night: a smear of a figure, upright, going between the rocks.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on an invoice: somebody standing in a pair of headlights, with a round snout and pointed " +
                "ears, like a pig's.",
            Witness(WitnessFigure.WOMAN, "The plumber"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the van's front grille: several long, coarse hairs. She'd washed the van that morning.",
        ),
    ),
    suspects = VERMONT_SUSPECTS,
    answerId = NORTHFIELD_PIGMAN.id,
    solvedNote = "Below the bend there's a dry place under the rocks, with a bed of straw in it, and the straw is " +
        "fresh. The Pigman is still at home in the Washbowl.",
)

private val THE_TRASH_CANS = CaseDefinition(
    id = "the-trash-cans",
    state = "VT",
    scene = Scene.PASTURE,
    place = "A hill farm above Northfield",
    headlines = listOf(
        "Northfield Farmer Puts On the Porch Light, Regrets It",
        "\"I Went Out to Chase Off a Raccoon\"",
        "Something's Been at the Trash on the Hill",
        "Farm Dog Declines to Investigate",
        "Who's Going Through the Cans at Midnight?",
    ),
    teasers = listOf(
        "It had the lid off already, he says, and had set it down neatly.",
        "He had a broom with him. He left it there.",
        "The dog is eleven and afraid of nothing. It was under the stove.",
        "Four farms along the hill have lost their trash this month.",
        "He has started leaving the porch light on, and the curtains shut.",
    ),
    lead = "A farmer on the hill above Northfield heard his trash cans go over at midnight and went out with a " +
        "broom, expecting a raccoon. He put on the porch light. Whatever was bent over the cans straightened up, " +
        "looked at him, and went off across the pasture without any hurry.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Round the cans and off across the mud by the gate: split hoofprints. He keeps hens, and nothing " +
                "with hooves.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The baby monitor in the back bedroom picked it up: the cans going over, the porch door, and then a " +
                "thin, high screech, a long way up the hill.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera he put up for foxes at the henhouse: something walking by upright, too blurred and too " +
                "close to make out.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "He drew it on a feed bill: it stands like a man, and it has a pig's snout and a pig's ears.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the rim of the biggest can, where something leaned in: a few stiff, coarse hairs.",
        ),
    ),
    suspects = VERMONT_SUSPECTS,
    answerId = NORTHFIELD_PIGMAN.id,
    solvedNote = "It took the apple peelings, the stale bread and half a pie, and left the rest. Fifty years on, the " +
        "Pigman still does his rounds on the hill.",
)

private val THE_APPLES_ON_THE_PORCH = CaseDefinition(
    id = "the-apples-on-the-porch",
    state = "FL",
    scene = Scene.TIMBER,
    place = "A house on the woods east of Sarasota",
    headlines = listOf(
        "Something Is Taking the Apples",
        "Three Nights on the Back Porch",
        "\"I Could Smell It Before I Saw It\"",
        "Widow Says Visitor Isn't a Bear",
        "Porch Raider Leaves a Stink Behind",
    ),
    teasers = listOf(
        "A woman east of Sarasota says something has come to her back porch three nights running.",
        "It takes the apples she keeps out there, and nothing else.",
        "She says it squatted on the steps to eat them, its arms nearly on the ground.",
        "The smell, she says, was like a skunk that had rolled in rotten eggs.",
        "In 2000 someone near here mailed the sheriff two photos of the same thing.",
    ),
    lead = "A woman living on the edge of the woods east of Sarasota says something has been coming to her " +
        "back porch for three nights to take the apples she keeps out there. Last night she turned the " +
        "light on. It was squatting on the steps, shaggy and reddish, with arms down to the boards, and " +
        "the whole porch reeked.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the sand at the foot of the steps: big, deep prints, the big toe set off to the side " +
                "like a thumb.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "She had her phone recording through the screen door. The porch light clicking on, then a " +
                "scream, high and sudden, and branches cracking as it went.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Her grandson's camera over the steps: a figure standing up on two legs at the edge of the " +
                "light, stooped, its arms hanging past its knees.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Her drawing: something hunched on the steps, with a high, domed head and long arms " +
                "reaching down to the porch.",
            Witness(WitnessFigure.GRANDMOTHER, "The woman with the porch"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long, reddish, matted hairs caught in the screen door. The bag still stinks when it's " +
                "sealed.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = SKUNK_APE.id,
    solvedNote = "Apples, a stink and arms down to the ground. Sarasota's sheriff got a letter just like this in 2000.",
)

private val THE_AIRBOAT_TOUR = CaseDefinition(
    id = "the-airboat-tour",
    state = "FL",
    scene = Scene.PINE_BARRENS,
    place = "The Big Cypress, near Ochopee",
    headlines = listOf(
        "Airboat Tour Gets More Than It Paid For",
        "Tourists Film Figure on a Hammock",
        "\"The Smell Hit Us First\"",
        "Something Crossed the Sawgrass",
        "Everglades Guide Has Seen It Before",
    ),
    teasers = listOf(
        "An airboat tour out of Ochopee cut its engine by a hammock, and the smell rolled over them.",
        "Then something stood up in the trees, reddish and shaggy.",
        "The guide says it walked off stooped over, its arms swinging nearly to the mud.",
        "Half the boat was filming. Half the boat was being sick over the side.",
        "Ochopee has a whole research headquarters for this. It sells T-shirts.",
    ),
    lead = "An airboat tour out of Ochopee cut its engine beside a hammock in the Big Cypress, and a stench " +
        "rolled over the boat. Then something stood up among the trees, shaggy and reddish, and walked " +
        "off into the cypress stooped over, its long arms swinging.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the marl at the edge of the hammock: deep prints, much bigger than a man's, sunk well " +
                "into the mud.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A tourist's video: someone retching over the side, the guide saying to keep still, and " +
                "then from the trees a scream that has the whole boat yelling.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the hammock, set out for deer: a figure upright on two legs between the " +
                "cabbage palms, stooped, with very long arms.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The guide's drawing: hunched, round-shouldered, the head high and domed, the arms " +
                "longer than the legs.",
            Witness(WitnessFigure.DECKHAND, "The airboat's guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Long reddish hairs on the sawgrass where it went in. They smell as bad as the tourists " +
                "said.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = SKUNK_APE.id,
    solvedNote = "Shaggy, stooped and foul. The Skunk Ape is still out in the Big Cypress.",
)

private val THE_CALF_AT_THE_POND = CaseDefinition(
    id = "the-calf-at-the-pond",
    state = "FL",
    scene = Scene.LAKE_SHORE,
    place = "A farm pond outside Esto",
    headlines = listOf(
        "Calf Dragged Into Farm Pond",
        "One Track Had Only Two Toes",
        "Farmer Says It Was as Long as His Truck",
        "Esto's Old Gator, Back Again?",
        "Something Is Bellowing in the Pond",
    ),
    teasers = listOf(
        "A farmer outside Esto says a calf was dragged off the bank of his pond last night.",
        "The drag marks run straight into the water.",
        "One of the tracks beside them had only two toes.",
        "He says what he saw at dusk was as long as his pickup.",
        "Esto has thrown a festival for Two-Toed Tom since 1987.",
    ),
    lead = "A farmer outside Esto went down to his pond at dusk to look for a calf. He found drag marks " +
        "going into the water, and out on the pond, something long and dark lying still on the surface, " +
        "as long as his pickup. Then it went under without a ripple.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Clawed prints in the mud either side of a broad tail drag. One front foot has left only " +
                "two toe marks, every step.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His phone, left recording on the porch: after midnight, one long, low bellow out on the " +
                "pond, so deep the phone can barely hold it.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera at the cattle gate: something very long and very low sliding down the bank " +
                "into the water.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: an alligator, plain enough, but he's drawn his pickup next to it, and it's " +
                "longer.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the fence wire by the water: a scale off a back, as big as the palm of his hand.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = TWO_TOED_TOM.id,
    solvedNote = "Two toes on one foot and a calf gone. Pap Haines lost his mules the same way, they say.",
)

private val THE_JON_BOAT = CaseDefinition(
    id = "the-jon-boat",
    state = "FL",
    scene = Scene.PINE_BARRENS,
    place = "A cypress swamp on the Choctawhatchee",
    headlines = listOf(
        "Something Lifted the Boat",
        "Fishermen Bumped by Giant in the Swamp",
        "\"It Was Longer Than We Were\"",
        "Swamp Gator Shrugs Off a Shot",
        "Panhandle Anglers Head for the Bank",
    ),
    teasers = listOf(
        "Two men fishing a cypress swamp on the Choctawhatchee say something came up under their boat.",
        "It lifted the bow clean out of the water.",
        "When it surfaced beside them, it was longer than the boat.",
        "One of them fired at it. It didn't seem to notice.",
        "There's an old story about a gator that bullets wouldn't stop.",
    ),
    lead = "Two men fishing from a jon boat in a cypress swamp off the Choctawhatchee say something came up " +
        "under them and lifted the bow out of the water. It surfaced beside the boat, longer than the " +
        "boat, and when one of them fired at it, it sank away as if nothing had happened.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On a mudbank where they pulled out: clawed prints either side of a deep tail drag, and " +
                "one foot with only two toes.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A recording from the bank that night: a bellow, long and low, rolling out over the " +
                "swamp, and the frogs going quiet after it.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A game camera on a cypress knee: a long, low back moving through the shallows, the " +
                "length of the frame.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The younger one's drawing: an alligator's long snout and ridged back, with the boat drawn " +
                "small beside it.",
            Witness(WitnessFigure.HUNTER, "The man who fired"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Wedged in a gouge on the boat's hull: a thick, ridged scale.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = TWO_TOED_TOM.id,
    solvedNote = "Two toes, a bellow and a bullet that did nothing. Two-Toed Tom is still in the swamp.",
)

private val PINK_AS_BOILED_SHRIMP = CaseDefinition(
    id = "pink-as-boiled-shrimp",
    state = "FL",
    scene = Scene.RIVER_TOWN,
    place = "The St. Johns at Jacksonville",
    headlines = listOf(
        "\"Pink as a Boiled Shrimp\"",
        "Head Rears Out of the St. Johns",
        "Dinner Cruise Sees Something in the River",
        "Long Neck Seen off the Riverwalk",
        "Pinky Is Back, Say Boaters",
    ),
    teasers = listOf(
        "Passengers on a dinner cruise on the St. Johns say a head rose out of the river beside them.",
        "It came up on a long neck, higher than the rail.",
        "It was pink, they say. Pink like a boiled shrimp.",
        "Then it slid back under, and the river went flat.",
        "Five people fishing near here saw the same thing in May 1975.",
    ),
    lead = "Passengers on a dinner cruise on the St. Johns at Jacksonville say a head rose out of the river " +
        "beside the boat, up on a long neck, as high as the rail. It was pink, they say, the pink of a " +
        "boiled shrimp. It looked them over and slid back under.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The riverbank searched for a mile each way. Nothing came out of the water: not a mark " +
                "in the mud.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A passenger's video: the band playing, someone shouting to look, and a heavy splash that " +
                "rocks the boat.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a marina dock: something long and low moving just under the surface, a wake " +
                "spreading behind it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The captain's drawing: humps in the water behind, and the long neck up in front.",
            Witness(WitnessFigure.DECKHAND, "The cruise's captain"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Smeared down the hull where it surfaced: a thick, fishy slime.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = PINKY.id,
    solvedNote = "A long neck, a splash and that pink. Jacksonville has called it Pinky since 1975.",
)

private val LAKE_GEORGE_AT_DAWN = CaseDefinition(
    id = "lake-george-at-dawn",
    state = "FL",
    scene = Scene.LAKE_SHORE,
    place = "Lake George, near Astor",
    headlines = listOf(
        "Fishing Guide Sees Neck Rise at Dawn",
        "Something Big in Lake George",
        "Astor's Monster, Seen Again",
        "Clients Ask for Their Money Back",
        "\"It Wasn't a Manatee\"",
    ),
    teasers = listOf(
        "A fishing guide on Lake George says a long neck rose out of the mist at dawn.",
        "Behind it, he says, the water humped up like something huge rolling over.",
        "He has seen plenty of manatees. He says this wasn't one.",
        "His clients asked to go back to the dock.",
        "People around Astor have told of something in this water since 1953.",
    ),
    lead = "A fishing guide on Lake George, where the St. Johns opens out above Astor, says a long neck rose " +
        "out of the mist at dawn with a head on it the size of a man's. Behind it the water humped up " +
        "twice. Then all of it went down together, and his clients asked to go in.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The shore for a mile either side walked at low water. Nothing came out: not a track.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The guide's phone, filming: the mist, the outboard ticking over, and one enormous " +
                "splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the fish camp's dock: a long, low shape just under the surface, passing " +
                "slowly.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: two humps out on the water, and the long neck up in front of them.",
            Witness(WitnessFigure.DECKHAND, "The fishing guide"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the boat's side, where its wake hit: a film of slime that wouldn't rinse off.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = PINKY.id,
    solvedNote = "Humps, a neck and a splash. Pinky came up the river to Lake George.",
)

private val THREE_TOES_ON_THE_BEACH = CaseDefinition(
    id = "three-toes-on-the-beach",
    state = "FL",
    scene = Scene.LAKE_SHORE,
    place = "Clearwater Beach",
    headlines = listOf(
        "Giant Tracks Come Up Out of the Gulf",
        "Three Toes on Clearwater Beach",
        "Beach Walkers Follow Tracks to the Surf",
        "\"Like a Penguin, but Taller Than Me\"",
        "Clearwater's Old Visitor Returns",
    ),
    teasers = listOf(
        "Early walkers on Clearwater Beach found huge three-toed tracks coming up out of the Gulf.",
        "Each one is fourteen inches long, and they go up the beach and back into the water.",
        "A man fishing off the beach before dawn says he saw what made them.",
        "It waddled, he says, like a penguin. A penguin taller than him.",
        "The same tracks turned up here in February 1948.",
    ),
    lead = "Early walkers on Clearwater Beach found huge three-toed tracks coming up out of the Gulf, up " +
        "the sand to the dunes and back down into the water. A man fishing off the beach before dawn " +
        "says he saw what made them: upright, waddling, as tall as he is.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the wet sand: three long toes splayed forward from a narrow heel, fourteen inches " +
                "long, in a line from the surf to the dunes.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The fisherman's phone, in his pocket: waves, his reel ticking, and then one heavy splash " +
                "off the sandbar.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on a lifeguard tower: a short, broad figure standing upright on the sand, " +
                "rocking from side to side as it goes.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "His drawing: a fat bird standing up straight, with flippers for wings and a little head.",
            Witness(WitnessFigure.GRANDFATHER, "The man fishing off the beach"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "At the end of the tracks: a short, stiff, dark feather, not like any gull's.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = GIANT_PENGUIN.id,
    solvedNote = "Three toes, a waddle and a feather. Clearwater's giant penguin came back out of the Gulf.",
)

private val OVER_THE_SUWANNEE = CaseDefinition(
    id = "over-the-suwannee",
    state = "FL",
    scene = Scene.LAKE_SHORE,
    place = "The Suwannee River below Old Town",
    headlines = listOf(
        "Pilot Spots Giant Bird on the Suwannee",
        "\"It Had Flippers, Not Wings\"",
        "Three-Toed Tracks on a River Sandbar",
        "Something Waddled Into the Suwannee",
        "Crop Duster Circles Back for a Second Look",
    ),
    teasers = listOf(
        "A crop-duster pilot flying low along the Suwannee says something was standing on a sandbar.",
        "He circled back. It was a bird, he says, standing up, as tall as a man.",
        "It had flippers instead of wings, and it waddled into the river.",
        "Three-toed tracks on the sandbar match what Clearwater found in 1948.",
        "A naturalist said he saw the same thing from a plane here that November.",
    ),
    lead = "A crop-duster pilot flying low along the Suwannee below Old Town says something was standing on a " +
        "sandbar: a great grey bird, upright, as tall as a man, with flippers where its wings should " +
        "be. He circled back for a better look, and it waddled down into the river.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the sandbar: a line of huge bird tracks, three long toes forward, going down into " +
                "the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A kayaker's camera, round the bend: the plane's engine, and then a great splash from " +
                "upriver.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera at a boat ramp, the night before: an upright figure, short and heavy, rocking " +
                "as it walks the bank.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The pilot's drawing: a fat, upright bird with short flippers held out from its sides.",
            Witness(WitnessFigure.FARMER, "The crop-duster pilot"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the sandbar by the tracks: a stiff, short, scale-like feather.",
        ),
    ),
    suspects = FLORIDA_SUSPECTS,
    answerId = GIANT_PENGUIN.id,
    solvedNote = "Flippers, three toes and a waddle. Sanderson saw it from the air over the Suwannee in 1948.",
)

private val THE_LOG_LANDING = CaseDefinition(
    id = "the-log-landing",
    state = "WI",
    scene = Scene.TIMBER,
    place = "A log landing outside Three Lakes",
    headlines = listOf(
        "Logging Crew Finds Its Landing Torn Up",
        "\"It Shoved the Log Pile Over\"",
        "Something Heavy Came Through the Cut Overnight",
        "Crew Boss Wants to Know Who Moved His Logs",
        "Sawyers Start Late, and in Pairs",
    ),
    teasers = listOf(
        "A crew came in at first light to find a stack of pine logs pushed over and scattered.",
        "The bark was scraped off some of them, down low, in long stripes.",
        "No machine had been moved, and no truck had been in.",
        "The night watchman heard it happen and stayed in his truck.",
        "The crew boss has asked everyone to stop leaving lunch in the skidder.",
    ),
    lead = "A logging crew came in at first light to find a stack of pine logs shoved over and rolled across the " +
        "landing. No machine had been moved. The night watchman had heard it from his truck, something heavy " +
        "grunting and pushing in the dark, and he had decided to stay in his truck.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the churned mud round the logs: broad prints with deep claw marks ahead of them, and the groove " +
                "of a tail dragged between.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The watchman's phone, held up to a crack in the window: a deep roar that climbs, hangs over the " +
                "trees and dies away.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the fuel tank caught one frame: something low and heavy, on all fours, going past the " +
                "bottom of the picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The watchman's drawing, done on the back of a load slip: a pair of thick, curving horns. He says he " +
                "didn't wait to see more.",
            Witness(WitnessFigure.FARMER, "The night watchman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck fast in a pine log at knee height: a stiff grey spike as long as a hand, with a dark, sharp " +
                "tip.",
        ),
    ),
    suspects = WISCONSIN_SUSPECTS,
    answerId = HODAG.id,
    solvedNote = "Claws, horns and a spike left in the wood. The lumberjacks always said the Hodag was still out " +
        "there.",
)

private val THE_FRIDAY_FISH_FRY = CaseDefinition(
    id = "the-friday-fish-fry",
    state = "WI",
    scene = Scene.LAKE_SHORE,
    place = "A supper club on Pelican Lake",
    headlines = listOf(
        "Something Got Into the Fish Fry",
        "Supper Club Loses a Whole Barrel of Fryer Grease",
        "\"It Licked the Barrel Clean\"",
        "Diners Asked to Leave by the Front Door",
        "Friday Night Crowd Hears It From the Bar",
    ),
    teasers = listOf(
        "A supper club cook went out the back on Friday night and found the grease barrel on its side, empty.",
        "The barrel had been full, and it takes two men to tip it.",
        "Half the dining room heard the noise. The other half says it was the polka.",
        "Whatever it was went off along the shore toward the reeds.",
        "The fish fry will go ahead as usual next Friday.",
    ),
    lead = "The cook at a lakeside supper club went out the back during the Friday fish fry and found the grease " +
        "barrel tipped over and licked clean. Something big was moving off along the shore, taking its time. " +
        "The cook went back in, locked the door and turned up the polka.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Along the wet sand behind the kitchen: wide prints, each with long claw marks, on either side of a " +
                "dragging tail.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The polka band was recording its set. Between two numbers, from outside, comes a long, rising roar, " +
                "and somebody drops a tray.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The boat landing's camera, looking along the shore: a thick, low shape on four legs, nose to the " +
                "ground.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The cook's drawing, on an order pad: a pair of horns, gone over so hard the pen went through.",
            Witness(WitnessFigure.WOMAN, "The supper club cook"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Wedged in a split stave of the grease barrel: a long, stiff grey spine, dark at the point and sharp " +
                "enough to draw blood.",
        ),
    ),
    suspects = WISCONSIN_SUSPECTS,
    answerId = HODAG.id,
    solvedNote = "It came for the fish fry and left a spike in the barrel. The Hodag has always had an appetite.",
)

private val NINE_WHITE_DUCKS = CaseDefinition(
    id = "nine-white-ducks",
    state = "IN",
    scene = Scene.LAKE_SHORE,
    place = "A farm pond outside Columbia City",
    headlines = listOf(
        "Farm Pond Down to Two Ducks",
        "\"There Were Nine of Them on Sunday\"",
        "Something Is Eating Well in Whitley County",
        "Family Asks Who, or What, Took the Ducks",
        "Pond Closed to Swimmers Until Further Notice",
    ),
    teasers = listOf(
        "A family had nine white ducks on Sunday. By Thursday they had two, and those won't go near the water.",
        "Nobody saw a fox, and there wasn't a feather on the grass.",
        "One duck was there, and then there was a ring of ripples.",
        "The dock has been shoved a yard to the left.",
        "The remaining ducks have moved onto the porch.",
    ),
    lead = "A family outside Columbia City had nine white ducks on their pond on Sunday. By Thursday there were two, " +
        "and those had moved onto the porch and wouldn't be talked down. There were no feathers on the grass and " +
        "no hole in the fence. The dock had been pushed a yard to the left.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud by the dock: broad, heavy prints, each with a row of long claw marks dug in at the front.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A baby monitor, left on the porch for the ducks. Crickets for an hour, then one enormous splash and " +
                "the slap of ripples on the dock.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the fence post caught something broad and low hauling out at the water's edge, half " +
                "hidden by the cattails.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The son's drawing: a big round hump on four stick legs. He says it was much bigger than the paper.",
            Witness(WitnessFigure.BOY, "The family's son"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Jammed under the edge of the dock: a hard, ridged plate as wide as a saucer, worn smooth on one side.",
        ),
    ),
    suspects = INDIANA_SUSPECTS,
    answerId = BEAST_OF_BUSCO.id,
    solvedNote = "A shell, a splash and seven missing ducks. They tried ducks as bait for Oscar in 1949, too.",
)

private val ACROSS_THE_BEAN_FIELD = CaseDefinition(
    id = "across-the-bean-field",
    state = "IN",
    scene = Scene.PASTURE,
    place = "A bean field near Blue Lake",
    headlines = listOf(
        "Something Flattened a Lane Through the Beans",
        "Farmer Finds a Path He Didn't Make",
        "\"It Went Straight Through the Fence\"",
        "Bean Field Crossed Overnight, Slowly",
        "Neighbors Rule Out the Combine",
    ),
    teasers = listOf(
        "A lane as wide as a kitchen door, pressed flat through forty rows of beans.",
        "It starts at one pond and ends at another, and it doesn't go round anything.",
        "The fence in the middle was pushed over, not cut.",
        "A neighbor's dog followed the trail halfway and came home.",
        "By the farmer's reckoning, whatever it was took most of the night.",
    ),
    lead = "A farmer near Blue Lake walked out to check his beans and found a lane pressed flat through them, as " +
        "wide as a kitchen door, from the pond on one side to the ditch on the other. The fence in between had " +
        "been leaned on until it gave up. Nothing had been eaten, and nothing had been in a hurry.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Down both sides of the flattened lane, close together: wide prints with long claws that dug in at " +
                "every step.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The farmer left his phone on a fence post by the ditch. Wind in the beans, a long quiet, and then a " +
                "splash like a dropped engine block.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The deer camera at the field's edge has eleven frames of the same thing: something low and wide, " +
                "barely clearing the beans, getting very slightly closer.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A neighbor's drawing, from her kitchen window: a round hump, like an upturned bowl, going along on four " +
                "short legs. She didn't have her glasses on.",
            Witness(WitnessFigure.GRANDMOTHER, "The neighbor across the road"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the wire of the flattened fence: a thick, dark plate with rings in it like a tree's, as " +
                "tough as horn.",
        ),
    ),
    suspects = INDIANA_SUSPECTS,
    answerId = BEAST_OF_BUSCO.id,
    solvedNote = "Claws, a shell and no hurry at all. Some said Oscar had got away to another lake. He may still " +
        "be going.",
)

private val THE_STARING_CONTEST = CaseDefinition(
    id = "the-staring-contest",
    state = "TN",
    scene = Scene.RIDGE,
    place = "A rock shelter near Jamestown",
    headlines = listOf(
        "Hikers Lose Staring Contest",
        "\"It Did Not Blink\"",
        "Two Campers Give Up a Perfectly Good Campsite",
        "Something on the Plateau Won't Give Way",
        "Couple Timed It: Three Minutes Exactly",
    ),
    teasers = listOf(
        "Two hikers were cooking under a rock overhang when they saw they had company.",
        "It stood at the edge of the firelight and looked at them. They looked back.",
        "One of them had a watch on. It went on for three minutes.",
        "They left the beans.",
        "The beans were still there in the morning. It hadn't come for the beans.",
    ),
    lead = "Two hikers were cooking supper under a rock overhang near Jamestown when they noticed something at the " +
        "edge of the firelight, looking at them. Nobody moved. By one hiker's watch it was three minutes before " +
        "somebody gave way, and it was the hikers. They walked out in the dark and left the beans on the stove.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the sand under the overhang: three long toes to a print, splayed forward, like a big bird's. Both " +
                "feet side by side, and dug in.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One hiker had been recording the crickets. The crickets stop. For three minutes there's the stove, " +
                "somebody swallowing, and nothing else at all.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera above the shelter has it from behind: something standing upright, quite still, " +
                "facing the fire.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The hiker's drawing: a lump on two thin legs, with a scribble of hair on top. She says that's as much " +
                "as she'd like to remember.",
            Witness(WitnessFigure.WOMAN, "The hiker with the watch"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "On the sand where it stood: two hard, flat scales, one black and one a light yellow.",
        ),
    ),
    suspects = TENNESSEE_SUSPECTS,
    answerId = CREATURE_OF_THE_CUMBERLANDS.id,
    solvedNote = "Three minutes, face to face. It did just the same to two scouts in 1794, and they had a sword.",
)

private val THE_LEAF_BLOWER = CaseDefinition(
    id = "the-leaf-blower",
    state = "TN",
    scene = Scene.TIMBER,
    place = "A laurel thicket near Wartburg",
    headlines = listOf(
        "Trail Crew Startles Something, and the Other Way Round",
        "Leaf Blower Abandoned on Mountain Trail",
        "\"Straight Up, and Straight Down Again\"",
        "Volunteers Decline to Finish the Last Half Mile",
        "Laurel Thicket Has Somebody Living in It",
    ),
    teasers = listOf(
        "A volunteer started a leaf blower beside a laurel thicket, and something in there took it badly.",
        "It went straight up in the air, came down on the same spot, and stood there.",
        "Then it left, stopping every few yards to turn round and look at them.",
        "The leaf blower is still up there, if anyone wants it.",
        "The crew leader has marked the trail \"mostly clear\".",
    ),
    lead = "A trail crew near Wartburg was clearing leaves when a volunteer started the blower next to a laurel " +
        "thicket. Something jumped straight up out of the leaves, came down where it started, and looked at him. " +
        "Then it backed off into the laurel, turning round every few yards as if it might come back.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the bare dirt he'd just cleared: two sets of long, three-toed prints like a very large bird's, one " +
                "landed right on top of the other.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Video from a phone in someone's shirt pocket. The blower cuts out, and then there's no cry and no " +
                "growl, only five people breathing.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The trail counter's camera caught it leaving: an upright shape between the laurel stems, turned to look " +
                "back.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the volunteer on the back of the work plan: a lump, two thin legs and some hair sticking up. " +
                "The hair may have been the wind.",
            Witness(WitnessFigure.HIKER, "The volunteer with the blower"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the laurel bark at waist height: a stiff scale as big as a thumbnail, brown and black.",
        ),
    ),
    suspects = TENNESSEE_SUSPECTS,
    answerId = CREATURE_OF_THE_CUMBERLANDS.id,
    solvedNote = "Up eight feet and down on the same spot, just as the Knoxville Gazette had it.",
)

private val UNDER_THE_PORCH = CaseDefinition(
    id = "under-the-porch",
    state = "AL",
    scene = Scene.PASTURE,
    place = "A farmhouse outside Cullman",
    headlines = listOf(
        "Seven Coonhounds Refuse to Come Out",
        "\"These Dogs Have Treed Bears\"",
        "Something Screamed Down by the Creek",
        "Owner Now Sleeping With Seven Hounds",
        "Prize Pack Retires to Under the Porch",
    ),
    teasers = listOf(
        "A pack of seven coonhounds went under a porch on Tuesday night. They're still there.",
        "Whatever screamed did it once, from the creek. Then it did it again from the barn.",
        "The barn is a quarter mile from the creek. It took about as long as it takes to say so.",
        "The owner has been passing biscuits through the steps.",
        "Two of the dogs have ribbons for bravery.",
    ),
    lead = "A man outside Cullman keeps seven coonhounds that aren't afraid of anything. On Tuesday night " +
        "something screamed down by the creek, then screamed again behind the barn, a quarter mile off, before " +
        "he'd got his boots on. All seven dogs went under the porch, and biscuits haven't moved them.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground by the creek: big, broad prints with claw marks ahead of the toes. The next set is " +
                "a very long way from the first.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The owner's doorbell camera, sound only. A high scream, like a woman's. Then seven dogs going down " +
                "a set of steps at once.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the feed bin caught something big going by low, on all fours, and already leaving the " +
                "picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The owner's mother saw it from the kitchen. Her drawing is a great scribble of hair with four legs " +
                "under it.",
            Witness(WitnessFigure.GRANDMOTHER, "The owner's mother"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Snagged on the barbed wire behind the barn: a hank of long, coarse hair. None of the hounds has any " +
                "that long.",
        ),
    ),
    suspects = ALABAMA_SUSPECTS,
    answerId = WHITE_THANG.id,
    solvedNote = "One scream, a lot of hair, and gone before the boots were on. The White Thang never did hurt " +
        "anybody. Try telling the dogs.",
)

private val THE_BEST_NAP_IN_YEARS = CaseDefinition(
    id = "the-best-nap-in-years",
    state = "AL",
    scene = Scene.TIMBER,
    place = "The woods near Oneonta",
    headlines = listOf(
        "Turkey Hunter Wakes Up With Company",
        "\"I Thought It Was My Brother-in-Law\"",
        "Something Slept Beside Him All Afternoon",
        "Hunter Reports Best Nap in Years, With Reservations",
        "The Leaves Were Still Warm",
    ),
    teasers = listOf(
        "A turkey hunter sat down against an oak, shut his eyes, and woke up leaning on something.",
        "It was warm, it was breathing, and it was a good deal bigger than he was.",
        "He kept his eyes shut and counted to a hundred. It got up at sixty.",
        "There's a hollow pressed in the leaves next to where he sat, as long as a sofa.",
        "He didn't get a turkey.",
    ),
    lead = "A turkey hunter near Oneonta sat down against an oak and nodded off. He woke up leaning on something " +
        "warm that was breathing slowly. He kept his eyes shut and counted. At sixty it got up, stretched and " +
        "left, and a minute later something screamed on the next ridge. He'd like to know who he was sleeping next to.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the bare dirt between the roots: a pair of wide prints, side by side, with the claws stretched " +
                "right out in front.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "He'd left a recorder running for turkeys. Two sets of snoring. One stops. Then, from far off, a long, " +
                "high scream.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the next tree shows his boots, and past them something long and low, walking off on four " +
                "legs.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "He opened one eye, once. His drawing is a big mess of hair going away on four thin legs.",
            Witness(WitnessFigure.HUNTER, "The turkey hunter"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "All down the left sleeve of his jacket: long, coarse hairs, enough to stuff a cushion.",
        ),
    ),
    suspects = ALABAMA_SUSPECTS,
    answerId = WHITE_THANG.id,
    solvedNote = "They tell the same story in Winston County: a man fell asleep against a tree, and the White Thang " +
        "lay down beside him. It didn't hurt him, either.",
)

private val THE_DUMMY_TOURIST = CaseDefinition(
    id = "the-dummy-tourist",
    state = "CO",
    scene = Scene.RIDGE,
    place = "A gift shop outside Silverton",
    headlines = listOf(
        "Shop's Dummy Tourist Is Missing",
        "Mannequin Taken, Fudge Untouched",
        "\"He Never Did Anybody Any Harm\"",
        "Plastic Visitor Vanishes From Parking Lot",
        "Owner Offers Reward for a Man in Plaid Shorts",
    ),
    teasers = listOf(
        "The mannequin stood outside the shop for eleven summers, in plaid shorts, with a camera and a map.",
        "The bench he was leaning on is gone too.",
        "Whoever took him left the till, the fudge and the good binoculars.",
        "There's a smooth stripe down the parking lot, and the gravel in it is shiny.",
        "Live tourists are asked to stop standing in his spot for photos.",
    ),
    lead = "For eleven summers a mannequin in plaid shorts stood outside a gift shop near Silverton, holding a map " +
        "and looking lost. On Sunday night he went, bench and all. Nothing was stolen from the shop. A smooth stripe " +
        "runs across the parking lot where he stood, straight as a ruler, and it's slippery.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Not one footprint in the gravel, coming or going. Only the stripe, as smooth as if somebody had " +
                "ironed it.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The shop's alarm records sound. Crickets, a creak from the bench, and then no bench. Nothing calls or " +
                "growls. The crickets don't come back.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The parking lot camera has one frame of it: something big lying low along the ground, going out of the " +
                "bottom of the picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The shop owner looked out at the wrong moment. Her drawing is nearly all mouth, with a dot for an eye.",
            Witness(WitnessFigure.WOMAN, "The shop owner"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Scraped off the gravel: a thick, clear slime, as slick as axle grease. It took two days to get it " +
                "off the spatula.",
        ),
    ),
    suspects = COLORADO_SUSPECTS,
    answerId = SLIDE_ROCK_BOLTER.id,
    solvedNote = "In 1910 a ranger was said to have put out a dummy tourist for the Slide-Rock Bolter, packed with " +
        "explosives. This one was only full of sawdust. It may be disappointed.",
)

private val AVALANCHE_IN_AUGUST = CaseDefinition(
    id = "avalanche-in-august",
    state = "CO",
    scene = Scene.TIMBER,
    place = "A campground near Lake City",
    headlines = listOf(
        "Avalanche Reported, No Snow Involved",
        "Something Mowed Down the Spruces in One Go",
        "\"It Went Down This Side and Up the Other\"",
        "New Clearing Appears Overnight",
        "Campground Gains a View",
    ),
    teasers = listOf(
        "Campers woke to find a lane through the spruces, sixty feet wide and as straight as a street.",
        "All the trees are lying the same way, and every one of them is greasy.",
        "The lane runs down one side of the gulch and carries on up the other.",
        "It missed the campground by about the length of a picnic table. It took the picnic table.",
        "The county road crew says it wasn't them, but they'd like to know how it was done.",
    ),
    lead = "Campers near Lake City woke to a new view. A lane as wide as a street had been mown through the spruces " +
        "overnight, down one side of the gulch and up the other, with every tree laid flat the same way. One picnic " +
        "table is missing, along with somebody's guidebook.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "No tracks anywhere in the lane. The dirt between the stumps has been pressed flat and polished, and " +
                "nothing has walked on it.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A camper recorded the creek to help her sleep. No roar, no cry, no voice of any kind. Just a long, soft " +
                "rush going by, and then the creek again.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera, found under a spruce. The last thing it took is a dark shape pressed low to the " +
                "slope, much too wide for the frame.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A boy who'd got up for a drink of water drew what he saw go by: an enormous mouth, and not much else.",
            Witness(WitnessFigure.BOY, "The boy who got up for a drink"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "All down the flattened trunks: a clear, sticky slime that smells of old bacon. The squirrels are " +
                "sliding off it.",
        ),
    ),
    suspects = COLORADO_SUSPECTS,
    answerId = SLIDE_ROCK_BOLTER.id,
    solvedNote = "Down one side, up the other, and grease all the way. The book of 1910 says whole draws of spruce " +
        "have gone like that.",
)

private val GOATS_ON_THE_ROOF = CaseDefinition(
    id = "goats-on-the-roof",
    state = "CT",
    scene = Scene.PASTURE,
    place = "A goat farm near Colchester",
    headlines = listOf(
        "Eleven Goats on Barn Roof, Refuse to Come Down",
        "\"They Know Something\"",
        "Night Yells Upset Dairy Herd",
        "Farmer Milks on a Ladder",
        "Goat Farm Asks: What Was That?",
    ),
    teasers = listOf(
        "The goats went up on Friday night. Nobody knew they could.",
        "Something yelled in the back field, and the whole herd was on the roof before it had finished.",
        "The farmer, his wife and his brother all saw it. They've described three different animals.",
        "The fence is bent in, not out.",
        "The cheese has been excellent, the farmer says, but he'd like his ladder back.",
    ),
    lead = "On Friday night something yelled in the back field of a goat farm near Colchester, and eleven goats went " +
        "up on the barn roof. They haven't come down. The farmer, his wife and his brother all got a look at it by " +
        "flashlight, and they aren't speaking, because each of them saw a different animal.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "By the bent fence: broad, heavy prints with a row of claw marks in front. The farmer's own dog has " +
                "looked at them and gone home.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The baby monitor in the kidding pen. A long, high yell that goes up at the end, and then a great many " +
                "hooves on sheet metal.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the gate has it going by with its head down: something heavy, low to the ground, on all " +
                "fours.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The brother's drawing: a hunched thing on four legs with its shoulders up. The other two say that's not " +
                "it at all, except for the hunch and the legs.",
            Witness(WitnessFigure.FARMER, "The farmer's brother"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "In the bent wire: a tuft of coarse, dark hair. It isn't goat. The goats have been asked.",
        ),
    ),
    suspects = CONNECTICUT_SUSPECTS,
    answerId = GLAWACKUS.id,
    solvedNote = "A bear, a panther or a lion? In 1939 nobody could agree either, and they called it the Glawackus.",
)

private val FORTY_SEARCHERS = CaseDefinition(
    id = "forty-searchers",
    state = "CT",
    scene = Scene.TIMBER,
    place = "The woods behind Hebron",
    headlines = listOf(
        "Forty Searchers Find Each Other",
        "Hunt for Mystery Beast Ends in Cocoa",
        "\"It Was Behind Us the Whole Time\"",
        "Search Party Followed Home",
        "Volunteers Out All Night, Beast Out Longer",
    ),
    teasers = listOf(
        "Forty volunteers went into the woods in a line. They came out in a circle.",
        "Two trained hounds picked up the scent, thought about it, and got back in the truck.",
        "In the morning there was one set of tracks on top of everybody else's.",
        "It ate the sandwiches.",
        "A second search is planned, with more sandwiches.",
    ),
    lead = "Something has been yelling in the woods behind Hebron, so on Saturday forty people with flashlights went " +
        "to look for it. They found each other, several times. When it got light they saw that something had been " +
        "walking along behind them all night, and it had stopped by the truck and eaten the sandwiches.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On top of eighty boot prints: one line of big, wide paw marks, each with its claws out, keeping about " +
                "ten feet behind the last person.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Somebody left a walkie-talkie switched on. \"Did you hear that?\" Then a high, blood-curdling yell, and " +
                "then forty people saying they did.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "Thirty-nine pictures of searchers going past, and a fortieth of something low and heavy on four legs, " +
                "bringing up the rear.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The last person in the line looked round, once. She's drawn a big, hunched shape on all fours, with its " +
                "head down.",
            Witness(WitnessFigure.WOMAN, "The last person in the line"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the sandwich wrapper with mustard: a few long, dark, wiry hairs.",
        ),
    ),
    suspects = CONNECTICUT_SUSPECTS,
    answerId = GLAWACKUS.id,
    solvedNote = "Two hundred people went out after the Glawackus in 1939, with hounds, and none of them caught it " +
        "either.",
)

private val ELEVEN_EXTRA_CHICKENS = CaseDefinition(
    id = "eleven-extra-chickens",
    state = "DE",
    scene = Scene.PASTURE,
    place = "A chicken farm near Millsboro",
    headlines = listOf(
        "Thief Leaves Eleven Chickens",
        "\"These Aren't Ours\"",
        "Farm Broken Into, Comes Out Ahead",
        "Hens Returned, Reason Unknown",
        "Police Seek Whoever Isn't Missing Any Chickens",
    ),
    teasers = listOf(
        "The farm had 4,000 chickens on Monday. On Tuesday it had 4,011.",
        "The gate was opened, the chickens were put inside, and the gate was shut again.",
        "Whatever it was screamed first, so they'd know.",
        "The new hens are in good health and won't say where they've been.",
        "The farmer has asked it to stop, or at least to bring feed.",
    ),
    lead = "Somebody has been breaking into a chicken farm near Millsboro and leaving chickens. It's eleven so far. " +
        "Each time there's a terrible scream from the tree line, then the latch goes, and in the morning there's one " +
        "more hen than there ought to be. Nobody for miles is missing any.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "By the gate: big, bare footprints, sunk deep in the mud. They're deeper on the way in, with the chicken.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The henhouse alarm picked it up: one long, high scream, a pause, and a latch being closed very gently.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The gate camera shows something tall going by on two legs, with a hen under its arm. The hen looks calm.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The farmer's drawing, done on a feed bill: a great stooped thing, all back and shoulders, with its head " +
                "hung forward.",
            Witness(WitnessFigure.FARMER, "The farmer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the latch: a pinch of coarse hair. It smells of smoke and wet ground.",
        ),
    ),
    suspects = DELAWARE_SUSPECTS,
    answerId = SELBYVILLE_SWAMP_MONSTER.id,
    solvedNote = "In 1964 people drove out to see the Swamp Monster and threw it chickens. It seems it has been " +
        "meaning to give them back.",
)

private val CONES_IN_THE_CYPRESS = CaseDefinition(
    id = "cones-in-the-cypress",
    state = "DE",
    scene = Scene.PINE_BARRENS,
    place = "A road crew's yard near Gumboro",
    headlines = listOf(
        "Sixty Traffic Cones Found Up Trees",
        "Road Crew Asks for Day Shift",
        "\"It Screamed, and We Went Home\"",
        "Resurfacing Delayed by Noises",
        "Cones Put Back, Taken Again",
    ),
    teasers = listOf(
        "Every night the crew locks up sixty cones. Every morning they're in the cypresses.",
        "They've been stacked by size, which the foreman says is more than his crew ever does.",
        "Something screams at nine o'clock, so the crew has started knocking off at ten to.",
        "The road roller has been moved a foot to the left. Nobody knows how.",
        "The county has offered to buy it a high-visibility vest.",
    ),
    lead = "A road crew near Gumboro keeps losing its traffic cones. They're locked in the yard at night, something " +
        "screams from the wet woods behind it, and in the morning all sixty are up in the cypress trees in neat " +
        "stacks. The foreman wants to know who's doing it, and whether they'd like a job.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Across a patch of fresh asphalt: a line of huge bare footprints, pressed in deep. The crew has had to " +
                "do that bit again.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The night watchman's phone: frogs, then a high scream that goes on much too long, then no frogs.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "One frame from the yard camera. Something is walking off upright, on two legs, with a stack of cones as " +
                "tall as it is.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The foreman drew it on the back of a work order: a big hunched shape, bent over as if the ceiling were " +
                "low. There wasn't a ceiling.",
            Witness(WitnessFigure.FARMER, "The foreman"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the tar on one cone: long, coarse hairs, matted together. The lab has asked for the cone back too.",
        ),
    ),
    suspects = DELAWARE_SUSPECTS,
    answerId = SELBYVILLE_SWAMP_MONSTER.id,
    solvedNote = "The man in the raccoon coat hung it up in 1964. The Swamp Monster was there before him, and it's " +
        "still at work.",
)

private val UNOFFICIAL_STATE_RECORD = CaseDefinition(
    id = "unofficial-state-record",
    state = "IL",
    scene = Scene.PASTURE,
    place = "A high school track near Fairfield",
    headlines = listOf(
        "Triple Jump Record Falls Overnight",
        "Nobody Entered, Somebody Won",
        "\"We'd Like It to Try Out\"",
        "Fifty Feet, No Name Given",
        "Coach Asks Sand Pit Intruder to Come Forward",
    ),
    teasers = listOf(
        "The sand was raked on Thursday evening. By Friday morning somebody had jumped fifty feet into it.",
        "The coach has measured it four times and sat down twice.",
        "The night custodian heard a yell, a thump, a thump and a thump.",
        "It can't be a record, the league says, without a birth certificate.",
        "The hurdles were all still standing. Something had gone over the lot.",
    ),
    lead = "Somebody got onto the track of a high school near Fairfield in the night and did fifty feet in the " +
        "triple jump. That would win the state meet. There was no meet. The coach isn't angry. The coach would like " +
        "to know what year it's in, and whether it has a physical on file.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the raked sand: prints a good deal like a dog's, only broader. The coach counted the toes, and then " +
                "had the team count them. Six.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The scoreboard microphone had been left on. One thin, high shriek goes out over the empty bleachers, " +
                "and then there's a thump.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera over the equipment shed got two great round eyes, shining, about as high as a hurdle. In the " +
                "next picture they're twice as high.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The custodian's drawing: a lump with three legs. The coach asked if one was a tail. The custodian has " +
                "underlined all three.",
            Witness(WitnessFigure.GRANDFATHER, "The night custodian"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The whole pit put through a sieve. Sand, a hair tie and a 1988 penny. Whatever jumped left nothing of itself.",
        ),
    ),
    suspects = ILLINOIS_SUSPECTS,
    answerId = ENFIELD_MONSTER.id,
    solvedNote = "Fifty feet in three jumps is just what it did in 1973. The Enfield Monster has kept in shape.",
)

private val SCRATCHING_AT_THE_DOOR = CaseDefinition(
    id = "scratching-at-the-door",
    state = "IL",
    scene = Scene.RIVER_TOWN,
    place = "A quiet street in Carmi",
    headlines = listOf(
        "Whole Street Kept Up by Scratching",
        "It Wants In",
        "Somebody at the Door, Nobody at the Door",
        "Dogs Decline to Investigate",
        "Residents Asked Not to Answer",
    ),
    teasers = listOf(
        "It starts at number 2 at ten o'clock and does every front door on the street.",
        "It scratches low down, waits, and moves on. It's very patient.",
        "Eleven dogs live on the street. On Tuesday all eleven were under the same bed.",
        "One household has put out a second doormat.",
        "The mail carrier says it isn't the mail carrier.",
    ),
    lead = "Every night at ten, something scratches at the front doors of a quiet street in Carmi, one after " +
        "another, down one side and up the other. When people look out it's gone, a long way, very fast. It hasn't " +
        "done any harm. It just seems to be looking for somebody.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the flower bed by number 9: prints like a big dog's, until you count the toes. There are six on every foot.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From a doorbell: scratching, a pause, more scratching. Somebody inside says \"Who is it?\" and it shrieks.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The doorbell camera at number 14 is all glare. Two big round eyes are shining straight into it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the boy at number 9, who looked through the mail slot. It's mostly legs, as that was the view. " +
                "He drew three.",
            Witness(WitnessFigure.BOY, "The boy at number 9"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "All fourteen doors dusted and swabbed. Long scratches in the paint, and nothing in them. Not a hair, not a flake.",
        ),
    ),
    suspects = ILLINOIS_SUSPECTS,
    answerId = ENFIELD_MONSTER.id,
    solvedNote = "It scratched at a door in 1973 and was shot at for it. The Enfield Monster still seems to think " +
        "somebody will ask it in.",
)

private val PADDLE_BOAT_AGROUND = CaseDefinition(
    id = "paddle-boat-aground",
    state = "KS",
    scene = Scene.LAKE_SHORE,
    place = "A city pond near Newton",
    headlines = listOf(
        "Paddle Boat Runs Aground, Ground Leaves",
        "Swan No. 4 Beached in Middle of Pond",
        "Couple Stranded on Something for Six Minutes",
        "City Says Pond Has No Sandbar",
        "\"Then It Went Out From Under Us\"",
    ),
    teasers = listOf(
        "The pond is nine feet deep where the swan boat ran aground. The city has checked.",
        "They had paid for half an hour and would like six minutes back.",
        "The boat was stuck fast, and then, very gently, it was put down.",
        "The ducks have asked for the other pond.",
        "The rental stand has added a line to the form.",
    ),
    lead = "A swan-shaped paddle boat ran aground on Saturday in the middle of a city pond near Newton. The pond is " +
        "nine feet deep there. The couple aboard sat high and dry for six minutes, and then whatever they were on " +
        "swam away. The city says there's no sandbar. It has been out in Swan No. 2 to look.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The whole bank walked, a full lap. Duck, duck, goose, and one lost sandal. Nothing big went in or came out.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From a phone on the boat: \"Are you pedaling?\" \"I'm pedaling.\" Then one enormous, slow splash, and " +
                "nobody says anything.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the rental stand shows the swan sitting a foot too high. There's something long and low " +
                "under it, and it sticks out at both ends.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of the rental form: a fat worm with a big smile. Under \"Damage to boat\" they've put " +
                "\"none, it was very careful\".",
            Witness(WitnessFigure.WOMAN, "The captain of Swan No. 4"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The bottom of the boat wiped down with a clean cloth. Pond water and old paint. Whatever held it up " +
                "left nothing on it.",
        ),
    ),
    suspects = KANSAS_SUSPECTS,
    answerId = SINKHOLE_SAM.id,
    solvedNote = "As big around as a tire, and as good as a sandbar. Sinkhole Sam seems to have enjoyed the company.",
)

private val WINDOWS_UP = CaseDefinition(
    id = "windows-up",
    state = "KS",
    scene = Scene.LAKE_SHORE,
    place = "A fishing pond near Lyons",
    headlines = listOf(
        "Fishing Derby Held Entirely From Cars",
        "Anglers Decline to Get Out",
        "Forty Cars, Forty Rods, All Windows Up",
        "Derby Won by Man With Sunroof",
        "It Took the Salad, Say Organizers",
    ),
    teasers = listOf(
        "They cast through a gap of about an inch.",
        "First prize went to the only car with a sunroof. There have been complaints.",
        "It didn't touch the bait. It had the coleslaw.",
        "The picnic table was four feet from the water. That turned out not to be enough.",
        "Several people described it as friendly. None of them opened a door.",
    ),
    lead = "The annual derby at a fishing pond near Lyons went ahead on Sunday with everybody in their cars and the " +
        "windows up. Something had put its head out of the water at the start and gone along the picnic table. It " +
        "left the hot dogs. It left the worms. It ate every salad there was, and it looked pleased about it.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Soft mud from the table to the water, and not a mark on it. Whatever had the salads never got out of the pond.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From a dashboard camera: car locks going down, one after another, all along the bank. Then a long, " +
                "heavy splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the dock has something long and low sliding past the end of it. It takes four pictures to go by.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn in the fog on a car window and copied down: a fat worm, smiling. The driver says it smiled first.",
            Witness(WitnessFigure.FARMER, "The derby's judge"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Eleven salad bowls, collected and swabbed. They're spotless. There's nothing on them at all, not even " +
                "dressing.",
        ),
    ),
    suspects = KANSAS_SUSPECTS,
    answerId = SINKHOLE_SAM.id,
    solvedNote = "They sat round a pond with the windows up in 1952 as well. A newspaper called it a vegetarian " +
        "then, and Sinkhole Sam has stuck to it.",
)

private val ROAD_CLOSED_FOR_ONE = CaseDefinition(
    id = "road-closed-for-one",
    state = "MN",
    scene = Scene.LAKE_SHORE,
    place = "A lake road near Waterville",
    headlines = listOf(
        "Pedestrian Holds Up Traffic, Has Tail",
        "Eleven Cars Wait While Something Crosses",
        "County Asked for New Kind of Crossing Sign",
        "It Looked Both Ways, Drivers Agree",
        "Lake Road Closed for One",
    ),
    teasers = listOf(
        "Nobody honked. They'd like that noted.",
        "It came up out of the lake, crossed over, had a look round and went back.",
        "The county has a sign for deer, a sign for ducks and a sign for snowmobiles.",
        "The third car back was the sheriff's. The sheriff waited too.",
        "One driver says it nodded. The others say that's just how it walks.",
    ),
    lead = "Eleven cars stopped on a lake road near Waterville on Sunday evening to let something cross. It came up " +
        "from the water on foot, crossed at a walk, stood on the far side for a minute and crossed back. All eleven " +
        "drivers have reported it. Each of them asked not to be the only one.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Wet prints over the road and back, drying as they were photographed. Big ones, with a long claw at the " +
                "end of every toe.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A dashboard camera, with the radio on. The fishing report plays right through. Then there's a splash " +
                "that goes on for some time.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The traffic counter's camera has a tall dark shape in the road, standing straight up. The counter has " +
                "put it down as a truck.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the driver of the first car: something upright, with two horns. They've also drawn their own " +
                "car, very small.",
            Witness(WitnessFigure.WOMAN, "The driver of the first car"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Swept up off the center line: a scale as big as a jar lid. It's yellow or blue. It depends how you hold it.",
        ),
    ),
    suspects = MINNESOTA_SUSPECTS,
    answerId = LAKE_MAZASKA_SERPENT.id,
    solvedNote = "It walked out into the road in 1886 as well. The Lake Mazaska Serpent doesn't seem to mind traffic.",
)

private val BAIT_SHOP_AFTER_HOURS = CaseDefinition(
    id = "bait-shop-after-hours",
    state = "MN",
    scene = Scene.LAKE_SHORE,
    place = "A bait shop on a lake near Le Center",
    headlines = listOf(
        "Bait Shop Broken Into, Shiners Taken",
        "Thief Ducked to Get In",
        "Two Holes Found in Ceiling",
        "Nothing Missing but the Minnows",
        "Till Untouched, Tank Empty",
    ),
    teasers = listOf(
        "It left the cash. It took nine dozen shiners and the tank's little plastic castle.",
        "The holes in the ceiling are about a foot apart, and quite neat.",
        "The bell over the door rang once, very late.",
        "The owner has put the ducks indoors.",
        "The insurance form has a box for flood and a box for theft. The owner has ticked both.",
    ),
    lead = "Something let itself into a bait shop on a lake near Le Center in the night, emptied the minnow tanks " +
        "and left by the dock. It didn't touch the till. The ceiling has two new holes in it, side by side, just " +
        "inside the door. The owner is six foot three and can't reach them.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Mud on the shop floor, in from the dock and out again: clawed prints, long in the toe. It wiped one " +
                "foot on the mat.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The answering machine picked up at two in the morning. The bell rings, the tanks slosh, and then " +
                "something very large goes off the end of the dock. Splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera over the door is meant for faces. It has a dark shape standing up on two legs, from about " +
                "the belt down.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The night fisherman on the next dock drew it: standing upright, two horns. He's written \"polite\" underneath.",
            Witness(WitnessFigure.DECKHAND, "The fisherman on the next dock"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Left in the bottom of the minnow tank: one flat, bright scale. No minnow ever had one that size.",
        ),
    ),
    suspects = MINNESOTA_SUSPECTS,
    answerId = LAKE_MAZASKA_SERPENT.id,
    solvedNote = "People blamed it for their missing ducks in 1875. The Lake Mazaska Serpent has moved on to " +
        "minnows, which is something.",
)

private val LUNCH_FOR_TWO = CaseDefinition(
    id = "lunch-for-two",
    state = "MO",
    scene = Scene.TIMBER,
    place = "A roadside picnic table near Clarksville",
    headlines = listOf(
        "Lunch for Two Feeds One",
        "Couple Lock Car, Watch Sandwiches Go",
        "It Left the Pickles",
        "Something Came Out of the Woods for Ham on Rye",
        "Picnic Table Reviewed, One Star",
    ),
    teasers = listOf(
        "They'd only gone back to the car for the mustard.",
        "It took the whole sack. Then it came back and took the napkins.",
        "The pickles were found on the bench, in a neat row.",
        "The windows were up. They'd like them to go up further.",
        "The highway department says the table is still open, and has moved the sign that says so.",
    ),
    lead = "A couple stopped for lunch at a roadside table near Clarksville and went back to the car for the " +
        "mustard. When they turned round, something had come down out of the trees and was going through the sack. " +
        "They locked the doors and watched it eat both sandwiches. It left the pickles.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground round the table: long, deep prints, each with a wide heel and three fat toes. They " +
                "go to the cooler first.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A phone left on the table, recording the birds. The birds stop. A roar starts low and climbs until it's " +
                "a shrill whistle. Then there's the sound of a paper sack.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The highway department's litter camera has something dark standing upright at the table. It's holding " +
                "the lid of the cooler. The department notes that it did put it back.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn through the windshield by the one who made the sandwiches: a haystack with feet. \"I looked for a " +
                "face,\" they've written. \"I looked for quite a while.\"",
            Witness(WitnessFigure.WOMAN, "The one who made the sandwiches"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck in the mustard: a few coarse, dark hairs. The mustard has been bagged as well.",
        ),
    ),
    suspects = MISSOURI_SUSPECTS,
    answerId = MOMO.id,
    solvedNote = "Two picnickers on Highway 79 lost a sack lunch the same way in 1971. Momo still leaves the pickles.",
)

private val BINGO_CALLED_OFF = CaseDefinition(
    id = "bingo-called-off",
    state = "MO",
    scene = Scene.RIVER_TOWN,
    place = "A bingo hall near Elsberry",
    headlines = listOf(
        "Bingo Called Off",
        "Stranger Takes Seat at Back, Clears Room",
        "Hall Aired for Third Day",
        "\"It Wasn't the Drains\"",
        "Everyone Blamed the Dog",
    ),
    teasers = listOf(
        "The drains have been checked. So has the kitchen. So has the dog.",
        "One player stayed in their seat. They only needed one more number.",
        "Somebody held the door for it. It seemed the quickest way.",
        "It was asked to take its hat off. It isn't certain that it was a hat.",
        "The hall is looking for a new chair for the back row, and a new back row.",
    ),
    lead = "Thursday bingo at a hall near Elsberry was called off at nine o'clock over a smell. The players say it " +
        "came in by the side door, sat down in the last row and stayed for two games. Nobody liked to turn round. " +
        "When they did, the side door was open and the chair was flat.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud by the side door: big, deep prints with a wide heel and three round toes. The boot scraper " +
                "has been used.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The caller's microphone was still on. Something in the last row lets out a growl that goes up and up " +
                "into a shrill whistle. Somebody asks if that was a bingo.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The parking lot camera has a dark figure standing upright by the road, as tall as the bus stop. It lets " +
                "two cars go by before it crosses.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the caller on the back of a bingo card: a haystack, with feet. \"I took it for a coat,\" " +
                "they've written.",
            Witness(WitnessFigure.GRANDFATHER, "The bingo caller"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Off the back of the chair: a tuft of long, dark hair. The hall has it in a jar, and the jar is outside.",
        ),
    ),
    suspects = MISSOURI_SUSPECTS,
    answerId = MOMO.id,
    solvedNote = "Three toes, no face, and a smell with its own seat. It was Momo, and nobody checked its card.",
)

private val SIGNS_TAKEN_DOWN = CaseDefinition(
    id = "signs-taken-down",
    state = "MS",
    scene = Scene.PINE_BARRENS,
    place = "A summer camp near Osyka",
    headlines = listOf(
        "Camp's \"Beware\" Signs Taken Down, Stacked",
        "Something Objects to Wording",
        "Nine Signs Pulled Up in One Night",
        "Counselors Say They Made It Up",
        "Camp Asks Who, If Not Us",
    ),
    teasers = listOf(
        "The counselors put the signs up to keep the new campers out of the woods. It has worked on the counselors.",
        "The signs were left by the gate, smallest on top.",
        "One of them had been put back, facing the camp.",
        "The canteen is missing two chickens and a tambourine.",
        "The camp has nobody on its books who can reach that high.",
    ),
    lead = "Counselors at a summer camp near Osyka put up nine signs reading \"Beware of the Monster\", so the new " +
        "campers would stay out of the woods. There isn't a monster. They'd like that understood. In the night all " +
        "nine were pulled up, posts and all, and stacked by the gate.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the wet ground where the first sign stood: broad prints with long claws. They stop in front of every " +
                "sign for about as long as it takes to read one.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The camp radio, left on overnight. A shrill scream out in the trees, twice. Then a counselor, " +
                "whispering: \"That wasn't us.\"",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the gate has something dark standing upright with a post under each arm. The posts are " +
                "eight feet long.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by one of the campers: a lump on two short legs, with arms that go right down to the ground. The " +
                "counselors have asked them to draw something else.",
            Witness(WitnessFigure.BOY, "The camper in the end bunk"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught on a nail in the ninth sign: a tuft of coarse, dark hair. The nail has been pulled out and left " +
                "on top.",
        ),
    ),
    suspects = MISSISSIPPI_SUSPECTS,
    answerId = CHATAWA_MONSTER.id,
    solvedNote = "The boarders at one school told the new ones it was out there, too. The Chatawa Monster can read.",
)

private val ONE_JACKET_SHORT = CaseDefinition(
    id = "one-jacket-short",
    state = "MS",
    scene = Scene.RIVER_TOWN,
    place = "A high school band hall near McComb",
    headlines = listOf(
        "Marching Band One Jacket Short",
        "Band Hall Broken Into, Tried On",
        "Thief Takes Largest Size",
        "Tuba Found Outside, Played",
        "Homecoming Will Go Ahead, Says Band",
    ),
    teasers = listOf(
        "Every jacket on the rail had been tried. The small ones didn't survive it.",
        "It took the drum major's spare, which has never fitted a drum major.",
        "The cymbals were on the lawn, a long way apart.",
        "The band's director says the tuba has never sounded better, and isn't happy about it.",
        "Neighbors heard a march at about two in the morning. They stood up for it.",
    ),
    lead = "Somebody got into a high school band hall near McComb on Friday night and tried on the uniforms. Eleven " +
        "jackets have split up the back. The biggest one is gone. The tuba was out on the lawn in the morning, and " +
        "the whole street says it was played.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the flower bed under the band hall window: broad, clawed prints, pressed in deep. They're keeping " +
                "time.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From a doorbell across the street: four notes on a tuba, a pause, and one long, shrill scream. The dog " +
                "next door joins in on the scream.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The parking lot camera has a big, dark figure standing upright on the marching line. It's in the right " +
                "place.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by a neighbor in curlers: a lump with two short legs, and arms that reach the ground. \"Good for " +
                "the cymbals,\" they've written.",
            Witness(WitnessFigure.GRANDMOTHER, "The neighbor across the street"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "From inside the collar of a split jacket: a handful of coarse, dark hairs. The dry cleaner has sent it " +
                "back.",
        ),
    ),
    suspects = MISSISSIPPI_SUSPECTS,
    answerId = CHATAWA_MONSTER.id,
    solvedNote = "It left the circus in a train wreck. The circus hasn't left the Chatawa Monster.",
)

private val NOT_THE_PLUMBING = CaseDefinition(
    id = "not-the-plumbing",
    state = "NC",
    scene = Scene.RIDGE,
    place = "A mountain inn near Balsam",
    headlines = listOf(
        "Inn Says Noise Isn't the Plumbing",
        "Guests Report Happy Grunting",
        "Croquet Lawn Dug Up, Put Back",
        "Room Six Asks to Be Moved Again",
        "Plumber Leaves Inn, Won't Say Why",
    ),
    teasers = listOf(
        "The grunting comes from under the dining room, and it sounds pleased.",
        "Eleven holes in the croquet lawn, all filled in again. The grass has been combed.",
        "The inn has knocked ten percent off. The guests would sooner have the grunting stopped.",
        "The plumber was down there for four minutes. The bill says \"No charge\".",
        "One guest has written \"very peaceful\" in the visitors' book. Nobody knows that guest.",
    ),
    lead = "Guests at an old mountain inn near Balsam have been kept awake by grunting under the dining room floor. " +
        "They all say it sounds happy. In the mornings there are holes in the croquet lawn, neatly filled in. The " +
        "owner has had the pipes looked at twice.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Across the croquet lawn: deep, wide prints, bare, with five toes. They go round every hoop.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Left running in the dining room overnight. Forty minutes of digging, and then one long, low howl from " +
                "up the mountain. The digging stops to listen.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The porch camera has a blurred, upright figure on the steps at 3 a.m. It's wiping its feet.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the guest in Room Six, on the back of the breakfast menu: a tall scribble of hair, with a jug " +
                "under one arm. They've ticked the eggs.",
            Witness(WitnessFigure.GRANDMOTHER, "The guest in Room Six"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "From the bottom of the last hole: three rough stones, red, green and purple. The owner had taken them " +
                "for gravel, and had complained about the color.",
        ),
    ),
    suspects = NORTH_CAROLINA_SUSPECTS,
    answerId = BOOJUM.id,
    solvedNote = "The first guests to complain about that noise were at a grand hotel on the next mountain. The " +
        "Boojum has been burying its treasure ever since.",
)

private val BEST_OWL_IN_SHOW = CaseDefinition(
    id = "best-owl-in-show",
    state = "NC",
    scene = Scene.TIMBER,
    place = "An owl-calling contest near Sylva",
    headlines = listOf(
        "Owl-Calling Won From Outside Tent",
        "Judges Can't Find First Place",
        "Contest's Best Hoot Wasn't Entered",
        "Runner-Up Asks for Recount",
        "Owls Also Came to Listen",
    ),
    teasers = listOf(
        "The winning call came from the woods, after the last entrant had sat down.",
        "All three judges gave it a ten. One of them gave it a ten from under the table.",
        "The trophy was left on a stump overnight. It's gone, and the stump has been dusted.",
        "Something on the next ridge answered it. The committee is treating that as a second entry.",
        "The rules say a contestant must be present, and don't say how near.",
    ),
    lead = "The owl-calling contest near Sylva had heard its last entrant when another call came in from the trees. " +
        "The judges say it was part owl and part something else, and it was the best they'd ever heard. Nobody has " +
        "come forward. The committee would like to give them the ham.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Behind the judges' tent: deep, wide, bare prints, side by side. Something heavy stood there through the " +
                "whole junior section.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The contest's own recording. Eleven people being owls, some polite clapping, and then a howl that goes " +
                "on for most of a minute. Nobody claps. Then everybody does.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A deer camera up the slope has a blurred, upright shape between two trees, with its head back.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by a junior entrant: a tall scribble of hair, holding a jug. They came fourth, and they'd like it " +
                "known that they didn't mind losing to this.",
            Witness(WitnessFigure.GIRL, "Fourth place, juniors"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Left on the stump where the trophy was: three rough, uncut stones. The committee thinks it's the entry " +
                "fee.",
        ),
    ),
    suspects = NORTH_CAROLINA_SUSPECTS,
    answerId = BOOJUM.id,
    solvedNote = "It wasn't calling to the judges. They say there's somebody on the next ridge who always answers " +
        "the Boojum.",
)

private val FOUR_LAPS_NO_ENGINE = CaseDefinition(
    id = "four-laps-no-engine",
    state = "ND",
    scene = Scene.LAKE_SHORE,
    place = "A walleye derby near Garrison",
    headlines = listOf(
        "Boat Does Four Laps Without Engine",
        "Derby Entrant Disqualified for Speed",
        "\"I Had a Bite,\" Says Angler",
        "Walleye Derby Lapped",
        "Judges Rule on What Counts as Fishing",
    ),
    teasers = listOf(
        "The engine was in the back of the truck, being mended.",
        "It overtook the patrol boat twice. The patrol boat has asked not to be named.",
        "The angler waved on the first lap, and on the second. After that they needed both hands.",
        "The line didn't break. The makers would like to use that in an advertisement.",
        "The derby has a no-wake zone. It's been moved.",
    ),
    lead = "An angler at a walleye derby near Garrison hooked something on Saturday morning, and was towed four " +
        "times round the bay at about thirty miles an hour. The boat had no engine in it. The judges have " +
        "disqualified the entry, and would like to know what to write under \"Reason\".",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The whole beach was raked at dawn for the weigh-in. Nothing has walked in or out of the water, all the " +
                "way round. The raking has been much admired.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From the angler's phone: the wind, a reel screaming, and one enormous splash. Then a small voice says, " +
                "\"I'd like to get off.\"",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The boat ramp camera has something long and low going past, and then a rope, and then a boat.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the angler, whose hand hasn't stopped shaking: one long wiggle, with a pair of jaws at the " +
                "front. \"Some of the wiggle is me,\" they've written.",
            Witness(WitnessFigure.DECKHAND, "The angler"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the lure: a single scale, too big for any walleye. The judges weighed it. It would have come " +
                "third.",
        ),
    ),
    suspects = NORTH_DAKOTA_SUSPECTS,
    answerId = DEVILS_LAKE_MONSTER.id,
    solvedNote = "The Devils Lake Monster did the same to a fisherman in 1895. It's still the only thing in the lake " +
        "that catches people.",
)

private val WRONG_WAY_ROUND = CaseDefinition(
    id = "wrong-way-round",
    state = "ND",
    scene = Scene.LAKE_SHORE,
    place = "A lakeside bandstand near Bottineau",
    headlines = listOf(
        "Audience Faces Wrong Way",
        "Band Plays to Backs of Heads",
        "Concert Upstaged by Lake",
        "Two Encores, Neither for Band",
        "Hotel Full Until September",
    ),
    teasers = listOf(
        "Halfway through the second march, three hundred people turned their chairs round.",
        "The conductor turned round to see what it was. The band finished without a conductor, and sooner.",
        "The hotel says it had nothing to do with it, and has put its prices up.",
        "One review calls it \"a commanding stage presence\". The band has framed it by mistake.",
        "It left before the anthem. There have been letters.",
    ),
    lead = "The summer band concert near Bottineau was going well until the second march, when the whole audience " +
        "turned their chairs round to face the lake. They clapped at something out there for ten minutes. The band " +
        "would like to know what it was, and whether it has an agent.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The mud in front of the stage is smooth from end to end. Whatever they were clapping never set foot on " +
                "shore.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The concert recording. A march, a silence, and a great splash, almost on the beat. The applause is for " +
                "the splash.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The hotel's camera has something long and low, stretched out along the water in the last of the sun.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of a program by someone in row F: one long wiggle, with great jaws at one end. " +
                "They've given it four stars, and the band two.",
            Witness(WitnessFigure.GRANDFATHER, "A regular, row F"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Washed up under the bandstand steps: a thick scale as wide as a saucer. The bass drummer has been " +
                "keeping their sandwich on it.",
        ),
    ),
    suspects = NORTH_DAKOTA_SUSPECTS,
    answerId = DEVILS_LAKE_MONSTER.id,
    solvedNote = "In 1915 the Devils Lake Monster lay in the evening sun in front of admiring crowds. It has missed " +
        "them.",
)

private val FIRST_TO_BLINK = CaseDefinition(
    id = "first-to-blink",
    state = "NH",
    scene = Scene.PASTURE,
    place = "A country fair near Keene",
    headlines = listOf(
        "Staring Champion Loses to Hedge",
        "Nine-Year Record Ends in Twenty Minutes",
        "Title Goes to Unknown Challenger",
        "Champion \"Needs to Lie Down\"",
        "Fair Has Trophy, No One to Give It To",
    ),
    teasers = listOf(
        "The champion once outstared a barn owl. The owl has sent no comment.",
        "It was only meant to be a practice.",
        "The referee stopped looking after ten minutes, for personal reasons.",
        "The champion says it wasn't even trying.",
        "The pie contest next door finished, and nobody noticed.",
    ),
    lead = "The champion of the staring contest at a country fair near Keene hadn't lost in nine years. On Saturday " +
        "they were warming up on their own behind the tent, and something in the hedge stared back. It took twenty " +
        "minutes. The champion blinked, reached out to shake on it, and ran.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground by the hedge: a few small, round, flat prints, with no toes at all. They don't shift " +
                "about. It never once lost its nerve.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The referee's stopwatch app was recording. Twenty minutes of nothing, then one shrill scream. The " +
                "champion says that one wasn't them. The second one was.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The fair's parking camera has a blurred figure standing upright by the hedge. It's in every picture for " +
                "twenty minutes, and it's the same picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the champion, looking at the paper the whole time: a round head with two long ears hanging " +
                "right down past it. They've left the eyes out. They don't want to talk about the eyes.",
            Witness(WitnessFigure.WOMAN, "The former champion"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The fair's volunteers went through the hedge with a comb. They found a mitten, two forks and last " +
                "year's raffle, and nothing from whatever stood there.",
        ),
    ),
    suspects = NEW_HAMPSHIRE_SUSPECTS,
    answerId = DERRY_FAIRY.id,
    solvedNote = "The last person to try it, in 1956, also lasted twenty minutes. The Derry Fairy is unbeaten.",
)

private val QUIET_PLEASE = CaseDefinition(
    id = "quiet-please",
    state = "NH",
    scene = Scene.RIVER_TOWN,
    place = "A public library near Littleton",
    headlines = listOf(
        "Library's Loudest Night Since 1911",
        "Scream From Bottom Shelf",
        "Librarian Shushes, Is Obeyed",
        "Reader Reaches for Atlas, Regrets It",
        "Quiet Hour Moved to Another Building",
    ),
    teasers = listOf(
        "The atlas was on the bottom shelf. So was something else.",
        "Two windows and a pair of glasses have cracked.",
        "It stopped the moment it was shushed. The librarian has had the sign reprinted.",
        "The 1911 record was set by a trombone, and it was dropped.",
        "The reader has since joined a different library.",
    ),
    lead = "It was quiet hour at the public library near Littleton when a reader felt along the bottom shelf for an " +
        "atlas, and took hold of something that wasn't one. The scream was heard at the fire station. The librarian " +
        "said \"Shh\", and it stopped, and there was a sound of small footsteps leaving.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Outside the back door, in the flower bed: small, round, flat prints, without a toe among them. They go " +
                "round the tulips, not through them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "From the answering machine at the front desk. A caller is asking about late fees when a high, shrill " +
                "scream goes on for eleven seconds. \"I'll pay,\" says the caller.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera over the book drop has a blurred figure, standing upright in front of the opening times.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of an overdue notice: a round head, with two long ears that hang all the way down. " +
                "\"Not a book,\" the reader has written, and underlined it.",
            Witness(WitnessFigure.GRANDFATHER, "The reader, large print section"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "The librarian has been along the bottom shelf with a duster. Nothing was left there. The atlas is back, " +
                "and two others have been put in the right order.",
        ),
    ),
    suspects = NEW_HAMPSHIRE_SUSPECTS,
    answerId = DERRY_FAIRY.id,
    solvedNote = "It only ever screams when it's grabbed. The Derry Fairy would like that put on a sign.",
)

private val GOING_ONCE = CaseDefinition(
    id = "going-once",
    state = "OK",
    scene = Scene.PASTURE,
    place = "A farm auction near Weatherford",
    headlines = listOf(
        "Barn Door Sold, Barn Not Consulted",
        "Lot 40 Leaves Early",
        "Winning Bidder Declines Receipt",
        "Auction Beats Estimate, Loses Door",
        "Hinges Still for Sale",
    ),
    teasers = listOf(
        "Lot 41 was the barn. It has been marked down.",
        "The estimate was forty dollars. The door was in good condition until Saturday.",
        "Delivery was available. Nobody asked for it.",
        "The bidder at the back is still to pay.",
        "The auctioneer calls it the quickest collection in thirty years.",
    ),
    lead = "An auctioneer near Weatherford was selling off a farm, and put up the old barn door as Lot 40. It went " +
        "to a bidder at the back who didn't give a name. They collected it then and there. It was still on the barn.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud where the door used to be: handprints, set down flat, each with four fingers and a crooked " +
                "thumb. They go across the yard, one after another. It wasn't bidding. It was walking.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The auction was recorded for the accounts. The auctioneer asks the back row for a name eleven times. " +
                "The back row doesn't make a sound.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the tractor shed has something dark going by, low to the ground. The next picture is the " +
                "same yard with a better view of the inside of the barn.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by the auctioneer on the back of a bid sheet: something hunched, with its head hung low. They've " +
                "written SOLD across the corner, out of habit.",
            Witness(WitnessFigure.FARMER, "The auctioneer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Caught in the top hinge, seven feet up: a single feather. The barn had nothing in it but hay and Lots " +
                "12 to 39.",
        ),
    ),
    suspects = OKLAHOMA_SUSPECTS,
    answerId = EL_RENO_CHICKEN_MAN.id,
    solvedNote = "It took a door at El Reno in 1970, too. That one ended up in a zoo director's office. The Chicken " +
        "Man has yet to pay for either.",
)

private val A_FOURTH_OPINION = CaseDefinition(
    id = "a-fourth-opinion",
    state = "OK",
    scene = Scene.RIVER_TOWN,
    place = "A casserole contest near Ada",
    headlines = listOf(
        "Contest Had One Judge Too Many",
        "All Nine Casseroles Finished, None Scored",
        "Blindfold Rule Under Review",
        "Judges Shared Napkin With Stranger",
        "Tuna Bake \"Popular With Somebody\"",
    ),
    teasers = listOf(
        "The rules say three judges. The rules didn't say it firmly enough.",
        "One entrant has asked for the dish back. It has been licked.",
        "The fourth judge left no comments, and no leftovers.",
        "Second prize has also been eaten.",
        "The judges agree the company was quiet and the elbows were terrible.",
    ),
    lead = "The three judges at a casserole contest near Ada wear blindfolds, to keep things fair. When they took " +
        "them off on Sunday all nine dishes were empty. They'd had a small spoonful each. They all remember somebody " +
        "sitting at the end of the table.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft ground at the end of the judges' table: handprints, pressed in flat, with a thumb that " +
                "bends the wrong way. They come up to the table, and they go away again more slowly.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The judges' comments were taped. Three voices spend six minutes on a noodle. Nobody else makes a sound, " +
                "and at the end somebody says \"Thank you, that's very helpful.\"",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera over the parking lot has something dark and low to the ground, heading for the tent. An hour " +
                "later it's heading back, and it's lower.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn by a judge who peeked: something hunched over the table with its head right down. They've asked " +
                "us not to say which judge.",
            Witness(WitnessFigure.WOMAN, "A judge who peeked"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A single feather, stuck to the rim of the last dish. The cook would like it known that the recipe is " +
                "beef.",
        ),
    ),
    suspects = OKLAHOMA_SUSPECTS,
    answerId = EL_RENO_CHICKEN_MAN.id,
    solvedNote = "The Chicken Man has been known by one meal since 1970. It turns out nobody had offered it anything " +
        "else.",
)

private val A_FEW_WORDS = CaseDefinition(
    id = "a-few-words",
    state = "SD",
    scene = Scene.LAKE_SHORE,
    place = "A lakeside park near Madison",
    headlines = listOf(
        "Audience of Sixty Leaves as One",
        "Boat Ramp Opened, Then Abandoned",
        "Speaker Had Eleven Pages Left",
        "Ribbon Still Uncut",
        "Sixty Folding Chairs Need a Home",
    ),
    teasers = listOf(
        "The speech was called \"A Few Words\". It ran to nineteen pages.",
        "The speaker blames page eight.",
        "Three hats, a cane and a potato salad are at the town office.",
        "The scissors were rented by the hour.",
        "The speaker would like to finish. Nobody has agreed to a date.",
    ),
    lead = "Forty minutes into a speech about the new boat ramp, at a lakeside park near Madison, the whole audience " +
        "got up and ran. The speaker had their back to the water. They took it personally for nearly a minute, and " +
        "then they turned around.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The mud by the ramp has sixty people's shoes going one way, quickly. Below them, along the water, there " +
                "isn't a print of any kind.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The speech was recorded. At a line about drainage, something behind the speaker laughs, long and wild. " +
                "The speaker says thank you. It wasn't a joke.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the ramp was put up to count boats. It has something long and low going by in the water, " +
                "and has counted it as four.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn on the back of page nine: humps in the water, one behind another. It's the only page anybody has " +
                "asked to see.",
            Witness(WitnessFigure.WOMAN, "The speaker"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Stuck to the back of the podium: a scale the size of a saucer. The podium is on loan from a school, and " +
                "they'd like it back clean.",
        ),
    ),
    suspects = SOUTH_DAKOTA_SUSPECTS,
    answerId = LAKE_KAMPESKA_MONSTER.id,
    solvedNote = "In 1888 it was a picnic. The Lake Kampeska Monster has now cleared two lakeshores, and only one of " +
        "them was asking for it.",
)

private val BACK_ROW = CaseDefinition(
    id = "back-row",
    state = "SD",
    scene = Scene.RIVER_TOWN,
    place = "A riverside park near Yankton",
    headlines = listOf(
        "Class Photo Has One Too Many",
        "Reunion Can't Place Face in Back Row",
        "Nobody Remembers Tall Classmate",
        "Photographer Asked Back Row to Crouch",
        "Class of Thirty Counts Thirty-One",
    ),
    teasers = listOf(
        "It wasn't wearing a name tag. Several people were too polite to ask.",
        "Everybody else blinked.",
        "The yearbook has been checked twice.",
        "One classmate is sure they sat behind it in algebra.",
        "Prints are eight dollars. Nobody has ordered the big one.",
    ),
    lead = "Thirty old classmates lined up on the bank near Yankton for a reunion photo, with their backs to the " +
        "river. The photographer asked the one at the back to crouch down a little, and it did. There were only " +
        "supposed to be three rows.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Three rows of good shoes in the mud, heels to the water. Where the fourth row stood there's nothing. " +
                "It's river from there on.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "Somebody was filming. The photographer says \"cheese\", and out over the water something laughs, loud " +
                "and wild, and runs down slowly. Then there's a lot of running.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The park's camera has the class from the side. Behind them something long lies low in the water, and " +
                "it's holding very still for the picture.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The photographer drew what was behind the back row: humps, going away. They've written \"proof only\" " +
                "across it.",
            Witness(WitnessFigure.WOMAN, "The photographer"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A big, hard scale, found in the hood of somebody's raincoat. They were in the middle of the back row " +
                "and say they felt a tap.",
        ),
    ),
    suspects = SOUTH_DAKOTA_SUSPECTS,
    answerId = LAKE_KAMPESKA_MONSTER.id,
    solvedNote = "The Lake Kampeska Monster hadn't been seen since the 1880s. It's the only one in the picture who " +
        "hasn't aged.",
)

private val BEST_OPEN_TOP = CaseDefinition(
    id = "best-open-top",
    state = "VA",
    scene = Scene.RIVER_TOWN,
    place = "A classic car show near Wytheville",
    headlines = listOf(
        "Best Convertible Arrived With a Roof",
        "Judges Praise \"Bold\" Modification",
        "Owner Accepts Ribbon, Asks Questions",
        "Roof of Prize Car Found in Tree",
        "Second Place Demands Recount",
    ),
    teasers = listOf(
        "It was entered under Best Original Condition.",
        "The three long scratches were scored separately, and did well.",
        "The owner had gone for a hot dog.",
        "The judges say they reward risk.",
        "Parking at the far end is now free.",
    ),
    lead = "A classic car show near Wytheville gave its ribbon for Best Convertible to a blue sedan at the far end " +
        "of the lot. It had been a sedan when the owner parked it. They were gone for ten minutes, and the ribbon " +
        "was on it when they got back.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the soft grass by the car: very long, narrow prints, with three clawed toes. They go around it " +
                "twice, the way the judges did.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The loudspeaker was playing oldies, and the tape was running. In the second chorus something screams, " +
                "high and furious. A few people sang along.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The lot's camera has something low going along the back row, stopping at each car. It didn't care for " +
                "the station wagon either.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A judge drew who they took for the owner: something hunched beside the car, with its head hung low. " +
                "They'd put it down to nerves.",
            Witness(WitnessFigure.WOMAN, "A judge"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse hair, caught in the chrome where the roof used to be. The owner is bald, and would like that " +
                "noted.",
        ),
    ),
    suspects = VIRGINIA_SUSPECTS,
    answerId = DEVIL_MONKEY.id,
    solvedNote = "The Devil Monkey left three long scratches on a car in 1959, and is said to have had the top off " +
        "another. It has finally won something for it.",
)

private val EXIT_PURSUED = CaseDefinition(
    id = "exit-pursued",
    state = "VA",
    scene = Scene.TIMBER,
    place = "An outdoor theater near Staunton",
    headlines = listOf(
        "Actor Exits, Is Still Exiting",
        "Bear Misses Cue, Something Doesn't",
        "Critics Hail Third Act, Leave During It",
        "Bear Was in Dressing Room All Along",
        "Shakespeare Closes After One Chase",
    ),
    teasers = listOf(
        "The bear has an alibi, and a receipt from the snack bar.",
        "The actor was last seen passing the parking lot, still in character.",
        "One review calls it \"the first time I believed it\".",
        "The understudy has declined.",
        "The bear costume is for sale. It has not been worn.",
    ),
    lead = "A play in the woods near Staunton has a famous stage direction: \"Exit, pursued by a bear.\" On Saturday " +
        "the actor exited, and was pursued. It got a standing ovation. The bear was still in the dressing room, " +
        "looking for its other foot.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "Behind the stage, over the actor's boot prints: long, narrow prints with three clawed toes. The " +
                "costume's feet are round, and one of them is still missing.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The show was recorded. There's the line, then a high, awful scream from the wings. The script says " +
                "\"growl\". The director has asked who changed it.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the path has the actor going by, very upright. Four seconds later there's something dark, " +
                "low to the ground, and gaining.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Drawn in a program by someone in the front row: something hunched, with its head low, coming on from " +
                "the left. They've given it four stars.",
            Witness(WitnessFigure.WOMAN, "Front row, seat 6"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse hair on a splintered bit of scenery. The costume is polyester. This isn't.",
        ),
    ),
    suspects = VIRGINIA_SUSPECTS,
    answerId = DEVIL_MONKEY.id,
    solvedNote = "The actor is fine, and has been nominated. The Devil Monkey did the part once, without rehearsal, " +
        "and won't be asked back.",
)

val ALL_CASES = listOf(
    FLAT_WATER,
    CARRIES_OFF_DOGS,
    KNOCKS_IN_THE_TIMBER,
    LIGHTS_OVER_THE_PASTURE,
    THE_WATCHED_SHORE,
    SHADOW_OVER_THE_RIDGE,
    ROCKS_ON_THE_ROOF,
    SOMETHING_IN_THE_STRAIT,
    SOMETHING_LANDED_ON_THE_ROAD,
    DRAG_MARKS_AT_THE_DOCK,
    BULLETS_BOUNCED_OFF,
    TRACKS_ROUND_THE_DOZER,
    CLEAR_WATER,
    FIGURE_ON_THE_NEXT_RIDGE,
    ACROSS_THE_LAWN,
    SCREAMING_IN_THE_CANYON,
    SINGING_IN_THE_SAGEBRUSH,
    NO_WIND_ON_THE_LAKE,
    PINECONES_ON_THE_TENT,
    NOT_A_CARP,
    THE_TIRE_CAME_FLYING,
    DOWN_IN_THE_RIVER_BOTTOM,
    SOMETHING_RODE_THE_CAMEL,
    DUSK_CROSSING,
    ON_THE_BRIDGE,
    CHERRY_PICKERS,
    LAUGHING_IN_THE_CALVING_BARN,
    LOOKOUT_TOWER,
    THE_HUM_ON_THE_SECTION_ROAD,
    KIDS_FISHING_DERBY,
    THE_PARAGLIDER,
    HOOFPRINTS_ON_THE_ROOFS,
    CHANTERELLE_PICKERS,
    ORCA_TOUR,
    NIGHT_GROOMER,
    ORCHARD_SPRINKLERS,
    THE_WOODSHED,
    SALMON_RUN,
    THE_PADDLEWHEELER,
    THE_PAINTER,
    VINEYARD_FROST_WATCH,
    PACKING_HOUSE,
    SHEEP_WAGON,
    TRUCKERS_PULL_OVER,
    THE_SNOWCAT,
    THE_MINNOW_TRAP,
    THE_ISLAND_TRAIL,
    THE_HOG_TRAP,
    GHOST_RIDER_ON_THE_HIGHWAY,
    THE_IGLOOS,
    DRAGGED_INTO_THE_POTOMAC,
    THE_TROTLINE,
    LIGHT_ON_THE_HILLTOP,
    THE_HAY_FIELD,
    RIVER_ROAD,
    THE_FLOODWALL,
    UP_THE_HOLLOW,
    THE_STRIP_MINE,
    HOOKED_FROM_ABOVE,
    THE_LOOKOUT_ON_THE_RIDGE,
    THE_BACKYARD_AT_GAMBRILL,
    THE_HORSE_BARN,
    THE_OLD_NATIONAL_PIKE,
    THE_TRAIL_AT_FOXS_GAP,
    THE_FLAT_TIRE,
    THE_CHEWED_BUMPERS,
    THE_EMPTY_TRAP,
    CRYING_ON_THE_OVERLOOK,
    OVER_THE_GUARDRAIL,
    THE_FISHING_PIER,
    AT_THE_WINDOWS,
    THE_CAMPGROUND_AT_PENNYRILE,
    LIGHTS_IN_THE_HOCKOMOCK,
    PUKWUDGIE_CROSSING,
    THE_WALL_ON_FARM_STREET,
    THE_BRIDGE_ON_SPRINGDALE_AVENUE,
    THE_GUIDE_AT_LOBSTER_LAKE,
    THE_TOTE_ROAD,
    GRINDING_SEASON,
    THE_CAMP_ON_THE_BAYOU,
    DOBOY_SOUND,
    THE_RICE_CANALS,
    THE_EDDY_BELOW_NEWPORT,
    TOWHEAD_ISLAND,
    CARBUNCLE_POND,
    CARBUNCLE_HILL,
    LIGHT_OVER_MAIN_STREET,
    THE_CAPPED_SHAFT,
    THUD_IN_THE_CORN,
    OVER_THREE_FIRES,
    THE_EVENING_BOAT,
    THE_NIGHT_FREIGHT,
    THE_BRINE_BOAT,
    THE_SWITCHBACKS,
    THE_STOCK_TANK,
    THE_COOKOUT,
    THE_STAR_PARTY,
    THE_NIGHT_WATERING,
    BEHIND_THE_GYM,
    THE_WASHBOWL_ROAD,
    THE_TRASH_CANS,
    THE_APPLES_ON_THE_PORCH,
    THE_AIRBOAT_TOUR,
    THE_CALF_AT_THE_POND,
    THE_JON_BOAT,
    PINK_AS_BOILED_SHRIMP,
    LAKE_GEORGE_AT_DAWN,
    THREE_TOES_ON_THE_BEACH,
    OVER_THE_SUWANNEE,
    THE_LOG_LANDING,
    THE_FRIDAY_FISH_FRY,
    NINE_WHITE_DUCKS,
    ACROSS_THE_BEAN_FIELD,
    THE_STARING_CONTEST,
    THE_LEAF_BLOWER,
    UNDER_THE_PORCH,
    THE_BEST_NAP_IN_YEARS,
    THE_DUMMY_TOURIST,
    AVALANCHE_IN_AUGUST,
    GOATS_ON_THE_ROOF,
    FORTY_SEARCHERS,
    ELEVEN_EXTRA_CHICKENS,
    CONES_IN_THE_CYPRESS,
    UNOFFICIAL_STATE_RECORD,
    SCRATCHING_AT_THE_DOOR,
    PADDLE_BOAT_AGROUND,
    WINDOWS_UP,
    ROAD_CLOSED_FOR_ONE,
    BAIT_SHOP_AFTER_HOURS,
    LUNCH_FOR_TWO,
    BINGO_CALLED_OFF,
    SIGNS_TAKEN_DOWN,
    ONE_JACKET_SHORT,
    NOT_THE_PLUMBING,
    BEST_OWL_IN_SHOW,
    FOUR_LAPS_NO_ENGINE,
    WRONG_WAY_ROUND,
    FIRST_TO_BLINK,
    QUIET_PLEASE,
    GOING_ONCE,
    A_FOURTH_OPINION,
    A_FEW_WORDS,
    BACK_ROW,
    BEST_OPEN_TOP,
    EXIT_PURSUED,
) + ALASKA_HAWAII_CASES + REGIONAL_STORIES.flatMap { it.cases(FIELD_GUIDES) }

/** The case [id], whether it's from the paper or behind a reader's letter. */
fun caseById(id: String): CaseDefinition? = letterCase(id) ?: paperCaseById(id)

/** The paper's case [id], a false report included. */
internal fun paperCaseById(id: String): CaseDefinition? =
    ALL_CASES.firstOrNull { it.id == id } ?: FALSE_REPORT_CASES.firstOrNull { it.id == id }

/** Cases whose cryptid is reported in [state]. An area with no state gets none. */
fun casesIn(state: String?): List<CaseDefinition> = ALL_CASES.filter { state != null && it.state == state }
