package app.unconfirmed.shared

import kotlinx.serialization.Serializable

/*
 * Readers' letters: short cases about creatures the player has already confirmed. A reader writes to
 * say they've seen one, and the player goes to find out. There's a single clue, and the creature is
 * close from the start. Sometimes the reader is wrong, and it was an ordinary animal: a false report.
 *
 * The mailbag opens with the first cryptid the player confirms, and a letter comes every
 * [LETTER_HOURS] after that while there's room for it. A letter's case isn't one of the
 * paper's, so it never takes a story's place. It's built from one of them: see [letterCase].
 */

/** The most letters the mailbag holds, counting any the player is out on. */
const val MAX_LETTERS = 5

/** How many hours apart letters come. */
const val LETTER_HOURS = 8

private const val LETTER_MILLIS = LETTER_HOURS * 60 * 60 * 1000L

/** How often a reader is wrong, when there's an animal they could have mistaken it for. */
const val MISTAKEN_READER = 0.4

/** The heat a letter's case starts with: half of it all, as the reader has only just seen it. */
const val LETTER_HEAT = MAX_HEAT / 2

/** How many ways the same reader's story can be worded: see [letterWords]. */
private const val LETTER_WORDINGS = 10_000

/** How many wordings a new letter tries, to find one unlike the letters the player has just read. */
private const val WORDING_TRIES = 30

/** A letter from a reader who says they've seen [claimId]. [clueType] is the one clue its case, [caseId], has. */
@Serializable
data class Letter(val caseId: String, val claimId: String, val clueType: ClueType)

/** The letters the player hasn't finished with, oldest first, and when the last one came. */
@Serializable
data class Mailbag(val letters: List<Letter> = emptyList(), val lastAtMillis: Long? = null) {
    /** The letters still to be taken up: all but those whose cases are in [open], under way or paused. */
    fun waiting(open: Collection<String>): List<Letter> = letters.filter { it.caseId !in open }

    /** The mailbag with [letter] in it, if there is one and there's room. */
    fun with(letter: Letter?): Mailbag =
        if (letter == null || letters.size >= MAX_LETTERS) this else copy(letters = letters + letter)

    /**
     * The mailbag at [now], with a letter from [write] for each [LETTER_HOURS] gone by, as long as
     * there's room. The first comes straight away. The clock only runs while there's room, so a
     * player who empties a full mailbag waits the usual time for the next. [write] is given the
     * letters already in it.
     */
    fun delivered(now: Long, write: (List<Letter>) -> Letter?): Mailbag {
        val since = lastAtMillis ?: return with(write(letters)).copy(lastAtMillis = now)
        var bag = this
        var due = since + LETTER_MILLIS
        while (due <= now && bag.letters.size < MAX_LETTERS) {
            bag = bag.with(write(bag.letters))
            due += LETTER_MILLIS
        }
        val full = bag.letters.size >= MAX_LETTERS
        return bag.copy(lastAtMillis = if (full) now else due - LETTER_MILLIS)
    }

    /** The mailbag once [caseId] is closed. */
    fun without(caseId: String): Mailbag = copy(letters = letters.filter { it.caseId != caseId })
}

/** Whether readers write to the player yet: they do once a cryptid is confirmed. */
fun mailbagOpen(journal: List<JournalEntry>): Boolean = confirmedCreatures(journal).isNotEmpty()

/**
 * A new letter, or null if no reader has anything to write about. It claims a creature the player
 * has confirmed that no letter already in [letters] does. It comes from any state the creature is
 * reported in, as readers write from all over, whether or not the player's fame reaches there yet.
 * Each state is as likely as the next, however many stories it has. What's really there is that
 * creature or, now and then, an ordinary animal from a false report in the same sort of place there.
 * The one clue can always tell those two apart. It's worded as unlike the letters in the mailbag, and
 * the last few answered, as it can be.
 */
fun newLetter(journal: List<JournalEntry>, letters: List<Letter>, random: SeededRandom): Letter? {
    fun <T> pick(from: List<T>): T = from[random.nextInt(from.size)]
    val written = letters.map { it.claimId }.toSet()
    val claims = (confirmedCreatures(journal) - written).filter { id -> ALL_CASES.any { it.answerId == id } }.sorted()
    if (claims.isEmpty()) return null
    val claimId = pick(claims)
    val cases = ALL_CASES.filter { it.answerId == claimId }
    val from = pick(cases.map { it.state }.distinct().sorted())
    val truth = pick(cases.filter { it.state == from })
    val answered = journal.map { it.caseId }.filter { it.startsWith(LETTER_PREFIX) }.takeLast(MAX_LETTERS)
    val recent = (answered + letters.map { it.caseId })
        .mapNotNull { id -> letterCase(id)?.let { letterWords(id, it.scene) } }
    fun idFor(real: CaseDefinition): String =
        List(WORDING_TRIES) { letterId(claimId, real, random.nextInt(LETTER_WORDINGS)) }
            .minBy { id -> letterWords(id, real.scene).let { words -> recent.sumOf(words::linesShared) } }
    val mistakes = falseReportsIn(truth.state).filter { it.scene == truth.scene && telling(truth, it).isNotEmpty() }
    if (mistakes.isNotEmpty() && random.nextDouble() < MISTAKEN_READER) {
        val real = pick(mistakes)
        return Letter(idFor(real), claimId, pick(telling(truth, real)))
    }
    return Letter(idFor(truth), claimId, pick(letterClues(truth.answer).map { it.type }))
}

/** The kinds of clue that show something different for the creatures behind [claimed] and [real]. */
private fun telling(claimed: CaseDefinition, real: CaseDefinition): List<ClueType> =
    letterClues(real.answer).map { it.type }.filter { type ->
        claimed.answer.traits[type] != null && claimed.answer.traits[type] != real.answer.traits[type]
    }

// ---- The case behind a letter --------------------------------------------------------------------

private const val LETTER_PREFIX = "letter:"

private fun letterId(claimId: String, real: CaseDefinition, wording: Int) = "$LETTER_PREFIX$claimId:${real.id}:$wording"

/** Whether this is the case behind a reader's letter rather than a story in the paper. */
val CaseDefinition.isLetter: Boolean get() = id.startsWith(LETTER_PREFIX)

private val letterCases = java.util.concurrent.ConcurrentHashMap<String, CaseDefinition>()

/**
 * The case behind the letter [id], or null if it isn't one or its creatures are no longer in the
 * game. It has the state, scene, field guide and answer of the paper's case it's named for, but
 * words of its own: a player who had already solved that one would know its clues on sight. Letters
 * from before there were wordings have none in their ids, and still work.
 */
fun letterCase(id: String): CaseDefinition? {
    if (!id.startsWith(LETTER_PREFIX)) return null
    letterCases[id]?.let { return it }
    val (claimId, realId) = id.removePrefix(LETTER_PREFIX).split(':').takeIf { it.size in 2..3 } ?: return null
    val real = paperCaseById(realId) ?: return null
    val claim = ALL_CASES.firstOrNull { it.answerId == claimId }?.answer?.name ?: return null
    return real.copy(
        id = id,
        place = null,
        headlines = listOf("A Letter About $claim", "Reader Reports $claim", "A Reader Swears It’s $claim"),
        teasers = listOf("A reader writes in about $claim."),
        lead = letterWords(id, real.scene).text(claim),
        clues = letterClues(real.answer),
        solvedNote = if (claimId == real.answerId) {
            "The reader had it right, and has asked for that in writing."
        } else {
            "The reader had been sure it was $claim. They say it was the light."
        },
        story = id,
    ).also { letterCases[id] = it }
}

/** The lines a letter is made of. [closing] comes after the signature if it's a [postscript]. */
internal data class LetterWords(
    val greeting: String?,
    val opening: String,
    val claim: String,
    val closing: String,
    val signature: String,
    val postscript: Boolean,
) {
    /** The whole letter, saying the reader saw [creature]. */
    fun text(creature: String): String {
        val story = "$opening ${claim.replace("%", creature)}"
        val rest = if (postscript) listOf(story, signature, "P.S. $closing") else listOf("$story $closing", signature)
        return (listOfNotNull(greeting) + rest).joinToString("\n\n")
    }

    /** How many lines a player who had read [other] would know. Greetings don't count, as those are stock. */
    fun linesShared(other: LetterWords): Int =
        listOf(opening == other.opening, claim == other.claim, closing == other.closing, signature == other.signature)
            .count { it }
}

/**
 * How the letter [id], from a place like [scene], is worded. It's always the same for the same id. It
 * never depends on whether the reader is right, so there's nothing in it to give that away.
 */
internal fun letterWords(id: String, scene: Scene): LetterWords {
    val random = SeededRandom(id.hashCode().toLong())
    fun pick(from: List<String>) = from[random.nextInt(from.size)]

    // Only a line that clashes is picked again, so every other letter keeps the words it had.
    fun pickToFit(from: List<String>, soFar: String): String {
        val line = pick(from)
        return if (spousesClash(soFar, line)) pick(from.filterNot { spousesClash(soFar, it) }) else line
    }
    val greeting = pick(LETTER_GREETINGS).takeIf { random.nextInt(2) == 0 }
    val opening = pick(LETTER_OPENINGS.getValue(scene))
    val claim = pickToFit(LETTER_CLAIMS, opening)
    val closing = pickToFit(LETTER_CLOSINGS, "$opening $claim")
    return LetterWords(
        greeting = greeting,
        opening = opening,
        claim = claim,
        closing = closing,
        signature = pick(LETTER_SIGNATURES),
        postscript = random.nextInt(3) == 0,
    )
}

private val SPOUSE = Regex("\\bmy (wife|husband)\\b", RegexOption.IGNORE_CASE)

/** Whether one of these mentions the reader's wife and the other their husband. */
private fun spousesClash(one: String, other: String): Boolean {
    fun spouseIn(text: String) = SPOUSE.find(text)?.groupValues?.get(1)
    val first = spouseIn(one) ?: return false
    val second = spouseIn(other) ?: return false
    return first != second
}

/** One clue of each kind that shows something of [creature], in words that fit anything with the same trait. */
private fun letterClues(creature: Suspect): List<Clue> = ClueType.entries.mapNotNull { type ->
    LETTER_CLUES[type to creature.traits[type]]?.let { Clue(type.name.lowercase(), type, it) }
}

/** How some letters begin. The rest go straight in. */
private val LETTER_GREETINGS = listOf(
    "Dear Editor,",
    "To whom it may concern,",
    "Dear Sir or Madam,",
    "To the monster desk,",
    "Hello again,",
    "Dear Unconfirmed,",
)

/**
 * How a letter opens, by the kind of place it's from. None of them says what the thing looked or
 * sounded like, or what it did, as the reader may be wrong about what it was.
 */
private val LETTER_OPENINGS = mapOf(
    Scene.LAKE_SHORE to listOf(
        "I was down by the water with a thermos and no plans when I found I had company.",
        "My brother-in-law says nothing ever happens at the water’s edge. My brother-in-law was not there on Tuesday.",
        "I have fished the same spot for twenty years and never had a story worth telling. I have one now.",
        "I only went down to the water to rinse out a bucket. The bucket is still there.",
        "We were having a picnic by the water. We are now a family that picnics indoors.",
        "I was teaching my nephew to skip stones. He got to four, and then neither of us was counting.",
        "There’s a bench by the water with my late uncle’s name on it. I was sitting on it at the time. He’d have loved this.",
        "I had just got the boat tied up, and I have never been so glad to be done with a boat.",
        "My doctor told me to spend more time near water, for my nerves. I’ll be taking that up with my doctor.",
        "I sketch the shoreline on my days off. That day’s page has one line on it, and the line goes off the edge.",
    ),
    Scene.TIMBER to listOf(
        "I walk the same trail every morning, and every morning it has been trees. Not this morning.",
        "I went into the woods for some peace and quiet and got neither.",
        "I was looking for mushrooms, so I had my eyes on the ground. I should have kept them there.",
        "I know every stump in those woods by name. What I met was not a stump.",
        "My hiking club has nine members. On Saturday we all took the short way back, and nobody discussed it.",
        "I had stopped to tie my boot. I did the rest of the trail with it untied.",
        "I count birds for a hobby. I put my pencil down at eleven birds and one other thing.",
        "The trail map says “points of interest” and lists a footbridge. The map needs updating.",
        "I was stacking firewood at the edge of the trees. It’s half a stack, and it’s staying that way.",
        "I told my wife I’d be an hour in the woods. I was back in ten minutes, and she knew better than to ask.",
    ),
    Scene.PASTURE to listOf(
        "The cows all turned to look at the same spot, so I did too. I wish the cows had kept it to themselves.",
        "I was mending fence out in the far field, and something was out there with me.",
        "I’ve farmed this land all my life, and I thought I’d been introduced to everything on it.",
        "I had one gate left to shut. Somebody else can shut it.",
        "My tractor quit in the middle of the field, which was only the second worst part of my day.",
        "You can see for miles out here, and most days there’s nothing to see. I miss most days.",
        "The dog wouldn’t get out of the truck. I ought to have listened to the dog.",
        "I was flying a kite with my granddaughter in the big field. We let go of the kite.",
        "My neighbor and I haven’t spoken since the business with the hay. We spoke on Thursday, on account of this.",
        "I went out to check the water trough. The trough is fine. I am less so.",
    ),
    Scene.RIDGE to listOf(
        "I climbed up to the ridge for the view. The view was not what I remember most.",
        "My knees don’t care for the ridge, and after last week the rest of me agrees with them.",
        "I had my lunch laid out on a flat rock. I hope whoever has it now enjoys the egg salad.",
        "I collect rocks. I came down from the high ground without a single one, which has never happened before.",
        "It takes me two hours to climb up there and one to get down. My new record is fifteen minutes.",
        "There’s a register at the top where hikers sign their names. I wrote “LEAVING” and left.",
        "I went up there to scatter some wildflower seed. I scattered all of it at once.",
        "My phone gets one bar up on the rocks. I used it to call my mother.",
        "I proposed to my wife up on those rocks, so I thought I knew what a shock felt like up there.",
        "I’d set up my telescope on the high ground. In the end I didn’t need it.",
    ),
    Scene.RIVER_TOWN to listOf(
        "I was putting the bins out, in my good slippers, when I saw it at the end of the street.",
        "We are a quiet town. I have lived here forty years and the last big news was a new stop sign.",
        "I was locking up the shop when I saw it. I unlocked the shop, went back in, and stayed a while.",
        "I’m on the neighborhood watch. For six years I have watched the neighborhood, and it finally did something.",
        "I was waiting for the bus. I have decided I’m a person who walks.",
        "I had just found a good parking spot, right out front. I gave it up without a second thought.",
        "I deliver the mail, so I know what belongs on our street and what doesn’t.",
        "I’ve complained to the town about that alley before. This time I had to ask for a different form.",
        "I was up a ladder doing the gutters, so I had a better look than I would have liked.",
        "The whole street came out to see what I was shouting about. They were very quick to go back in.",
    ),
    Scene.PINE_BARRENS to listOf(
        "I took the old road through the wet ground because it saves ten minutes. It did not save ten minutes.",
        "Nobody goes out to the bog without a reason. Mine was a lost hat, and it can stay lost.",
        "I was picking berries out by the bog. I have half a pail, and that will have to do for the pie.",
        "I lost a boot in the mud out there. I did not stop for it, and you’ll soon see why.",
        "My grandmother always said to keep out of the marsh. She never said why, and I’d like a word with her.",
        "I photograph wildflowers in the wetlands. I have forty pictures of flowers and one of my own thumb.",
        "There’s a boardwalk through the marsh, and I have never before seen the point of a railing.",
        "I was showing a visitor our wetlands. They’ve gone home early and left me a very short review.",
        "My truck got stuck where the road goes soft. I hoped somebody would come along. I’ll be more specific next time.",
        "I study moss. It’s calm work, as a rule.",
    ),
)

/** What the reader says it was. The creature's name goes in for %, bare, as only some take a "the" or an "a". */
private val LETTER_CLAIMS = listOf(
    "I know what I saw, and what I saw was this: %.",
    "I’ll put it plainly, since my husband won’t. %.",
    "I read your column, so I knew right away. %. No question.",
    "I looked it up afterwards, and there’s only one thing it could be: %.",
    "My daughter says to just write it down, so here it is. %.",
    "I’ve been over it all with a cup of tea, and then a second cup. %. It has to be.",
    "The library had one book on the subject, and I’ve read it twice. My verdict: %.",
    "I’ll save you some time. %.",
    "I took it to the breakfast crowd at the diner, and we put it to a vote. The winner: %.",
    "I’m told I exaggerate, so I’ll use as few words as I can. %.",
    "There’s a name for what I saw, and I’m not too proud to use it: %.",
    "I never believed a word of it until now. %. There, I’ve said it.",
    "I have ruled out everything else, including my cousin. That leaves this: %.",
    "My hand is shaking a little, so I’ll print it clearly. %.",
    "I did a crossword to settle my nerves, and all I could think to write in it was this: %.",
    "You’ll have had letters like this before, but not from me. %.",
)

/** How a letter ends, or its P.S.: each has to make sense as either. */
private val LETTER_CLOSINGS = listOf(
    "Please send your expert. I have told everyone they’re coming.",
    "I would have taken a picture, but I was busy leaving.",
    "It may still be about. I have not been back to check, and I won’t be.",
    "Kindly print this before my sister writes in with her version.",
    "I am not a nervous person. Ask anyone but the neighbors.",
    "If it turns out to be a dog, please don’t use my name.",
    "I’ve marked the spot. You can’t miss it, though I’d like to.",
    "I don’t want any fuss. A front page would be plenty.",
    "I had not been drinking. I’d like that printed too.",
    "My wife thinks I should let it go. My wife wasn’t there.",
    "Is there a reward? I’m only asking for a friend.",
    "I’ve started leaving the porch light on, and I’d like to be able to stop.",
    "If your expert does come, they should bring sensible shoes.",
    "I told the sheriff, who told me to write to you.",
    "Please hurry. My brother is charging people to look at the spot.",
    "I’ve enclosed a map, but I drew it in a hurry and north may be wrong.",
    "You may keep the stamp.",
    "I’d be glad to be wrong about this, for once.",
    "My book club would like a speaker, if your expert is free.",
    "I have canceled my other paper.",
)

private val LETTER_SIGNATURES = listOf(
    "Yours, wide awake,\nDot",
    "Respectfully,\nA longtime subscriber",
    "Sincerely,\nWalt (retired)",
    "Yours in haste,\nMarlene",
    "Regards,\nName withheld, though everyone here will guess",
    "Faithfully,\nGus, and Gus’s dog",
    "With some urgency,\nPearl",
    "Yours truly,\nA former skeptic",
    "Cordially,\nThe Hendersons (all five of us)",
    "Best wishes,\nEarl, no relation to the other Earl",
    "Yours, indoors,\nBernadette",
    "Sincerely,\nA concerned citizen, and a good speller",
    "Hoping never to write again,\nLou",
    "Thanking you in advance,\nMrs. Alvarez, Room 12",
    "Yours, with the door locked,\nTheo",
    "Signed,\nA reliable witness",
    "Warmly,\nOpal, age 81 and sharp as a tack",
    "Regards,\nRuss, from the hardware store",
)

/** What each kind of clue says for each trait. It says only what the trait does: see Traits.kt. */
internal val LETTER_CLUES: Map<Pair<ClueType, String?>, String> = mapOf(
    ClueType.FOOTPRINTS to mapOf(
        PRINTS_DEEP to "Right where the reader said to look: wide prints, pressed deep into the mud.",
        PRINTS_NONE to "The ground is soft right where the reader said to look, and there isn’t a print on it.",
        PRINTS_SHALLOW to
            "Faint prints, far apart and barely pressed in. Whatever made them hardly weighed on the ground.",
        PRINTS_CLAWED to "Clawed prints in the mud, with a long drag mark running between them.",
        PRINTS_HOOVES to "A line of hoof prints in the mud, cloven and neat, going the way the reader pointed.",
        PRINTS_PADDED to "Round, padded prints, four toes to each and no claw marks at all.",
        PRINTS_CANINE to "Narrow, oval prints like a dog’s, four toes and the nicks of claws, in a tidy line.",
        PRINTS_SIX_TOED to "Prints something like a dog’s, but too broad, and there are six toes to every one of them.",
        PRINTS_TOELESS to "Small, round prints at the spot the reader marked, pressed flat, with no toes to them.",
        PRINTS_THREE_TOED to
            "Long, deep prints with a wide heel and three fat, round toes. The reader has counted twice.",
        PRINTS_HAND to
            "Not footprints. Handprints, pressed flat in the mud, each with four fingers and a crooked thumb.",
        PRINTS_LONG_FOOTED to
            "Very long, narrow prints, three toes to each and a claw to every toe. They’re longer than the reader’s own.",
        PRINTS_BIRD to "Three long toes to a print, splayed forward from a narrow heel, like a big bird’s.",
    ),
    ClueType.AUDIO to mapOf(
        CALL_SHRILL to "The reader left a tape recorder out. Near the end, something shrieks, high and sharp.",
        CALL_HOWL to "The reader left a tape recorder out. Near the end there’s a long, rising howl.",
        CALL_NONE to
            "The reader left a tape recorder out. It ran for hours and caught nothing at all, not even a cricket.",
        CALL_SPLASH to "The reader left a tape recorder out. Near the end there’s one great splash, then quiet.",
        CALL_VOICE to "The reader left a tape recorder out, singing to themselves. On the tape, something sings back.",
        CALL_KNOCK to "The reader left a tape recorder out. It picked up tapping, steady as a hammer on rock.",
        CALL_WEEP to "The reader left a tape recorder out. Near the end, something is sobbing softly.",
        CALL_LAUGH to "The reader left a tape recorder out. Something laughs, long and wild. Nobody had told a joke.",
        CALL_BARK to "The reader left a tape recorder out. There’s one short, gruff bark, from very low down.",
    ),
    ClueType.TRAIL_CAM to mapOf(
        CAM_LOW to "The reader’s trail camera got one frame: something long and low to the ground, mostly out of shot.",
        CAM_UPRIGHT to "The reader’s trail camera got one frame: a blurred shape, standing upright.",
        CAM_SHADOW to "The reader’s trail camera got one frame. There’s nothing in it but a very large shadow.",
        CAM_GLOW to "The reader’s trail camera got one frame, and something pale in the middle of it is glowing.",
    ),
    ClueType.WITNESS_SKETCH to mapOf(
        SKETCH_HUMPS to "The reader left a drawing: humps in a row, coming up out of water.",
        SKETCH_SMUDGE to "The reader left a drawing. It’s a smudge. A note says the smudge is accurate.",
        SKETCH_HUNCHED to "The reader left a drawing of something hunched, with its head hung low.",
        SKETCH_MAN to "The reader left a drawing of a tall figure, shaped like a man.",
        SKETCH_WINGED to "The reader left a drawing. Most of the page is wings.",
        SKETCH_LIZARD to "The reader left a drawing of something a good deal like an alligator.",
        SKETCH_LEGS to "The reader left a drawing. It’s nearly all legs.",
        SKETCH_HORNED to "The reader left a drawing of an upright figure, with horns gone over twice in pencil.",
        SKETCH_HORNED_BEAST to "The reader left a drawing of something on four legs, with a pair of horns.",
        SKETCH_TURTLE to "The reader left a drawing. It’s a big round hump on four short legs.",
        SKETCH_TUFT to "The reader left a drawing of a lump on two thin legs, with a scribble of hair on top.",
        SKETCH_MANE to "The reader left a drawing. It’s a great scribble of hair, with four thin legs under it.",
        SKETCH_HAYSTACK to "The reader left a drawing. It’s a haystack, and it’s got feet.",
        SKETCH_EARS to "The reader left a drawing. It’s a round head with two long ears, and they hang right down.",
        SKETCH_JAWS to "The reader left a drawing of one long wiggle, with a great pair of jaws at the front.",
        SKETCH_JUG to "The reader left a drawing of a tall scribble of hair, with a jug under one arm.",
        SKETCH_LONG_ARMS to "The reader left a drawing of a lump on two short legs. Its arms go all the way down.",
        SKETCH_MOUTH to "The reader left a drawing. It’s nearly all mouth, with a dot for an eye.",
        SKETCH_THREE_LEGS to
            "The reader left a drawing of a lump on three legs. They’ve written “yes, three” beside it.",
        SKETCH_DOG to "The reader left a drawing of an upright figure with a dog’s head and pointed ears.",
        SKETCH_CAT to "The reader left a drawing of a long, low cat with a long tail.",
        SKETCH_HOOP to "The reader left a drawing of a snake bent round into a ring, tail in its mouth.",
        SKETCH_TENTACLES to "The reader left a drawing of long arms curling up out of the water.",
        SKETCH_FROG to "The reader left a drawing of an upright figure with a wide, flat frog’s head.",
        SKETCH_SPIDER to "The reader left a drawing of a round, hairy body with eight legs, counted and numbered.",
        SKETCH_PENGUIN to "The reader left a drawing of a fat, upright bird with flippers for wings.",
        SKETCH_MELON to "The reader left a drawing of a thin little figure, a head like a melon, big round eyes.",
        SKETCH_SERPENT to "The reader left a drawing of a long snake, bent in waves, up in the air.",
        SKETCH_WORM to "The reader left a drawing. It’s a fat worm, and it’s smiling.",
        SKETCH_PIG to "The reader left a drawing of an upright figure with a pig’s ears and a flat, round snout.",
    ),
    ClueType.SAMPLE to mapOf(
        SAMPLE_HAIR to "A tuft of coarse hair, snagged on a twig at the spot the reader marked.",
        SAMPLE_SLIME to "A smear of clear slime at the spot the reader marked. It hasn’t dried.",
        SAMPLE_FEATHER to "One long, dark feather, lying at the spot the reader marked.",
        SAMPLE_NOTHING to "The spot the reader marked has been gone over twice. Nothing was left behind.",
        SAMPLE_SCALE to "A single large scale, at the spot the reader marked.",
        SAMPLE_SILK to "A strand of pale silk at the spot the reader marked, far too thick for any web.",
        SAMPLE_QUILL to "A long, stiff grey quill at the spot the reader marked, longer than a porcupine’s.",
        SAMPLE_SALT to "A flake of salt crust at the spot the reader marked, with a rainbow sheen to it.",
        SAMPLE_THORN to "A stiff, pale thorn at the spot the reader marked, with a root like a hair’s.",
        SAMPLE_GEM to "Three rough stones at the spot the reader marked, dull until they catch the light.",
    ),
).flatMap { (type, words) -> words.map { (trait, text) -> (type to trait) to text } }.toMap()
