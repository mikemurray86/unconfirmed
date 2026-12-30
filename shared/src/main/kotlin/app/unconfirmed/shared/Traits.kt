package app.unconfirmed.shared

/*
 * What each clue type can show. Two suspects with the same trait for a type can't be told apart by
 * that clue. The app draws every value: see ClueArt.kt, which keeps its own copy of these names.
 */
internal const val PRINTS_DEEP = "deep"
internal const val PRINTS_NONE = "none"
internal const val PRINTS_SHALLOW = "shallow"
internal const val PRINTS_CLAWED = "clawed"
internal const val PRINTS_HOOVES = "hooves"

/** Round pads with no claw marks, like a big cat's. */
internal const val PRINTS_PADDED = "padded"

/** Narrow, oval dog prints: four toes round a pad, with claw marks ahead of them. A coyote's. */
internal const val PRINTS_CANINE = "canine"

/** Dog-like, but broader and with six toe pads: the Enfield Monster. */
internal const val PRINTS_SIX_TOED = "six-toed"

/** A long foot with a wide heel and three thick, round toes: Momo. */
internal const val PRINTS_THREE_TOED = "three-toed"

/** Small, round and flat, with no toes at all: the Derry Fairy. */
internal const val PRINTS_TOELESS = "toeless"

/** The print of a broad hand, four fingers and a crooked thumb, set down flat: the El Reno Chicken Man. */
internal const val PRINTS_HAND = "hand"

/** A long, narrow foot like a kangaroo's, with three clawed toes: the Devil Monkey. */
internal const val PRINTS_LONG_FOOTED = "long-footed"

/** A big bird's: three long toes forward from a narrow heel. A crane's. */
internal const val PRINTS_BIRD = "bird"

internal const val CALL_SHRILL = "shrill"
internal const val CALL_HOWL = "howl"
internal const val CALL_NONE = "silent"
internal const val CALL_SPLASH = "splash"

/** A voice singing back: only the Jackalope. */
internal const val CALL_VOICE = "voice"

/** Steady tapping, like a hammer on rock: the Tommyknocker. */
internal const val CALL_KNOCK = "knock"

/** Soft, broken sobbing, like someone crying: the Squonk. */
internal const val CALL_WEEP = "weep"

/** A great, wild laugh that runs down as it goes: the Lake Kampeska Monster. */
internal const val CALL_LAUGH = "laugh"

/** A short, gruff bark from down low, like a small dog's: the barking spider. */
internal const val CALL_BARK = "bark"

/**
 * Not any creature's trait: a call heard from too far off to make out, played before the player
 * has found the audio clue that says what the creature sounds like. See [farCallKind].
 */
const val CALL_UNCLEAR = "unclear"

internal const val CAM_LOW = "low"
internal const val CAM_UPRIGHT = "upright"
internal const val CAM_SHADOW = "shadow"
internal const val CAM_GLOW = "glow"

internal const val SKETCH_HUMPS = "humps"
internal const val SKETCH_SMUDGE = "smudge"
internal const val SKETCH_HUNCHED = "hunched"
internal const val SKETCH_MAN = "man"
internal const val SKETCH_WINGED = "winged"
internal const val SKETCH_LIZARD = "lizard"
internal const val SKETCH_LEGS = "legs"

/** An upright figure with horns, like the Goatman. Something horned on four legs is [SKETCH_HORNED_BEAST]. */
internal const val SKETCH_HORNED = "horned"

/** Something on four legs with a pair of horns: the Jackalope, the Wimpus, the Specter Moose and the Hodag. */
internal const val SKETCH_HORNED_BEAST = "horned-beast"

/** A big round hump on four short legs, drawn too roughly to say more: the Beast of Busco and the Ogua. */
internal const val SKETCH_TURTLE = "turtle"

/** A small, lumpy figure on two thin legs with a scribbled tuft on top: the Creature of the Cumberlands. */
internal const val SKETCH_TUFT = "tuft"

/** A great scribble of hair on four thin legs, drawn too roughly to say more: the White Thang. */
internal const val SKETCH_MANE = "mane"

/** A haystack with two feet sticking out of the bottom, drawn too roughly to say more: Momo. */
internal const val SKETCH_HAYSTACK = "haystack"

/** A small round head with two long ears hanging down past it: the Derry Fairy. */
internal const val SKETCH_EARS = "ears"

/** A long wiggle with a pair of toothy jaws at one end: the Devils Lake Monster. */
internal const val SKETCH_JAWS = "jaws"

/** A tall scribble of hair with a jug under one arm: the Boojum. */
internal const val SKETCH_JUG = "jug"

/** A lump on two short legs, with arms that reach the ground: the Chatawa Monster. */
internal const val SKETCH_LONG_ARMS = "long-arms"

/** A wedge that's nearly all mouth, with a dot for an eye: the Slide-Rock Bolter. */
internal const val SKETCH_MOUTH = "mouth"

/** A lump on three stick legs, drawn too roughly to say more: the Enfield Monster. */
internal const val SKETCH_THREE_LEGS = "three-legs"

/** A man-shaped figure with a dog's head and pointed ears: Dogman. */
internal const val SKETCH_DOG = "dog"

/** A long, low cat with a long tail: the black panther. */
internal const val SKETCH_CAT = "cat"

/** A snake bent into a ring with its tail in its mouth: the hoop snake. */
internal const val SKETCH_HOOP = "hoop"

/** Long arms curling up out of the water: the kraken. */
internal const val SKETCH_TENTACLES = "tentacles"

/** An upright figure with a wide, flat frog's head and bulging eyes: the Loveland Frog. */
internal const val SKETCH_FROG = "frog"

/** A round, hairy body on eight jointed legs: the barking spider. */
internal const val SKETCH_SPIDER = "spider"

/** A fat, upright bird with flippers for wings: Florida's giant penguin. */
internal const val SKETCH_PENGUIN = "penguin"

/** A thin little figure with a huge head shaped like a melon and big round eyes: the Dover Demon. */
internal const val SKETCH_MELON = "melon"

/** A long snake up in the air, its body bent in waves: the Flying Serpent. */
internal const val SKETCH_SERPENT = "serpent"

/** A fat worm of a thing with a great smile, drawn too roughly to say more: Sinkhole Sam. */
internal const val SKETCH_WORM = "worm"

/** A man-shaped figure with a pig's ears and a flat, round snout: the Northfield Pigman. */
internal const val SKETCH_PIG = "pig"

internal const val SAMPLE_HAIR = "hair"
internal const val SAMPLE_SLIME = "slime"
internal const val SAMPLE_FEATHER = "feather"
internal const val SAMPLE_NOTHING = "nothing"
internal const val SAMPLE_SCALE = "scale"

/** A strand of spider silk, far thicker than any web's: the barking spider. */
internal const val SAMPLE_SILK = "silk"

/** A long, stiff grey quill, longer than any porcupine's: the Pukwudgie. */
internal const val SAMPLE_QUILL = "quill"

/** A flake of salt crust with a rainbow sheen: the Stansbury Island Monster. */
internal const val SAMPLE_SALT = "salt"

/** A stiff, pale thorn with a root like a hair's: the Cactus Cat. */
internal const val SAMPLE_THORN = "thorn"

/** A few rough, uncut gemstones: the Boojum. */
internal const val SAMPLE_GEM = "gem"

internal fun traits(prints: String, call: String, cam: String, sketch: String, sample: String) = mapOf(
    ClueType.FOOTPRINTS to prints,
    ClueType.AUDIO to call,
    ClueType.TRAIL_CAM to cam,
    ClueType.WITNESS_SKETCH to sketch,
    ClueType.SAMPLE to sample,
)
