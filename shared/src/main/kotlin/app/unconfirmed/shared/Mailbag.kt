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
 * Each state is as likely as the next, however many stories it has. What's really there is that creature or, now and then, an ordinary animal from a
 * false report in the same sort of place there. The one clue can always tell those two apart.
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
    val mistakes = falseReportsIn(truth.state).filter { it.scene == truth.scene && telling(truth, it).isNotEmpty() }
    if (mistakes.isNotEmpty() && random.nextDouble() < MISTAKEN_READER) {
        val real = pick(mistakes)
        return Letter(letterId(claimId, real), claimId, pick(telling(truth, real)))
    }
    return Letter(letterId(claimId, truth), claimId, pick(letterClues(truth.answer).map { it.type }))
}

/** The kinds of clue that show something different for the creatures behind [claimed] and [real]. */
private fun telling(claimed: CaseDefinition, real: CaseDefinition): List<ClueType> =
    letterClues(real.answer).map { it.type }.filter { type ->
        claimed.answer.traits[type] != null && claimed.answer.traits[type] != real.answer.traits[type]
    }

// ---- The case behind a letter --------------------------------------------------------------------

private const val LETTER_PREFIX = "letter:"

private fun letterId(claimId: String, real: CaseDefinition) = "$LETTER_PREFIX$claimId:${real.id}"

/** Whether this is the case behind a reader's letter rather than a story in the paper. */
val CaseDefinition.isLetter: Boolean get() = id.startsWith(LETTER_PREFIX)

private val letterCases = java.util.concurrent.ConcurrentHashMap<String, CaseDefinition>()

/**
 * The case behind the letter [id], or null if it isn't one or its creatures are no longer in the
 * game. It has the state, scene, field guide and answer of the paper's case it's named for, but
 * words of its own: a player who had already solved that one would know its clues on sight.
 */
fun letterCase(id: String): CaseDefinition? {
    if (!id.startsWith(LETTER_PREFIX)) return null
    letterCases[id]?.let { return it }
    val (claimId, realId) = id.removePrefix(LETTER_PREFIX).split(':', limit = 2).takeIf { it.size == 2 } ?: return null
    val real = paperCaseById(realId) ?: return null
    val claim = ALL_CASES.firstOrNull { it.answerId == claimId }?.answer?.name ?: return null
    val random = SeededRandom(id.hashCode().toLong())
    fun pick(from: List<String>) = from[random.nextInt(from.size)]
    val opening = pick(LETTER_OPENINGS.getValue(real.scene))
    val body = "$opening ${pick(LETTER_CLAIMS).replace("%", claim)} ${pick(LETTER_CLOSINGS)}"
    return real.copy(
        id = id,
        place = null,
        headlines = listOf("A Letter About $claim", "Reader Reports $claim", "A Reader Swears It’s $claim"),
        teasers = listOf("A reader writes in about $claim."),
        lead = "$body\n\n${pick(LETTER_SIGNATURES)}",
        clues = letterClues(real.answer),
        solvedNote = if (claimId == real.answerId) {
            "The reader had it right, and has asked for that in writing."
        } else {
            "The reader had been sure it was $claim. They say it was the light."
        },
        story = id,
    ).also { letterCases[id] = it }
}

/** One clue of each kind that shows something of [creature], in words that fit anything with the same trait. */
private fun letterClues(creature: Suspect): List<Clue> = ClueType.entries.mapNotNull { type ->
    LETTER_CLUES[type to creature.traits[type]]?.let { Clue(type.name.lowercase(), type, it) }
}

/** How a letter opens, by the kind of place it's from. None of them says what the thing looked like. */
private val LETTER_OPENINGS = mapOf(
    Scene.LAKE_SHORE to listOf(
        "I was down by the water with a thermos and no plans when I found I had company.",
        "My brother-in-law says nothing ever happens at the water’s edge. My brother-in-law was not there on Tuesday.",
    ),
    Scene.TIMBER to listOf(
        "I walk the same trail every morning, and every morning it has been trees. Not this morning.",
        "I went into the woods for some peace and quiet and got neither.",
    ),
    Scene.PASTURE to listOf(
        "The cows all turned to look at the same spot, so I did too. I wish the cows had kept it to themselves.",
        "I was mending fence out in the far field, and something was out there with me.",
    ),
    Scene.RIDGE to listOf(
        "I climbed up to the ridge for the view. The view was not what I remember most.",
        "My knees don’t care for the ridge, and after last week the rest of me agrees with them.",
    ),
    Scene.RIVER_TOWN to listOf(
        "I was putting the bins out, in my good slippers, when I saw it at the end of the street.",
        "We are a quiet town. I have lived here forty years and the last big news was a new stop sign.",
    ),
    Scene.PINE_BARRENS to listOf(
        "I took the old road through the wet ground because it saves ten minutes. It did not save ten minutes.",
        "Nobody goes out to the bog without a reason. Mine was a lost hat, and it can stay lost.",
    ),
)

/** What the reader says it was. The creature's name goes in for %, bare, as only some take a "the" or an "a". */
private val LETTER_CLAIMS = listOf(
    "I know what I saw, and what I saw was this: %.",
    "I’ll put it plainly, since my husband won’t. %.",
    "I read your column, so I knew right away. %. No question.",
    "I looked it up afterwards, and there’s only one thing it could be: %.",
)

private val LETTER_CLOSINGS = listOf(
    "Please send your expert. I have told everyone they’re coming.",
    "I would have taken a picture, but I was busy leaving.",
    "It may still be about. I have not been back to check, and I won’t be.",
    "Kindly print this before my sister writes in with her version.",
    "I am not a nervous person. Ask anyone but the neighbors.",
    "If it turns out to be a dog, please don’t use my name.",
)

private val LETTER_SIGNATURES = listOf(
    "Yours, wide awake,\nDot",
    "Respectfully,\nA longtime subscriber",
    "Sincerely,\nWalt (retired)",
    "Yours in haste,\nMarlene",
    "Regards,\nName withheld, though everyone here will guess",
    "Faithfully,\nGus, and Gus’s dog",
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
        SKETCH_DOG to "The reader left a drawing of an upright figure with a dog’s head and pointed ears.",
        SKETCH_CAT to "The reader left a drawing of a long, low cat with a long tail.",
        SKETCH_HOOP to "The reader left a drawing of a snake bent round into a ring, tail in its mouth.",
        SKETCH_TENTACLES to "The reader left a drawing of long arms curling up out of the water.",
        SKETCH_FROG to "The reader left a drawing of an upright figure with a wide, flat frog’s head.",
        SKETCH_SPIDER to "The reader left a drawing of a round, hairy body with eight legs, counted and numbered.",
        SKETCH_PENGUIN to "The reader left a drawing of a fat, upright bird with flippers for wings.",
        SKETCH_MELON to "The reader left a drawing of a thin little figure, a head like a melon, big round eyes.",
        SKETCH_SERPENT to "The reader left a drawing of a long snake, bent in waves, up in the air.",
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
    ),
).flatMap { (type, words) -> words.map { (trait, text) -> (type to trait) to text } }.toMap()
