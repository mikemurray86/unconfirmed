package app.unconfirmed.game.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.unconfirmed.game.LocalSound
import app.unconfirmed.game.R
import app.unconfirmed.shared.CreatureSpot
import app.unconfirmed.shared.EncounterPath
import app.unconfirmed.shared.EncounterSetup
import app.unconfirmed.shared.GeoPoint
import app.unconfirmed.shared.Photo
import app.unconfirmed.shared.Region
import app.unconfirmed.shared.Scene
import app.unconfirmed.shared.TRACKING_WANDER_DEGREES
import app.unconfirmed.shared.creatureSpot
import app.unconfirmed.shared.shotScore
import kotlin.math.PI
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val POST_SHOT_PAUSE_MILLIS = 1_200L

/**
 * The quickest a walker's legs go, in full strides a second. When it crosses ground faster than
 * that, its feet slide a little rather than the walk turning into a blur.
 */
private const val MAX_STRIDES_PER_SECOND = 1.6

/**
 * The share of the box a swimming serpent fills. The scene sinks a swimmer by 0.4 of its height, and
 * the serpents' rig draws the waterline at 70 of the 100 units, so 95 - 40 × fill = 70.
 */
private const val SERPENT_FILL = 0.625f

@Composable
fun EncounterScreen(
    creatureId: String,
    guessedRight: Boolean,
    cluesFound: Int,
    scene: Scene,
    region: Region,
    point: GeoPoint?,
    onFinished: (List<Photo>) -> Unit,
    taken: List<Photo> = emptyList(),
    onPhoto: (Photo) -> Unit = {},
) {
    val setup = remember(guessedRight, cluesFound) { EncounterSetup.forSighting(guessedRight, cluesFound) }
    // Photos already taken before the game was closed mid-encounter still use up their film, so
    // closing it isn't a way to start again with a full roll. Read once: the ones taken from here
    // on are the scene's to count.
    val before = remember { taken }
    val film = (setup.shots - before.size).coerceAtLeast(0)
    if (film == 0) {
        LaunchedEffect(Unit) { onFinished(before) }
        return
    }
    var started by remember { mutableStateOf(false) }
    val canTurn = rememberHasRotationSensor()

    if (!started) {
        val shots = if (film == 1) "one shot" else "$film shots"
        val follow = if (canTurn) {
            "Hold your phone up and turn to follow it."
        } else {
            "Drag across the screen to look around and follow it."
        }
        MessageScreen(
            title = "It's close",
            // Says nothing of whether the player's guesses were right: they're never told.
            body = "You saw it, and it hasn't gone far. You have $shots. $follow " +
                "Wait until it's clear and in the middle of the frame.",
            action = "Raise the camera" to { started = true },
        )
        return
    }

    EncounterScene(creatureId, setup, scene, region, point, before, onPhoto, onFinished)
}

@Composable
private fun EncounterScene(
    creatureId: String,
    setup: EncounterSetup,
    scene: Scene,
    region: Region,
    point: GeoPoint?,
    taken: List<Photo>,
    onPhoto: (Photo) -> Unit,
    onFinished: (List<Photo>) -> Unit,
) {
    var seconds by remember { mutableDoubleStateOf(0.0) }
    var shotsLeft by remember { mutableIntStateOf(setup.shots - taken.size) }
    val photos = remember { taken.toMutableStateList() }
    var lastScore by remember { mutableStateOf<Int?>(null) }
    // The size the scene is drawn at, in dp, so each photo can be drawn again the same way.
    var frame by remember { mutableStateOf(DpSize.Zero) }
    val density = LocalDensity.current
    var finished by remember { mutableStateOf(false) }
    val profile = creatureProfile(creatureId)

    // The player turns on the spot with the phone held up, which could tip the screen round
    // mid-shot. It stays whichever way up it was until the encounter's over.
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val before = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (before != null) activity.requestedOrientation = before }
    }

    val sky = rememberSky(point)
    // Without a rotation sensor (older tablets have none), or before it has given a reading, the
    // player drags across the scene to turn instead.
    var draggedHeading by remember { mutableDoubleStateOf(0.0) }
    val sensed = rememberHeading(fallbackDegrees = null)
    // Either way the player can turn, so the creature roams all around for them to follow.
    val wander = TRACKING_WANDER_DEGREES

    // How many strides or wingbeats it has made, for its animation. A walker's steps follow the
    // ground it covers, so its feet don't skate. Wings beat at their own steady pace.
    var gait by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var last = profile.spot(setup, 0.0, wander)
        while (isActive && !finished) {
            val now = (withFrameNanos { it } - start) / 1_000_000_000.0
            val dt = now - seconds
            seconds = now
            val spot = profile.spot(setup, now, wander)
            gait += when (profile.motion) {
                CreatureMotion.WALKS -> {
                    val across = Math.toRadians(spot.offsetDegrees - last.offsetDegrees) * spot.distanceMeters
                    val covered = hypot(across, spot.distanceMeters - last.distanceMeters)
                    minOf(covered / profile.strideMeters, MAX_STRIDES_PER_SECOND * dt)
                }
                else -> (spot.stride - last.stride) * profile.pace * profile.motion.beatsPerStride
            }
            last = spot
            if (seconds >= setup.durationSeconds) finished = true
        }
    }
    LaunchedEffect(finished) {
        if (finished) {
            delay(POST_SHOT_PAUSE_MILLIS)
            onFinished(photos.toList())
        }
    }

    val spot = profile.spot(setup, seconds, wander)
    // Its path is turned so it starts straight ahead of wherever the player was first facing.
    var startBearing by remember { mutableStateOf<Double?>(null) }
    val aim = sensed ?: draggedHeading
    if (startBearing == null && (sensed != null || seconds > 0.5)) {
        startBearing = aim - profile.spot(setup, 0.0, wander).offsetDegrees
    }
    val creatureBearing = (startBearing ?: aim) + spot.offsetDegrees
    // Any lake or river lies out across the middle of the creature's roam.
    val waterBearing = startBearing ?: aim

    // The music tightens for the whole encounter, and most of all while the creature is clear.
    val sound = LocalSound.current
    SideEffect { sound?.tension = 0.6f + 0.4f * spot.visibility.toFloat() }
    DisposableEffect(sound) { onDispose { sound?.tension = 0f } }

    // The scene and the weather over it move on one clock, so they redraw together.
    val clock = rememberSceneClock()
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { frame = with(density) { it.toSize().toDpSize() } }
            .pointerInput(Unit) {
                // Like grabbing the scene and pulling it: drag right and the view turns left.
                detectHorizontalDragGestures { change, dx ->
                    change.consume()
                    val pxPerDegree = scenePxPerDegree(size.width.toFloat(), size.height.toFloat())
                    draggedHeading = (draggedHeading - dx / pxPerDegree + 360.0) % 360.0
                }
            },
    ) {
        FirstPersonScene(
            scene = scene,
            region = region,
            sky = sky,
            headingDegrees = aim,
            walkedMeters = { 0.0 },
            trail = null,
            modifier = Modifier.fillMaxSize(),
            creature = sceneCreature(
                creatureId,
                bearing = creatureBearing,
                distance = spot.distanceMeters,
                visibility = spot.visibility,
                movingRight = spot.movingRight,
                stride = gait,
                crouched = true,
            ),
            waterBearing = waterBearing,
            clock = clock,
        )
        AtmosphereOverlay(biome = scene.biome, sky = sky, modifier = Modifier.fillMaxSize(), clock = clock)
        Viewfinder(Modifier.fillMaxSize())

        val remaining = (setup.durationSeconds - seconds).toInt().coerceAtLeast(0)
        Column(
            Modifier.align(Alignment.TopCenter).safeTopPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FilmStrip(total = setup.shots, left = shotsLeft)
            lastScore?.let {
                Spacer(Modifier.height(4.dp))
                Text(describeShot(it), color = Amber)
            }
        }

        // The time left drains round the shutter, where the player's thumb already is.
        TimeRing(
            left = (1 - seconds / setup.durationSeconds).toFloat(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeBottomPadding()
                .padding(bottom = 28.dp - SHUTTER_RING_GAP)
                .size(SHUTTER_SIZE + SHUTTER_RING_GAP * 2),
        )
        val shotsWord = if (shotsLeft == 1) "1 shot" else "$shotsLeft shots"
        Button(
            onClick = {
                val score = shotScore(
                    offAimDegrees = turnDegrees(aim, creatureBearing),
                    distanceMeters = spot.distanceMeters,
                    visibility = spot.visibility,
                )
                lastScore = score
                val photo = Photo(
                    score = score,
                    headingDegrees = aim,
                    creatureBearing = creatureBearing,
                    distanceMeters = spot.distanceMeters,
                    visibility = spot.visibility,
                    movingRight = spot.movingRight,
                    stride = gait,
                    sceneSeconds = seconds,
                    timeOfDay = sky.timeOfDay,
                    weather = sky.weather,
                    frameWidthDp = frame.width.value,
                    frameHeightDp = frame.height.value,
                    takenAtMillis = System.currentTimeMillis(),
                    waterBearing = waterBearing,
                )
                photos += photo
                onPhoto(photo)
                shotsLeft -= 1
                if (shotsLeft == 0) finished = true
            },
            enabled = shotsLeft > 0 && !finished,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeBottomPadding()
                .padding(bottom = 28.dp)
                .size(SHUTTER_SIZE)
                .semantics { contentDescription = "Take a photo. $shotsWord left, $remaining seconds" },
        ) {}
    }
}

private val SHUTTER_SIZE = 76.dp
private val SHUTTER_RING_GAP = 8.dp

/** The last few seconds, when the ring round the shutter turns amber. */
private const val TIME_RUNNING_OUT = 0.2f

/**
 * The roll of film at the top of the screen: a frame for each shot, bright while it's still
 * unexposed and dark once it's been taken.
 */
@Composable
private fun FilmStrip(total: Int, left: Int) {
    val used = total - left
    Canvas(
        Modifier
            .size(width = (FILM_FRAME_WIDTH + FILM_FRAME_GAP) * total + FILM_FRAME_GAP, height = 24.dp)
            .semantics { contentDescription = if (left == 1) "1 shot left" else "$left shots left" },
    ) {
        val frameW = FILM_FRAME_WIDTH.toPx()
        val gap = FILM_FRAME_GAP.toPx()
        val hole = 2.5.dp.toPx()
        val holeRow = 4.dp.toPx()
        drawRoundRect(FilmBase, size = size, cornerRadius = CornerRadius(2.dp.toPx()))
        // Sprocket holes along both edges.
        var x = gap / 2
        while (x + hole < size.width) {
            drawRect(Color.White.copy(alpha = 0.35f), Offset(x, (holeRow - hole) / 2), Size(hole, hole))
            drawRect(Color.White.copy(alpha = 0.35f), Offset(x, size.height - (holeRow + hole) / 2), Size(hole, hole))
            x += hole * 2.2f
        }
        val frameH = size.height - holeRow * 2
        repeat(total) { i ->
            val topLeft = Offset(gap + i * (frameW + gap), holeRow)
            val radius = CornerRadius(1.5.dp.toPx())
            if (i < used) {
                val outline = Stroke(1.dp.toPx())
                drawRoundRect(Color.White.copy(alpha = 0.3f), topLeft, Size(frameW, frameH), radius, style = outline)
            } else {
                drawRoundRect(Color.White.copy(alpha = 0.9f), topLeft, Size(frameW, frameH), radius)
            }
        }
    }
}

private val FILM_FRAME_WIDTH = 18.dp
private val FILM_FRAME_GAP = 5.dp
private val FilmBase = Color(0xCC1A1410)

/** The time left, as a ring round the shutter that drains clockwise from the top. */
@Composable
private fun TimeRing(left: Float, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = 4.dp.toPx()
        val inset = stroke / 2
        val arc = Size(size.width - stroke, size.height - stroke)
        val share = left.coerceIn(0f, 1f)
        drawArc(Color.White.copy(alpha = 0.2f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
        drawArc(
            if (share <= TIME_RUNNING_OUT) Amber else Color.White.copy(alpha = 0.85f),
            -90f + 360f * (1 - share),
            360f * share,
            false,
            Offset(inset, inset),
            arc,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

private fun describeShot(score: Int) = when {
    score >= 75 -> "That's the one. ($score)"
    score >= 35 -> "Usable. Blurry, but usable. ($score)"
    score > 0 -> "Mostly trees. ($score)"
    else -> "Nothing on film."
}

/**
 * How many degrees of the panorama the viewfinder spans: 60% of a portrait screen's width. It sits
 * dead in the middle of the screen. It's measured in degrees rather than in screen widths, so a
 * shot is just as hard to frame whichever way up the phone is.
 */
const val VIEWFINDER_DEGREES = 42f

/** The frame in the middle of the screen. A shot scores for how close the creature is to its centre. */
@Composable
private fun Viewfinder(modifier: Modifier) {
    Canvas(modifier) {
        val side = VIEWFINDER_DEGREES * scenePxPerDegree(size.width, size.height)
        val topLeft = Offset(center.x - side / 2, size.height * 0.5f - side / 2)
        drawRect(
            color = Color.White.copy(alpha = 0.7f),
            topLeft = topLeft,
            size = Size(side, side),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

/**
 * The art for each creature, so the one in the viewfinder is the one the case was about. It's
 * always the real creature, even after a wrong guess: that's what was out there. Walkers, fliers
 * and the Dark Watchers have a cycle of frames from tools/cryptid_frames.py. The swimmers have a
 * single silhouette that the scene bends into motion. Creatures only share art when they're
 * regional versions of the same kind of thing, like one lake serpent and another. A new creature
 * needs an entry here and in [creatureProfile].
 */
fun creatureFrames(creatureId: String): List<Int> = when (creatureId) {
    "bigfoot" -> CreatureFrames.bigfoot
    "mothman" -> CreatureFrames.mothman
    "jersey-devil" -> CreatureFrames.jerseyDevil
    "flathead-lake-monster" -> CreatureFrames.flatheadLakeMonster
    "ringdocus" -> CreatureFrames.ringdocus
    "prairie-giant" -> CreatureFrames.prairieGiant
    "blacktail-monster" -> listOf(R.drawable.cryptid_blacktail_monster)
    "thunderbird" -> CreatureFrames.thunderbird
    // Washington's sea serpent and California's lake monster are the same kind of creature as
    // Montana's: Caddy swims on the Flathead monster's rig with its own horse-like head, and Tessie is
    // the Blacktail's dark back under the water.
    "cadborosaurus" -> CreatureFrames.caddy
    "tahoe-tessie" -> listOf(R.drawable.cryptid_blacktail_monster)
    "batsquatch" -> CreatureFrames.batsquatch
    "lake-chelan-monster" -> CreatureFrames.lakeChelan
    "gumberoo" -> CreatureFrames.gumberoo
    "dark-watchers" -> CreatureFrames.darkWatchers
    "fresno-nightcrawler" -> CreatureFrames.nightcrawler
    "billiwhack-monster" -> CreatureFrames.billiwhack
    "jackalope" -> CreatureFrames.jackalope
    "wimpus" -> CreatureFrames.wimpus
    // Smetty is a lake serpent like the Flathead monster and Caddy, on the same rig with its mane.
    "smetty" -> CreatureFrames.smetty
    "chupacabra" -> CreatureFrames.chupacabra
    "red-ghost" -> CreatureFrames.redGhost
    "winged-monster" -> CreatureFrames.wingedMonster
    // The same kinds of creature as Bigfoot and the Billiwhack: the Southwest's own Bigfoot, and
    // Fort Worth's goatman.
    "mogollon-monster" -> CreatureFrames.bigfoot
    "lake-worth-monster" -> CreatureFrames.billiwhack
    // Creatures that range over a whole region. Goatman is the same kind of creature as the
    // Billiwhack, Champ, Bessie, the Bear Lake Monster and the Atlantic sea serpent are lake and sea
    // serpents like the Flathead monster, and the rest are already in other states' guides. Champ
    // has its own slender neck and small head, from the Mansi photograph, and the Atlantic serpent's
    // "head like a snake's or a horse's" is Caddy's.
    "goatman" -> CreatureFrames.billiwhack
    "champ" -> CreatureFrames.champ
    "south-bay-bessie", "bear-lake-monster" -> CreatureFrames.flatheadLakeMonster
    "sea-serpent" -> CreatureFrames.caddy
    "black-panther" -> CreatureFrames.blackPanther
    "dogman" -> CreatureFrames.dogman
    "hoop-snake" -> CreatureFrames.hoopSnake
    "hidebehind" -> CreatureFrames.hidebehind
    "tommyknocker" -> CreatureFrames.tommyknocker
    // Alaska's and Hawaii's. Illie is a dark back under the water like Tessie and the Blacktail
    // monster, Alaska's Caddy and the Pacific serpent are Flathead's kind, and Hawaii's big cat is
    // the same kind of creature as the black panther.
    "iliamna-lake-monster" -> listOf(R.drawable.cryptid_blacktail_monster)
    "pacific-sea-serpent" -> CreatureFrames.flatheadLakeMonster
    "island-big-cat" -> CreatureFrames.blackPanther
    "caiman" -> CreatureFrames.caiman
    "kraken" -> CreatureFrames.kraken
    "menehune" -> CreatureFrames.menehune
    // West Virginia's own.
    "flatwoods-monster" -> CreatureFrames.flatwoodsMonster
    "grafton-monster" -> CreatureFrames.graftonMonster
    "sheepsquatch" -> CreatureFrames.sheepsquatch
    "ogua" -> CreatureFrames.ogua
    // The Appalachians'. The Dwayyo is Frederick County's own Dogman, so it walks in Dogman's frames.
    "dwayyo" -> CreatureFrames.dogman
    "snallygaster" -> CreatureFrames.snallygaster
    "snarly-yow" -> CreatureFrames.snarlyYow
    "lizard-man" -> CreatureFrames.lizardMan
    "squonk" -> CreatureFrames.squonk
    "hodag" -> CreatureFrames.hodag
    "beast-of-busco" -> CreatureFrames.beastOfBusco
    "creature-of-the-cumberlands" -> CreatureFrames.cumberlandCreature
    "white-thang" -> CreatureFrames.whiteThang
    "slide-rock-bolter" -> CreatureFrames.slideRockBolter
    "glawackus" -> CreatureFrames.glawackus
    "selbyville-swamp-monster" -> CreatureFrames.selbyvilleSwampMonster
    "enfield-monster" -> CreatureFrames.enfieldMonster
    "sinkhole-sam" -> CreatureFrames.sinkholeSam
    "lake-mazaska-serpent" -> CreatureFrames.lakeMazaskaSerpent
    "momo" -> CreatureFrames.momo
    "chatawa-monster" -> CreatureFrames.chatawaMonster
    "boojum" -> CreatureFrames.boojum
    "devils-lake-monster" -> CreatureFrames.devilsLakeMonster
    "derry-fairy" -> CreatureFrames.derryFairy
    "devil-monkey" -> CreatureFrames.devilMonkey
    "lake-kampeska-monster" -> CreatureFrames.lakeKampeskaMonster
    "el-reno-chicken-man" -> CreatureFrames.elRenoChickenMan
    "loveland-frog" -> CreatureFrames.lovelandFrog
    "hopkinsville-goblin" -> CreatureFrames.hopkinsvilleGoblin
    "pukwudgie" -> CreatureFrames.pukwudgie
    "specter-moose" -> CreatureFrames.specterMoose
    "rougarou" -> CreatureFrames.rougarou
    // Georgia's river serpent is the Flathead monster's kind, with a porpoise's head and flippers. Arkansas's and Rhode
    // Island's rear out of the water like Pinky, one with a horn and a spiny ridge, one with a glowing gem.
    "altamaha-ha" -> CreatureFrames.altamahaHa
    "white-river-monster" -> CreatureFrames.whiteRiverMonster
    "carbuncle" -> CreatureFrames.carbuncle
    "van-meter-visitor" -> CreatureFrames.vanMeterVisitor
    "flying-serpent" -> CreatureFrames.flyingSerpent
    "stansbury-island-monster" -> CreatureFrames.stansburyMonster
    "cactus-cat" -> CreatureFrames.cactusCat
    "northfield-pigman" -> CreatureFrames.northfieldPigman
    "dover-demon" -> CreatureFrames.doverDemon
    "barking-spider" -> CreatureFrames.barkingSpider
    // Florida's own.
    "skunk-ape" -> CreatureFrames.skunkApe
    "two-toed-tom" -> CreatureFrames.twoToedTom
    "pinky" -> CreatureFrames.pinky
    "giant-penguin" -> CreatureFrames.giantPenguin
    // The ordinary animals behind false reports. A black bear is drawn as itself, not as Bigfoot.
    "black-bear" -> CreatureFrames.blackBear
    "mangy-coyote" -> CreatureFrames.mangyCoyote
    "sandhill-crane" -> CreatureFrames.sandhillCrane
    "river-otters" -> CreatureFrames.riverOtters
    else -> missingArt(creatureId)
}

/**
 * [creatureId] out in the scene, in its own art and with its own way of moving. [crouched] is for
 * the encounter and its photos, where the player gets down low for a small creature: see
 * [CreatureProfile.eyeHeight].
 */
@Composable
fun sceneCreature(
    creatureId: String,
    bearing: Double,
    distance: Double,
    visibility: Double,
    movingRight: Boolean,
    stride: Double,
    glow: Float = 0f,
    crouched: Boolean = false,
): SceneCreature {
    val profile = creatureProfile(creatureId)
    return SceneCreature(
        frames = creatureFrames(creatureId).map { painterResource(it) },
        motion = profile.motion,
        heightMeters = profile.heightMeters,
        bearing = bearing,
        distance = distance.toFloat(),
        visibility = visibility.toFloat(),
        movingRight = movingRight,
        stride = stride.toFloat(),
        fill = profile.fill,
        footprint = profile.footprint,
        glow = glow,
        eyeHeight = if (crouched) profile.eyeHeight else EYE_HEIGHT,
    )
}

/**
 * How far off [creatureId] shows itself during the search, for a sighting that would put most
 * creatures [meters] away. One small enough that the player crouches for it in the encounter (see
 * [CreatureProfile.eyeHeight]) would be a speck that far off, so it comes to a fifth of that: still
 * far enough that, standing, it's on the screen and not round their feet.
 */
fun sightingMeters(creatureId: String, meters: Double): Double =
    if (creatureProfile(creatureId).eyeHeight < EYE_HEIGHT) meters * 0.2 else meters

/**
 * A single picture of each creature for the journal: walkers in mid-stride, and fliers with their
 * wings level on the way up, spread their widest.
 */
@DrawableRes
fun creatureArt(creatureId: String): Int {
    val frames = creatureFrames(creatureId)
    val walks = creatureProfile(creatureId).motion == CreatureMotion.WALKS
    return if (walks) frames[frames.size / 4 % frames.size] else frames.first()
}

/**
 * How a creature moves, and how tall it stands, in metres, from the ground or waterline. A walker
 * covers [strideMeters] with each full stride of its walk cycle, both feet. A flier's or swimmer's
 * [pace] sets how quickly its wings beat or its body rolls: big wings beat slowly. [fill] and
 * [footprint] fit the scene to its art: see [SceneCreature]. A small creature comes [nearness] times
 * as close as the others, so it isn't a speck in the viewfinder. One so small that it comes within
 * a couple of metres would be down round the player's feet, under the viewfinder, so they crouch
 * to look at it: [eyeHeight] is how high their eyes are then.
 */
private class CreatureProfile(
    val motion: CreatureMotion,
    val heightMeters: Float,
    val strideMeters: Double = 1.0,
    val pace: Double = 1.0,
    val fill: Float = ART_FILL,
    val footprint: Float = 0.4f,
    val nearness: Double = 1.0,
    val eyeHeight: Float = EYE_HEIGHT,
) {
    /** Something that stands still keeps watch from posts, rather than roaming. */
    val path: EncounterPath get() = if (motion == CreatureMotion.STANDS) EncounterPath.WATCHES else EncounterPath.ROAMS

    /** Where it is [seconds] in, on its own path and at its own range: see [nearness]. */
    fun spot(setup: EncounterSetup, seconds: Double, wanderDegrees: Double): CreatureSpot =
        creatureSpot(setup, seconds, wanderDegrees, path).let { it.copy(distanceMeters = it.distanceMeters * nearness) }
}

/** Whether [creatureId] keeps to the water, so nothing on land would see it go by. */
internal fun swims(creatureId: String): Boolean = creatureProfile(creatureId).motion == CreatureMotion.SWIMS

/** Whether [creatureId] is seen on the wing. */
internal fun flies(creatureId: String): Boolean = creatureProfile(creatureId).motion == CreatureMotion.FLIES

/** How many metres across [creatureId]'s art is, empty space and all. */
internal fun artMeters(creatureId: String): Float = creatureProfile(creatureId).let { it.heightMeters / it.fill }

/** Wingbeats or rolls of the body for each unit of [app.unconfirmed.shared.CreatureSpot.stride]. */
private val CreatureMotion.beatsPerStride: Double get() = when (this) {
    CreatureMotion.WALKS -> 0.0
    CreatureMotion.FLIES -> 3.0 / (2 * PI)
    CreatureMotion.SWIMS -> 1.2 / (2 * PI)
    // A creature that stands still is timed by the clock: its loop runs once every four seconds.
    CreatureMotion.STANDS -> 0.25
}

private fun creatureProfile(creatureId: String): CreatureProfile = when (creatureId) {
    // Stride lengths match the walk cycles' art, so the feet stay put on the ground.
    // The Ringdocus is wolf-sized and longer than it is tall, so its art fills a little over half its
    // box from top to bottom.
    "bigfoot", "mogollon-monster" -> CreatureProfile(CreatureMotion.WALKS, 2.4f, strideMeters = 1.9, footprint = 0.2f)
    "ringdocus" -> CreatureProfile(CreatureMotion.WALKS, 1.0f, strideMeters = 0.64, fill = 0.58f, footprint = 0.4f)
    "prairie-giant" -> CreatureProfile(CreatureMotion.WALKS, 3.2f, strideMeters = 1.9, footprint = 0.12f)
    // Mothman was "taller than a man", about 2 m. It has no head, so its art runs from the top of the
    // shoulders to its hanging feet, under three quarters of the box. It mostly glides, with one beat
    // a cycle, as witnesses said it kept up with cars without flapping.
    "mothman" -> CreatureProfile(CreatureMotion.FLIES, 2.0f, pace = 0.8, fill = 0.74f, footprint = 0.3f)
    // The Jersey Devil is drawn side-on, hunched, from the ear tips to the dangling hooves: about
    // 68 of the 100 units, with the raised wing above that not counted in its height.
    "jersey-devil" -> CreatureProfile(CreatureMotion.FLIES, 1.5f, pace = 1.2, fill = 0.68f, footprint = 0.28f)
    "thunderbird" -> CreatureProfile(CreatureMotion.FLIES, 2.2f, pace = 0.65, footprint = 0.35f)
    // The lake and sea serpents swim on one rig, drawn with the waterline at 70 of the 100 units, so
    // their fill is SERPENT_FILL. Their heights are the box's lower 62.5 units, of which the scene keeps
    // the 37.5 above the water: a Flathead neck of 2.2 m shows about 1.3 m of itself.
    "flathead-lake-monster" -> CreatureProfile(CreatureMotion.SWIMS, 2.2f, fill = SERPENT_FILL)
    "blacktail-monster" -> CreatureProfile(CreatureMotion.SWIMS, 1.2f)
    "cadborosaurus" -> CreatureProfile(CreatureMotion.SWIMS, 2.6f, fill = SERPENT_FILL)
    "tahoe-tessie" -> CreatureProfile(CreatureMotion.SWIMS, 1.6f)
    // Measured from the art: the Gumberoo's box is mostly empty above its back, the Nightcrawlers
    // are a pair and only the nearer one sets the height, and the Lake Chelan dragon is long and
    // very low. The Gumberoo fills 0.77 of its box, so one art unit is 1.7 / 77 m; its paws are
    // planted with foot_cycle (stride 22, duty 0.62), so the ground covers 22 / 0.62 ≈ 35.5 units a
    // cycle, about 0.78 m.
    "gumberoo" -> CreatureProfile(CreatureMotion.WALKS, 1.7f, strideMeters = 0.78, fill = 0.77f, footprint = 0.38f)
    // The Billiwhack stands 83 art units tall (hoof to horn top), so one unit is 2.3 / 83 m. Its
    // hooves are planted with foot_cycle (stride 24, duty 0.6), covering 24 / 0.6 = 40 units a cycle,
    // about 1.11 m.
    "billiwhack-monster", "lake-worth-monster" -> CreatureProfile(
        CreatureMotion.WALKS,
        2.3f,
        strideMeters = 1.11,
        fill = 0.83f,
        footprint = 0.2f,
    )
    "fresno-nightcrawler" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.1f,
        strideMeters = 1.07,
        fill = 0.56f,
        footprint = 0.25f,
    )
    // The Lake Chelan dragon was redrawn low and long: 28 art units tall (head raised) and 96 long,
    // nose to tail tip. Kept at about the length it had before (~3.9 m), one unit is 1.15 / 28 ≈
    // 0.041 m. Its feet cover stride / duty = 14 / 0.68 ≈ 20.6 units a cycle, so ≈ 0.85 m.
    "lake-chelan-monster" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.15f,
        strideMeters = 0.85,
        fill = 0.28f,
        footprint = 0.4f,
    )
    // Nine feet, 2.7 m, from its ear tufts to its talons, which is about 76 units of art. Its wings are huge, so they
    // beat slowly.
    "batsquatch" -> CreatureProfile(CreatureMotion.FLIES, 2.7f, pace = 0.7, fill = 0.76f, footprint = 0.3f)
    "dark-watchers" -> CreatureProfile(CreatureMotion.STANDS, 2.3f, fill = 0.89f, footprint = 0.18f)
    "jackalope" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.6f,
        strideMeters = 0.7,
        fill = 0.51f,
        footprint = 0.25f,
        nearness = 0.35,
    )
    "smetty" -> CreatureProfile(CreatureMotion.SWIMS, 2.4f, fill = SERPENT_FILL)
    // Spine tips to toes is 52 units of the box (fill 0.52), so 0.9 m makes a unit 1.73 cm. Its walk
    // covers stride / duty = 20 / 0.64 = 31.3 units a cycle, about 0.54 m.
    "chupacabra" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.9f,
        strideMeters = 0.54,
        fill = 0.52f,
        footprint = 0.4f,
        nearness = 0.6,
    )
    "red-ghost" -> CreatureProfile(CreatureMotion.WALKS, 2.6f, strideMeters = 1.6, fill = 0.78f, footprint = 0.32f)
    // Seen side-on, long-bodied and the size of a small plane, so it's drawn bigger than the others.
    "winged-monster" -> CreatureProfile(CreatureMotion.FLIES, 4.0f, pace = 0.6, footprint = 0.45f)
    // Nobody in 1903 said how big the Van Meter Visitor was, only that it made "a great form" in the
    // bank's window. It's drawn a little bigger than a man, 2.4 m from the tip of its horn to its toes,
    // about 81 units of art. Its wings are big, so they beat slowly.
    "van-meter-visitor" -> CreatureProfile(CreatureMotion.FLIES, 2.4f, pace = 0.75, fill = 0.81f, footprint = 0.3f)
    // "As much as a foot wide" in 1887. Its body is 8 units thick at the widest, so a 4 m box makes that 32 cm,
    // and the serpent some 4.5 m long round its bends. They reach 37 units up from the ground line. A cycle is one
    // bend running down the body, and something that big writhes slowly.
    "flying-serpent" -> CreatureProfile(CreatureMotion.FLIES, 1.5f, pace = 0.6, fill = 0.375f, footprint = 0.42f)
    // The two hunters made it 50 and 65 feet long, which wouldn't fit in the viewfinder. It's the biggest flier in
    // the game instead, a step up from the Winged Monster, and its wings beat the slowest.
    "stansbury-island-monster" -> CreatureProfile(CreatureMotion.FLIES, 5.0f, pace = 0.55, footprint = 0.45f)
    // As big as a bobcat: 0.53 m at the top of its back, which is 39 units of the box, so a unit is 1.36 cm. The tip of
    // its tail is 70.5 units up (fill 0.705), so 0.96 m. Its walk covers stride / duty = 20 / 0.64 = 31.3 units, 0.43 m.
    "cactus-cat" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.96f,
        strideMeters = 0.43,
        fill = 0.705f,
        footprint = 0.3f,
        nearness = 0.6,
    )
    // Reported between five and a half and six feet tall, the size of a man: 1.8 m to the tips of its ears, which are 83
    // units up, so a unit is 2.17 cm. Its walk covers stride / duty = 32 / 0.6 = 53.3 units, 1.16 m.
    "northfield-pigman" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.8f,
        strideMeters = 1.16,
        fill = 0.83f,
        footprint = 0.2f,
    )
    "goatman" -> CreatureProfile(CreatureMotion.WALKS, 2.3f, strideMeters = 1.24, fill = 0.93f, footprint = 0.2f)
    "champ", "south-bay-bessie", "sea-serpent" -> CreatureProfile(CreatureMotion.SWIMS, 2.4f, fill = SERPENT_FILL)
    "bear-lake-monster" -> CreatureProfile(CreatureMotion.SWIMS, 2.0f, fill = SERPENT_FILL)
    // Measured from the art, like the others. The hoop snake's stride is one turn of the hoop.
    "black-panther" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.8f,
        strideMeters = 0.58,
        fill = 0.45f,
        footprint = 0.4f,
        nearness = 0.6,
    )
    // Dogman walks on a dog's hind legs, a foot cycle of 36 / 0.6 = 60 units, and stands 87 units tall:
    // at 2.2 / 87 m a unit that is 1.52 m a cycle.
    "dogman" -> CreatureProfile(CreatureMotion.WALKS, 2.2f, strideMeters = 1.52, fill = 0.87f, footprint = 0.2f)
    "hoop-snake" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.0f,
        strideMeters = 2.99,
        fill = 0.62f,
        footprint = 0.3f,
        nearness = 0.6,
    )
    // The Hidebehind's box is mostly the dead snag it hides behind.
    "hidebehind" -> CreatureProfile(CreatureMotion.STANDS, 4.0f, fill = 0.94f, footprint = 0.16f)
    "iliamna-lake-monster" -> CreatureProfile(CreatureMotion.SWIMS, 2.0f)
    "pacific-sea-serpent" -> CreatureProfile(CreatureMotion.SWIMS, 2.6f, fill = SERPENT_FILL)
    "island-big-cat" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.8f,
        strideMeters = 0.58,
        fill = 0.45f,
        footprint = 0.4f,
        nearness = 0.6,
    )
    // The caiman is long and very low, so it comes in closer than most.
    "caiman" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.45f,
        strideMeters = 0.4,
        fill = 0.21f,
        footprint = 0.48f,
        nearness = 0.45,
    )
    // The kraken rises from the water at its posts, like the Dark Watchers on their ridges.
    "kraken" -> CreatureProfile(CreatureMotion.STANDS, 4.0f, fill = 0.81f, footprint = 0.4f)
    // A pair of small figures: the nearer one sets the height.
    "menehune" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.9f,
        strideMeters = 0.49,
        fill = 0.54f,
        footprint = 0.3f,
        nearness = 0.5,
    )
    // West Virginia's, measured from the art like the others. The Flatwoods Monster hangs just off
    // the ground and the Grafton Monster stands at the roadside, so both keep watch from posts. The
    // Sheepsquatch is on all fours, and the Ogua is long and low, so it comes in closer.
    "flatwoods-monster" -> CreatureProfile(CreatureMotion.STANDS, 3.0f, fill = 0.92f, footprint = 0.2f)
    "grafton-monster" -> CreatureProfile(CreatureMotion.STANDS, 2.5f, fill = 0.86f, footprint = 0.18f)
    "sheepsquatch" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.4f,
        strideMeters = 0.8,
        fill = 0.62f,
        footprint = 0.4f,
    )
    "ogua" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.0f,
        strideMeters = 0.5,
        fill = 0.34f,
        footprint = 0.46f,
        nearness = 0.7,
    )
    // The Appalachians'. Heights are from the reports and fill from the art. The upright walkers'
    // strides were scaled from the earlier, man-legged Dogman rig's 1.73 m by how far a planted foot
    // slides per cycle in each rig (the Lizard Man's 0.85 of his, the frog's 0.57) and by art scale.
    // The Dwayyo walks in Dogman's frames, so it takes Dogman's numbers. The Snarly Yow's legs are the
    // black panther's made 1.17 times longer and swung 1.1 times wider, so its stride is the
    // panther's 33 units times 1.28. The Squonk's comes from its foot cycle: 8 / 0.66 units at
    // 0.016 m a unit. The Goblins hang just off the ground, like the Flatwoods Monster.
    "dwayyo" -> CreatureProfile(CreatureMotion.WALKS, 2.2f, strideMeters = 1.52, fill = 0.87f, footprint = 0.2f)
    "lizard-man" -> CreatureProfile(CreatureMotion.WALKS, 2.1f, strideMeters = 1.51, fill = 0.86f, footprint = 0.2f)
    "loveland-frog" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.2f,
        strideMeters = 0.80,
        fill = 0.62f,
        footprint = 0.18f,
        nearness = 0.6,
    )
    // Said to be seven feet long. The art is 91 units from its chin to its tail hooks and 54 to the tallest
    // spike, so at 1.3 m tall a unit is 2.4 cm and it's 2.2 m long. A foot cycle covers 15 / 0.62 = 24.2
    // units, 0.58 m. It's low, so it comes in a little closer.
    "hodag" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.3f,
        strideMeters = 0.58,
        fill = 0.54f,
        footprint = 0.45f,
        nearness = 0.7,
    )
    // Four feet high, which is 76 units to the crown of its head, so a unit is 1.6 cm and the tuft takes it to
    // 1.34 m. A foot cycle covers 20 / 0.62 = 32.3 units, 0.52 m. It's small, so it comes in a little closer.
    "creature-of-the-cumberlands" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.34f,
        strideMeters = 0.52,
        fill = 0.84f,
        footprint = 0.2f,
        nearness = 0.6,
    )
    // The shell was said to be the size of a dining table. It's 53 units long in the art, so at 1.5 m a unit is
    // 2.8 cm, and it stands 37 units, 1.04 m, at the top of its back. A foot cycle covers 12 / 0.7 = 17.1
    // units, 0.48 m.
    "beast-of-busco" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.04f,
        strideMeters = 0.48,
        fill = 0.37f,
        footprint = 0.44f,
        nearness = 0.7,
    )
    // It never moves from its crag, so it keeps watch from its posts. Nobody gave its size, only an "immense" head: at
    // 5 m to the top of its tail, 87 units, a unit is 5.7 cm and it's about 6 m from lip to crest.
    "slide-rock-bolter" -> CreatureProfile(CreatureMotion.STANDS, 5.0f, fill = 0.87f, footprint = 0.45f)
    // Thirty feet of it stretched out would stand about twice this tall, which wouldn't fit. At 3.2 m to the tips of its
    // horns, 89 units up, a unit is 3.6 cm. Its walk covers stride / duty = 25 / 0.58 = 43 units a cycle, 1.55 m.
    "lake-mazaska-serpent" -> CreatureProfile(
        CreatureMotion.WALKS,
        3.2f,
        strideMeters = 1.55,
        fill = 0.89f,
        footprint = 0.3f,
    )
    // Seven feet of it, 2.1 m over 85 units, so a unit is 2.5 cm. Its feet cover about 60 units a cycle: 1.49 m.
    "momo" -> CreatureProfile(CreatureMotion.WALKS, 2.1f, strideMeters = 1.49, fill = 0.85f, footprint = 0.22f)
    // On the serpents' waterline. Its head is 25 units long, and "as large as a yearling calf": at 3 m to 62.5 units
    // that's 1.2 m. The papers' 200 feet of it wouldn't fit in the lake's shallows, or the picture.
    "lake-kampeska-monster" -> CreatureProfile(CreatureMotion.SWIMS, 3.0f, fill = SERPENT_FILL)
    // Three feet high on all fours, so 0.94 m to the top of its haunches, 62 units, and a unit is 1.5 cm. A foot cycle
    // covers 20 / 0.62 = 32.3 units, 0.49 m.
    "devil-monkey" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.94f,
        strideMeters = 0.49,
        fill = 0.62f,
        footprint = 0.4f,
        nearness = 0.7,
    )
    // Nobody saw it, so its size is worked out. Its hand is 15.6 units long, and the print was seven inches: at
    // that it would hardly reach a door handle, so it's a metre to the crown, 65 units, and the hand is a bit big for
    // its print. A foot cycle covers 21 / 0.62 = 33.9 units, 0.52 m.
    "el-reno-chicken-man" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.0f,
        strideMeters = 0.52,
        fill = 0.65f,
        footprint = 0.4f,
        nearness = 0.7,
    )
    // Two feet, so 0.61 m over 69 units, and a unit is 0.88 cm. Its feet step 12 units with a duty of 0.62: 19.4 units a
    // cycle, 0.17 m. It's in no hurry, and it's the smallest creature on two legs, so it comes in close.
    "derry-fairy" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.61f,
        strideMeters = 0.17,
        fill = 0.69f,
        footprint = 0.16f,
        nearness = 0.35,
    )
    // On the serpents' waterline. Its body is 13 units thick, and 2.4 m makes that half a metre: the papers of 1915 said
    // between one foot and two.
    "devils-lake-monster" -> CreatureProfile(CreatureMotion.SWIMS, 2.4f, fill = SERPENT_FILL)
    // About eight feet, so 2.4 m over 92 units. A unit is 2.6 cm, and its feet cover about 58 a cycle: 1.51 m.
    "boojum" -> CreatureProfile(
        CreatureMotion.WALKS,
        2.4f,
        strideMeters = 1.51,
        fill = 0.92f,
        footprint = 0.24f,
    )
    // Put at 2 to 2.5 m, so 2.1 m over 86 units, stooped. A unit is 2.4 cm, and its feet cover about 53 a cycle: 1.29 m.
    "chatawa-monster" -> CreatureProfile(
        CreatureMotion.WALKS,
        2.1f,
        strideMeters = 1.29,
        fill = 0.86f,
        footprint = 0.24f,
    )
    // On the serpents' waterline, but fatter: its body is 16 units thick, and 2.6 m makes that about 0.67 m, a tire.
    "sinkhole-sam" -> CreatureProfile(CreatureMotion.SWIMS, 2.6f, fill = SERPENT_FILL)
    // Four and a half feet tall, 1.4 m, over the 75 units it stands between hops, so a unit is 1.87 cm. It goes 64
    // units a hop, 1.2 m, an easy pace for something said to do seventeen feet when it's in a hurry.
    "enfield-monster" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.4f,
        strideMeters = 1.2,
        fill = 0.75f,
        footprint = 0.2f,
        nearness = 0.8,
    )
    // Only "large and heavy" in the old story. It's seven feet to the top of its hump here, 2.1 m over 78 units, so a
    // unit is 2.7 cm. The ears of the hat go a little higher. A foot cycle covers 21 / 0.62 = 33.9 units, 0.91 m.
    "selbyville-swamp-monster" -> CreatureProfile(
        CreatureMotion.WALKS,
        2.1f,
        strideMeters = 0.91,
        fill = 0.78f,
        footprint = 0.2f,
    )
    // Witnesses made it anything from a yard long to the size of a lion. It's as big as a black bear here: 57 units
    // to the top of its hump, 1.1 m, so a unit is 1.9 cm. A foot cycle covers 16 / 0.66 = 24.2 units, 0.47 m.
    "glawackus" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.1f,
        strideMeters = 0.47,
        fill = 0.57f,
        footprint = 0.4f,
        nearness = 0.7,
    )
    // Lion-sized: 1.1 m at the back, which is 48 units up in the art, so a unit is 2.3 cm and the brush of its
    // raised tail is at 1.4 m, 62 units. A foot cycle covers 19 / 0.64 = 29.7 units, 0.68 m.
    "white-thang" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.4f,
        strideMeters = 0.68,
        fill = 0.62f,
        footprint = 0.4f,
        nearness = 0.8,
    )
    "squonk" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.6f,
        strideMeters = 0.19,
        fill = 0.38f,
        footprint = 0.3f,
        nearness = 0.6,
    )
    "snarly-yow" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.1f,
        strideMeters = 0.85,
        fill = 0.54f,
        footprint = 0.4f,
    )
    "snallygaster" -> CreatureProfile(CreatureMotion.FLIES, 1.8f, pace = 0.7, footprint = 0.35f)
    "hopkinsville-goblin" -> CreatureProfile(CreatureMotion.STANDS, 0.9f, fill = 0.72f, footprint = 0.12f)
    "tommyknocker" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.9f,
        strideMeters = 0.51,
        fill = 0.52f,
        footprint = 0.15f,
        nearness = 0.5,
    )
    // The Pukwudgie is about 0.75 m, 43.5 units of art, so a unit is 1.7 cm. Its legs are the
    // Tommyknocker's at 0.89 of the length with the same swing, so a cycle covers 26 units.
    "pukwudgie" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.75f,
        strideMeters = 0.45,
        fill = 0.44f,
        footprint = 0.15f,
        nearness = 0.5,
    )
    // The Dover Demon was reported three and a half to four feet tall: about 1.1 m, 70.5 units of art
    // with its head, so a unit is 1.56 cm. Its legs are the Pukwudgie's at 1.45 of the length with a
    // swing of 22 degrees rather than 26, so a cycle covers about 32.5 units.
    "dover-demon" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.1f,
        strideMeters = 0.51,
        fill = 0.71f,
        footprint = 0.15f,
        nearness = 0.5,
    )
    // The Specter Moose is reported far bigger than a real bull: about 3.4 m to the top of the rack,
    // 81.5 units of art, so a unit is 4.2 cm. Its feet follow foot_cycle with a stride of 19 and a
    // duty of 0.64, so a cycle covers 29.7 units.
    "specter-moose" -> CreatureProfile(
        CreatureMotion.WALKS,
        3.4f,
        strideMeters = 1.24,
        fill = 0.815f,
        footprint = 0.32f,
    )
    // The Rougarou is a big man with a wolf's head, about 2.1 m to the tips of its ears, which reach
    // 91.5 units of art, so a unit is 2.3 cm. It walks on a man's legs like Bigfoot's, a little shorter
    // and with less swing: its planted foot slides 0.9 times as far as Bigfoot's, which covers 70
    // units, so a cycle covers 63 units, 1.45 m.
    "rougarou" -> CreatureProfile(CreatureMotion.WALKS, 2.1f, strideMeters = 1.45, fill = 0.915f, footprint = 0.2f)
    // Altie swims on the serpents' rig and rides about as high as Champ.
    "altamaha-ha" -> CreatureProfile(CreatureMotion.SWIMS, 2.4f, fill = SERPENT_FILL)
    // Rearing in place like Pinky. Whitey's horn tip stands 59 units above the bottom of the art, and
    // 2.0 m for that makes its near hump, 26 units across, about 0.9 m: with the far one and the neck
    // the back above water runs about the length of a car. The Carbuncle's slender neck reaches 74
    // units, about 3 m: a giant snake, but thinner than either river monster.
    "white-river-monster" -> CreatureProfile(CreatureMotion.STANDS, 2.0f, fill = 0.59f, footprint = 0.4f)
    "carbuncle" -> CreatureProfile(CreatureMotion.STANDS, 3.0f, fill = 0.74f, footprint = 0.35f)
    // The Wimpus stays in the water: its crawl plays as a paddle, riding low with the gills up.
    "wimpus" -> CreatureProfile(CreatureMotion.SWIMS, 0.3f, pace = 2.0, fill = 0.29f, nearness = 0.25)
    // Florida's. The Skunk Ape is stooped to about 1.7 m, 72 units of art, so a unit is 2.4 cm. Its
    // planted foot slides 0.81 times as far per cycle as Bigfoot's, which covers 70 units, so it
    // covers 57 units, 1.34 m. Tom is 1.1 m to the top of his scutes, 26 units, so his 97 units of
    // length come to 4.1 m, near fourteen feet; each foot steps 12 units with a duty of 0.72, so a
    // cycle covers 16.7 units, 0.71 m. Long and low like the caiman, he comes in closer than most.
    // Pinky rears out of the river at its posts, like the kraken, with its head 3 m up. The penguin
    // is as tall as a man, 1.9 m over 83 units, and waddles 7 units a step with a duty of 0.6:
    // 11.7 units, 0.27 m, a cycle.
    "skunk-ape" -> CreatureProfile(CreatureMotion.WALKS, 1.7f, strideMeters = 1.34, fill = 0.72f, footprint = 0.22f)
    "two-toed-tom" -> CreatureProfile(
        CreatureMotion.WALKS,
        1.1f,
        strideMeters = 0.71,
        fill = 0.26f,
        footprint = 0.48f,
        nearness = 0.6,
    )
    "pinky" -> CreatureProfile(CreatureMotion.STANDS, 3.0f, fill = 0.70f, footprint = 0.4f)
    "giant-penguin" -> CreatureProfile(CreatureMotion.WALKS, 1.9f, strideMeters = 0.27, fill = 0.83f, footprint = 0.2f)
    // The barking spider is the size of a fist: about 9 cm to the tops of its knees, which stand
    // 38 units off the ground in its art, so a unit is 2.4 mm. Each foot steps 7 units with a duty
    // of 0.6, so a cycle covers 11.7 units, 2.8 cm. Its feet spread 45 units either side of the
    // middle. It roams 0.9 to 3.3 m off. Standing, ground that near is 26° to 60° below eye level,
    // well under the viewfinder's 21°, so the player crouches with their eyes 30 cm up, which puts
    // it 5° to 18° below.
    "barking-spider" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.09f,
        strideMeters = 0.028,
        fill = 0.38f,
        footprint = 0.45f,
        nearness = 0.15,
        eyeHeight = 0.3f,
    )
    // The false reports' animals, measured from their art. The bear's back is 45 units up, 0.95 m,
    // so a unit is 2.1 cm, and each foot steps 15 units with a duty of 0.66: 23 units, 0.48 m.
    "black-bear" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.95f,
        strideMeters = 0.48,
        fill = 0.45f,
        footprint = 0.4f,
        nearness = 0.7,
    )
    // The coyote's ear tips are 48 units up, 0.68 m, a unit 1.4 cm; a trot of 15 units at a duty of
    // 0.5 covers 30 units, 0.43 m, each cycle.
    "mangy-coyote" -> CreatureProfile(
        CreatureMotion.WALKS,
        0.68f,
        strideMeters = 0.43,
        fill = 0.48f,
        footprint = 0.35f,
        nearness = 0.6,
    )
    // Drawn side-on in flight, 73 units from bill to trailing toes, about 1.3 m, so the box is 1.8 m.
    "sandhill-crane" -> CreatureProfile(CreatureMotion.FLIES, 1.8f, pace = 0.8, fill = 1.0f, footprint = 0.3f)
    // The waterline is at 80 in the art, 15 units above the feet line, which puts it where the
    // scene's own waterline falls for a fill of 0.375. Each arc is 18 units, about a metre.
    "river-otters" -> CreatureProfile(CreatureMotion.SWIMS, 2.1f, pace = 0.8, fill = 0.375f)
    else -> missingArt(creatureId)
}

/**
 * There's no stand-in: a creature without its own art and profile would turn up as someone else.
 * CreatureArtTest checks every creature a case can end on has both, so this can't reach a player.
 */
private fun missingArt(creatureId: String): Nothing = error(
    "$creatureId has no art. Draw it with tools/cryptid_frames.py, then add it to creatureFrames " +
        "and creatureProfile in EncounterScreen.kt",
)
