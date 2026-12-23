package app.unconfirmed.shared

/**
 * Something the player passes on the walk, now and then, so it feels like going somewhere rather
 * than through scenery that loops: an empty cabin, a rusted truck, a cold fire ring. They're only
 * scenery in the drawn view, never a place in the real world to go to. Tapping one finds the next clue
 * there if it's close by (see [lookFindsClue]), and otherwise gives one of its [notes], a line about
 * what the player sees. [where] says where a clue found there was. A [HOUSE] is knocked at instead, and
 * its notes are for when nobody answers.
 */
enum class Landmark(val where: String, val notes: List<String>) {
    CABIN(
        "on the porch of an empty cabin",
        listOf(
            "An empty cabin, its door hanging open. Something's been at the woodpile.",
            "A hunting cabin, long shut up. Muddy prints cross the porch boards and stop at the door.",
            "The cabin windows are boarded from the inside.",
        ),
    ),
    TRUCK(
        "behind an old truck",
        listOf(
            "An old pickup, rusted down to its rims. Long scratches run down the driver's door.",
            "A truck left to the weeds. Someone wrote HELP in the dust on the back window, a long time ago.",
            "A rusted pickup. A nest of something big has been made in the cab.",
        ),
    ),
    SIGNPOST(
        "at the foot of a trail sign",
        listOf(
            "A trail sign. Someone's scratched a crude face into it.",
            "A LOST DOG poster, faded almost blank. Under it, three more.",
            "A notice board: NO CAMPING AFTER DARK. Someone added: \"for your own good\".",
            "A sign for a trail nobody seems to use, the arrow knocked crooked.",
        ),
    ),
    FALLEN_TREE(
        "by a fallen tree",
        listOf(
            "A tree down across the way. It didn't fall: it was twisted off.",
            "A fallen trunk, hollow and dark. Something's been sleeping in it.",
            "A big tree, uprooted. The roots still have fresh earth on them.",
        ),
    ),
    CAIRN(
        "beside a cairn",
        listOf(
            "A cairn of stacked stones, taller than you are. The top stone is still warm.",
            "Stones piled into a little tower. Nobody's footprints lead to it.",
            "A cairn. Someone's left a feather wedged between the stones.",
        ),
    ),
    FIRE_RING(
        "by a cold fire ring",
        listOf(
            "A ring of stones round a cold fire. The ashes are still faintly warm.",
            "An old fire ring. Gnawed bones in the ashes, too big for a rabbit.",
            "Somebody's campfire, left in a hurry. A boot lies on its side nearby.",
        ),
    ),
    HOUSE(
        "at a house along the way",
        listOf(
            "You wait. Nobody comes.",
            "No answer. A curtain moves, then it's still.",
            "Nobody's home. The note on the door says BACK SOON, and it's been there a while.",
            "No answer. A dog barks twice inside, then thinks better of it.",
            "You hear footsteps come up to the door, and stop. It doesn't open.",
        ),
    ),
    ;

    /** Note number [index], wrapping round so any number finds one. */
    fun note(index: Int): String = notes[Math.floorMod(index, notes.size)]
}

/** Which landmarks belong in each kind of place. */
fun landmarksFor(scene: Scene): List<Landmark> = when (scene) {
    Scene.LAKE_SHORE -> listOf(
        Landmark.CABIN,
        Landmark.FIRE_RING,
        Landmark.SIGNPOST,
        Landmark.FALLEN_TREE,
        Landmark.HOUSE,
    )
    Scene.TIMBER -> listOf(
        Landmark.CABIN,
        Landmark.FALLEN_TREE,
        Landmark.FIRE_RING,
        Landmark.SIGNPOST,
        Landmark.HOUSE,
    )
    Scene.PASTURE -> listOf(
        Landmark.TRUCK,
        Landmark.SIGNPOST,
        Landmark.FIRE_RING,
        Landmark.CABIN,
        Landmark.HOUSE,
    )
    Scene.RIDGE -> listOf(Landmark.CAIRN, Landmark.FIRE_RING, Landmark.SIGNPOST, Landmark.FALLEN_TREE)
    Scene.RIVER_TOWN -> listOf(Landmark.TRUCK, Landmark.SIGNPOST, Landmark.FIRE_RING, Landmark.HOUSE)
    Scene.PINE_BARRENS -> listOf(
        Landmark.CABIN,
        Landmark.TRUCK,
        Landmark.FIRE_RING,
        Landmark.SIGNPOST,
        Landmark.HOUSE,
    )
}

/** The shortest and longest walk, in metres, between one landmark and the next. */
const val LANDMARK_MIN_METERS = 90.0
const val LANDMARK_MAX_METERS = 170.0

/**
 * The landmark number [index] the player passes on a case with [seed], in [scene]. The same case
 * passes the same ones in the same order, and never the same kind twice running.
 */
fun landmarkAt(scene: Scene, seed: Long, index: Int): Landmark {
    val kinds = landmarksFor(scene)
    if (index == 0 || kinds.size == 1) return kinds[SeededRandom(seed).nextInt(kinds.size)]
    val before = landmarkAt(scene, seed, index - 1)
    val others = kinds - before
    return others[SeededRandom(seed xor (index.toLong() * 0x9E3779B9L)).nextInt(others.size)]
}

/** How far the player walks, in metres, after landmark number [index] before the next one comes into view. */
fun landmarkGap(seed: Long, index: Int): Double {
    val roll = SeededRandom(seed xor 0x6C616E64L xor index.toLong()).nextDouble()
    return LANDMARK_MIN_METERS + (LANDMARK_MAX_METERS - LANDMARK_MIN_METERS) * roll
}
