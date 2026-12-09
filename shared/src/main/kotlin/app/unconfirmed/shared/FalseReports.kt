package app.unconfirmed.shared

/*
 * False reports: stories that read like any other in the paper, where what people saw was an
 * ordinary animal. They only run for players who turn them on in Options. Then the animals join
 * every field guide in their range, on every case, so finding one there gives nothing away, and the
 * player has to tell a bear from a Bigfoot on the evidence. Naming the wrong one, either way, costs
 * fame like any wrong name.
 *
 * Each animal is the everyday explanation most often given for the creature it's mistaken for: a
 * black bear up on its hind legs for Bigfoot, a coyote bald with mange for the Chupacabra, a
 * sandhill crane for Mothman (the explanation offered in 1966 by a West Virginia University
 * biologist), and otters swimming in a line for a lake monster's humps.
 *
 * Like regional stories, each runs as its own case in every state in its animal's range, so the
 * words mustn't name a place.
 */

private val LOWER_48_WEST = setOf("WA", "OR", "CA", "ID", "MT", "WY", "CO", "UT", "NV", "AZ", "NM")

internal val BLACK_BEAR = RegionalCreature(
    Suspect(
        "black-bear",
        "Black bear",
        "Not a cryptid at all. North America's commonest bear, black or cinnamon-brown, up to six " +
            "feet long. It often stands on its hind legs to look and sniff, and can walk a few steps " +
            "that way, so it's the animal most often taken for Bigfoot. Deep hind prints with five " +
            "toes, startlingly like a man's bare foot. It's quiet: a huff or a click of the jaws at " +
            "most. Down on all fours it's hunched, with its head low, and it leaves coarse hair on " +
            "bark and fences.",
        traits(PRINTS_DEEP, CALL_NONE, CAM_UPRIGHT, SKETCH_HUNCHED, SAMPLE_HAIR),
        ordinary = true,
    ),
    setOf(
        "AK", "WA", "OR", "CA", "ID", "MT", "WY", "CO", "NM", "AZ", "UT", "MN", "WI", "MI", "NY", "PA",
        "VT", "NH", "ME", "MA", "CT", "NJ", "MD", "VA", "WV", "KY", "TN", "NC", "SC", "GA", "FL", "AL",
        "MS", "LA", "AR", "OK",
    ),
)

internal val MANGY_COYOTE = RegionalCreature(
    Suspect(
        "mangy-coyote",
        "Coyote with mange",
        "Not a cryptid at all. An ordinary coyote with sarcoptic mange, a mite that eats the fur " +
            "away and leaves grey, thickened, wrinkled skin. Thin, hunched and sickly, it looks like " +
            "nothing on earth, and when the carcass of a \"Chupacabra\" has been tested, it has turned " +
            "out to be one of these nearly every time. Narrow, oval dog prints, four toes with claw " +
            "marks. It yips and screams at night, and leaves patchy tufts of hair behind.",
        traits(PRINTS_CANINE, CALL_SHRILL, CAM_LOW, SKETCH_HUNCHED, SAMPLE_HAIR),
        ordinary = true,
    ),
    setOf("TX", "NM", "AZ", "OK", "LA", "MS", "AL", "GA", "FL", "AR", "SC"),
)

internal val SANDHILL_CRANE = RegionalCreature(
    Suspect(
        "sandhill-crane",
        "Sandhill crane",
        "Not a cryptid at all. A grey bird as tall as a child, with a wingspan of six feet or more " +
            "and a patch of bare red skin round its eyes that can glow in headlights. When Mothman " +
            "was seen in 1966, a biologist said this was what people saw. Its prints are a bird's: " +
            "three long toes forward. Its call is a loud, rolling, rattling bugle that carries for " +
            "miles. It stands tall and upright, and leaves long grey feathers.",
        traits(PRINTS_BIRD, CALL_SHRILL, CAM_UPRIGHT, SKETCH_WINGED, SAMPLE_FEATHER),
        ordinary = true,
    ),
    LOWER_48_WEST + setOf(
        "AK", "WV", "OH", "MI", "WI", "MN", "IN", "IL", "IA", "NE", "ND", "SD", "KS", "OK", "TX", "MS",
        "GA", "FL",
    ),
)

internal val RIVER_OTTERS = RegionalCreature(
    Suspect(
        "river-otters",
        "River otters",
        "Not a cryptid at all. Otters travel in family groups, swimming in a line and diving one " +
            "after another, so from the shore they make a row of dark humps moving through the water, " +
            "the oldest explanation for a lake monster. Five-toed, clawed prints at the water's edge, " +
            "often with the drag of a thick tail between them. Splashing as they dive, low and long " +
            "on the bank, and they leave fine brown fur where they haul out.",
        traits(PRINTS_CLAWED, CALL_SPLASH, CAM_LOW, SKETCH_HUMPS, SAMPLE_HAIR),
        ordinary = true,
    ),
    setOf(
        "AK", "WA", "OR", "CA", "ID", "MT", "WY", "CO", "ND", "SD", "NE", "KS", "OK", "TX", "MN", "WI",
        "MI", "IA", "MO", "IL", "IN", "OH", "KY", "TN", "AR", "LA", "MS", "AL", "GA", "FL", "SC", "NC",
        "VA", "WV", "MD", "DE", "PA", "NJ", "NY", "CT", "RI", "MA", "VT", "NH", "ME",
    ),
)

/** The ordinary animals that false reports turn out to be. */
val FALSE_REPORT_ANIMALS: List<RegionalCreature> = listOf(BLACK_BEAR, MANGY_COYOTE, SANDHILL_CRANE, RIVER_OTTERS)

/** The animals that join [state]'s field guide while false reports are on. */
fun ordinaryAnimalsIn(state: String): List<Suspect> =
    FALSE_REPORT_ANIMALS.filter { state in it.range }.map { it.suspect }

// ---- The stories ---------------------------------------------------------------------------------

private val AT_THE_DUMPSTER = RegionalStory(
    id = "at-the-dumpster",
    creature = BLACK_BEAR,
    scene = Scene.TIMBER,
    headlines = listOf(
        "Campground Host Won't Go Out After Dark",
        "Something Stood Up by the Dumpster",
        "\"Seven Feet Tall If It Was an Inch\"",
        "Campers Pack Up in the Night",
        "Big, Dark and On Two Legs",
    ),
    teasers = listOf(
        "The campground host says it rose up on two legs and looked right at her.",
        "A family loaded the car in the dark and drove off without the tent.",
        "It was going through the dumpster, then it stood up taller than the lid.",
        "Prints by the creek, the host says, like a man's bare feet, only wider.",
        "Hair on the fence, and nobody slept.",
    ),
    lead = "The host at a campground up in the woods heard the dumpster lid bang after midnight and went " +
        "out with a flashlight. Something big and dark rose up on two legs behind it, taller than she is, " +
        "and stood looking at her. Then it dropped out of the beam and was gone into the trees.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud where the creek runs past the dumpster: deep, wide prints, five toes in a row " +
                "across the front, uncomfortably like a big man's bare foot.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A camper's phone left recording by the fire ring: the lid banging, something heavy shifting " +
                "about, and no voice at all, not a howl or a call.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The host's camera on the bird feeder: a dark, heavy figure standing upright with its front " +
                "end against the post, reaching for the top.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A camper who saw it go drew it from memory: dropped down on all fours, hunched, its head " +
                "low and its shoulders high.",
            Witness(WitnessFigure.HIKER, "A camper who saw it go"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Coarse, dark hair caught in the wire of the fence behind the dumpster, at about waist height.",
        ),
    ),
    solvedNote = "No howl, a hunched shape on all fours, and prints like a bare foot. It stood up to " +
        "look, the way bears do, and that's all it took. The dumpster has a lock on it now.",
)

private val THE_BIRDFEEDER = RegionalStory(
    id = "the-birdfeeder",
    creature = BLACK_BEAR,
    scene = Scene.RIVER_TOWN,
    headlines = listOf(
        "Retiree Swears It Walked Upright Across His Yard",
        "Neighbors Hear Bird Feeder Torn Down",
        "\"It Had Arms Like a Man\"",
        "Upright Figure Seen Between the Houses",
        "Police Called to a Walking Shadow",
    ),
    teasers = listOf(
        "He watched it from the kitchen window: on two legs, at the bird feeder.",
        "The feeder pole was bent flat by morning.",
        "A neighbor across the street saw it too, and called the police.",
        "It walked upright, he says, from the feeder to the hedge.",
        "Officers found prints, and a lot of torn-up lawn.",
    ),
    lead = "A man at the edge of town was woken at three in the morning by his bird feeder coming down. " +
        "From the kitchen window he saw a big, dark figure standing upright at the pole with its arms " +
        "raised, then walking a few steps on two legs towards the hedge before it dropped from sight.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the flowerbed under the feeder: deep prints, wide at the front, with five toes in a row. " +
                "Pressed in hard, by something far heavier than a man.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The doorbell camera's microphone: the pole creaking and the seed spilling, a heavy " +
                "breath, and then nothing. No cry of any kind.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The doorbell camera caught a corner of the yard: a dark figure upright beside the feeder " +
                "pole, as tall as the pole itself.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The neighbor drew what she saw from across the street: something hunched and heavy going " +
                "through the hedge with its head held low.",
            Witness(WitnessFigure.GRANDMOTHER, "The neighbor across the street"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A tuft of coarse, dark hair on the hedge, where it pushed through.",
        ),
    ),
    solvedNote = "Silent, low through the hedge, and a fondness for sunflower seed. Bears stand up at " +
        "feeders all the time. The feeder's coming in at night from now on.",
)

private val THE_GOAT_PEN = RegionalStory(
    id = "the-goat-pen",
    creature = MANGY_COYOTE,
    scene = Scene.PASTURE,
    headlines = listOf(
        "Rancher Finds Two Goats Dead in the Pen",
        "Bald Grey Thing Seen in the Headlights",
        "\"No Hair at All, and That Skin\"",
        "Something Sickly Is Getting Into Pens",
        "Goat-Sucker Back, Ranchers Say",
    ),
    teasers = listOf(
        "A rancher says the thing in his headlights had no fur at all.",
        "Two goats dead, and something grey and hunched loping off.",
        "Its skin was grey and wrinkled, he says, like an old man's.",
        "Neighbors say it screams at night, like nothing they know.",
        "His granddad told him about the goat-sucker. He laughed then.",
    ),
    lead = "A rancher driving out at dawn caught something in his headlights at the goat pen: thin, " +
        "hunched, grey and almost bald, with wrinkled skin and a long snout. It looked back at him, then " +
        "slunk off into the brush. Two of his goats were dead in the pen.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the dust by the pen gate: narrow, oval prints, four toes and a pad, with the marks of " +
                "claws ahead of the toes, a dog's size or a little less.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "His wife recorded it from the porch two nights later: sharp yips running together into a " +
                "high, wavering scream out in the dark.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera on the water trough: something long and low, slinking along the fence line, " +
                "almost no fur on it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The rancher's sketch: hunched, high in the hips, head low, a thin tail hanging, and the " +
                "skin drawn in heavy wrinkles.",
            Witness(WitnessFigure.FARMER, "The rancher"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A few patchy tufts of greyish-tan hair on the pen wire, short and coarse, falling out at " +
                "the roots.",
        ),
    ),
    solvedNote = "Dog prints, yips and hair falling out at the roots. A coyote with mange, sick and " +
        "hungry enough to come to the pens. It's what nearly every Chupacabra has turned out to be.",
)

private val THE_STORM_DRAIN = RegionalStory(
    id = "the-storm-drain",
    creature = MANGY_COYOTE,
    scene = Scene.RIVER_TOWN,
    headlines = listOf(
        "Hairless Creature Seen by the Storm Drain",
        "Something Grey Is Living Under the Bridge",
        "\"It Looked Like It Had Been Skinned\"",
        "Cats Going Missing on the River Side of Town",
        "Teenagers Film a Bald Beast Near the River",
    ),
    teasers = listOf(
        "Two teenagers say they saw it come out of the storm drain.",
        "It had no fur at all, and it looked straight at them.",
        "Cats have been disappearing for weeks, residents say.",
        "One video, very dark, has been shared thousands of times.",
        "Something screams near the river after midnight.",
    ),
    lead = "Two teenagers walking home along the river after a ball game saw something come out of the " +
        "big storm drain under the bridge: grey, nearly hairless, with a hunched back and a long, thin " +
        "tail. It stared at them in the streetlight and then trotted off down the bank.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the silt at the mouth of the drain: oval prints of four toes round a pad, each toe with " +
                "a sharp claw mark in front, in a neat straight line.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A resident's recording from her back step: short, high yips, and then a long scream " +
                "that breaks into barks.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A shop's security camera on the river road: something low and long trotting under a " +
                "streetlight, its back bare and grey.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "One of the teenagers drew it for the paper: hunched, head low, bony hips higher than its " +
                "shoulders.",
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Patchy, coarse hair on the drain's grate, tan and grey, in tufts that come away in the hand.",
        ),
    ),
    solvedNote = "Four toes and claws, yips and loose tufts of hair. A coyote, sick with mange, " +
        "living in the drain and taking the cats. Animal control has trapped it, and it's being treated.",
)

private val RED_FACE_IN_THE_FIELD = RegionalStory(
    id = "red-face-in-the-field",
    creature = SANDHILL_CRANE,
    scene = Scene.PASTURE,
    headlines = listOf(
        "Couple Chased by Red-Eyed Thing on Farm Road",
        "\"Wings Wider Than the Truck\"",
        "Grey Figure Rose Out of the Field",
        "Red Eyes Seen Over the Bean Field",
        "Drivers Report Huge Winged Shape at Dusk",
    ),
    teasers = listOf(
        "It stood up out of the field taller than the fence, a couple says.",
        "Its eyes glowed red in the headlights.",
        "Then it spread its wings and came up after the truck.",
        "It made a sound, they say, like nothing alive.",
        "Two other drivers have called the paper since.",
    ),
    lead = "A couple driving a farm road at dusk saw a tall grey figure standing in the field beside the " +
        "road, with red round its eyes that glowed in the headlights. As they slowed, it spread huge " +
        "wings and rose up after the truck with a sound they can't describe, then turned off over the " +
        "trees.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the wet ground at the field's edge: a bird's prints, three long, thin toes splayed " +
                "forward, each print as long as a hand.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The truck's dash camera picked up the sound: a loud, rolling, rattling cry, high and " +
                "harsh, repeated as it rose.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A hunting camera on the field's edge: a tall, thin grey figure standing upright, blurred, " +
                "nearly as high as the fence post.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The wife drew it as they saw it last: a figure with great wings spread, flying low over " +
                "the truck.",
            Witness(WitnessFigure.WOMAN, "The wife"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A long grey feather from the field's edge, softer and plainer than any eagle's.",
        ),
    ),
    solvedNote = "A bird's three toes, a rattling bugle and a grey feather. A sandhill crane, four feet " +
        "tall with bare red skin round its eyes, put up off the field by the truck. Mothman was blamed on " +
        "one too.",
)

private val THE_MARSH_BOARDWALK = RegionalStory(
    id = "the-marsh-boardwalk",
    creature = SANDHILL_CRANE,
    scene = Scene.PINE_BARRENS,
    headlines = listOf(
        "Birders Flee the Boardwalk",
        "Something Tall Was Watching From the Reeds",
        "\"It Screamed and Spread Its Wings\"",
        "Winged Figure Seen Over the Marsh at Dawn",
        "Nature Trail Closed After Strange Sighting",
    ),
    teasers = listOf(
        "Two birders say a tall grey figure stood up out of the reeds.",
        "It was taller than the railing, they say, and it watched them.",
        "Then it opened wings as wide as the boardwalk.",
        "The trail is closed while rangers take a look.",
        "One of them dropped her binoculars, and didn't go back for them.",
    ),
    lead = "Two birders on the marsh boardwalk at first light saw a tall grey shape rise up out of the " +
        "reeds a few yards off, red round the eyes and taller than the railing. It let out a terrible " +
        "rattling scream and spread wings as wide as the boardwalk, and they ran.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "In the mud under the boardwalk: three long toes forward from a narrow heel, a bird's " +
                "prints, but a very big bird's.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One of them was recording birdsong: then a loud, rolling rattle, high and harsh, that " +
                "drowns everything else.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A ranger's camera on the marsh: a tall, thin grey figure standing upright among the reeds, " +
                "blurred, its head small and high.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The other birder drew it on her checklist: great wings spread wide, rising out of the reeds.",
            Witness(WitnessFigure.WOMAN, "The other birder"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "A long, soft grey feather caught on the boardwalk railing.",
        ),
    ),
    solvedNote = "A big bird's prints, a rattling call and a long grey feather. Two birders should " +
        "have known a sandhill crane, but nobody expects one to stand up that close in the half-dark.",
)

private val HUMPS_OFF_THE_POINT = RegionalStory(
    id = "humps-off-the-point",
    creature = RIVER_OTTERS,
    scene = Scene.LAKE_SHORE,
    headlines = listOf(
        "Row of Humps Seen Off the Point",
        "\"It Was Forty Feet Long\"",
        "Lake Monster Back, Say Fishermen",
        "Something Long Swam Against the Wind",
        "Retired Teacher Films Humps in the Water",
    ),
    teasers = listOf(
        "Four dark humps, one after another, moving fast along the shore.",
        "Two fishermen say it dived and came up again further on.",
        "It was long, they say, longer than their boat.",
        "A retired teacher has video, but it's a long way off.",
        "It went against the wind, so it wasn't a log.",
    ),
    lead = "Two men fishing off the point at sunrise watched a line of dark humps, four or five of them, " +
        "moving fast along the shore against the wind. It dived, all of it, and came up again further " +
        "along, still in a line, longer than their boat.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the sand where the humps went in: small prints with five clawed toes, a lot of them, " +
                "and a long drag mark running between them into the water.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The teacher's video has sound: a run of splashes, quick and close together, then quiet as " +
                "it goes under.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A cabin's camera on the dock: something long and low and dark, sliding off the boards into " +
                "the water.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The fishermen drew it on the back of a bait box: a row of humps in the water, one behind " +
                "another.",
            Witness(WitnessFigure.DECKHAND, "One of the fishermen"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Fine, dense brown fur on the rocks where the humps came ashore, slick and still damp.",
        ),
    ),
    solvedNote = "Five-toed prints, a tail drag and fur on the rocks. A family of otters swimming " +
        "in a line, diving one after another, looks like one long back in humps. They make a lot of " +
        "lake monsters.",
)

private val UNDER_THE_BRIDGE = RegionalStory(
    id = "under-the-bridge",
    creature = RIVER_OTTERS,
    scene = Scene.RIVER_TOWN,
    headlines = listOf(
        "Serpent Seen Under the Old Bridge",
        "\"Like a Snake as Long as a Car\"",
        "Something in the River Is Back",
        "Anglers Watch a Long Back Rise and Dive",
        "Bridge Walkers Report River Monster",
    ),
    teasers = listOf(
        "People on the bridge watched a long back roll through the water below.",
        "It came up in humps, they say, one after another.",
        "An angler says it took his stringer of fish.",
        "Kids have been dared to swim there for years. Not this summer.",
        "There's a photo, and it's very blurry.",
    ),
    lead = "People crossing the old bridge in the evening watched something long and dark roll through " +
        "the river below, its back breaking the surface in humps one after another, before it all went " +
        "under at once. An angler on the bank says it took the fish off his stringer.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "On the muddy bank under the bridge: small five-toed prints with claws, crowded together, " +
                "and a thick drag line between them.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A video from the bridge: a burst of splashing, quick and busy, and then the river going quiet.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A camera on the boat ramp: a long, low, dark shape coming out on the concrete.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "A boy on the bridge drew it: humps in the water, in a row, getting smaller towards the end.",
            Witness(WitnessFigure.BOY, "A boy who was on the bridge"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Soft brown fur in the mud at the ramp, short and very dense, and a scatter of fish scales.",
        ),
    ),
    solvedNote = "Clawed prints, a tail drag and soft fur. Otters, a whole family of them, swimming " +
        "in a line under the bridge and helping themselves to the angler's fish.",
)

private val FALSE_REPORT_STORIES = listOf(
    AT_THE_DUMPSTER,
    THE_BIRDFEEDER,
    THE_GOAT_PEN,
    THE_STORM_DRAIN,
    RED_FACE_IN_THE_FIELD,
    THE_MARSH_BOARDWALK,
    HUMPS_OFF_THE_POINT,
    UNDER_THE_BRIDGE,
)

/**
 * Every false report, one case for each state its animal ranges over. Each state's case uses the
 * field guide that state's own cases use, with the animals that range there added, as every case
 * there shows while false reports are on.
 */
val FALSE_REPORT_CASES: List<CaseDefinition> by lazy {
    val guides = ALL_CASES.groupBy { it.state }.mapValues { (state, cases) ->
        (cases.first().suspects + ordinaryAnimalsIn(state)).distinctBy { it.id }
    }
    FALSE_REPORT_STORIES.flatMap { it.cases(guides) }
}

/** The false reports that run in [state]'s paper, for a player who has them on. */
fun falseReportsIn(state: String?): List<CaseDefinition> = FALSE_REPORT_CASES.filter {
    state != null &&
        it.state == state
}

/** Whether [definition] is a false report: its answer is an ordinary animal. */
val CaseDefinition.isFalseReport: Boolean get() = answer.ordinary

/**
 * The field guide the player picks from on [definition]: its own suspects, plus the ordinary
 * animals in range when [falseReports] is on. A false report always has them, as it only runs with
 * them on.
 */
fun fieldGuideFor(definition: CaseDefinition, falseReports: Boolean): List<Suspect> =
    if (falseReports || definition.isFalseReport) {
        (definition.suspects + ordinaryAnimalsIn(definition.state)).distinctBy { it.id }
    } else {
        definition.suspects.filter { !it.ordinary }
    }

/** The suspect [id] the player could have named on [definition], ordinary animals included. */
fun suspectOn(definition: CaseDefinition, id: String?): Suspect? = id?.let {
    definition.suspects.firstOrNull { s -> s.id == it }
        ?: ordinaryAnimalsIn(definition.state).firstOrNull { s -> s.id == it }
}
