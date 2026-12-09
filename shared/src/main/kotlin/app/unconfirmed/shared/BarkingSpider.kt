package app.unconfirmed.shared

/*
 * The barking spider: blamed for a noise at picnics, campouts and family suppers all over the
 * country. The cases play it straight. Only the headlines and the solved notes let on.
 *
 * Australia's whistling tarantulas really do make a noise when cornered, by rubbing spines on
 * their jaws, and one is called the barking spider. That's what the field guide builds on.
 *
 * Nothing here may refer to the vals in Cases.kt, which reads these lists while it's being set up.
 */

/** Reported everywhere, so it's in every state's field guide. */
internal val BARKING_SPIDER = RegionalCreature(
    Suspect(
        "barking-spider",
        "Barking Spider",
        "Reported under porches, picnic tables and tent floors in every state, and nearly always heard " +
            "rather than seen. A hairy spider the size of a fist, said to rear up and give a short, gruff " +
            "bark when it's cornered, much as Australia's whistling tarantulas hiss. Too light to leave " +
            "prints. It keeps low, and strings silk as thick as fishing line.",
        traits(PRINTS_NONE, CALL_BARK, CAM_LOW, SKETCH_SPIDER, SAMPLE_SILK),
    ),
    setOf(
        "AL", "AZ", "AR", "CA", "CO", "CT", "DE", "FL", "GA", "ID", "IL", "IN", "IA", "KS", "KY", "LA",
        "ME", "MD", "MA", "MI", "MN", "MS", "MO", "MT", "NE", "NV", "NH", "NJ", "NM", "NY", "NC", "ND",
        "OH", "OK", "OR", "PA", "RI", "SC", "SD", "TN", "TX", "UT", "VT", "VA", "WA", "WV", "WI", "WY",
        "AK", "HI",
    ),
)

private val THE_REUNION = RegionalStory(
    id = "the-reunion",
    creature = BARKING_SPIDER,
    scene = Scene.PASTURE,
    place = "The park pavilion",
    headlines = listOf(
        "Barking Under the Reunion Table",
        "Something Barked During Grace",
        "Family Reunion Ends Early",
        "Nobody at the Reunion Will Own Up to It",
        "Uncle Blames Spider, Family Unconvinced",
    ),
    teasers = listOf(
        "Halfway through grace, something under the table barked.",
        "There's no dog in the family. There wasn't one at the park.",
        "An uncle says he saw something dark and leggy run off into the grass.",
        "The bark came from down low, near the end of the long table.",
        "Forty people heard it. Every one of them says it came from somewhere else.",
    ),
    lead = "A family reunion at a park pavilion broke up early yesterday after a short, gruff bark came " +
        "from under the long table, right in the middle of grace. Nobody brought a dog. An uncle at the " +
        "end of the table says he saw something dark, round and leggy run off into the grass.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The dirt under the table is scuffed by forty pairs of shoes, and nothing else. Whatever was " +
                "down there was too light to leave a mark.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "A cousin was filming grace. In the quiet, from somewhere under the table, one short, gruff " +
                "bark, then a smaller one, then a lot of people talking at once.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "A wildlife camera on a pavilion post caught something low in the grass at dusk, no bigger " +
                "than a fist, with legs splayed out all round it.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The uncle's drawing: a round, hairy body on eight bent legs. He's drawn its mouth open, " +
                "mid-bark.",
            Witness(WitnessFigure.FARMER, "The uncle from the end of the table"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Strung between two table legs, a single strand of silk as thick as fishing line.",
        ),
    ),
    solvedNote = "Eight legs, one bark, and never anyone's fault. Every family reunion has one.",
)

private val THE_TENT = RegionalStory(
    id = "the-tent",
    creature = BARKING_SPIDER,
    scene = Scene.TIMBER,
    place = "The scout camp",
    headlines = listOf(
        "Something Barked in the Tent at 2 A.M.",
        "Six Scouts, One Tent, Nobody Talking",
        "Troop Leader Blames Spider",
        "Campout Cut Short After Chili Night",
        "Scouts Report Noise Inside Tent",
    ),
    teasers = listOf(
        "Six boys in one tent, and something in there with them barked.",
        "The troop leader heard it from the next tent over.",
        "One of the boys says he felt something walk across his sleeping bag.",
        "They checked the tent with flashlights and found nothing at all.",
        "The troop packed up at first light, a day early.",
    ),
    lead = "A scout troop camping in the woods says something barked inside one of the tents at two in " +
        "the morning. The six boys in it were all awake by then, and all six say it wasn't them. One says " +
        "he felt something small with a lot of legs walk across his sleeping bag.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The tent floor and the dirt around it, checked at dawn. Boot prints, and nothing small " +
                "enough to fit through the door flap.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "One boy's phone was recording the rain. Under it, from right inside the tent, a single gruff " +
                "bark. Then six boys shouting.",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera the troop set for deer caught something low and round crossing the campsite, " +
                "its legs a blur.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "The boy's drawing: a fat, furry body with eight long legs. He says the legs are \"about " +
                "right\" and the body was bigger.",
            Witness(WitnessFigure.BOY, "One of the scouts from the tent"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Across the tent door, at ankle height, a strand of silk so tough it had to be cut with a " +
                "pocketknife.",
        ),
    ),
    solvedNote = "Low, light, eight legs and a bark. The troop leader has put \"check for spiders\" on the " +
        "camping list, right under \"no more chili.\"",
)

private val GRANDPAS_CHAIR = RegionalStory(
    id = "grandpas-chair",
    creature = BARKING_SPIDER,
    scene = Scene.RIVER_TOWN,
    place = "A front porch in town",
    headlines = listOf(
        "Grandpa Says It's Been Under His Chair for Years",
        "Barking on the Porch After Supper",
        "Retiree Stands By His Story",
        "Family Sets Up Camera to Prove Grandpa Wrong",
        "It Only Barks When He Sits Down",
    ),
    teasers = listOf(
        "He says something lives under the porch and barks most evenings.",
        "His family has heard it. They have other ideas about where it comes from.",
        "His grandchildren set up a camera to settle it.",
        "He's told the story for years. This time he has a recording.",
        "It's quiet all day, he says, and barks after supper.",
    ),
    lead = "An old man in town says something has lived under his front porch for years, and barks most " +
        "evenings after supper, usually just as he sits down in his rocking chair. His family has always " +
        "laughed it off. This week his grandchildren set up a camera to prove him wrong.",
    clues = listOf(
        Clue(
            "prints",
            ClueType.FOOTPRINTS,
            "The dust under the porch boards hasn't been disturbed in years. Nothing heavy has walked " +
                "through it.",
        ),
        Clue(
            "audio",
            ClueType.AUDIO,
            "The grandchildren's recording: the rocker creaks, and from under the boards comes a short, " +
                "gruff bark. Then a long silence, and Grandpa saying, \"Told you.\"",
        ),
        Clue(
            "trailcam",
            ClueType.TRAIL_CAM,
            "The camera under the porch caught something low and round at the edge of the frame, legs " +
                "spread wide, and then not.",
        ),
        Clue(
            "sketch",
            ClueType.WITNESS_SKETCH,
            "Grandpa's drawing, made years ago and kept in a drawer: a hairy, round body on eight " +
                "jointed legs.",
            Witness(WitnessFigure.GRANDFATHER, "Grandpa"),
        ),
        Clue(
            "sample",
            ClueType.SAMPLE,
            "Under the rocking chair, a strand of silk thicker than any web's, stretched between two " +
                "porch boards.",
        ),
    ),
    solvedNote = "It's real, it barks, and it only ever lives right under Grandpa's chair. He'd like an apology.",
)

/** The barking spider's stories, which Cases.kt runs with the other regional ones. */
internal val BARKING_SPIDER_STORIES: List<RegionalStory> = listOf(THE_REUNION, THE_TENT, GRANDPAS_CHAIR)
