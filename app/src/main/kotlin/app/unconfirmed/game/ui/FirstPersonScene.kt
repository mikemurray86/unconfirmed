package app.unconfirmed.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.unconfirmed.game.LocalSound
import app.unconfirmed.shared.FieldCue
import app.unconfirmed.shared.Landmark
import app.unconfirmed.shared.Region
import app.unconfirmed.shared.Scene
import app.unconfirmed.shared.SeededRandom
import app.unconfirmed.shared.SkyState
import app.unconfirmed.shared.TimeOfDay
import app.unconfirmed.shared.TrailPrint
import app.unconfirmed.shared.Weather
import app.unconfirmed.shared.landmarkAt
import app.unconfirmed.shared.landmarkGap
import app.unconfirmed.shared.windingTrail
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** How many degrees of the panorama fit across the screen's shorter side. */
private const val FIELD_OF_VIEW = 70f

/** The most of the panorama a wide screen shows from edge to edge, so a phone on its side isn't a fish-eye strip. */
private const val WIDEST_VIEW = 120f

/**
 * Screen pixels per degree of the panorama, for a scene [width] by [height]. A portrait screen
 * shows [FIELD_OF_VIEW] across, as it always has. A landscape one keeps the same scale for its
 * shorter side and sees further round to the left and right, up to [WIDEST_VIEW].
 */
fun scenePxPerDegree(width: Float, height: Float): Float =
    maxOf(minOf(width, height) / FIELD_OF_VIEW, width / WIDEST_VIEW)

/** The horizon, as a fraction of the way down the scene. */
private const val HORIZON = 0.5f

private const val STILL_SECONDS = 11.7f

/** A steady walk, in metres per second. */
internal const val WALKING_PACE = 1.4

/** The player's eye height in metres, which sets how far below the horizon the ground lies. */
const val EYE_HEIGHT = 1.6f

/**
 * Where on a scene of [width] by [height] pixels a spot on the ground [distance] metres away at
 * [bearing] falls, when facing [heading], for laying something over the scene. It's at the scale
 * of the nearest layer, so it turns with the ground.
 */
fun sceneGroundPoint(width: Float, height: Float, heading: Double, bearing: Double, distance: Float): Offset {
    val pxPerDegree = scenePxPerDegree(width, height)
    val focal = pxPerDegree * (180f / PI.toFloat())
    val x = width / 2 + turnDegrees(heading, bearing).toFloat() * pxPerDegree
    return Offset(x, height * HORIZON + focal * EYE_HEIGHT / distance)
}

/** Things closer than this, in metres, fade out rather than filling the screen. */
private const val NEAR_CLIP = 1.2f

/**
 * A pine starts fading out this many metres away for each metre of its height, so a 12 m pine is
 * gone by about 3 m and never fills the screen as it goes by.
 */
private const val PINE_CLIP_PER_METRE = 0.25f

/** Distances, in metres, where low mist lies across the ground. */
private val MIST_DISTANCES = listOf(45f, 22f, 11f)

/**
 * The closest the player comes to the water's edge, in metres. Walking on towards it, they follow
 * the shore instead. Ground nearer than about 2.5 m is below the bottom of the screen, so this
 * leaves a strip of bank in view in front of them, and they're plainly on it, not in the water.
 */
private const val SHORE_STOP = 3.5f

/**
 * How far round from facing straight out over the water the player turns, as the sine of the angle,
 * before following the shore switches to their side. Below it they keep going the way they were,
 * so a wobbly compass doesn't send them back and forth.
 */
private const val SHORE_SWITCH = 0.2f

/** How many points round a bog pool its ragged edge is given at. */
private const val POOL_POINTS = 10

/** How many points round a bog pool its edge is drawn through, so it curves smoothly in perspective. */
private const val POOL_SAMPLES = 48

/** The least dry ground between one bog pool and the next, or where the player starts, in metres. */
private const val POOL_GAP = 6f

/** How far in front of the player's feet a bog pool is cut off, in metres, so standing in one still draws. */
private const val POOL_NEAREST = 0.3f

/** How far below the ground a bog pool's water lies, in metres, which shows as its far bank. */
private const val POOL_DEPTH = 0.12f

/** How far the player walks between sloshes while wading through a pool, in metres: a full stride. */
private const val SLOSH_STRIDE = 1.5f

/** How far a landmark stands back from the furthest reach of a pool's edge, in metres. */
private const val LANDMARK_POOL_CLEAR = 4f

/** How far out from the edge rocks and eyes can stand in the shallows, in metres. */
private const val SHALLOWS = 10f

/** Reeds grow in a strip this many metres either side of the water's edge. */
private const val REED_REACH = 4f

/**
 * In an encounter with a swimmer, the water's edge is this many metres off, so all the way round
 * its roam the creature is out in the water.
 */
private const val SWIMMER_SHORE = 3f

/** In an encounter with anything else, the water is this many metres off, so the creature stays on land. */
private const val LANDLUBBER_SHORE = 30f

/** Metres between fence posts. A ground patch's size must be a whole number of these. */
private const val FENCE_SPACING = 3f

// How fast each layer slides as the player turns. Only the near layer is true to the compass,
// so the hint and the track line up with it. The others lag behind to give a sense of depth.
private const val SKY_PARALLAX = 0.5f
private const val FAR_PARALLAX = 0.7f
private const val MID_PARALLAX = 0.85f
private const val NEAR_PARALLAX = 1f

/**
 * The first-person view while investigating: a cartoon panorama of the kind of place the case is
 * set in, which pans as the player turns. [headingDegrees] is the way they're facing, or null if
 * the phone can't tell, and [trail] is the creature's trail on the ground, leading roughly where
 * the next clue's tracks seem to go. It's only a suggestion: walking any way finds the clue. [walkedMeters] carries the player
 * across the ground, and moves [headBob] on in step with it. With [frozenAt], the scene holds still at that many seconds in, as a
 * photo of it does.
 */
@Composable
fun FirstPersonScene(
    scene: Scene,
    region: Region,
    sky: SkyState,
    headingDegrees: Double?,
    walkedMeters: () -> Double,
    trail: SceneTrail?,
    modifier: Modifier = Modifier,
    creature: SceneCreature? = null,
    frozenAt: Float? = null,
    /** True when [walkedMeters] already moves smoothly, as it does with the scouting stick. */
    steadyStride: Boolean = false,
    /** Kept up to date with where [creature] is on screen, when given. */
    hit: CreatureHit? = null,
    /**
     * The compass way out across the lake or river, for a scene that has one. Without it, the water
     * lies the way the player first faced.
     */
    waterBearing: Double? = null,
    /** The landmarks passed on the walk, for a scene that has them. See [SceneLandmarks]. */
    landmarks: SceneLandmarks? = null,
    /**
     * The clock the scene moves on. Share one with whatever is drawn over the scene, so they redraw
     * together. Without one, the scene keeps its own. Unused when [frozenAt] is given.
     */
    clock: SceneClock? = null,
    /** Moved on as the player walks, for [headBob] on the scene and what's drawn over it. */
    headBob: HeadBob? = null,
    /**
     * An ordinary animal going by in the background, if one is. It's drawn like the creature, at its
     * own size and among the trees, but never shown through them and never tapped. One that walks
     * keeps to the land and one that swims to the water: see [placedFor].
     */
    wildlife: SceneCreature? = null,
    /**
     * Keeps the water's edge where it is whatever's showing, for a scene the player walks about in.
     * The player follows the shore rather than ever stepping into the water, so the edge must never
     * move under them: anything showing is placed to suit the water instead (see [ashore] and
     * [afloat]). Without it, as in an encounter, the edge is moved to suit the creature.
     */
    steadyShore: Boolean = false,
    /** Moved on as the player walks, to keep what's laid over the scene in its place on the ground. */
    ground: SceneGround? = null,
) {
    val ticking = when {
        frozenAt != null -> null
        clock != null -> clock
        else -> rememberSceneClock()
    }
    val animate = ticking?.animated == true
    // Read only while drawing, so the clock redraws the scene without recomposing it.
    val seconds = { STILL_SECONDS + (frozenAt ?: ticking?.seconds ?: 0f) }
    // How far the scene has walked, moved on by the clock and read only there and while drawing, so
    // walking redraws the scene with the clock rather than recomposing it every frame. GPS reports
    // walking in jumps of ten metres or more, so each jump is played back at walking pace. That
    // keeps the scene moving steadily while the player walks, instead of lurching.
    val currentWalked by rememberUpdatedState(walkedMeters)
    val currentSteady by rememberUpdatedState(steadyStride)
    val glide = remember { StrideGlide(walkedMeters().toFloat()) }
    val sound = LocalSound.current
    var stride by remember { mutableFloatStateOf(glide.shown) }
    val layout = remember(scene, region) { layoutFor(scene, region) }
    val palette = paletteFor(sky, region)
    val heading = headingDegrees ?: 0.0
    val shownTrail = trail.takeIf { headingDegrees != null }

    // With water, the ground patch is turned so its north runs straight out across the water, and
    // the water's edge runs east and west across it. Otherwise it's true to the compass.
    val firstHeading = remember(layout) { arrayOfNulls<Double>(1) }
    if (firstHeading[0] == null) firstHeading[0] = headingDegrees
    val water = layout.water
    val turn = if (water == null) 0.0 else waterBearing ?: firstHeading[0] ?: heading
    // How far north of where the player started the water's edge is.
    val shore = when {
        water == null -> 0f
        // Someone standing on land, like a witness, leaves the water where it is too: they're kept
        // ashore themselves, so the scene doesn't jump when they turn up.
        creature == null || steadyShore || creature.onLand -> water.shore
        creature.motion == CreatureMotion.SWIMS -> SWIMMER_SHORE
        else -> LANDLUBBER_SHORE
    }

    // Where the player stands on the ground patch, in metres east and north. Each bit of walking
    // carries them forward the way they're facing, so nearby things come towards them and pass by.
    var walker by remember(layout) { mutableStateOf(Offset.Zero) }
    // The creature's trail, laid on the ground where the player is. It's laid again further on
    // when they've followed it to its end, wandered well away from it, or the hint changes.
    var prints by remember(layout) { mutableStateOf<List<TrailPrint>>(emptyList()) }
    val currentTrail by rememberUpdatedState(shownTrail)
    val currentHeading by rememberUpdatedState(heading)
    val currentTurn by rememberUpdatedState(turn)
    val currentShore by rememberUpdatedState(shore)
    // The landmark coming up or being passed, if any, and how far into the walk the next one comes.
    var placed by remember(layout, landmarks?.seed) { mutableStateOf<PlacedLandmark?>(null) }
    val currentLandmarks by rememberUpdatedState(landmarks)
    if (ticking != null) {
        val walk = remember(layout) { WalkProgress(Snapshot.withoutReadObservation { stride }) }
        // Moved on with each tick of the clock, in the same frame the scene is drawn.
        OnSceneTick(ticking) { tickSeconds ->
            stride = glide.step(currentWalked().toFloat(), tickSeconds, currentSteady)
            val currentStride = stride
            headBob?.step(currentStride, tickSeconds, animate)
            currentLandmarks?.let { marks ->
                val facing = currentHeading - currentTurn
                if (walk.nextLandmarkAt.isNaN()) walk.nextLandmarkAt = currentStride + firstLandmarkGap(marks)
                val now = placed
                if (now == null && (marks.soon || currentStride >= walk.nextLandmarkAt)) {
                    placed = placeLandmark(marks, scene, walker, facing, water?.let { currentShore }, layout)
                } else if (now != null && landmarkPassed(now, walker, facing, layout.world)) {
                    placed = null
                    walk.nextLandmarkAt = currentStride + landmarkGap(marks.seed, marks.index).toFloat()
                    marks.onPassed()
                }
            }
            val wanted = currentTrail
            if (wanted == null) {
                if (prints.isNotEmpty()) prints = emptyList()
                walk.laidFor = null
            } else if (
                wanted.bearing != walk.laidFor?.bearing ||
                wanted.seed != walk.laidFor?.seed ||
                trailLeftBehind(prints, walker, layout.world)
            ) {
                walk.laidFor = wanted
                prints = windingTrail(
                    wanted.seed + walk.laid++,
                    walker.x.toDouble(),
                    walker.y.toDouble(),
                    wanted.bearing - currentTurn,
                    TRAIL_LENGTH,
                )
            }
            ground?.ashore = { bearing, distance ->
                val near = currentShore - walker.y
                val line = water?.let { Waterline(currentTurn, near, it.width?.let { width -> near + width }) }
                ashore(bearing, distance, line) ?: (bearing to distance)
            }
            val step = currentStride - walk.last
            walk.last = currentStride
            val before = walker
            if (step != 0f) {
                val facing = Math.toRadians(currentHeading - currentTurn)
                val across = sin(facing).toFloat()
                val moved = walker + Offset(across * step, cos(facing).toFloat() * step)
                val stop = currentShore - SHORE_STOP
                walker = when {
                    water == null -> layout.world.wrap(moved)
                    // The edge is the only one, so north never wraps round to another.
                    moved.y <= stop -> Offset(layout.world.wrapped(moved.x), moved.y)
                    else -> {
                        // At the water's edge, walking on follows the shore at the same pace, so
                        // the reeds and rocks keep going by and the walk still shows.
                        if (abs(across) > SHORE_SWITCH) walk.along = if (across > 0) 1f else -1f
                        val reached = (stop - walker.y).coerceAtLeast(0f)
                        val rest = sqrt((step * step - reached * reached).coerceAtLeast(0f))
                        Offset(layout.world.wrapped(walker.x + walk.along * rest), stop)
                    }
                }
                ground?.let {
                    // From the patch's own north to the compass's.
                    val east = layout.world.wrapped(walker.x - before.x)
                    val north = layout.world.wrapped(walker.y - before.y)
                    val a = Math.toRadians(currentTurn)
                    val (s, c) = sin(a).toFloat() to cos(a).toFloat()
                    it.walked += Offset(east * c + north * s, north * c - east * s)
                }
                // Wading through a bog pool sloshes, as the player steps in and every stride on.
                val wading = layout.pools.any {
                    it.holds(layout.world.wrapped(walker.x - it.east), layout.world.wrapped(walker.y - it.north))
                }
                if (wading && (!walk.wading || abs(currentStride - walk.sloshedAt) >= SLOSH_STRIDE)) {
                    sound?.footstep(FieldCue.SLOSH)
                    walk.sloshedAt = currentStride
                }
                walk.wading = wading
            }
        }
    }

    Canvas(modifier.semantics { contentDescription = sceneDescription(scene, region) }) {
        val view = View(this, heading, creature?.eyeHeight ?: EYE_HEIGHT)
        val waterline = water?.let {
            val near = shore - walker.y
            Waterline(turn, near, it.width?.let { width -> near + width })
        }
        val seconds = seconds()
        drawSky(view, layout, palette, seconds, sky.timeOfDay)
        drawSkyline(view, layout.skyline, palette)
        drawGround(view, layout, waterline, palette, seconds)
        layout.layers.forEach { layer ->
            drawLayer(view, layer, turn, layout.moonBearing, palette, seconds)
            // Mist pools at the foot of each band, so the bands read as separate planes.
            drawMist(view, layer, palette)
        }
        drawPools(view, layout, walker, turn, palette, seconds)
        shownTrail?.let {
            drawTrail(view, layout.world, walker, turn, waterline, layout.pools, prints, it, palette, seconds)
        }
        val animal = wildlife?.let { placedFor(it, waterline) }
        val shown = creature?.let {
            when {
                it.footing != null -> it.footing.place(it, walker, turn, layout.world::wrapped) { c ->
                    ashore(c, waterline)
                }
                steadyShore && it.motion == CreatureMotion.SWIMS -> afloat(it, waterline)
                it.onLand || (steadyShore && it.motion != CreatureMotion.FLIES) -> ashore(it, waterline)
                else -> it
            }
        }
        drawWorld(view, layout, walker, waterline, palette, seconds, shown, placed, landmarks?.hit, animal)
        hit?.bounds = shown?.let { creatureBounds(view, it) }
        hit?.placed = shown?.let { it.bearing to it.distance }
        hit?.landward = waterline?.let { it.bearing + 180.0 }
    }
}

/**
 * Plays each jump in the distance walked back at walking pace, a tick at a time: a jump takes as
 * long as walking it would, but no less than 1.5 seconds and no more than 9.
 */
private class StrideGlide(shown: Float) {
    var shown = shown
        private set
    private var target = shown
    private var speed = 0f

    /** Moves on [seconds] towards [walked], or straight to it when it already moves [steady]ily. */
    fun step(walked: Float, seconds: Float, steady: Boolean): Float {
        if (steady) {
            shown = walked
            target = walked
            return shown
        }
        if (walked != target) {
            val glideSeconds = (abs(walked - target) / WALKING_PACE.toFloat()).coerceIn(1.5f, 9f)
            target = walked
            speed = abs(target - shown) / glideSeconds
        }
        val gap = target - shown
        shown = if (abs(gap) <= speed * seconds) target else shown + sign(gap) * speed * seconds
        return shown
    }
}

/** Where the walk across the scene has got to, kept from one tick of the clock to the next. */
private class WalkProgress(
    /** The stride at the last tick, to tell how far the player has moved since. */
    var last: Float,
) {
    /** Which way along the shore the player follows it, east or west across the patch. */
    var along = 1f

    /** Whether the player was standing in a bog pool at the last tick. */
    var wading = false

    /** The stride at the last slosh, while wading. */
    var sloshedAt = 0f
    var laidFor: SceneTrail? = null
    var laid = 0

    /** How far into the walk the next landmark comes, once it's been worked out. */
    var nextLandmarkAt = Float.NaN
}

private fun sceneDescription(scene: Scene, region: Region): String {
    val trees = when (region) {
        Region.NORTHWEST, Region.ALASKA -> "pines"
        Region.DESERT -> "junipers"
        Region.PLAINS -> "cottonwoods"
        Region.MIDWEST, Region.EAST -> "hardwoods"
        Region.SOUTH -> "live oaks and pines"
        Region.HAWAII -> "palms"
    }
    val distance = when (region) {
        Region.NORTHWEST -> "under the mountains"
        Region.DESERT -> "under red mesas"
        Region.PLAINS -> "on the open prairie"
        Region.MIDWEST -> "in flat farm country"
        Region.EAST -> "under long, wooded ridges"
        Region.SOUTH -> "in the low, green South"
        Region.ALASKA -> "under snow-capped peaks"
        Region.HAWAII -> "under volcanic mountains"
    }
    return when (scene) {
        Scene.LAKE_SHORE -> "A lake shore $distance, ringed with $trees"
        Scene.TIMBER -> if (region ==
            Region.DESERT
        ) {
            "Dark pine timber up on the high country"
        } else {
            "Dark woods of $trees"
        }
        Scene.PASTURE -> "Pasture with a fence line and a windmill, $distance"
        Scene.RIDGE -> "A rocky ridge $distance"
        Scene.RIVER_TOWN -> "A river town with an old steel bridge, $distance"
        Scene.PINE_BARRENS -> "Scrubby pine barrens dotted with bog pools"
    }
}

// ---- Creatures --------------------------------------------------------------------------------

/** How a cryptid gets about, which sets its gait and how it meets the ground. One that [STANDS] stays put. */
enum class CreatureMotion { WALKS, FLIES, SWIMS, STANDS }

/**
 * A cryptid out in the scene. [bearing] is its compass direction from the player and [distance]
 * how many metres off it is. [visibility] runs from 0, lost in the dark, to 1, clear. [stride]
 * counts its full strides (both feet), wingbeats or rolls of its body, and its fraction is how far
 * through the current one it is. Its art faces left, and is turned round while [movingRight].
 *
 * [frames] is either a cycle of poses spread evenly over one full stride, played in step with
 * [stride], or a single silhouette that's bent into motion instead. [fill] is how much of its
 * square box the art fills from top to bottom, which is less for something long and low, and
 * [footprint] is how far its shadow reaches either side, as a fraction of the box.
 */
class SceneCreature(
    val frames: List<Painter>,
    val motion: CreatureMotion,
    val heightMeters: Float,
    val bearing: Double,
    val distance: Float,
    val visibility: Float,
    val movingRight: Boolean,
    val stride: Float,
    val fill: Float = ART_FILL,
    val footprint: Float = 0.4f,
    /** A soft light round it, from 0 to 1, so a creature showing itself during the search catches the eye. */
    val glow: Float = 0f,
    /**
     * How high the player's eyes are while it's in view, in metres. Lower than [EYE_HEIGHT] when
     * they've crouched to get a look at something small, so the ground near them comes up into view.
     */
    val eyeHeight: Float = EYE_HEIGHT,
    /** Someone standing on the ground, such as a witness: kept out of any lake or river. See [ashore]. */
    val onLand: Boolean = false,
    /** Whether a faint arrow shows which way it went while it's off screen. Not for a witness walking off. */
    val pointer: Boolean = true,
    /** For someone who keeps their place on the ground as the player walks. Without it, it keeps its place from the player. */
    val footing: Footing? = null,
)

/**
 * Keeps someone where they are on the ground while the player walks about. Their [SceneCreature.bearing]
 * and distance are then from where the player stood when the scene first drew them with this. The scene
 * works out the rest as it draws. Each new place to stand, or to set off from, needs a new one.
 */
class Footing {
    private var last: Offset? = null
    private var aside = Offset.Zero

    /** How far the player has moved since, in metres east and north on the ground patch. */
    private var moved = Offset.Zero

    /** How far the player is from where they stood then, in metres. */
    val walked: Float get() = moved.getDistance()

    /** Where [c] is from the player now at [walker], with the patch turned by [turn]. [settle] finds them dry land at first. */
    internal fun place(
        c: SceneCreature,
        walker: Offset,
        turn: Double,
        wrapped: (Float) -> Float,
        settle: (SceneCreature) -> SceneCreature,
    ): SceneCreature {
        fun spot(of: SceneCreature): Offset {
            val a = Math.toRadians(of.bearing - turn)
            return Offset(of.distance * sin(a).toFloat(), of.distance * cos(a).toFloat())
        }
        val before = last
        if (before == null) {
            aside = spot(settle(c)) - spot(c)
        } else {
            moved += Offset(wrapped(walker.x - before.x), wrapped(walker.y - before.y))
        }
        last = walker
        val at = spot(c) + aside - moved
        return c.movedTo(
            at.getDistance().coerceAtLeast(CLOSEST_FOOTING),
            Math.toDegrees(atan2(at.x, at.y).toDouble()) + turn,
        )
    }
}

/** Someone on the ground is never drawn nearer than this, in metres, even as the player walks through them. */
private const val CLOSEST_FOOTING = 0.8f

/**
 * Where the creature was last drawn on screen, in the scene's own pixels, or null when it's off
 * screen or there isn't one. It's written as the scene draws, for telling whether a tap hit it.
 */
class CreatureHit {
    var bounds: Rect? = null

    /**
     * Where it was last placed, as a compass bearing and metres off, after being kept out of or
     * sent into any water: null when there isn't one.
     */
    var placed: Pair<Double, Float>? = null

    /** The compass way straight away from the water, for something leaving on foot, or null with no water. */
    var landward: Double? = null
}

/** Most creature art fills about this much of its square box, from head to feet. */
const val ART_FILL = 0.9f

/** Where the feet are in the creature art, as a fraction of the way down its box. */
private const val ART_FEET = 0.95f

// ---- Palette ----------------------------------------------------------------------------------

private class Palette(
    val skyTop: Color,
    val skyBottom: Color,
    val far: Color,
    val mid: Color,
    val near: Color,
    val groundFar: Color,
    val ground: Color,
    val water: Color,
    val ink: Color,
    val moon: Color,
    val eyes: Color,
    /** How bright the eyes glow: they barely show by day. */
    val eyeGlow: Float,
    val stars: Boolean,
)

/**
 * How a region shifts the land's colours, as a multiplier on red, green and blue. Multiplying keeps
 * night dark and day light, so the same tint works at every time of day.
 */
private class Tint(
    val ground: Triple<Float, Float, Float>,
    val far: Triple<Float, Float, Float>,
    val foliage: Triple<Float, Float, Float>,
    val water: Triple<Float, Float, Float>,
)

private val NO_CHANGE = Triple(1f, 1f, 1f)

private fun tintFor(region: Region): Tint = when (region) {
    Region.NORTHWEST -> Tint(NO_CHANGE, NO_CHANGE, NO_CHANGE, NO_CHANGE)
    // Ochre ground and red-rock mesas under a dusty green.
    Region.DESERT -> Tint(
        Triple(1.5f, 1.15f, 0.72f),
        Triple(1.45f, 1.0f, 0.82f),
        Triple(1.1f, 1.05f, 0.82f),
        Triple(1.1f, 1.0f, 0.9f),
    )
    // Tawny grass to the horizon.
    Region.PLAINS -> Tint(
        Triple(1.3f, 1.17f, 0.78f),
        Triple(1.12f, 1.06f, 0.92f),
        Triple(1.05f, 1.05f, 0.88f),
        NO_CHANGE,
    )
    Region.MIDWEST -> Tint(
        Triple(1.05f, 1.15f, 0.82f),
        Triple(1.0f, 1.05f, 0.95f),
        Triple(1.0f, 1.12f, 0.85f),
        NO_CHANGE,
    )
    // The blue haze of the ridges, over deep green woods.
    Region.EAST -> Tint(Triple(1.0f, 1.08f, 0.9f), Triple(0.88f, 0.98f, 1.18f), Triple(0.98f, 1.1f, 0.88f), NO_CHANGE)
    // Humid green and murky, tea-coloured water.
    Region.SOUTH -> Tint(
        Triple(1.06f, 1.12f, 0.82f),
        Triple(1.0f, 1.06f, 0.92f),
        Triple(0.95f, 1.1f, 0.8f),
        Triple(0.95f, 1.05f, 0.8f),
    )
    // Brown tundra, and cold blue-grey distance.
    Region.ALASKA -> Tint(
        Triple(1.12f, 1.02f, 0.88f),
        Triple(0.95f, 1.02f, 1.15f),
        Triple(0.95f, 1.02f, 1.0f),
        Triple(0.9f, 1.0f, 1.1f),
    )
    // Lush green, and turquoise water.
    Region.HAWAII -> Tint(
        Triple(0.85f, 1.22f, 0.85f),
        Triple(0.88f, 1.08f, 1.02f),
        Triple(0.85f, 1.22f, 0.9f),
        Triple(0.7f, 1.15f, 1.3f),
    )
}

private fun Color.times(m: Triple<Float, Float, Float>) = Color(
    (red * m.first).coerceIn(0f, 1f),
    (green * m.second).coerceIn(0f, 1f),
    (blue * m.third).coerceIn(0f, 1f),
    alpha,
)

private fun paletteFor(sky: SkyState, region: Region): Palette {
    val tint = tintFor(region)
    val base = when (sky.timeOfDay) {
        TimeOfDay.NIGHT -> Palette(
            skyTop = Color(0xFF110C2B), skyBottom = Color(0xFF3A2A5E), far = Color(0xFF2B2452),
            mid = Color(0xFF1B1737), near = Color(0xFF0F0C21), groundFar = Color(0xFF29254A),
            ground = Color(0xFF15132A), water = Color(0xFF1C2A57), ink = Color(0xFF06040E),
            moon = Color(0xFFF4EBB8), eyes = Color(0xFFFFE15A), eyeGlow = 1f, stars = true,
        )
        TimeOfDay.DUSK -> Palette(
            skyTop = Color(0xFF2A1745), skyBottom = Color(0xFFE27B4B), far = Color(0xFF5C2F5F),
            mid = Color(0xFF34203F), near = Color(0xFF1A1124), groundFar = Color(0xFF4A2A44),
            ground = Color(0xFF24172C), water = Color(0xFF6A3A5E), ink = Color(0xFF0A050C),
            moon = Color(0xFFFFD27C), eyes = Color(0xFFFFD34A), eyeGlow = 0.8f, stars = false,
        )
        TimeOfDay.DAWN -> Palette(
            skyTop = Color(0xFF2E3A6B), skyBottom = Color(0xFFE9A1AF), far = Color(0xFF6B5B8B),
            mid = Color(0xFF3E3A5F), near = Color(0xFF221F3A), groundFar = Color(0xFF55506F),
            ground = Color(0xFF2A2740), water = Color(0xFF5E6C9A), ink = Color(0xFF0B0915),
            moon = Color(0xFFF6E7D0), eyes = Color(0xFFFFE07A), eyeGlow = 0.5f, stars = false,
        )
        // Even by day it's a gloomy, storybook kind of day.
        TimeOfDay.DAY -> Palette(
            skyTop = Color(0xFF7A9CA6), skyBottom = Color(0xFFCAD7BF), far = Color(0xFF7D8F87),
            mid = Color(0xFF4B6056), near = Color(0xFF2B3A32), groundFar = Color(0xFF6E7D5A),
            ground = Color(0xFF45553B), water = Color(0xFF5F8A92), ink = Color(0xFF111A15),
            moon = Color(0xFFF7F1D2), eyes = Color(0xFFFFF0A0), eyeGlow = 0.22f, stars = false,
        )
    }
    // Murky weather washes the distance out towards the sky.
    val haze = when (sky.weather) {
        Weather.FOG -> 0.55f
        Weather.CLOUDY, Weather.DRIZZLE -> 0.2f
        Weather.RAIN, Weather.SNOW -> 0.3f
        Weather.STORM -> 0.35f
        Weather.CLEAR -> 0f
    }
    val gloom = if (sky.weather == Weather.STORM || sky.weather == Weather.RAIN) 0.25f else 0f
    fun hazed(c: Color, amount: Float) = lerp(lerp(c, base.skyBottom, haze * amount), Color.Black, gloom * 0.5f)
    return Palette(
        skyTop = lerp(base.skyTop, Color.Black, gloom),
        skyBottom = lerp(base.skyBottom, base.skyTop, gloom),
        far = hazed(base.far.times(tint.far), 1f),
        mid = hazed(base.mid.times(tint.foliage), 0.6f),
        near = hazed(base.near.times(tint.foliage), 0.25f),
        groundFar = hazed(base.groundFar.times(tint.ground), 0.8f),
        ground = hazed(base.ground.times(tint.ground), 0.2f),
        water = hazed(base.water.times(tint.water), 0.6f),
        ink = base.ink,
        moon = base.moon,
        eyes = base.eyes,
        eyeGlow = base.eyeGlow,
        stars = base.stars && sky.weather == Weather.CLEAR,
    )
}

// ---- Layout -----------------------------------------------------------------------------------

private enum class Skyline {
    MOUNTAINS,
    HILLS,
    JAGGED,
    TREELINE,
    LOW_TREELINE,
    TOWN,

    /** Flat-topped mesas with sheer sides. */
    MESAS,

    /** Almost nothing: the prairie runs flat to the sky. */
    FLAT,

    /** The rounded crowns of hardwoods. */
    ROUND_TREELINE,

    /** Long, smooth, wooded ridges, one behind another. */
    ROLLING,

    /** Mountains with snow on the peaks. */
    SNOWCAPS,

    /** Broad volcanic mountains. */
    VOLCANO,
}

private enum class Kind {
    PINE,
    SCRUB_PINE,
    TRUNK,
    FERN,
    REEDS,
    ROCK,
    GRASS,
    WINDMILL,
    BRIDGE,
    WATER_TOWER,
    EYES,
    POST,
    BROADLEAF,
    LIVE_OAK,
    PALM,
    JUNIPER,
    SAGE,
    PALMETTO,
    CABIN,
    TRUCK,
    SIGNPOST,
    FALLEN_TREE,
    CAIRN,
    FIRE_RING,
    HOUSE,
}

/** [size] is a fraction of the scene's height. [depth] runs from 0 at the horizon to 1 at the bottom. */
private class Prop(val kind: Kind, val bearing: Double, val size: Float, val depth: Float, val seed: Int)

/**
 * One band of the scene at a single distance. [nearness] runs from 0 at the horizon to 1 right in
 * front of the player, and sets how fast the band slides, how hazy it is and how strong its lines are.
 */
private class Layer(val nearness: Float, val props: List<Prop>) {
    /** Where the band meets the ground, for its mist. */
    val baseDepth: Float = props.map { it.depth }.sorted().let { it.getOrElse(it.size / 2) { 0f } }
}

/** Something standing on the ground near the player, [east] and [north] metres from the patch's middle. */
private class Thing(val kind: Kind, val east: Float, val north: Float, val height: Float, val seed: Int)

/**
 * The ground around the player: a square patch [size] metres across that repeats in every
 * direction, so there's always more ahead however far they walk. [fog] is the distance, in
 * metres, over which things fade into the haze.
 */
private class World(val size: Float, val fog: Float, val things: List<Thing>) {
    /** Keeps a position inside the patch, so it never grows large enough to lose precision. */
    fun wrap(point: Offset) = Offset(wrapped(point.x), wrapped(point.y))

    /** The shortest way across the patch's repeats, from -size/2 to size/2. */
    fun wrapped(metres: Float) = wrapped(metres, size)
}

/** The shortest way across a patch [size] metres across and its repeats, from -size/2 to size/2. */
private fun wrapped(metres: Float, size: Float) = metres - size * kotlin.math.round(metres / size)

/**
 * A bog pool lying in the ground, its middle [east] and [north] metres from the patch's middle. Its
 * ragged edge is [radii] metres out from the middle at even steps round from north, through east.
 */
private class Pool(val east: Float, val north: Float, val radii: FloatArray, val seed: Int) {
    /** The furthest its edge reaches from its middle. */
    val reach = radii.max()

    /** How far out its edge is at [angle] radians round from north through east, between the points given. */
    fun radiusAt(angle: Float): Float {
        val turns = angle / (2 * PI.toFloat())
        val at = (turns - floor(turns)) * radii.size
        val k = at.toInt() % radii.size
        val f = at - floor(at)
        return radii[k] + (radii[(k + 1) % radii.size] - radii[k]) * f
    }

    /** Whether a spot [dx] and [dy] metres east and north of its middle is in the water. */
    fun holds(dx: Float, dy: Float) = hypot(dx, dy) < radiusAt(atan2(dx, dy))
}

/** The things not standing in any of [pools], on a patch [size] metres across. */
private fun List<Thing>.outside(pools: List<Pool>, size: Float) = filter { thing ->
    pools.none { hypot(wrapped(thing.east - it.east, size), wrapped(thing.north - it.north, size)) < it.reach + 0.3f }
}

/**
 * Open water off to one side of the player, its edge running straight across their way: a lake
 * that reaches the horizon, or a river [width] metres across with land beyond. [shore] is how far
 * off its near edge is when the scene opens.
 */
private class Water(val shore: Float, val width: Float? = null)

/**
 * Where the water is from where the player stands now. [bearing] is the compass way straight
 * across it, and [near] and [far] how far off its edges are that way. [far] is null for a lake.
 */
private class Waterline(val bearing: Double, val near: Float, val far: Float?) {
    /** Whether a spot [along] metres the way across the water is in it. */
    fun wet(along: Float) = along > near && (far == null || along < far)

    /** How far a spot [along] metres the way across the water is from its nearest edge. */
    fun fromEdge(along: Float) = minOf(abs(along - near), far?.let { abs(along - it) } ?: Float.MAX_VALUE)
}

private class Layout(
    val skyline: Skyline,
    /** The lake or river, if there is one. */
    val water: Water?,
    /** The far bands on the horizon, far to near. */
    val layers: List<Layer>,
    val world: World,
    val moonBearing: Double,
    /** Bog pools lying in the ground, which the player walks round. */
    val pools: List<Pool> = emptyList(),
)

private class Scatter(seed: Long) {
    private val random = SeededRandom(seed)
    private var next = 0
    fun roll(): Float = random.nextDouble().toFloat()
    fun between(low: Float, high: Float) = low + (high - low) * roll()

    /** [count] props spread round the full circle, jittered so they don't look planted in rows. */
    fun around(kind: Kind, count: Int, size: ClosedFloatingPointRange<Float>, depth: ClosedFloatingPointRange<Float>) =
        (0 until count).map { i ->
            val bearing = (i + roll() * 0.8) * 360.0 / count
            Prop(
                kind,
                bearing,
                between(size.start, size.endInclusive),
                between(depth.start, depth.endInclusive),
                next++,
            )
        }

    fun at(kind: Kind, bearing: Double, size: Float, depth: Float) = Prop(kind, bearing, size, depth, next++)

    /** [count] things placed at random across a ground patch [size] metres across. */
    fun scatter(kind: Kind, count: Int, height: ClosedFloatingPointRange<Float>, size: Float) = (0 until count).map {
        Thing(
            kind,
            (roll() - 0.5f) * size,
            (roll() - 0.5f) * size,
            between(height.start, height.endInclusive),
            next++,
        )
    }

    /**
     * Up to [count] bog pools of about [radius] metres, placed at random across a patch [size] metres
     * across. Each is kept clear of the others, with dry ground between, and of where the player
     * starts, so they never begin the scene standing in one.
     */
    fun pools(count: Int, radius: ClosedFloatingPointRange<Float>, size: Float): List<Pool> {
        val pools = ArrayList<Pool>(count)
        var tries = 0
        while (pools.size < count && tries++ < count * 30) {
            val base = between(radius.start, radius.endInclusive)
            // Longer one way than the other, at a random slant, with a ragged edge.
            val slant = roll() * 2 * PI.toFloat()
            val radii = FloatArray(POOL_POINTS) { k ->
                val angle = k * 2 * PI.toFloat() / POOL_POINTS - slant
                val oval = 1f / hypot(cos(angle) / 1.35f, sin(angle) / 0.8f)
                base * oval * (0.8f + roll() * 0.4f)
            }
            val pool = Pool((roll() - 0.5f) * size, (roll() - 0.5f) * size, radii, next++)
            val clear = hypot(pool.east, pool.north) > pool.reach + POOL_GAP &&
                pools.all {
                    hypot(wrapped(it.east - pool.east, size), wrapped(it.north - pool.north, size)) >
                        it.reach + pool.reach + POOL_GAP
                }
            if (clear) pools += pool
        }
        return pools
    }

    /** Reeds and sedge in clumps round the edge of [pool]. */
    fun rim(pool: Pool): List<Thing> = (0 until 7).map { k ->
        val angle = (k + roll() * 0.6f) * 2 * PI.toFloat() / 7
        val out = pool.radiusAt(angle) + 0.15f
        val reeds = k % 2 == 0
        Thing(
            if (reeds) Kind.REEDS else Kind.GRASS,
            pool.east + sin(angle) * out,
            pool.north + cos(angle) * out,
            if (reeds) between(1f, 1.7f) else between(0.4f, 0.7f),
            next++,
        )
    }

    /** A fence running north and south right across the patch, so it joins up with its repeats. */
    fun fence(east: Float, spacing: Float, height: Float, size: Float) =
        (0 until (size / spacing).toInt()).map { i -> Thing(Kind.POST, east, -size / 2 + i * spacing, height, i) }
}

/** The scene's layout, with the skyline, trees and plants swapped for the region's own. */
private fun layoutFor(scene: Scene, region: Region): Layout {
    val layout = baseLayout(scene)
    if (region == Region.NORTHWEST || scene == Scene.PINE_BARRENS) return layout
    return Layout(
        skyline = regionalSkyline(layout.skyline, region),
        water = layout.water,
        layers = layout.layers.map { layer ->
            Layer(
                layer.nearness,
                layer.props.map { p ->
                    val (kind, scale) = regionalKind(p.kind, p.seed, scene, region, far = true)
                    Prop(kind, p.bearing, p.size * scale, p.depth, p.seed)
                },
            )
        },
        world = World(
            layout.world.size,
            layout.world.fog,
            layout.world.things.map { t ->
                val (kind, scale) = regionalKind(t.kind, t.seed, scene, region)
                Thing(kind, t.east, t.north, t.height * scale, t.seed)
            },
        ),
        moonBearing = layout.moonBearing,
        pools = layout.pools,
    )
}

private fun regionalSkyline(skyline: Skyline, region: Region): Skyline = when (region) {
    Region.NORTHWEST -> skyline
    Region.DESERT -> when (skyline) {
        Skyline.MOUNTAINS, Skyline.HILLS, Skyline.JAGGED -> Skyline.MESAS
        else -> skyline
    }
    Region.PLAINS -> when (skyline) {
        Skyline.MOUNTAINS, Skyline.HILLS -> Skyline.FLAT
        Skyline.TREELINE -> Skyline.ROUND_TREELINE
        Skyline.JAGGED -> Skyline.MESAS
        else -> skyline
    }
    Region.MIDWEST, Region.SOUTH -> when (skyline) {
        Skyline.MOUNTAINS, Skyline.TREELINE -> Skyline.ROUND_TREELINE
        Skyline.HILLS -> Skyline.FLAT
        Skyline.JAGGED -> Skyline.HILLS
        else -> skyline
    }
    Region.EAST -> when (skyline) {
        Skyline.MOUNTAINS, Skyline.HILLS, Skyline.JAGGED -> Skyline.ROLLING
        Skyline.TREELINE -> Skyline.ROUND_TREELINE
        else -> skyline
    }
    Region.ALASKA -> when (skyline) {
        Skyline.MOUNTAINS, Skyline.HILLS, Skyline.JAGGED -> Skyline.SNOWCAPS
        else -> skyline
    }
    Region.HAWAII -> when (skyline) {
        Skyline.TOWN -> skyline
        else -> Skyline.VOLCANO
    }
}

/**
 * What grows in the region in place of [kind], and how its height compares. Woods that mix two kinds
 * pick by [seed], so the same tree is always the same kind. [far] is for the bands on the horizon.
 */
private fun regionalKind(kind: Kind, seed: Int, scene: Scene, region: Region, far: Boolean = false): Pair<Kind, Float> =
    when (kind) {
        Kind.PINE -> when (region) {
            Region.NORTHWEST, Region.ALASKA -> Kind.PINE to 1f
            // Ponderosa up on the rims, junipers everywhere lower down.
            Region.DESERT -> if (scene == Scene.TIMBER) Kind.PINE to 1f else Kind.JUNIPER to 0.45f
            Region.PLAINS -> Kind.BROADLEAF to 0.9f
            Region.MIDWEST -> if (scene == Scene.TIMBER && seed % 4 == 0) Kind.PINE to 1f else Kind.BROADLEAF to 0.9f
            Region.EAST -> if (seed % 3 == 0) Kind.PINE to 1f else Kind.BROADLEAF to 0.95f
            // A live oak's broad, low dome flattens into a thin cap at a distance, so far off the woods
            // are pines and rounded hardwoods, and the live oaks only stand up close.
            Region.SOUTH -> when {
                seed % 2 == 0 -> Kind.PINE to 1.05f
                far -> Kind.BROADLEAF to 0.85f
                else -> Kind.LIVE_OAK to 0.7f
            }
            Region.HAWAII -> if (scene == Scene.TIMBER && seed % 3 != 0) Kind.BROADLEAF to 0.9f else Kind.PALM to 0.9f
        }
        Kind.FERN -> when (region) {
            Region.DESERT -> Kind.SAGE to 1f
            Region.SOUTH -> Kind.PALMETTO to 1.1f
            Region.PLAINS -> Kind.GRASS to 0.8f
            else -> Kind.FERN to 1f
        }
        Kind.GRASS -> when (region) {
            Region.DESERT -> if (seed % 2 == 0) Kind.SAGE to 1.2f else Kind.GRASS to 0.8f
            Region.SOUTH -> if (seed % 7 == 0) Kind.PALMETTO to 1.8f else Kind.GRASS to 1f
            else -> Kind.GRASS to 1f
        }
        else -> kind to 1f
    }

private fun baseLayout(scene: Scene): Layout {
    val s = Scatter(0x5CE7EL + scene.ordinal)

    // Far bands stay put on the horizon. Within a band, props are sorted far to near.
    fun band(nearness: Float, vararg groups: List<Prop>) =
        Layer(nearness, groups.toList().flatten().sortedBy { it.depth })

    // Everything closer stands on the ground around the player and moves as they walk.
    fun world(size: Float, fog: Float, vararg groups: List<Thing>) = World(size, fog, groups.toList().flatten())

    return when (scene) {
        Scene.LAKE_SHORE -> Layout(
            skyline = Skyline.MOUNTAINS,
            water = Water(shore = 12f),
            moonBearing = 20.0,
            layers = listOf(
                band(0f, s.around(Kind.PINE, 56, 0.03f..0.05f, 0f..0.002f)),
                band(0.25f, s.around(Kind.PINE, 34, 0.06f..0.09f, 0.003f..0.006f)),
            ),
            world = world(
                120f,
                60f,
                // Spread over the whole patch, but only those along the water's edge grow.
                s.scatter(Kind.REEDS, 900, 1.2f..2f, 120f),
                s.scatter(Kind.ROCK, 110, 0.5f..1.2f, 120f),
                s.scatter(Kind.GRASS, 300, 0.3f..0.6f, 120f),
                s.scatter(Kind.EYES, 15, 0.5f..0.5f, 120f),
            ),
        )
        Scene.TIMBER -> Layout(
            skyline = Skyline.TREELINE,
            water = null,
            moonBearing = 300.0,
            layers = listOf(
                band(0f, s.around(Kind.PINE, 72, 0.08f..0.12f, 0f..0.012f)),
                band(
                    0.3f,
                    s.around(Kind.PINE, 48, 0.15f..0.2f, 0.02f..0.035f),
                ),
            ),
            world = world(
                140f,
                40f,
                s.scatter(Kind.PINE, 170, 9f..16f, 140f),
                // Young firs coming up under the old ones, so the wood grows at every height.
                s.scatter(Kind.PINE, 140, 3f..6f, 140f),
                s.scatter(Kind.TRUNK, 120, 6f..9f, 140f),
                s.scatter(Kind.FERN, 450, 0.6f..0.9f, 140f),
                s.scatter(Kind.EYES, 30, 0.5f..0.5f, 140f),
            ),
        )
        Scene.PASTURE -> Layout(
            skyline = Skyline.HILLS,
            water = null,
            moonBearing = 70.0,
            layers = listOf(
                band(0.1f, s.around(Kind.PINE, 12, 0.04f..0.06f, 0.004f..0.01f)),
                band(
                    0.35f,
                    listOf(s.at(Kind.WINDMILL, 140.0, 0.3f, 0.08f)),
                ),
            ),
            world = world(
                120f,
                70f,
                s.scatter(Kind.GRASS, 500, 0.35f..0.7f, 120f),
                s.scatter(Kind.ROCK, 30, 0.3f..0.6f, 120f),
                s.scatter(Kind.EYES, 12, 0.5f..0.5f, 120f),
                s.fence(east = 9f, spacing = FENCE_SPACING, height = 1.3f, size = 120f),
            ),
        )
        Scene.RIDGE -> Layout(
            skyline = Skyline.JAGGED,
            water = null,
            moonBearing = 230.0,
            layers = listOf(
                band(
                    0.15f,
                    s.around(Kind.ROCK, 10, 0.03f..0.05f, 0.02f..0.06f),
                ),
            ),
            world = world(
                120f,
                60f,
                s.scatter(Kind.ROCK, 240, 0.4f..2.6f, 120f),
                s.scatter(Kind.GRASS, 200, 0.3f..0.5f, 120f),
                s.scatter(Kind.EYES, 20, 0.5f..0.5f, 120f),
            ),
        )
        Scene.RIVER_TOWN -> Layout(
            skyline = Skyline.TOWN,
            water = Water(shore = 10f, width = 40f),
            moonBearing = 340.0,
            layers = listOf(
                // Far off down the river, which runs across at 90 degrees.
                band(0.2f, listOf(s.at(Kind.BRIDGE, 75.0, 0.22f, 0f))),
            ),
            world = world(
                120f,
                60f,
                s.scatter(Kind.GRASS, 300, 0.35f..0.6f, 120f),
                s.scatter(Kind.PINE, 30, 7f..11f, 120f),
                s.scatter(Kind.EYES, 10, 0.5f..0.5f, 120f),
                s.fence(east = -4f, spacing = FENCE_SPACING, height = 1.1f, size = 120f),
                // Back from the river, off behind the player's left shoulder when they arrive.
                listOf(Thing(Kind.WATER_TOWER, east = -20f, north = -14f, height = 18f, seed = 0)),
            ),
        )
        Scene.PINE_BARRENS -> {
            val pools = s.pools(25, 2f..3.5f, 120f)
            Layout(
                skyline = Skyline.LOW_TREELINE,
                water = null,
                moonBearing = 150.0,
                pools = pools,
                layers = listOf(band(0f, s.around(Kind.SCRUB_PINE, 60, 0.04f..0.06f, 0f..0.01f))),
                world = world(
                    120f,
                    55f,
                    s.scatter(Kind.SCRUB_PINE, 220, 2.5f..5f, 120f).outside(pools, 120f),
                    s.scatter(Kind.GRASS, 400, 0.3f..0.6f, 120f).outside(pools, 120f),
                    s.scatter(Kind.EYES, 25, 0.5f..0.5f, 120f).outside(pools, 120f),
                    pools.flatMap { s.rim(it) },
                ),
            )
        }
    }
}

// ---- Projection -------------------------------------------------------------------------------

/** Where things land on screen for the current heading. */
private class View(scope: DrawScope, val heading: Double, val eye: Float) {
    val width = scope.size.width
    val height = scope.size.height
    val center = width / 2
    val horizon = height * HORIZON
    val pxPerDegree = scenePxPerDegree(width, height)

    /** How many degrees of the panorama are on screen, edge to edge. */
    val fieldOfView = width / pxPerDegree

    /** Pixels per metre of height at one metre away, for drawing things in perspective. */
    val focal = pxPerDegree * (180f / PI.toFloat())
    val ink = with(scope) { 1.6.dp.toPx() }
    val thinInk = with(scope) { 1.dp.toPx() }

    /** Screen x for [bearing] in a layer that slides at [parallax]. */
    fun x(bearing: Double, parallax: Float): Float {
        val loop = 360f * pxPerDegree * parallax
        var d = (((bearing - heading) / 360.0).toFloat() * loop) % loop
        if (d > loop / 2) d -= loop
        if (d < -loop / 2) d += loop
        return center + d
    }

    /** Where on the strip of a layer the screen column [x] falls, from 0 to 1 round the circle. */
    fun around(x: Float, parallax: Float): Float {
        val loop = 360f * pxPerDegree * parallax
        val u = ((heading / 360.0).toFloat() * loop + (x - center)) / loop
        return u - floor(u)
    }

    fun groundY(depth: Float) = horizon + depth * (height - horizon)

    fun visible(x: Float, halfWidth: Float) = x + halfWidth > 0 && x - halfWidth < width
}

// ---- Drawing helpers --------------------------------------------------------------------------

/** A repeatable number from 0 to 1, so the same prop always gets the same wobble. */
/**
 * Paths used again and again for the scene's most numerous shapes (pines, old trunks, ferns),
 * rather than hundreds of new ones each frame, whose garbage makes a slow phone stutter. Drawing
 * a path records a copy of it, so the same one can be emptied and filled again straight after.
 * The scene is only ever drawn on the main thread.
 */
private object ScratchPaths {
    val shape = Path()
    val crown = Path()
    val frond = Path()
}

/** [path], emptied and ready to fill. */
private fun fresh(path: Path): Path = path.apply { reset() }

private fun noise(i: Int, k: Int): Float {
    val x = sin(i * 127.1 + k * 311.7) * 43758.5453
    return (x - floor(x)).toFloat()
}

/** A fill with an outline round it. */
private fun DrawScope.inked(path: Path, fill: Color, ink: Color, width: Float) {
    drawPath(path, fill)
    if (width > 0f) drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Which side the moon lights a prop from, and the shadow laid over the other side. */
private class Light(val fromRight: Boolean, val shadow: Color)

/**
 * A fill with its shadowed half darkened, split at [splitX]. The lit half faces the moon, which
 * gives each shape some roundness. The outline goes on last.
 */
private fun DrawScope.shaded(path: Path, fill: Color, light: Light, splitX: Float, ink: Color, width: Float) {
    drawPath(path, fill)
    val left = if (light.fromRight) -size.width else splitX
    val right = if (light.fromRight) splitX else size.width * 2
    clipRect(left = left, top = -size.height, right = right, bottom = size.height * 2) {
        drawPath(path, light.shadow)
    }
    if (width > 0f) drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A thick stroke with an outline, for trunks, posts and branches. */
private fun DrawScope.inkedLine(a: Offset, b: Offset, fill: Color, ink: Color, thickness: Float, outline: Float) {
    if (outline > 0f) drawLine(ink, a, b, thickness + outline * 2, StrokeCap.Round)
    drawLine(fill, a, b, thickness, StrokeCap.Round)
}

/** A closed shape through [points], drawn with soft corners so edges look hand-drawn. */
private fun blob(points: List<Offset>): Path = Path().apply {
    val mid = { a: Offset, b: Offset -> Offset((a.x + b.x) / 2, (a.y + b.y) / 2) }
    val start = mid(points.last(), points.first())
    moveTo(start.x, start.y)
    for (i in points.indices) {
        val point = points[i]
        val end = mid(point, points[(i + 1) % points.size])
        quadraticTo(point.x, point.y, end.x, end.y)
    }
    close()
}

// ---- Sky and distance -------------------------------------------------------------------------

private fun DrawScope.drawSky(view: View, layout: Layout, palette: Palette, t: Float, time: TimeOfDay) {
    drawRect(Brush.verticalGradient(listOf(palette.skyTop, palette.skyBottom), 0f, view.horizon))
    if (palette.stars) {
        repeat(60) { i ->
            val x = view.x(noise(i, 1) * 360.0, SKY_PARALLAX)
            val y = noise(i, 2) * view.horizon * 0.75f
            val twinkle = 0.5f + 0.5f * sin(t * (1f + noise(i, 3) * 2f) + i)
            drawCircle(
                palette.moon.copy(alpha = 0.25f + 0.55f * twinkle),
                (1f + noise(i, 4) * 1.5f).dp.toPx(),
                Offset(x, y),
            )
        }
    }
    // A big moon, or a pale sun behind the murk by day.
    val moonX = view.x(layout.moonBearing, SKY_PARALLAX)
    val moonY = view.horizon * 0.32f
    val r = view.height * 0.07f
    if (view.visible(moonX, r * 4)) {
        val centre = Offset(moonX, moonY)
        drawCircle(
            Brush.radialGradient(listOf(palette.moon.copy(alpha = 0.35f), Color.Transparent), centre, r * 3.2f),
            r * 3.2f,
            centre,
        )
        drawCircle(palette.moon, r, centre)
        if (time != TimeOfDay.DAY) {
            drawCircle(palette.moon.copy(alpha = 0.6f), r * 0.18f, centre + Offset(-r * 0.35f, -r * 0.2f))
            drawCircle(lerp(palette.moon, palette.skyTop, 0.25f), r * 0.12f, centre + Offset(r * 0.3f, r * 0.3f))
        }
    }
    // Soft clouds that drift by slowly.
    repeat(6) { i ->
        val bearing = (noise(i, 5) * 360f + t * 0.6f).toDouble()
        val x = view.x(bearing, SKY_PARALLAX)
        val width = view.height * (0.16f + noise(i, 6) * 0.12f)
        if (!view.visible(x, width)) return@repeat
        val y = view.horizon * (0.12f + noise(i, 7) * 0.4f)
        val puffs = (0 until 5).map { k ->
            val angle = k * PI.toFloat() * 2 / 5
            Offset(x + cos(angle) * width * 0.5f, y + sin(angle) * width * 0.16f - abs(sin(angle)) * width * 0.08f)
        }
        val cloud = lerp(palette.skyBottom, palette.skyTop, 0.45f).copy(alpha = 0.55f)
        drawPath(blob(puffs), cloud)
    }
}

/** The far horizon, a single ink line all the way round. */
private fun DrawScope.drawSkyline(view: View, skyline: Skyline, palette: Palette) {
    val h = view.height
    fun heightAt(u: Float): Float {
        val a = u * 2 * PI.toFloat()
        return when (skyline) {
            Skyline.MOUNTAINS -> {
                val peaks = abs(sin(a * 5 + 0.3f)) * 0.13f + abs(sin(a * 11 + 1.7f)) * 0.06f
                h * (0.03f + peaks + 0.02f * sin(a * 37))
            }
            Skyline.HILLS -> h * (0.035f + 0.025f * sin(a * 3 + 1f) + 0.015f * sin(a * 7 + 2f))
            Skyline.JAGGED -> {
                val saw = abs((u * 23) - floor(u * 23) - 0.5f) * 2
                h * (0.06f + 0.05f * sin(a * 4) + 0.05f * saw * (0.5f + noise(floor(u * 23).toInt(), 9)))
            }
            Skyline.TREELINE, Skyline.LOW_TREELINE -> {
                val count = 140
                val spike = 1 - abs((u * count) - floor(u * count) - 0.5f) * 2
                val tall = noise(floor(u * count).toInt(), 8)
                val base = if (skyline == Skyline.TREELINE) 0.05f else 0.025f
                h * (base + spike * (0.03f + 0.04f * tall) + 0.01f * sin(a * 5))
            }
            Skyline.TOWN -> {
                val block = floor(u * 90).toInt()
                val gap = noise(block, 4) < 0.18f
                if (gap) h * 0.012f else h * (0.02f + 0.06f * noise(block, 3))
            }
            Skyline.MESAS -> {
                // Some stretches rise into a mesa: a flat top and steep sides. The rest is low desert.
                val cells = 9
                val cell = floor(u * cells).toInt()
                val v = u * cells - cell
                val mesa = noise(cell, 21) > 0.35f
                val edge = (minOf(v, 1 - v) / 0.1f).coerceIn(0f, 1f)
                val top = 0.05f + 0.07f * noise(cell, 22)
                h * (0.012f + 0.004f * sin(a * 29) + if (mesa) top * edge * edge * (3 - 2 * edge) else 0f)
            }
            Skyline.FLAT -> {
                // A windbreak or a farmstead's trees, now and then.
                val cell = floor(u * 160).toInt()
                val v = u * 160 - cell
                val clump = if (noise(cell, 23) > 0.86f) sqrt(maxOf(0f, 1 - (2 * v - 1) * (2 * v - 1))) * 0.012f else 0f
                h * (0.006f + 0.003f * sin(a * 3) + clump)
            }
            Skyline.ROUND_TREELINE -> {
                val count = 110
                val v = u * count - floor(u * count)
                val crown = sqrt(maxOf(0f, 1 - (2 * v - 1) * (2 * v - 1)))
                val tall = noise(floor(u * count).toInt(), 8)
                h * (0.03f + crown * (0.012f + 0.02f * tall) + 0.008f * sin(a * 5))
            }
            Skyline.ROLLING -> {
                val v = u * 150 - floor(u * 150)
                val crowns = sqrt(maxOf(0f, 1 - (2 * v - 1) * (2 * v - 1))) * 0.004f
                h * (0.045f + 0.03f * sin(a * 2 + 1f) + 0.015f * sin(a * 5 + 2f) + crowns)
            }
            Skyline.SNOWCAPS -> {
                val peaks = abs(sin(a * 4 + 0.6f)) * 0.17f + abs(sin(a * 9 + 1.2f)) * 0.07f
                h * (0.03f + peaks + 0.015f * sin(a * 41))
            }
            Skyline.VOLCANO -> {
                // Two broad shield volcanoes, gentle-sided, with the sea's flat line between them.
                fun shield(centre: Float, reach: Float, tall: Float): Float {
                    val d = abs(u - centre).let { minOf(it, 1 - it) }
                    return tall * maxOf(0f, 1 - d / reach).pow(1.4f)
                }
                h * (0.008f + shield(0.15f, 0.2f, 0.17f) + shield(0.62f, 0.16f, 0.12f) + 0.003f * sin(a * 23))
            }
        }
    }
    if (skyline == Skyline.ROLLING) {
        // A paler ridge further off, as the Blue Ridge fades away behind itself.
        val back = Path().apply {
            moveTo(-view.width * 0.01f, view.horizon)
            var x = -3f
            while (x <= view.width + 3f) {
                val a = view.around(x, FAR_PARALLAX * 0.7f) * 2 * PI.toFloat()
                lineTo(x, view.horizon - h * (0.075f + 0.03f * sin(a * 3 + 2.5f) + 0.012f * sin(a * 7)))
                x += 3.dp.toPx()
            }
            lineTo(view.width + 3f, view.horizon)
            close()
        }
        drawPath(back, lerp(palette.far, palette.skyBottom, 0.45f))
    }
    val step = 3.dp.toPx()
    val path = Path().apply {
        moveTo(-step, view.horizon + step)
        var x = -step
        while (x <= view.width + step) {
            lineTo(x, view.horizon - heightAt(view.around(x, FAR_PARALLAX)))
            x += step
        }
        lineTo(view.width + step, view.horizon + step)
        close()
    }
    inked(path, palette.far, palette.ink.copy(alpha = 0.35f), view.thinInk)
    if (skyline == Skyline.SNOWCAPS) {
        // Snow on everything above the snowline, its lower edge ragged. Each peak gets its own patch,
        // so nothing is drawn where the range dips below the line.
        val snowline = h * 0.18f
        fun ragged(u: Float) = snowline + h * 0.012f * noise(floor(u * 300).toInt(), 24)
        val snow = lerp(palette.moon, palette.far, 0.3f).copy(alpha = 0.85f)
        var run = mutableListOf<Offset>()
        fun finish() {
            if (run.size > 1) {
                val patch = Path().apply {
                    moveTo(run.first().x, view.horizon - ragged(view.around(run.first().x, FAR_PARALLAX)))
                    run.forEach { lineTo(it.x, it.y) }
                    for (p in run.reversed()) lineTo(p.x, view.horizon - ragged(view.around(p.x, FAR_PARALLAX)))
                    close()
                }
                drawPath(patch, snow)
            }
            run = mutableListOf()
        }
        var x = -step
        while (x <= view.width + step) {
            val u = view.around(x, FAR_PARALLAX)
            val top = heightAt(u)
            if (top > ragged(u)) run += Offset(x, view.horizon - top) else finish()
            x += step
        }
        finish()
    }
    if (skyline == Skyline.TOWN) {
        // A few lit windows. Somebody's still up.
        repeat(40) { i ->
            val x = view.x(noise(i, 11) * 360.0, FAR_PARALLAX)
            if (!view.visible(x, 4f)) return@repeat
            val u = view.around(x, FAR_PARALLAX)
            val top = view.horizon - heightAt(u)
            val y = top + (view.horizon - top) * (0.25f + noise(i, 12) * 0.5f)
            if (y < view.horizon - 4.dp.toPx()) {
                drawRect(palette.eyes.copy(alpha = 0.55f), Offset(x, y), Size(3.dp.toPx(), 4.dp.toPx()))
            }
        }
    }
}

private fun DrawScope.drawGround(view: View, layout: Layout, waterline: Waterline?, palette: Palette, t: Float) {
    val bottom = view.height + 12.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(palette.groundFar, palette.ground), view.horizon, bottom),
        Offset(0f, view.horizon),
        Size(view.width, bottom - view.horizon),
    )
    waterline?.let { drawWater(view, it, layout.moonBearing, palette, t) }
    drawLine(palette.ink.copy(alpha = 0.3f), Offset(0f, view.horizon), Offset(view.width, view.horizon), view.thinInk)
}

/**
 * The lake or river, in perspective from where the player stands. Each column of the screen looks
 * out along the ground at its own bearing, and the more it slants away from straight across the
 * water, the further off it meets the edge. So the shore curves away towards the horizon on either
 * side, comes closer as the player walks up to it, and isn't there at all behind them.
 */
private fun DrawScope.drawWater(view: View, w: Waterline, moonBearing: Double, palette: Palette, t: Float) {
    val step = 4.dp.toPx()
    val columns = (view.width / step).toInt() + 1
    fun edge(x: Float, distance: Float?): Float {
        if (distance == null) return view.horizon
        val bearing = view.heading + (x - view.center) / view.pxPerDegree
        val slant = cos(Math.toRadians(bearing - w.bearing)).toFloat().coerceAtLeast(0f)
        return view.horizon + view.focal * view.eye * slant / distance
    }
    val near = (0..columns).map { i -> Offset(i * step, edge(i * step, w.near)) }
    val far = (0..columns).map { i -> Offset(i * step, edge(i * step, w.far)) }
    val top = view.horizon
    val deepest = near.maxOf { it.y }
    if (deepest - top < 1f) return

    val surface = Path().apply {
        moveTo(near.first().x, near.first().y)
        near.forEach { lineTo(it.x, it.y) }
        far.asReversed().forEach { lineTo(it.x, it.y) }
        close()
    }
    clipPath(surface) {
        drawRect(
            Brush.verticalGradient(listOf(lerp(palette.water, palette.skyBottom, 0.3f), palette.water), top, deepest),
            Offset(0f, top),
            Size(view.width, deepest - top),
        )
        // The moon's wobbling reflection, and a few ripples.
        val moonX = view.x(moonBearing, SKY_PARALLAX)
        var y = top + 4.dp.toPx()
        var k = 0
        while (y < deepest - 2.dp.toPx()) {
            val half = view.height * 0.05f * (1f - (y - top) / (deepest - top) * 0.6f)
            val sway = sin(t * 1.6f + k) * 6.dp.toPx()
            drawLine(
                palette.moon.copy(alpha = 0.55f),
                Offset(moonX - half + sway, y),
                Offset(moonX + half * 0.7f + sway, y),
                2.dp.toPx(),
                StrokeCap.Round,
            )
            y += 7.dp.toPx()
            k++
        }
        repeat(12) { i ->
            val x = view.x(noise(i, 13) * 360.0, MID_PARALLAX)
            val ry = top + (deepest - top) * noise(i, 14)
            val len = view.height * 0.03f
            drawLine(
                palette.ink.copy(alpha = 0.35f),
                Offset(x - len, ry),
                Offset(x + len, ry),
                1.5.dp.toPx(),
                StrokeCap.Round,
            )
        }
    }
    // The water's edge, and the far bank's when it's a river.
    val ink = palette.ink.copy(alpha = 0.4f)
    for (line in listOfNotNull(near, far.takeIf { w.far != null })) {
        val path = Path().apply {
            moveTo(line.first().x, line.first().y)
            line.forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, ink, style = Stroke(view.thinInk))
    }
}

// ---- Props ------------------------------------------------------------------------------------

/** [turn] swings the band round with the ground patch, so it keeps its place beside the water. */
private fun DrawScope.drawLayer(
    view: View,
    layer: Layer,
    turn: Double,
    moonBearing: Double,
    palette: Palette,
    t: Float,
) {
    val parallax = FAR_PARALLAX + (NEAR_PARALLAX - FAR_PARALLAX) * layer.nearness
    layer.props.forEach { prop ->
        val bearing = prop.bearing + turn
        val x = view.x(bearing, parallax)
        val s = prop.size * view.height
        val reach = if (prop.kind == Kind.BRIDGE) s * 3 else s
        if (!view.visible(x, reach)) return@forEach
        val fromRight = turnDegrees(bearing, moonBearing) > 0
        drawProp(view, prop.kind, x, view.groundY(prop.depth), s, prop.seed, layer.nearness, 1f, fromRight, palette, t)
    }
}

/**
 * Draws one thing. [nearness] runs from 0 far off in the haze to 1 right beside the player, and
 * sets its colour, line and shadow. [fade] lets things ease in and out at the edges of the view.
 */
private fun DrawScope.drawProp(
    view: View,
    kind: Kind,
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    nearness: Float,
    fade: Float,
    lightFromRight: Boolean,
    palette: Palette,
    t: Float,
) {
    val n = nearness
    // Distant things fade into the haze. Near ones are dark and crisp.
    val fog = lerp(palette.skyBottom, palette.far, 0.45f)
    val tone = lerp(lerp(palette.mid, palette.near, n), fog, (1 - n) * (1 - n) * 0.75f)
    val fill = tone.faded(fade)
    val ink = palette.ink.copy(alpha = (0.15f + 0.55f * n) * fade)
    // Outlines are the costliest thing in the scene to draw, so in light detail only near things get them.
    val width = if (n < if (SceneDetail.light) LIGHT_OUTLINE_NEARNESS else 0.15f) 0f else view.ink * (0.35f + 0.65f * n)
    val light = Light(lightFromRight, Color.Black.copy(alpha = (0.12f + 0.2f * n) * fade))
    // A soft contact shadow pins trees and rocks to the ground.
    if ((kind == Kind.HOUSE || kind == Kind.CABIN) && n > 0f) {
        // A building's is straight-edged: a low slab along the foot of its front wall, slanting away from the moon.
        val half = s * if (kind == Kind.HOUSE) 0.48f else 0.7f
        val slant = s * if (lightFromRight) -0.12f else 0.12f
        val shadow = Path().apply {
            moveTo(x - half, base)
            lineTo(x + half, base)
            lineTo(x + half + slant, base + s * 0.045f)
            lineTo(x - half + slant, base + s * 0.045f)
            close()
        }
        drawPath(shadow, Color.Black.copy(alpha = (0.3f * n + 0.08f) * fade))
    } else if (kind in GROUNDED && n > 0f) {
        val spread = when (kind) {
            Kind.TRUNK -> s * 0.18f
            Kind.LIVE_OAK -> s * 0.75f
            Kind.TRUCK -> s * 1.4f
            Kind.FALLEN_TREE -> s * 2.6f
            Kind.CAIRN -> s * 0.4f
            else -> s * 0.3f
        }
        drawOval(
            Color.Black.copy(alpha = (0.3f * n + 0.08f) * fade),
            Offset(x - spread, base - spread * 0.12f),
            Size(spread * 2, spread * 0.24f),
        )
    }
    when (kind) {
        Kind.PINE -> drawPine(x, base, s, seed, fill, light, ink, width)
        Kind.SCRUB_PINE -> drawScrubPine(x, base, s, seed, fill, light, ink, width)
        Kind.TRUNK -> drawTrunk(x, base, s, seed, fill, light, ink, width, palette, t)
        Kind.FERN -> drawFern(x, base, s, seed, lerp(tone, palette.mid, 0.4f).faded(fade), ink, width)
        Kind.REEDS -> drawReeds(x, base, s, seed, fill, ink, width)
        Kind.ROCK -> drawRock(x, base, s, seed, lerp(tone, palette.far, 0.3f).faded(fade), light, ink, width)
        Kind.GRASS -> drawGrass(x, base, s, seed, lerp(tone, palette.mid, 0.3f).faded(fade), ink, width)
        Kind.WINDMILL -> drawWindmill(x, base, s, fill, ink, width, t)
        Kind.BRIDGE -> drawBridge(x, base, s, fill, ink, width)
        Kind.WATER_TOWER -> drawWaterTower(x, base, s, fill, ink, width)
        Kind.EYES -> drawEyes(x, base - s * 0.4f, s, seed, palette, t, fade)
        Kind.BROADLEAF -> drawBroadleaf(x, base, s, seed, fill, light, ink, width)
        Kind.LIVE_OAK -> drawLiveOak(x, base, s, seed, fill, light, ink, width, palette)
        Kind.PALM -> drawPalm(x, base, s, seed, fill, light, ink, width)
        Kind.JUNIPER -> drawJuniper(x, base, s, seed, fill, light, ink, width)
        Kind.SAGE -> drawSage(x, base, s, seed, lerp(tone, Color(0xFF8E9A84), 0.25f).faded(fade), ink, width)
        Kind.PALMETTO -> drawPalmetto(x, base, s, seed, lerp(tone, palette.mid, 0.35f).faded(fade), ink, width)
        Kind.POST -> inkedLine(
            Offset(x, base),
            Offset(x, base - s),
            postWood(tone).faded(fade),
            ink,
            s * 0.08f,
            width / 2,
        )
        Kind.CABIN -> drawCabin(x, base, s, seed, fill, light, ink, width, palette, t, fade)
        Kind.HOUSE -> drawHouse(x, base, s, seed, fill, light, ink, width, palette, fade)
        Kind.TRUCK -> drawTruck(x, base, s, seed, fill, light, ink, width, palette, fade)
        Kind.SIGNPOST -> drawSignpost(x, base, s, seed, tone, ink, width, palette, fade)
        Kind.FALLEN_TREE -> drawFallenTree(x, base, s, seed, fill, ink, width, palette, fade)
        Kind.CAIRN -> drawCairn(x, base, s, seed, lerp(tone, palette.far, 0.3f).faded(fade), light, ink, width)
        Kind.FIRE_RING -> drawFireRing(
            x, base, s, seed,
            lerp(
                tone,
                palette.far,
                0.3f,
            ).faded(fade),
            ink, width, palette, t, fade,
        )
    }
}

private fun postWood(tone: Color) = lerp(tone, Color(0xFF6A5540), 0.3f)

private fun Color.faded(fade: Float) = if (fade >= 1f) this else copy(alpha = alpha * fade)

/**
 * Where a thing on the ground lands on screen from where the player stands. [wet] is true when it
 * stands in the water.
 */
private class Seen(
    val thing: Thing,
    val x: Float,
    val base: Float,
    val s: Float,
    val r: Float,
    val bearing: Double,
    val wet: Boolean,
)

/** Where a spot on the ground lands on screen from where the player stands, or null if it's behind them. */
private fun look(
    view: View,
    world: World,
    walker: Offset,
    turn: Double,
    east: Float,
    north: Float,
    height: Float,
): Triple<Float, Float, Float>? {
    val dx = world.wrapped(east - walker.x)
    val dy = world.wrapped(north - walker.y)
    val r = hypot(dx, dy)
    if (r < NEAR_CLIP * 0.5f) return null
    val bearing = Math.toDegrees(atan2(dx, dy).toDouble()) + turn
    if (abs(turnDegrees(view.heading, bearing)) > 89.0) return null
    val x = view.x(bearing, NEAR_PARALLAX)
    return Triple(x, view.horizon + view.focal * view.eye / r, view.focal * height / r)
}

/**
 * The ground around the player, drawn in true perspective from where they stand: far things small
 * and high, near things big and low, and everything swinging out to the sides as they walk past.
 */
private fun DrawScope.drawWorld(
    view: View,
    layout: Layout,
    walker: Offset,
    waterline: Waterline?,
    palette: Palette,
    t: Float,
    creature: SceneCreature?,
    landmark: PlacedLandmark? = null,
    landmarkHit: LandmarkHit? = null,
    wildlife: SceneCreature? = null,
) {
    val world = layout.world
    val half = world.size / 2
    val turn = waterline?.bearing ?: 0.0
    val seen = ArrayList<Seen>(world.things.size / 4)
    fun consider(thing: Thing) {
        val dx = world.wrapped(thing.east - walker.x)
        val dy = world.wrapped(thing.north - walker.y)
        if (waterline != null && !belongs(thing.kind, dy, waterline)) return
        val r = hypot(dx, dy)
        if (r < NEAR_CLIP) return
        // In light detail, ferns far off in the haze are left out: there are hundreds of them.
        if (thing.kind == Kind.FERN && r > LIGHT_FERN_METERS && SceneDetail.light) return
        val bearing = Math.toDegrees(atan2(dx, dy).toDouble()) + turn
        if (abs(turnDegrees(view.heading, bearing)) > view.fieldOfView / 2 + 30) return
        val x = view.x(bearing, NEAR_PARALLAX)
        val s = view.focal * thing.height / r
        if (!view.visible(x, s * landmarkReach(thing.kind))) return
        val base = view.horizon + view.focal * view.eye / r
        seen += Seen(thing, x, base, s, r, bearing, waterline?.wet(dy) == true)
    }
    for (thing in world.things) if (landmark == null || !crowds(thing, landmark.thing, world)) consider(thing)
    landmark?.let { consider(it.thing) }
    var landmarkBounds: Rect? = null
    seen.sortByDescending { it.r }
    val markSeen = landmark?.let { mark -> seen.firstOrNull { it.thing === mark.thing } }

    // Mist banks and the creature are slotted in among the things on the ground by distance, so
    // whatever stands in front of the creature hides it, and mist further off lies behind it.
    var mist = 0
    // The creature and any animal going by, furthest first.
    val pending = ArrayDeque(listOfNotNull(creature, wildlife).sortedByDescending { it.distance })
    fun drawEverythingBeyond(r: Float) {
        while (true) {
            val nextMist = MIST_DISTANCES.getOrNull(mist)?.takeIf { it > r }
            val nextCreature = pending.firstOrNull()?.distance?.takeIf { it > r }
            when {
                nextMist != null && (nextCreature == null || nextMist >= nextCreature) -> {
                    drawMistAt(
                        view,
                        view.horizon + view.focal * view.eye / nextMist,
                        exp(-nextMist / world.fog),
                        palette,
                    )
                    mist++
                }
                nextCreature != null -> drawCreature(
                    view,
                    pending.removeFirst(),
                    palette,
                    layout.moonBearing,
                    world.fog,
                    t,
                )
                else -> return
            }
        }
    }
    for (it in seen) {
        drawEverythingBeyond(it.r)
        val thing = it.thing
        val dx = abs(world.wrapped(thing.east - walker.x))
        val dy = abs(world.wrapped(thing.north - walker.y))
        // Eases things in at the far edge of the patch and out as they brush past the player.
        val edge = ((1f - maxOf(dx, dy) / half) / 0.15f).coerceIn(0f, 1f)
        // Tall things fade sooner, so the player seems to pass between them rather than into them.
        val clip = if (thing.kind in TALL_THINGS) thing.height * PINE_CLIP_PER_METRE else NEAR_CLIP
        val close = ((it.r - clip) / clip).coerceIn(0f, 1f)
        val fade = edge * close * seeThrough(view, creature, it)
        if (fade <= 0.01f) continue
        if (landmark != null && thing === landmark.thing && fade > 0.3f) {
            val reach = it.s * landmarkReach(thing.kind)
            landmarkBounds = Rect(it.x - reach, it.base - it.s * landmarkTop(thing.kind), it.x + reach, it.base)
        }
        // A landmark stands a little clearer of the haze than the trees round it, so it reads as somewhere.
        val nearness = exp(-it.r / world.fog).let { n -> if (it === markSeen) maxOf(n, LANDMARK_CLARITY) else n }
        val fromRight = turnDegrees(it.bearing, layout.moonBearing) > 0
        when (thing.kind) {
            // Eyes peer out from about waist height, whatever their distance, or just above the water.
            Kind.EYES -> drawEyes(
                it.x,
                it.base - view.focal * (if (it.wet) 0.15f else 1.1f) / it.r,
                view.focal * 0.5f / it.r,
                thing.seed,
                palette,
                t,
                fade,
            )
            Kind.POST -> {
                drawRails(view, world, walker, waterline, thing, it, nearness, fade, palette)
                drawProp(view, thing.kind, it.x, it.base, it.s, thing.seed, nearness, fade, fromRight, palette, t)
            }
            else -> if (it.wet) {
                drawWading(view, it, fade, palette, t) {
                    drawProp(view, thing.kind, it.x, it.base, it.s, thing.seed, nearness, fade, fromRight, palette, t)
                }
            } else {
                drawProp(view, thing.kind, it.x, it.base, it.s, thing.seed, nearness, fade, fromRight, palette, t)
            }
        }
    }
    drawEverythingBeyond(0f)
    landmarkHit?.let { hit ->
        hit.bounds = landmarkBounds
        hit.shown = landmark?.takeIf { landmarkBounds != null }?.let { it.landmark to it.index }
    }
}

/**
 * A cryptid in perspective: smaller and hazier further off, with a gait for how it gets about, a
 * moonlit edge, and a shadow or ripples where it meets the ground. When it's hard to see, it smears
 * like a shaky photo. Off screen, a faint arrow shows which way it went.
 */
private fun DrawScope.drawCreature(
    view: View,
    c: SceneCreature,
    palette: Palette,
    moonBearing: Double,
    fogDistance: Float,
    t: Float,
) {
    val vis = c.visibility
    if (vis <= 0.01f) return
    val d = c.distance
    val x = view.x(c.bearing, NEAR_PARALLAX)
    val ground = view.horizon + view.focal * view.eye / d
    val height = view.focal * c.heightMeters / d
    val side = height / c.fill
    if (!view.visible(x, side * 0.4f)) {
        if (c.pointer) drawCreatureArrow(view, turnDegrees(view.heading, c.bearing) > 0, vis, t)
        return
    }
    val haze = 1f - exp(-d / fogDistance)
    // How far through its stride, wingbeat or roll of its body it is, in radians.
    val gait = c.stride * 2 * PI.toFloat()
    // With a cycle of frames the art itself steps or beats its wings, bobbing as it goes, so it's
    // drawn as it is.
    val animated = c.frames.size > 1
    val art = if (animated) c.frames[frameAt(gait, c.frames.size)] else c.frames.first()
    // Walkers rise on each step, fliers lift on each downstroke, swimmers ride low in the water.
    val lift = when (c.motion) {
        CreatureMotion.WALKS -> if (animated) 0f else abs(sin(gait)) * height * 0.035f
        CreatureMotion.FLIES -> view.focal * (1.6f + if (animated) 0f else 0.25f * sin(gait)) / d
        CreatureMotion.SWIMS -> -height * 0.4f + sin(gait * 0.5f) * height * 0.03f
        CreatureMotion.STANDS -> 0f
    }
    val feet = ground - lift

    if (c.glow > 0f) {
        val middle = Offset(x, feet - height * 0.5f)
        val reach = height * 0.95f
        drawCircle(
            Brush.radialGradient(
                listOf(palette.moon.copy(alpha = 0.5f * c.glow * vis), Color.Transparent),
                center = middle,
                radius = reach,
            ),
            reach,
            middle,
        )
    }

    if (c.motion == CreatureMotion.SWIMS) {
        // Rings spreading out across the water round it.
        repeat(3) { k ->
            val grow = (t * 0.45f + k / 3f) % 1f
            val w = side * (0.35f + 0.45f * grow)
            drawOval(
                palette.moon.copy(alpha = 0.35f * vis * (1 - grow)),
                Offset(x - w, ground - w * 0.08f),
                Size(w * 2, w * 0.16f),
                style = Stroke(1.5.dp.toPx()),
            )
        }
    } else {
        val w = side * c.footprint
        val strength = if (c.motion == CreatureMotion.FLIES) 0.2f else 0.4f
        drawOval(
            Color.Black.copy(alpha = strength * vis * (1 - haze * 0.5f)),
            Offset(x - w, ground - w * 0.1f),
            Size(w * 2, w * 0.2f),
        )
    }

    val sway = when (c.motion) {
        CreatureMotion.WALKS -> if (animated) 0f else sin(gait) * 2.5f
        CreatureMotion.FLIES -> sin(gait * 0.3f) * 6f
        CreatureMotion.SWIMS -> sin(gait * 0.4f) * 2f
        CreatureMotion.STANDS -> 0f
    }
    val mirror = if (c.movingRight) -1f else 1f
    val middle = Offset(side / 2, side / 2)
    val fog = ColorFilter.tint(lerp(palette.skyBottom, palette.far, 0.45f), BlendMode.SrcIn)
    val moonlight = ColorFilter.tint(palette.moon, BlendMode.SrcIn)
    val rim = 1.4.dp.toPx() * if (turnDegrees(c.bearing, moonBearing) > 0) 1f else -1f
    // Swimmers are cut off at the waterline.
    val bottom = if (c.motion == CreatureMotion.SWIMS) ground else size.height * 2
    clipRect(left = -size.width, top = -size.height, right = size.width * 2, bottom = bottom) {
        translate(x - side / 2, feet - side * ART_FEET) {
            rotate(sway, pivot = Offset(side / 2, side * ART_FEET)) {
                // A smear trailing behind it when it's hard to make out, like a shaky photo.
                val smear = 1f - vis
                if (smear > 0.05f) {
                    val behind = if (c.movingRight) -1f else 1f
                    for (k in 1..2) {
                        translate(behind * k * side * 0.07f * smear, 0f) {
                            scale(mirror, 1f, pivot = middle) {
                                drawBending(art, side, 0.22f * vis, fog, c.motion.takeUnless { animated }, gait)
                            }
                        }
                    }
                }
                // Moonlight along the edge facing the moon.
                translate(rim, -abs(rim)) {
                    scale(mirror, 1f, pivot = middle) {
                        drawBending(
                            art,
                            side,
                            0.55f * vis * (1 - haze),
                            moonlight,
                            c.motion.takeUnless {
                                animated
                            },
                            gait,
                        )
                    }
                }
                scale(mirror, 1f, pivot = middle) {
                    drawBending(art, side, vis, null, c.motion.takeUnless { animated }, gait)
                    // Further off, the haze settles over it like everything else.
                    drawBending(art, side, haze * 0.75f * vis, fog, c.motion.takeUnless { animated }, gait)
                }
            }
        }
    }
}

/**
 * Where an animal going by can really be, given the water: one that walks is brought in to the
 * near shore, and one that swims is sent out past it (and kept short of a river's far bank).
 * Null when it can't be anywhere that way, like a swimmer with no water, or the shore is too close.
 */
private fun placedFor(c: SceneCreature, waterline: Waterline?): SceneCreature? {
    val swims = c.motion == CreatureMotion.SWIMS
    if (waterline == null) return c.takeUnless { swims }
    val toward = cos(Math.toRadians(c.bearing - waterline.bearing)).toFloat()
    if (waterline.wet(c.distance * toward) == swims) return c
    // Facing away from the water, there's no water that way for a swimmer.
    if (toward < 0.2f) return null
    val distance = if (swims) {
        val out = (waterline.near + 3f) / toward
        waterline.far?.let { minOf(out, (it - 1.5f) / toward) } ?: out
    } else {
        (waterline.near - 2f) / toward
    }
    if (distance < MIN_WILDLIFE_METERS ||
        (swims && waterline.far != null && distance * toward <= waterline.near)
    ) {
        return null
    }
    return SceneCreature(
        frames = c.frames,
        motion = c.motion,
        heightMeters = c.heightMeters,
        bearing = c.bearing,
        distance = distance,
        visibility = c.visibility,
        movingRight = c.movingRight,
        stride = c.stride,
        fill = c.fill,
        footprint = c.footprint,
    )
}

/**
 * Where something on land can really be, given the water: where it'd be in it, it's brought in to
 * stand back from the near shore, and moved along the shore if that would bring it too close to the
 * player. When there's no shore between it and the player, it's left where it is.
 */
private fun ashore(c: SceneCreature, waterline: Waterline?): SceneCreature =
    ashore(c.bearing, c.distance, waterline)?.let { (bearing, distance) -> c.movedTo(distance, bearing) } ?: c

/** The same for a spot [distance] metres off at [bearing]: where it's moved to, or null if it stays where it is. */
private fun ashore(bearing: Double, distance: Float, waterline: Waterline?): Pair<Double, Float>? {
    if (waterline == null) return null
    val angle = Math.toRadians(turnDegrees(waterline.bearing, bearing))
    val along = distance * cos(angle).toFloat()
    if (!waterline.wet(along)) return null
    val inshore = waterline.near - SHORE_GAP
    if (inshore <= 0f) return null
    var across = distance * sin(angle).toFloat()
    val least = sqrt((MIN_STANDING_METERS * MIN_STANDING_METERS - inshore * inshore).coerceAtLeast(0f))
    if (abs(across) < least) across = if (across < 0f) -least else least
    return waterline.bearing + Math.toDegrees(atan2(across, inshore).toDouble()) to hypot(across, inshore)
}

/**
 * Where a swimmer can really be, given the water: where it'd be on land, it's sent on out the same
 * way past the near shore (and kept short of a river's far bank). With no water that way, it's left
 * where it is.
 */
private fun afloat(c: SceneCreature, waterline: Waterline?): SceneCreature {
    if (waterline == null) return c
    val toward = cos(Math.toRadians(c.bearing - waterline.bearing)).toFloat()
    if (waterline.wet(c.distance * toward) || toward < 0.2f) return c
    val out = (waterline.near + SHORE_GAP * 2) / toward
    return c.movedTo(waterline.far?.let { minOf(out, (it - SHORE_GAP) / toward) } ?: out, c.bearing)
}

/** The same, [distance] metres off at [bearing] instead. */
private fun SceneCreature.movedTo(distance: Float, bearing: Double) = SceneCreature(
    frames = frames,
    motion = motion,
    heightMeters = heightMeters,
    bearing = bearing,
    distance = distance,
    visibility = visibility,
    movingRight = movingRight,
    stride = stride,
    fill = fill,
    footprint = footprint,
    glow = glow,
    eyeHeight = eyeHeight,
    onLand = onLand,
    pointer = pointer,
    footing = footing,
)

/** How far back from the water's edge someone brought ashore stands, and how close they come at most, in metres. */
private const val SHORE_GAP = 1.5f
private const val MIN_STANDING_METERS = 3.5f

/** An animal going by is never nearer than this, so it doesn't brush past the player. */
private const val MIN_WILDLIFE_METERS = 6f

/** The box the creature fills on screen, as [drawCreature] places it, or null when it's off screen. */
private fun creatureBounds(view: View, c: SceneCreature): Rect? {
    if (c.visibility <= 0.01f) return null
    val x = view.x(c.bearing, NEAR_PARALLAX)
    val height = view.focal * c.heightMeters / c.distance
    val side = height / c.fill
    if (!view.visible(x, side * 0.4f)) return null
    val ground = view.horizon + view.focal * view.eye / c.distance
    val lift = if (c.motion == CreatureMotion.FLIES) view.focal * 1.6f / c.distance else 0f
    val feet = ground - lift
    return Rect(x - side * 0.4f, feet - height, x + side * 0.4f, feet)
}

/** Which of [count] frames, spread evenly over one stride, to show at [gait] radians into it. */
private fun frameAt(gait: Float, count: Int): Int {
    val cycle = (gait / (2 * PI.toFloat())).let { it - floor(it) }
    return (cycle * count).toInt().coerceIn(0, count - 1)
}

/** Thin enough that the steps between neighbouring strips don't show. */
private const val BEND_STRIPS = 24

/**
 * Draws one creature's art bent into motion, or just as it is when [motion] is null because the
 * art is already a frame of its own animation. A single silhouette has no separate limbs, so it's
 * cut into thin strips, each shifted a little:
 *  - walkers in rows, so the legs swing with each step, the body counter-sways and the head nods
 *  - fliers in columns, so the outer wings rise and fall about a steady body
 *  - swimmers in columns, so a wave rolls along the body and its humps rise and fall
 * The shifts change smoothly from strip to strip, so the silhouette bends rather than breaks.
 */
private fun DrawScope.drawBending(
    art: Painter,
    side: Float,
    alpha: Float,
    filter: ColorFilter?,
    motion: CreatureMotion?,
    gait: Float,
) {
    if (alpha <= 0.01f) return
    val box = Size(side, side)
    if (motion == null) {
        with(art) { draw(box, alpha, filter) }
        return
    }
    val step = side / BEND_STRIPS
    for (i in 0 until BEND_STRIPS) {
        // Where this strip falls across the art, from 0 to 1.
        val f = (i + 0.5f) / BEND_STRIPS
        var dx = 0f
        var dy = 0f
        when (motion) {
            CreatureMotion.WALKS -> {
                val legs = ((f - 0.55f) / 0.45f).coerceAtLeast(0f).let { it * sqrt(it) }
                val head = ((0.3f - f) / 0.3f).coerceAtLeast(0f)
                dx = side * (sin(gait) * (0.08f * legs - 0.012f) + sin(gait + 0.6f) * 0.012f * head)
            }
            CreatureMotion.FLIES -> {
                val out = (f - 0.5f) * 2
                dy = -sin(gait) * side * 0.14f * out * out
            }
            CreatureMotion.SWIMS -> dy = sin(gait - f * 7.5f) * side * 0.035f
            CreatureMotion.STANDS -> Unit
        }
        val from = i * step
        val to = from + step
        if (motion == CreatureMotion.WALKS) {
            clipRect(left = -side, top = from, right = side * 2, bottom = to) {
                translate(dx, dy) { with(art) { draw(box, alpha, filter) } }
            }
        } else {
            clipRect(left = from, top = -side, right = to, bottom = side * 2) {
                translate(dx, dy) { with(art) { draw(box, alpha, filter) } }
            }
        }
    }
}

/** A faint chevron at the edge of the screen pointing the way the creature went. */
private fun DrawScope.drawCreatureArrow(view: View, right: Boolean, visibility: Float, t: Float) {
    val dir = if (right) 1f else -1f
    val x = if (right) view.width - 24.dp.toPx() else 24.dp.toPx()
    val y = view.horizon - 30.dp.toPx()
    val nudge = sin(t * 4f) * 3.dp.toPx() * dir
    val arrow = Path().apply {
        moveTo(x + nudge - dir * 8.dp.toPx(), y - 13.dp.toPx())
        lineTo(x + nudge + dir * 6.dp.toPx(), y)
        lineTo(x + nudge - dir * 8.dp.toPx(), y + 13.dp.toPx())
    }
    drawPath(
        arrow,
        Color.White.copy(alpha = 0.55f * visibility),
        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/**
 * Trees and rocks standing between the player and the creature thin out, so it shows through them
 * like a shape glimpsed between branches instead of vanishing for half the encounter.
 */
private fun seeThrough(view: View, creature: SceneCreature?, seen: Seen): Float {
    if (creature == null || seen.r >= creature.distance || seen.thing.kind !in SEE_THROUGH) return 1f
    val creatureX = view.x(creature.bearing, NEAR_PARALLAX)
    val creatureHalf = view.focal * creature.heightMeters / creature.distance / creature.fill / 2
    val reach = seen.s * if (seen.thing.kind == Kind.TRUNK) 0.12f else 0.3f
    // Eases in as the creature moves behind it rather than snapping, and only while it can be seen.
    val overlap = ((creatureHalf + reach - abs(seen.x - creatureX)) / (creatureHalf + reach * 0.5f)).coerceIn(0f, 1f)
    return 1f - 0.65f * overlap * creature.visibility
}

private val SEE_THROUGH = setOf(
    Kind.CABIN,
    Kind.HOUSE,
    Kind.TRUCK,
    Kind.FALLEN_TREE,
    Kind.CAIRN,
    Kind.PINE,
    Kind.SCRUB_PINE,
    Kind.TRUNK,
    Kind.ROCK,
    Kind.REEDS,
    Kind.BROADLEAF,
    Kind.LIVE_OAK,
    Kind.PALM,
    Kind.JUNIPER,
)

/** Things tall enough that the player seems to pass between them rather than into them. */
private val TALL_THINGS = setOf(Kind.PINE, Kind.BROADLEAF, Kind.LIVE_OAK, Kind.PALM, Kind.WATER_TOWER)

/** Rails from a fence post back to the posts either side of it that are further away. */
private fun DrawScope.drawRails(
    view: View,
    world: World,
    walker: Offset,
    waterline: Waterline?,
    post: Thing,
    here: Seen,
    nearness: Float,
    fade: Float,
    palette: Palette,
) {
    val tone = lerp(
        lerp(palette.mid, palette.near, nearness),
        lerp(palette.skyBottom, palette.far, 0.45f),
        (1 - nearness) * (1 - nearness) * 0.75f,
    )
    val wood = postWood(tone).faded(fade)
    val ink = palette.ink.copy(alpha = (0.15f + 0.55f * nearness) * fade)
    val width = if (nearness < 0.15f) 0f else view.ink * (0.35f + 0.65f * nearness)
    for (step in listOf(-FENCE_SPACING, FENCE_SPACING)) {
        val north = post.north + step
        // The fence stops at the water, with no rails out to a post that isn't there.
        if (waterline?.wet(world.wrapped(north - walker.y)) == true) continue
        val turn = waterline?.bearing ?: 0.0
        val (nx, nBase, ns) = look(view, world, walker, turn, post.east, north, post.height) ?: continue
        val r = hypot(world.wrapped(post.east - walker.x), world.wrapped(north - walker.y))
        if (r <= here.r) continue
        for (f in listOf(0.35f, 0.75f)) {
            inkedLine(
                Offset(here.x, here.base - here.s * f),
                Offset(nx, nBase - ns * f),
                wood,
                ink,
                here.s * 0.05f,
                width / 2,
            )
        }
    }
}

private val IN_WATER = setOf(Kind.REEDS, Kind.ROCK, Kind.EYES)

/**
 * Whether a thing [along] metres the way out across the water has a place there. Reeds grow only
 * along the water's edge, on either side of it. Out in the water, only the few things at home there
 * stand, and only in the shallows.
 */
private fun belongs(kind: Kind, along: Float, waterline: Waterline): Boolean = when {
    kind == Kind.REEDS -> waterline.fromEdge(along) < REED_REACH
    waterline.wet(along) -> kind in IN_WATER && waterline.fromEdge(along) < SHALLOWS
    else -> true
}

/**
 * Draws something standing in the water: its foot sunk below the surface, so it doesn't sit on top
 * of it, with rings of ripples spreading round where it comes up.
 */
private inline fun DrawScope.drawWading(
    view: View,
    seen: Seen,
    fade: Float,
    palette: Palette,
    t: Float,
    draw: DrawScope.() -> Unit,
) {
    val sunk = view.focal * 0.15f / seen.r
    clipRect(left = -size.width, top = -size.height, right = size.width * 2, bottom = seen.base) {
        translate(0f, sunk) { draw() }
    }
    val reach = view.focal * 0.45f / seen.r
    repeat(2) { k ->
        val grow = (t * 0.3f + k / 2f + noise(seen.thing.seed, 21)) % 1f
        val w = reach * (0.6f + 0.6f * grow)
        drawOval(
            palette.moon.copy(alpha = 0.3f * fade * (1 - grow)),
            Offset(seen.x - w, seen.base - w * 0.1f),
            Size(w * 2, w * 0.2f),
            style = Stroke(1.dp.toPx()),
        )
    }
}

private val GROUNDED = setOf(
    Kind.CABIN,
    Kind.HOUSE,
    Kind.TRUCK,
    Kind.FALLEN_TREE,
    Kind.CAIRN,
    Kind.PINE,
    Kind.SCRUB_PINE,
    Kind.TRUNK,
    Kind.ROCK,
    Kind.BROADLEAF,
    Kind.LIVE_OAK,
    Kind.PALM,
    Kind.JUNIPER,
)

/** A soft bank of mist lying along the foot of a band, thicker the further off it is. */
private fun DrawScope.drawMist(view: View, layer: Layer, palette: Palette) =
    drawMistAt(view, view.groundY(layer.baseDepth), layer.nearness, palette)

private fun DrawScope.drawMistAt(view: View, y: Float, nearness: Float, palette: Palette) {
    val rise = view.height * (0.04f + 0.08f * nearness)
    val fog = lerp(palette.skyBottom, palette.far, 0.45f).copy(alpha = 0.22f + 0.18f * (1 - nearness))
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, fog, fog.copy(alpha = fog.alpha * 0.5f)),
            y - rise,
            y + rise * 0.3f,
        ),
        Offset(0f, y - rise),
        Size(view.width, rise * 1.3f),
    )
}

private fun DrawScope.drawPine(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val lean = (noise(seed, 1) - 0.5f) * 0.1f * s
    // A square-cut trunk, so the tree stands on the ground instead of hanging off a peg.
    drawLine(lerp(fill, Color.Black, 0.3f), Offset(x, base), Offset(x, base - s * 0.12f), s * 0.05f, StrokeCap.Butt)
    // Six ragged tiers whose tips droop, narrowing to a thin leader at the top: up the left side
    // from the bottom tier, over the tip, and back down the right.
    val tiers = 6
    val droop = s * 0.025f
    fun y(i: Int) = base - s * (0.08f + 0.14f * i)
    fun half(i: Int) = s * (0.27f - 0.038f * i) * (0.85f + noise(seed, i + 2) * 0.3f)
    fun middle(i: Int) = x + lean * i / tiers
    val path = fresh(ScratchPaths.shape).apply {
        for (i in 0 until tiers) {
            val half = half(i)
            if (i == 0) moveTo(middle(i) - half, y(i) + droop) else lineTo(middle(i) - half, y(i) + droop)
            lineTo(middle(i) - half * 0.35f, y(i) - s * 0.07f)
        }
        lineTo(x + lean, base - s)
        for (i in tiers - 1 downTo 0) {
            val half = half(i)
            lineTo(middle(i) + half * 0.35f, y(i) - s * 0.07f)
            lineTo(middle(i) + half * (0.9f + noise(seed, i + 9) * 0.2f), y(i) + droop)
        }
        close()
    }
    shaded(path, fill, light, x + lean * 0.5f, ink, width)
}

private fun DrawScope.drawScrubPine(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val lean = (noise(seed, 1) - 0.5f) * 0.3f * s
    inkedLine(
        Offset(x, base),
        Offset(x + lean * 0.5f, base - s * 0.45f),
        lerp(fill, Color.Black, 0.25f),
        ink,
        s * 0.07f,
        width / 2,
    )
    // Pitch pines grow in ragged clumps rather than neat cones.
    repeat(3) { i ->
        val cx = x + lean * (0.4f + i * 0.3f) + (noise(seed, i + 5) - 0.5f) * s * 0.3f
        val cy = base - s * (0.45f + i * 0.2f)
        val r = s * (0.28f - i * 0.05f)
        val points = (0 until 9).map { k ->
            val angle = k * 2 * PI.toFloat() / 9
            val wobble = 0.75f + noise(seed * 7 + i, k) * 0.45f
            Offset(cx + cos(angle) * r * wobble, cy + sin(angle) * r * 0.6f * wobble)
        }
        shaded(blob(points), fill, light, cx, ink, width)
    }
}

private fun DrawScope.drawTrunk(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
    palette: Palette,
    t: Float,
) {
    val w = s * 0.12f
    val lean = (noise(seed, 1) - 0.5f) * s * 0.12f
    // An old-growth fir: a bare trunk for half its height, then a narrow crown. It's [TRUNK_TALL]
    // times its scattered height, so near ones run up out of view and far ones end in their crowns.
    val tall = s * TRUNK_TALL
    val crownBase = base - tall * (0.48f + noise(seed, 11) * 0.12f)
    val top = base - tall
    val path = fresh(ScratchPaths.shape).apply {
        moveTo(x - w * 0.9f, base + w * 0.2f)
        quadraticTo(x - w * 0.55f, base - w * 0.4f, x - w * 0.5f, base - w)
        quadraticTo(x - w * 0.4f + lean * 0.5f, (base + crownBase) / 2, x - w * 0.22f + lean, crownBase)
        lineTo(x + lean, top)
        lineTo(x + w * 0.22f + lean, crownBase)
        quadraticTo(x + w * 0.45f + lean * 0.5f, (base + crownBase) / 2, x + w * 0.5f, base - w)
        quadraticTo(x + w * 0.55f, base - w * 0.4f, x + w * 0.9f, base + w * 0.2f)
        close()
    }
    // Rounded like a real trunk: lit on the moon's side, falling away into shadow on the other.
    val lit = lerp(fill, palette.moon, 0.12f)
    val dark = lerp(fill, Color.Black, 0.45f)
    val tones = if (light.fromRight) listOf(dark, fill, lit, fill) else listOf(fill, lit, fill, dark)
    drawPath(path, Brush.horizontalGradient(tones, x - w, x + w + lean))
    drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Bark grooves.
    repeat(3) { i ->
        val gx = x + (i - 1) * w * 0.25f + lean * 0.4f
        val y0 = base - s * (0.15f + noise(seed, i + 3) * 0.2f)
        drawLine(
            ink.copy(alpha = 0.35f),
            Offset(gx, y0),
            Offset(gx + lean * 0.1f, y0 - s * 0.25f),
            width * 0.5f,
            StrokeCap.Round,
        )
    }
    // Dead lower branches, snapped off short, where the crown once reached before the shade killed them.
    repeat(3) { i ->
        if (noise(seed, i + 20) < 0.35f) return@repeat
        val along = 0.4f + 0.18f * i + noise(seed, i + 23) * 0.08f
        val y = base - (base - crownBase) * along
        val side = if (noise(seed, i + 26) < 0.5f) -1f else 1f
        val from = Offset(x + lean * along + side * w * 0.3f, y)
        val reach = w * (0.9f + noise(seed, i + 29) * 0.8f)
        drawLine(
            ink.copy(alpha = 0.6f),
            from,
            from + Offset(side * reach, reach * 0.35f),
            width * 0.9f,
            StrokeCap.Round,
        )
    }
    // The crown: ragged tiers of drooping boughs, short at the top, widest near the bottom.
    drawFirCrown(x + lean, crownBase, top, w, seed, fill, light, ink, width)
    // Some trunks have a knot hole, and some knot holes have something in them.
    if (noise(seed, 9) > 0.45f) {
        val hole = Offset(x + lean * 0.3f, base - s * 0.42f)
        drawOval(palette.ink, hole - Offset(w * 0.18f, w * 0.26f), Size(w * 0.36f, w * 0.52f))
        if (noise(seed, 10) > 0.4f) drawEyes(hole.x, hole.y, w * 0.5f, seed, palette, t)
    }
}

/** In light detail (see [SceneDetail]), only things at least this near, from 0 to 1, get an outline. */
private const val LIGHT_OUTLINE_NEARNESS = 0.45f

/** In light detail, no ferns are drawn further off than this, in metres. */
private const val LIGHT_FERN_METERS = 20f

/** How many times its scattered height an old-growth trunk stands, from the ground to its tip. */
private const val TRUNK_TALL = 4.2f

/**
 * An old fir's narrow crown from [bottom] up to its tip at [top], above a trunk [w] wide at the
 * base: uneven tiers of drooping boughs, gappy as old crowns are, so it doesn't read as a cone.
 */
private fun DrawScope.drawFirCrown(
    x: Float,
    bottom: Float,
    top: Float,
    w: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val height = bottom - top
    val tiers = 8
    val droop = height * 0.03f
    fun y(i: Int) = bottom - height * (i / tiers.toFloat())

    // Widest a little above the bottom, and ragged: some boughs much shorter than the rest.
    fun half(i: Int): Float {
        val u = i / tiers.toFloat()
        return w * 3.4f * (1f - u) * (0.75f + 0.25f * (1f - abs(u - 0.2f) * 2f).coerceAtLeast(0f))
    }
    // Up the left side from the bottom tier, over the tip, and back down the right.
    val path = fresh(ScratchPaths.crown).apply {
        for (i in 0 until tiers) {
            val half = half(i)
            val tip = x - half * (0.6f + noise(seed, i + 40) * 0.5f)
            if (i == 0) moveTo(tip, y(i) + droop) else lineTo(tip, y(i) + droop)
            lineTo(x - half * 0.3f, y(i) - height * 0.06f)
        }
        lineTo(x, top)
        for (i in tiers - 1 downTo 0) {
            val half = half(i)
            lineTo(x + half * 0.3f, y(i) - height * 0.06f)
            lineTo(x + half * (0.6f + noise(seed, i + 50) * 0.5f), y(i) + droop)
        }
        close()
    }
    shaded(path, fill, light, x, ink, width)
}

/** A lumpy outline round [centre], [rx] by [ry], for crowns and bushes. */
private fun lumpy(centre: Offset, rx: Float, ry: Float, seed: Int, lumps: Int = 11, flatBottom: Boolean = false): Path =
    blob(
        (0 until lumps).map { k ->
            val angle = k * 2 * PI.toFloat() / lumps
            val wobble = 0.8f + noise(seed, k + 30) * 0.35f
            val y = sin(angle) * ry * wobble
            Offset(centre.x + cos(angle) * rx * wobble, centre.y + if (flatBottom && y > 0) y * 0.45f else y)
        },
    )

/** A hardwood: a straight trunk under a big, rounded, lumpy crown. */
private fun DrawScope.drawBroadleaf(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val lean = (noise(seed, 1) - 0.5f) * 0.08f * s
    inkedLine(
        Offset(x, base),
        Offset(x + lean, base - s * 0.5f),
        lerp(fill, Color.Black, 0.3f),
        ink,
        s * 0.06f,
        width / 2,
    )
    val crown = Offset(x + lean, base - s * 0.66f)
    val rx = s * (0.3f + 0.08f * noise(seed, 2))
    shaded(lumpy(crown, rx, s * 0.32f, seed), fill, light, crown.x, ink, width)
    // A second, smaller mass of leaves on one side breaks up the outline.
    val side = if (noise(seed, 3) > 0.5f) 1f else -1f
    shaded(
        lumpy(crown + Offset(side * rx * 0.55f, s * 0.08f), rx * 0.5f, s * 0.18f, seed + 1, 9),
        fill,
        light,
        crown.x + side * rx * 0.55f,
        ink,
        width,
    )
}

/**
 * A live oak: a short, massive trunk that splits low into heavy limbs sprawling out sideways, a
 * broad dome of separate, rough leaf masses with sky between them, and Spanish moss hanging in
 * ragged curtains from underneath.
 */
private fun DrawScope.drawLiveOak(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
    palette: Palette,
) {
    val bark = lerp(fill, Color(0xFF3A3028), 0.45f)
    val fork = Offset(x, base - s * 0.26f)
    // The trunk flares at the foot and is nearly as thick as it is tall.
    val trunk = Path().apply {
        moveTo(x - s * 0.13f, base)
        quadraticTo(x - s * 0.07f, base - s * 0.06f, x - s * 0.065f, fork.y)
        lineTo(x + s * 0.065f, fork.y)
        quadraticTo(x + s * 0.07f, base - s * 0.06f, x + s * 0.14f, base)
        close()
    }
    inked(trunk, bark, ink, width)
    // Leaf masses spread wide and low at the ends, higher over the middle.
    val masses = 7
    val centres = (0 until masses).map { k ->
        val t = k / (masses - 1f) * 2 - 1
        Offset(
            x + t * s * 0.68f + (noise(seed, k + 60) - 0.5f) * s * 0.08f,
            base - s * (0.5f + 0.24f * (1 - t * t)) - noise(seed, k + 70) * s * 0.06f,
        )
    }
    // Heavy limbs from the fork out to the masses, bending up and then out.
    for ((k, c) in centres.withIndex()) {
        if (k % 2 == 1 && k != masses / 2) continue
        val limb = Path().apply {
            moveTo(fork.x, fork.y + s * 0.02f)
            quadraticTo((fork.x + c.x) / 2, fork.y - s * 0.02f - abs(c.x - x) * 0.15f, c.x, c.y + s * 0.06f)
        }
        drawPath(limb, ink, style = Stroke(s * 0.045f + width, cap = StrokeCap.Round))
        drawPath(limb, bark, style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    }
    for ((k, c) in centres.withIndex()) {
        val rx = s * (0.19f + 0.06f * noise(seed, k + 80))
        val ry = s * (0.13f + 0.04f * noise(seed, k + 90))
        val lumps = 13
        val outline = blob(
            (0 until lumps).map { i ->
                val angle = i * 2 * PI.toFloat() / lumps
                val wobble = 0.7f + noise(seed * 3 + k, i) * 0.55f
                Offset(c.x + cos(angle) * rx * wobble, c.y + sin(angle) * ry * wobble)
            },
        )
        shaded(outline, fill, light, c.x, ink, width)
    }
    // Spanish moss: loose clumps of thin, wavy strands in the shade under each mass. Each clump hangs
    // from one spot, its strands of different lengths fading out at the ends.
    val moss = lerp(fill, Color(0xFF9AA08E), 0.4f)
    for ((k, c) in centres.withIndex()) {
        repeat(3) { clump ->
            val hang = Offset(
                c.x + (clump - 1f) * s * 0.11f + (noise(seed + clump, k * 3) - 0.5f) * s * 0.05f,
                c.y + s * (0.06f + 0.05f * noise(seed, k * 17 + clump)),
            )
            val clumpLength = s * (0.1f + 0.18f * noise(seed + clump * 13, k * 11))
            repeat(6) { strand ->
                val length = clumpLength * (0.55f + 0.45f * noise(seed + strand, k * 7 + clump))
                val spread = (strand - 2.5f) * s * 0.009f
                val steps = 6
                for (step in 0 until steps) {
                    val f0 = step / steps.toFloat()
                    val f1 = (step + 1) / steps.toFloat()
                    // Strands fan out a little as they hang, and wave.
                    val at = { f: Float ->
                        Offset(
                            hang.x + spread * (0.4f + f) + sin(f * 6f + strand * 1.9f + k) * s * 0.008f * f,
                            hang.y + length * f,
                        )
                    }
                    drawLine(
                        moss.copy(alpha = fill.alpha * 0.7f * (1f - f0 * 0.8f)),
                        at(f0),
                        at(f1),
                        s * 0.0065f,
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/** A coconut palm: a thin, curving trunk and a burst of drooping fronds at the top. */
private fun DrawScope.drawPalm(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val lean = (noise(seed, 1) - 0.5f) * 0.5f * s
    val top = Offset(x + lean, base - s)
    val trunk = Path().apply {
        moveTo(x, base)
        quadraticTo(x + lean * 0.1f, base - s * 0.6f, top.x, top.y)
    }
    drawPath(trunk, ink, style = Stroke(s * 0.045f + width, cap = StrokeCap.Round))
    drawPath(trunk, lerp(fill, Color(0xFF6A5A44), 0.35f), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    repeat(7) { i ->
        val angle = (-150f + i * 50f + (noise(seed, i + 2) - 0.5f) * 20f) * PI.toFloat() / 180f
        val reach = s * (0.32f + 0.08f * noise(seed, i + 9))
        val tip = Offset(top.x + cos(angle) * reach, top.y + abs(sin(angle)) * reach * 0.2f + reach * 0.35f)
        val bend = Offset(top.x + cos(angle) * reach * 0.55f, top.y - reach * 0.18f)
        val frond = Path().apply {
            moveTo(top.x, top.y)
            quadraticTo(bend.x, bend.y - s * 0.03f, tip.x, tip.y)
            quadraticTo(bend.x, bend.y + s * 0.03f, top.x, top.y + s * 0.02f)
            close()
        }
        shaded(frond, fill, light, top.x, ink, width)
    }
}

/** A juniper: short and gnarled, wider than it is tall, its foliage in dense, uneven masses. */
private fun DrawScope.drawJuniper(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val lean = (noise(seed, 1) - 0.5f) * 0.4f * s
    inkedLine(
        Offset(x, base),
        Offset(x + lean * 0.4f, base - s * 0.35f),
        lerp(fill, Color(0xFF5A4636), 0.4f),
        ink,
        s * 0.09f,
        width / 2,
    )
    repeat(2) { i ->
        val c = Offset(x + lean * (0.3f + 0.4f * i) + (i - 0.5f) * s * 0.25f, base - s * (0.5f + 0.18f * i))
        shaded(lumpy(c, s * (0.34f - 0.06f * i), s * (0.26f - 0.04f * i), seed + i, 10), fill, light, c.x, ink, width)
    }
}

/** A low, round, grey-green sagebrush. */
private fun DrawScope.drawSage(x: Float, base: Float, s: Float, seed: Int, fill: Color, ink: Color, width: Float) {
    inked(lumpy(Offset(x, base - s * 0.4f), s * 0.6f, s * 0.42f, seed, 10, flatBottom = true), fill, ink, width)
}

/** A palmetto: a fan of stiff, pointed leaves from the ground. */
private fun DrawScope.drawPalmetto(x: Float, base: Float, s: Float, seed: Int, fill: Color, ink: Color, width: Float) {
    repeat(7) { i ->
        val angle = (-75f + i * 25f + (noise(seed, i) - 0.5f) * 10f) * PI.toFloat() / 180f
        val stem = Offset(x + sin(angle) * s * 0.3f, base - cos(angle) * s * 0.4f)
        inkedLine(Offset(x, base), stem, fill, ink, s * 0.025f, width / 2)
        // Each leaf is a fan of narrow blades.
        val blades = Path().apply {
            moveTo(stem.x, stem.y)
            for (k in -2..2) {
                val b = angle + k * 0.16f
                lineTo(stem.x + sin(b) * s * 0.42f, stem.y - cos(b) * s * 0.36f)
                lineTo(stem.x + sin(b + 0.08f) * s * 0.15f, stem.y - cos(b + 0.08f) * s * 0.13f)
            }
            close()
        }
        inked(blades, fill, ink, width)
    }
}

private fun DrawScope.drawFern(x: Float, base: Float, s: Float, seed: Int, fill: Color, ink: Color, width: Float) {
    repeat(5) { i ->
        val angle = (-70f + i * 35f + (noise(seed, i) - 0.5f) * 20f) * PI.toFloat() / 180f
        val tip = Offset(x + sin(angle) * s * 0.7f, base - cos(angle) * s * 0.55f)
        val bend = Offset(x + sin(angle) * s * 0.25f, base - s * 0.6f)
        val path = fresh(ScratchPaths.frond).apply {
            moveTo(x, base)
            quadraticTo(bend.x, bend.y, tip.x, tip.y)
        }
        drawPath(path, ink, style = Stroke(s * 0.07f + width, cap = StrokeCap.Round))
        drawPath(path, fill, style = Stroke(s * 0.07f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawReeds(x: Float, base: Float, s: Float, seed: Int, fill: Color, ink: Color, width: Float) {
    repeat(6) { i ->
        val lean = (noise(seed, i) - 0.5f) * s * 0.35f
        val foot = Offset(x + (i - 2.5f) * s * 0.05f, base)
        val tip = Offset(foot.x + lean, base - s * (0.6f + noise(seed, i + 7) * 0.4f))
        inkedLine(foot, tip, fill, ink, s * 0.025f, width / 2)
        if (i % 2 == 0) {
            val head = Offset(foot.x + lean * 0.85f, tip.y + s * 0.12f)
            val cattail = Path().apply {
                addOval(
                    Rect(
                        head.x - s * 0.035f,
                        head.y - s * 0.09f,
                        head.x + s * 0.035f,
                        head.y + s * 0.09f,
                    ),
                )
            }
            inked(cattail, Color(0xFF4A3426), ink, width / 2)
        }
    }
}

private fun DrawScope.drawRock(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    val points = (0 until 8).map { k ->
        val angle = PI.toFloat() + k * PI.toFloat() / 7
        val wobble = 0.75f + noise(seed, k) * 0.4f
        Offset(x + cos(angle) * s * 0.55f * wobble, base + sin(angle) * s * 0.6f * wobble)
    }
    val outline = points + Offset(x + s * 0.5f, base) + Offset(x - s * 0.5f, base)
    shaded(blob(outline), fill, light, x + s * 0.1f, ink, width)
    drawLine(
        Color.White.copy(alpha = 0.18f),
        Offset(x - s * 0.25f, base - s * 0.35f),
        Offset(
            x + s * 0.05f,
            base - s * 0.45f,
        ),
        width,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawGrass(x: Float, base: Float, s: Float, seed: Int, fill: Color, ink: Color, width: Float) {
    val path = Path().apply {
        moveTo(x - s * 0.3f, base)
        repeat(5) { i ->
            val bx = x - s * 0.3f + i * s * 0.15f
            val lean = (noise(seed, i) - 0.5f) * s * 0.4f
            lineTo(bx + lean, base - s * (0.6f + noise(seed, i + 5) * 0.4f))
            lineTo(bx + s * 0.15f, base)
        }
        close()
    }
    inked(path, fill, ink, width)
}

private fun DrawScope.drawWindmill(x: Float, base: Float, s: Float, fill: Color, ink: Color, width: Float, t: Float) {
    val hub = Offset(x, base - s * 0.85f)
    for (side in listOf(-1f, 1f)) {
        inkedLine(Offset(x + side * s * 0.14f, base), hub, fill, ink, s * 0.025f, width / 2)
    }
    repeat(3) { i ->
        val y = base - s * (0.2f + i * 0.2f)
        val half = s * 0.14f * (1 - (base - y) / (s * 0.85f))
        drawLine(ink, Offset(x - half, y), Offset(x + half, y), width)
    }
    // The wheel turns on a breeze nobody else can feel.
    val spin = t * 0.5f
    repeat(10) { i ->
        val angle = spin + i * 2 * PI.toFloat() / 10
        val tip = hub + Offset(cos(angle) * s * 0.2f, sin(angle) * s * 0.2f)
        inkedLine(hub, tip, fill, ink, s * 0.03f, width / 2)
    }
    drawCircle(ink, s * 0.035f, hub)
    val vane = Path().apply {
        moveTo(hub.x, hub.y)
        lineTo(hub.x + s * 0.32f, hub.y - s * 0.04f)
        lineTo(hub.x + s * 0.32f, hub.y + s * 0.08f)
        close()
    }
    inked(vane, fill, ink, width / 2)
}

private fun DrawScope.drawBridge(x: Float, base: Float, s: Float, fill: Color, ink: Color, width: Float) {
    val span = s * 3
    val deck = base - s * 0.3f
    val left = x - span / 2
    // Stone piers down into the river.
    for (f in listOf(0.05f, 0.5f, 0.95f)) {
        inkedLine(
            Offset(left + span * f, deck),
            Offset(left + span * f, base + s * 0.12f),
            fill,
            ink,
            s * 0.1f,
            width / 2,
        )
    }
    inkedLine(Offset(left, deck), Offset(left + span, deck), fill, ink, s * 0.06f, width / 2)
    // Two humped steel trusses.
    for (half in 0..1) {
        val from = left + span * half / 2
        val panels = 6
        val tops = (0..panels).map { k ->
            val f = k / panels.toFloat()
            Offset(from + span / 2 * f, deck - s * 0.5f * sin(f * PI.toFloat()))
        }
        tops.zipWithNext().forEachIndexed { k, (a, b) ->
            drawLine(ink, a, b, width)
            drawLine(ink, Offset(b.x, deck), b, width * 0.6f)
            drawLine(
                ink,
                if (k % 2 ==
                    0
                ) {
                    Offset(a.x, deck)
                } else {
                    a
                },
                if (k % 2 == 0) b else Offset(b.x, deck),
                width * 0.5f,
            )
        }
    }
}

private fun DrawScope.drawWaterTower(x: Float, base: Float, s: Float, fill: Color, ink: Color, width: Float) {
    val tankBottom = base - s * 0.6f
    for (f in listOf(-0.22f, -0.07f, 0.07f, 0.22f)) {
        inkedLine(Offset(x + f * s * 1.3f, base), Offset(x + f * s, tankBottom), fill, ink, s * 0.02f, width / 2)
    }
    val tank = Path().apply {
        moveTo(x - s * 0.26f, tankBottom)
        lineTo(x - s * 0.26f, tankBottom - s * 0.22f)
        lineTo(x, tankBottom - s * 0.38f)
        lineTo(x + s * 0.26f, tankBottom - s * 0.22f)
        lineTo(x + s * 0.26f, tankBottom)
        close()
    }
    inked(tank, lerp(fill, Color.White, 0.08f), ink, width)
    drawLine(
        ink,
        Offset(x - s * 0.26f, tankBottom - s * 0.11f),
        Offset(x + s * 0.26f, tankBottom - s * 0.11f),
        width * 0.6f,
    )
}

/**
 * The bog pools, lying in the ground. Each point round a pool's edge is placed on the screen just as
 * the ground there is, so a pool keeps its true shape and size from any distance and grows as the
 * player walks up to it, as a lake's shore does, rather than fading. The water lies a little below
 * the ground, so the far bank shows above it and the near bank hides its near edge: that, not an
 * outline, is what sets it down into the ground. It holds the sky and a wobbling streak of moonlight.
 */
private fun DrawScope.drawPools(view: View, layout: Layout, walker: Offset, turn: Double, palette: Palette, t: Float) {
    if (layout.pools.isEmpty()) return
    val world = layout.world
    val half = world.size / 2
    val fog = lerp(palette.skyBottom, palette.far, 0.45f)
    // Still water catches what light there is, so even at night it stands out pale against the ground.
    val skyside = lerp(lerp(palette.skyBottom, palette.water, 0.25f), palette.moon, 0.26f)
    val deep = lerp(lerp(palette.skyTop, palette.water, 0.5f), Color(0xFF241608), 0.35f)
    val bank = lerp(palette.ground, Color.Black, 0.3f)
    val moonX = view.x(layout.moonBearing, SKY_PARALLAX)
    val placed = layout.pools.map { pool ->
        Triple(pool, world.wrapped(pool.east - walker.x), world.wrapped(pool.north - walker.y))
    }.sortedByDescending { (_, dx, dy) -> hypot(dx, dy) }
    for ((pool, dx, dy) in placed) {
        val r = hypot(dx, dy)
        val bearing = Math.toDegrees(atan2(dx, dy).toDouble()) + turn
        val offset = turnDegrees(view.heading, bearing).toFloat()
        if (r > pool.reach + 1f && abs(offset) > view.fieldOfView / 2 + 90) continue
        // Eased in at the far edge of the patch, as the things standing on it are.
        val edge = ((1f - maxOf(abs(dx), abs(dy)) / half) / 0.15f).coerceIn(0f, 1f)
        if (edge <= 0.01f) continue
        val rim = poolOutline(view, pool, dx, dy, turn, view.eye) ?: continue
        val water = poolOutline(view, pool, dx, dy, turn, view.eye + POOL_DEPTH) ?: continue
        val bounds = rim.getBounds()
        if (bounds.right < 0 || bounds.left > view.width || bounds.top > view.height || bounds.height < 0.5f) continue
        val nearness = exp(-r / world.fog)
        val haze = (1 - nearness) * (1 - nearness) * 0.75f
        fun hazed(c: Color) = lerp(c, fog, haze).copy(alpha = edge)

        drawPath(rim, hazed(bank))
        clipPath(rim) {
            clipPath(water) {
                drawRect(
                    Brush.verticalGradient(listOf(hazed(skyside), hazed(deep)), view.horizon, view.height),
                    Offset(bounds.left, bounds.top),
                    Size(bounds.width, bounds.height),
                )
                // Where the pool lies under the moon, its reflection wobbles across the water.
                var y = bounds.top + 2.dp.toPx()
                var k = 0
                // Wading, the pool's near edge projects far below the screen: stop at its bottom.
                val bottom = minOf(bounds.bottom, view.height)
                while (y < bottom) {
                    val reach = view.height * 0.04f * (0.5f + (y - view.horizon) / (view.height - view.horizon))
                    val sway = sin(t * 1.6f + k) * 5.dp.toPx()
                    drawLine(
                        palette.moon.copy(alpha = 0.45f * edge * (0.4f + 0.6f * nearness)),
                        Offset(moonX - reach + sway, y),
                        Offset(moonX + reach * 0.7f + sway, y),
                        1.5.dp.toPx(),
                        StrokeCap.Round,
                    )
                    y += 6.dp.toPx()
                    k++
                }
            }
        }
        drawPath(rim, palette.ink.copy(alpha = 0.2f * edge), style = Stroke(view.thinInk))
    }
}

/**
 * The edge of [pool], whose middle is [dx] and [dy] metres east and north of the player on a patch
 * turned [turn] degrees, as it shows on the screen from [eye] metres above it. Only the part in front
 * of the player is drawn, so it holds together however close they are, even standing in it, when the
 * water reaches the bottom of the screen. Null when none of it is in front of them.
 */
private fun poolOutline(view: View, pool: Pool, dx: Float, dy: Float, turn: Double, eye: Float): Path? {
    // Turned so the player looks along +y: x is how far to their right, y how far ahead.
    val facing = Math.toRadians(view.heading - turn)
    val sinF = sin(facing).toFloat()
    val cosF = cos(facing).toFloat()
    val ahead = ArrayList<Offset>(POOL_SAMPLES + 8)
    var last: Offset? = null
    fun keep(p: Offset) {
        // Straight lines on the ground curve on the screen, so long ones are drawn through points along them.
        last?.let { from ->
            val pieces = (hypot(p.x - from.x, p.y - from.y) / 0.4f).toInt().coerceIn(1, 40)
            for (k in 1 until pieces) ahead += from + (p - from) * (k / pieces.toFloat())
        }
        ahead += p
        last = p
    }
    val points = (0 until POOL_SAMPLES).map { i ->
        val angle = i * 2 * PI.toFloat() / POOL_SAMPLES
        val out = pool.radiusAt(angle)
        val east = dx + sin(angle) * out
        val north = dy + cos(angle) * out
        Offset(east * cosF - north * sinF, east * sinF + north * cosF)
    }
    // Cut off at a line just in front of the player's feet.
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        val aIn = a.y >= POOL_NEAREST
        val bIn = b.y >= POOL_NEAREST
        if (aIn) keep(a)
        if (aIn != bIn) keep(a + (b - a) * ((POOL_NEAREST - a.y) / (b.y - a.y)))
    }
    if (ahead.size < 3) return null
    // Joins back up to the first point through points along the way, as the rest do.
    keep(ahead.first())
    val path = Path()
    ahead.forEachIndexed { i, p ->
        val x = view.center + Math.toDegrees(atan2(p.x, p.y).toDouble()).toFloat() * view.pxPerDegree
        val y = view.horizon + view.focal * eye / hypot(p.x, p.y)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** A pair of glowing eyes that blink now and then, each pair on its own rhythm. */
private fun DrawScope.drawEyes(x: Float, y: Float, s: Float, seed: Int, palette: Palette, t: Float, fade: Float = 1f) {
    val period = 4f + noise(seed, 20) * 5f
    val phase = ((t + noise(seed, 21) * period) % period) / period
    // Shut briefly at the end of each cycle, and some pairs vanish for a while altogether.
    val open = when {
        phase > 0.96f -> 0.1f
        noise(seed + floor(t / period).toInt(), 22) < 0.3f -> 0f
        else -> 1f
    }
    if (open == 0f) return
    val gap = s * 0.32f
    val eye = Size(s * 0.22f, s * 0.14f * open)
    for (side in listOf(-1f, 1f)) {
        val c = Offset(x + side * gap / 2, y)
        drawCircle(
            Brush.radialGradient(
                listOf(palette.eyes.copy(alpha = 0.45f * palette.eyeGlow * fade), Color.Transparent),
                c,
                s * 0.4f,
            ),
            s * 0.4f,
            c,
        )
        drawOval(
            palette.eyes.copy(alpha = palette.eyeGlow.coerceAtLeast(0.35f) * fade),
            c - Offset(eye.width / 2, eye.height / 2),
            eye,
        )
        drawOval(
            palette.ink.faded(fade),
            c - Offset(eye.width * 0.08f, eye.height * 0.4f),
            Size(
                eye.width * 0.16f,
                eye.height * 0.8f,
            ),
        )
    }
}

// ---- The trail --------------------------------------------------------------------------------

/**
 * The creature's trail across the scene: which way it leads, roughly ([bearing], clockwise from
 * north), what its prints look like (its footprints clue's trait, [prints]), and how fresh it is,
 * from 0, old and crumbling, to 1, pressed in moments ago. [seed] keeps its windings the same.
 *
 * With [smudged] on, every print is the same soft smear and [prints] is ignored, so the trail
 * shows the way without giving away a footprints clue the player hasn't found.
 */
data class SceneTrail(
    val bearing: Double,
    val prints: String?,
    val freshness: Float,
    val seed: Long,
    val smudged: Boolean = false,
)

/** How far a trail is laid out ahead of the player at a time, in metres. */
private const val TRAIL_LENGTH = 70.0

/** Once the player is this close to the trail's last print, it's laid on again from where they are. */
private const val TRAIL_END_METERS = 12f

/** When the player is this far from every print, they've lost the trail, and pick it up again. */
private const val TRAIL_LOST_METERS = 9f

/** How far off the trail can be seen. */
private const val TRAIL_SIGHT_METERS = 30f

/**
 * Prints are drawn bigger than life, so they can be made out at a glance: this much near the
 * player, growing to [PRINT_SCALE_FAR] by [TRAIL_SIGHT_METERS], so the near ones don't overlap.
 */
private const val PRINT_SCALE_NEAR = 1.1f
private const val PRINT_SCALE_FAR = 2.6f

/** A smudged print, in metres: one size for every creature, so it can't be told by its size either. */
private val SMUDGE = Rect(-0.09f, -0.2f, 0.09f, 0.2f)

/** How much of a print the dark pit inside its lip takes up. */
private const val PRINT_PIT = 0.72f

/** Whether the player has followed [prints] to the end, or wandered away from them, so they need laying again. */
private fun trailLeftBehind(prints: List<TrailPrint>, walker: Offset, world: World): Boolean {
    if (prints.isEmpty()) return true
    fun away(p: TrailPrint) = hypot(
        world.wrapped(p.east.toFloat() - walker.x),
        world.wrapped(
            p.north.toFloat() - walker.y,
        ),
    )
    if (away(prints.last()) < TRAIL_END_METERS) return true
    return prints.none { away(it) < TRAIL_LOST_METERS }
}

/**
 * The trail's prints on the ground, in perspective from where the player stands, so they come
 * towards the player and pass underfoot as they follow it. Each is a dark pit with a faint pale lip
 * of pressed earth, just enough to pick out on dark ground. A fresh trail is crisp; an old one has
 * faded. None are drawn in the water.
 */
private fun DrawScope.drawTrail(
    view: View,
    world: World,
    walker: Offset,
    turn: Double,
    waterline: Waterline?,
    pools: List<Pool>,
    prints: List<TrailPrint>,
    trail: SceneTrail,
    palette: Palette,
    t: Float,
) {
    val shape = printShape(trail.prints)
    val lip = Color(0xFFD8CBA6)
    // Only the faintest shimmer, so a print catches the eye without shining.
    val pulse = 0.9f + 0.1f * sin(t * 2.2f)
    val fresh = 0.55f + 0.45f * trail.freshness.coerceIn(0f, 1f)
    // Far ones first, so near ones are drawn over them.
    val seen = prints.mapNotNull { p ->
        val dx = world.wrapped(p.east.toFloat() - walker.x)
        val dy = world.wrapped(p.north.toFloat() - walker.y)
        if (waterline != null && waterline.wet(dy)) return@mapNotNull null
        val east = p.east.toFloat()
        val north = p.north.toFloat()
        val inPool = pools.any { it.holds(world.wrapped(east - it.east), world.wrapped(north - it.north)) }
        if (inPool) return@mapNotNull null
        val r = hypot(dx, dy)
        if (r < NEAR_CLIP * 0.6f || r > TRAIL_SIGHT_METERS) return@mapNotNull null
        val toward = Math.toDegrees(atan2(dx, dy).toDouble()) + turn
        if (abs(turnDegrees(view.heading, toward)) > view.fieldOfView / 2 + 5) return@mapNotNull null
        Triple(p, r, toward)
    }.sortedByDescending { it.second }
    for ((p, r, toward) in seen) {
        val x = view.x(toward, NEAR_PARALLAX)
        val y = view.horizon + view.focal * view.eye / r
        val across = view.focal / r * (PRINT_SCALE_NEAR + (PRINT_SCALE_FAR - PRINT_SCALE_NEAR) * r / TRAIL_SIGHT_METERS)
        // Lying flat, a print is squashed the further off it is, but never to nothing.
        val along = across * (view.eye / r).coerceIn(0.28f, 1f)
        // Far prints fade into the dusk, and the very nearest as they pass underfoot.
        val distance =
            ((TRAIL_SIGHT_METERS - r) / 8f).coerceIn(0f, 1f) * ((r - NEAR_CLIP * 0.6f) / 0.8f).coerceIn(0f, 1f)
        val alpha = fresh * distance
        if (alpha <= 0.01f) continue
        val angle = turnDegrees(toward, p.bearing + turn).toFloat()
        withTransform({
            translate(x, y)
            scale(across, along, pivot = Offset.Zero)
            rotate(angle, pivot = Offset.Zero)
            if (p.left) scale(-1f, 1f, pivot = Offset.Zero)
        }) {
            if (trail.smudged) {
                // A soft smear, the same for every creature: something passed, but no shape is left.
                // The faint pale lip goes under it, so the smear reads as pressed into the earth.
                drawOval(lip.copy(alpha = 0.12f * pulse * alpha), topLeft = SMUDGE.topLeft, size = SMUDGE.size)
                drawOval(
                    Brush.radialGradient(
                        0f to palette.ink.copy(alpha = 0.7f * alpha),
                        0.6f to palette.ink.copy(alpha = 0.4f * alpha),
                        1f to Color.Transparent,
                        center = Offset.Zero,
                        radius = SMUDGE.height / 2,
                    ),
                    topLeft = SMUDGE.topLeft,
                    size = SMUDGE.size,
                )
            } else {
                // A faint lip of pressed earth, and the dark pit pressed in inside it.
                shape.pits.forEach { pit -> drawPath(pit, lip.copy(alpha = 0.35f * pulse * alpha)) }
                scale(PRINT_PIT, PRINT_PIT, pivot = Offset.Zero) {
                    shape.pits.forEach { pit -> drawPath(pit, palette.ink.copy(alpha = 0.75f * shape.depth * alpha)) }
                }
            }
        }
    }
}

// ---- Landmarks --------------------------------------------------------------------------------

/**
 * What the scene needs to put landmarks along the walk: the case's [seed], so the same case passes
 * the same ones, and the [index] of the next one. [onPassed] is called once each has been left
 * behind, and [hit] says where the one in view is, for tapping. While there's a witness to call on,
 * [houses] makes each one a house, and [soon] brings the next into view without the usual walk.
 */
class SceneLandmarks(
    val seed: Long,
    val index: Int,
    val hit: LandmarkHit,
    val houses: Boolean = false,
    val soon: Boolean = false,
    val onPassed: () -> Unit,
)

/**
 * Where the landmark in view was last drawn on screen, and which it is with its number, or nulls
 * when none is in view. Written as the scene draws. Unlike [CreatureHit] it's state, so a tip can
 * follow it about.
 */
class LandmarkHit {
    var bounds by mutableStateOf<Rect?>(null)
    var shown by mutableStateOf<Pair<Landmark, Int>?>(null)
}

/** A landmark set on the ground ahead of the player: which it is, its number, and the thing drawn. */
private class PlacedLandmark(val landmark: Landmark, val index: Int, val thing: Thing)

/** How far into a case the first landmark comes into view, so a new player meets one early. */
private const val FIRST_LANDMARK_METERS = 30f

/** How far into the walk the next landmark comes, on first opening the scene. */
private fun firstLandmarkGap(marks: SceneLandmarks): Float =
    if (marks.index == 0) FIRST_LANDMARK_METERS else landmarkGap(marks.seed, marks.index).toFloat()

/** How far ahead a landmark is set, in metres: far enough to come up out of the haze. */
private const val LANDMARK_AHEAD = 40f

/** How far to one side of the way ahead it's set, at least and at most, so the player passes it rather than into it. */
private const val LANDMARK_SIDE_MIN = 5f
private const val LANDMARK_SIDE_MAX = 11f

/** How much further to the side a house is set, in metres. */
private const val HOUSE_BACK = 3f

/** What's added to a landmark's number to seed its drawing, so a house is the same colour at its door. */
internal const val HOUSE_SEED = 9_000

/** The least nearness a landmark is drawn with, however far off it is: how clear of the haze it stands. */
private const val LANDMARK_CLARITY = 0.7f

/** How many spots are tried for a landmark, to find one the trees don't hide. */
private const val LANDMARK_TRIES = 16

/** How far along the way, in metres, the view of a landmark is checked from. */
private val LANDMARK_VIEWS = listOf(0f, 10f, 20f, 28f)

/** The clear ground round a landmark, in metres past its own sides. */
private const val LANDMARK_CLEARING = 1f

/** How far behind the player a landmark has to be before it's gone. */
private const val LANDMARK_BEHIND = 10f

private fun kindOf(landmark: Landmark): Kind = when (landmark) {
    Landmark.CABIN -> Kind.CABIN
    Landmark.TRUCK -> Kind.TRUCK
    Landmark.SIGNPOST -> Kind.SIGNPOST
    Landmark.FALLEN_TREE -> Kind.FALLEN_TREE
    Landmark.CAIRN -> Kind.CAIRN
    Landmark.FIRE_RING -> Kind.FIRE_RING
    Landmark.HOUSE -> Kind.HOUSE
}

/** How tall each landmark stands, in metres: what its drawing is scaled by. */
private fun heightOf(landmark: Landmark): Float = when (landmark) {
    Landmark.CABIN -> 4.2f
    Landmark.TRUCK -> 1.9f
    Landmark.SIGNPOST -> 2.1f
    Landmark.FALLEN_TREE -> 1.1f
    Landmark.CAIRN -> 1.6f
    Landmark.FIRE_RING -> 0.4f
    Landmark.HOUSE -> 6.4f
}

/** How far a thing reaches to each side of where it stands, as a fraction of its height. */
private fun landmarkReach(kind: Kind): Float = when (kind) {
    Kind.CABIN -> 0.85f
    Kind.TRUCK -> 1.45f
    Kind.SIGNPOST -> 0.45f
    Kind.FALLEN_TREE -> 3.0f
    Kind.CAIRN -> 0.45f
    Kind.FIRE_RING -> 2.2f
    Kind.HOUSE -> 0.6f
    else -> 1f
}

/** How high a landmark's drawing goes, as a fraction of its height, smoke, root plate and all. */
private fun landmarkTop(kind: Kind): Float = when (kind) {
    Kind.FIRE_RING -> 2.5f
    Kind.FALLEN_TREE -> 1.9f
    else -> 1f
}

/** How far a tree or rock spreads to each side, in metres. */
private fun spreadOf(thing: Thing): Float = thing.height * if (thing.kind == Kind.TRUNK) 0.12f else 0.3f

/** Whether [thing] is a tree or rock on the ground that landmark [mark] stands on, which is cleared for it. */
private fun crowds(thing: Thing, mark: Thing, world: World): Boolean {
    if (thing.kind !in SEE_THROUGH) return false
    val clear = mark.height * landmarkReach(mark.kind) + LANDMARK_CLEARING
    return hypot(world.wrapped(thing.east - mark.east), world.wrapped(thing.north - mark.north)) < clear
}

/**
 * How much the trees and rocks hide [mark] from someone walking from [walker] on the way [facing]:
 * the share of its width covered, added up over a few places along the way.
 */
private fun hidden(mark: Thing, walker: Offset, facing: Double, world: World): Float {
    val f = Math.toRadians(facing)
    val half = mark.height * landmarkReach(mark.kind)
    val blockers = world.things.filter { it.kind in SEE_THROUGH && !crowds(it, mark, world) }
    return LANDMARK_VIEWS.sumOf { along ->
        val east = walker.x + sin(f).toFloat() * along
        val north = walker.y + cos(f).toFloat() * along
        val dx = world.wrapped(mark.east - east)
        val dy = world.wrapped(mark.north - north)
        val away = hypot(dx, dy).coerceAtLeast(1f)
        blockers.sumOf { tree ->
            val tx = world.wrapped(tree.east - east)
            val ty = world.wrapped(tree.north - north)
            // How far along the line of sight it is, and how far off to the side as a share of the view there.
            val deep = (tx * dx + ty * dy) / away
            if (deep < NEAR_CLIP || deep >= away) {
                0.0
            } else {
                val scale = away / deep
                val off = abs(tx * dy - ty * dx) / away * scale
                val spread = spreadOf(tree) * scale
                ((minOf(half, off + spread) - maxOf(-half, off - spread)) / (2 * half)).coerceIn(0f, 1f).toDouble()
            }
        }
    }.toFloat()
}

/**
 * Sets the next landmark out ahead of the player, who's at [walker] facing [facing] on the ground
 * patch, a little to one side, wherever of a few spots the trees hide it least. In a scene with water, it's kept back from the edge at [shore], and
 * it's moved out of any of the [layout]'s pools to stand on the bank.
 */
private fun placeLandmark(
    marks: SceneLandmarks,
    scene: Scene,
    walker: Offset,
    facing: Double,
    shore: Float?,
    layout: Layout,
): PlacedLandmark {
    val random = SeededRandom(marks.seed xor (marks.index.toLong() * 7919L) xor 0x706C6163L)
    val landmark = if (marks.houses) Landmark.HOUSE else landmarkAt(scene, marks.seed, marks.index)
    // A house is wide, so it's set further back from the way.
    val back = if (landmark == Landmark.HOUSE) HOUSE_BACK else 0f
    val f = Math.toRadians(facing)
    fun spot(): Thing {
        val side = (if (random.nextDouble() < 0.5) -1f else 1f) *
            (back + LANDMARK_SIDE_MIN + (LANDMARK_SIDE_MAX - LANDMARK_SIDE_MIN) * random.nextDouble().toFloat())
        var east = walker.x + sin(f).toFloat() * LANDMARK_AHEAD + cos(f).toFloat() * side
        var north = walker.y + cos(f).toFloat() * LANDMARK_AHEAD - sin(f).toFloat() * side
        if (shore != null) north = minOf(north, shore - SHORE_STOP - 3f)
        for (pool in layout.pools) {
            val dx = layout.world.wrapped(east - pool.east)
            val dy = layout.world.wrapped(north - pool.north)
            val clear = pool.reach + LANDMARK_POOL_CLEAR
            val away = hypot(dx, dy)
            if (away < clear) {
                val angle = if (away < 0.01f) 0f else atan2(dx, dy)
                east = east - dx + sin(angle) * clear
                north = north - dy + cos(angle) * clear
            }
        }
        return Thing(kindOf(landmark), east, north, heightOf(landmark), HOUSE_SEED + marks.index)
    }
    val best = List(LANDMARK_TRIES) { spot() }.minBy { hidden(it, walker, facing, layout.world) }
    return PlacedLandmark(landmark, marks.index, best)
}

/** Whether the player has left [placed] well behind, or wandered too far off from it. */
private fun landmarkPassed(placed: PlacedLandmark, walker: Offset, facing: Double, world: World): Boolean {
    val dx = world.wrapped(placed.thing.east - walker.x)
    val dy = world.wrapped(placed.thing.north - walker.y)
    val f = Math.toRadians(facing)
    val ahead = dx * sin(f).toFloat() + dy * cos(f).toFloat()
    return ahead < -LANDMARK_BEHIND || hypot(dx, dy) > world.size / 2 - 5f
}

private val Wood = Color(0xFF6A5540)
private val Rust = Color(0xFF7A3B22)
private val NoticePaper = Color(0xFFE6E2D6)

/** An empty cabin: sagging roof, a door hanging open on the dark, and a window that isn't always empty. */
private fun DrawScope.drawCabin(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
    palette: Palette,
    t: Float,
    fade: Float,
) {
    val w = s * 0.7f
    val wallTop = base - s * 0.55f
    val wood = lerp(fill, Wood, 0.55f)
    val walls = Path().apply {
        moveTo(x - w, base)
        lineTo(x - w * 0.98f, wallTop)
        lineTo(x + w * 0.98f, wallTop + s * 0.02f)
        lineTo(x + w, base)
        close()
    }
    shaded(walls, wood, light, x + w * 0.25f, ink, width)
    // Plank lines along the walls.
    var y = base - s * 0.09f
    while (y > wallTop + s * 0.03f) {
        drawLine(ink.copy(alpha = ink.alpha * 0.4f), Offset(x - w, y), Offset(x + w, y), width * 0.4f)
        y -= s * 0.09f
    }
    // The roof's ridge has sagged in the middle.
    val eave = wallTop + s * 0.05f
    val roof = Path().apply {
        moveTo(x - w * 1.18f, eave)
        quadraticTo(x - w * 0.5f, base - s * 0.86f, x + w * 0.05f, base - s)
        quadraticTo(x + w * 0.55f, base - s * 0.84f, x + w * 1.18f, eave)
        close()
    }
    val chimney = Path().apply {
        addRect(Rect(x + w * 0.42f, base - s * 0.98f, x + w * 0.6f, base - s * 0.72f))
    }
    inked(chimney, lerp(fill, palette.far, 0.25f), ink, width)
    shaded(roof, lerp(fill, Color.Black, 0.3f), light, x + w * 0.05f, ink, width)
    // The doorway, dark inside, with the door swung half open.
    val doorLeft = x - w * 0.62f
    val doorRight = x - w * 0.22f
    val doorTop = base - s * 0.4f
    drawRect(palette.ink.faded(fade), Offset(doorLeft, doorTop), Size(doorRight - doorLeft, base - doorTop))
    val door = Path().apply {
        moveTo(doorLeft, doorTop)
        lineTo(doorLeft - w * 0.22f, doorTop + s * 0.04f)
        lineTo(doorLeft - w * 0.22f, base + s * 0.02f)
        lineTo(doorLeft, base)
        close()
    }
    inked(door, lerp(wood, Color.Black, 0.2f), ink, width * 0.7f)
    // The window, dark, and now and then something looking out of it.
    val win = Rect(x + w * 0.18f, wallTop + s * 0.1f, x + w * 0.6f, wallTop + s * 0.3f)
    drawRect(palette.ink.faded(fade), win.topLeft, win.size)
    drawLine(ink, Offset(win.center.x, win.top), Offset(win.center.x, win.bottom), width * 0.6f)
    drawLine(ink, Offset(win.left, win.center.y), Offset(win.right, win.center.y), width * 0.6f)
    if (noise(seed, 5) > 0.5f) drawEyes(win.center.x, win.center.y, win.width * 0.45f, seed, palette, t, fade)
}

/**
 * A small frame house, lived in: painted boards, a shingled gable, a porch over the front door, and
 * curtains in the windows. Whether anyone's in doesn't show.
 */
private fun DrawScope.drawHouse(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
    palette: Palette,
    fade: Float,
) {
    val w = s * 0.48f
    val solid = fill.copy(alpha = 1f)
    val paint = lerp(solid, housePaint(seed), 0.5f).faded(fade)
    val trim = lerp(solid, HouseTrim, 0.6f).faded(fade)
    val shingle = lerp(solid, Color.Black, 0.35f).faded(fade)
    val eave = base - s * 0.62f
    // The front wall runs up behind the roof's two slopes, which are drawn over its top edge, so no
    // sky shows between them.
    val wallTop = eave - s * 0.04f
    val front = Path().apply {
        moveTo(x - w, base)
        lineTo(x - w, wallTop)
        lineTo(x, base - s * 1.03f)
        lineTo(x + w, wallTop)
        lineTo(x + w, base)
        close()
    }
    val chimney = Path().apply { addRect(Rect(x + w * 0.45f, base - s, x + w * 0.68f, base - s * 0.7f)) }
    inked(chimney, lerp(solid, Rust, 0.35f).faded(fade), ink, width)
    shaded(front, paint, light, x + w * 0.2f, ink, width)
    clipPath(front) {
        var y = base - s * 0.05f
        while (y > base - s) {
            drawLine(ink.copy(alpha = ink.alpha * 0.3f), Offset(x - w, y), Offset(x + w, y), width * 0.35f)
            y -= s * 0.05f
        }
    }
    val roof = Path().apply {
        moveTo(x - w * 1.16f, eave + s * 0.05f)
        lineTo(x, base - s)
        lineTo(x + w * 1.16f, eave + s * 0.05f)
        lineTo(x + w * 1.16f, eave - s * 0.02f)
        lineTo(x, base - s * 1.07f)
        lineTo(x - w * 1.16f, eave - s * 0.02f)
        close()
    }
    inked(roof, shingle, ink, width)
    fun window(cx: Float, top: Float, half: Float, tall: Float) {
        val frame = Rect(cx - half, top, cx + half, top + tall)
        drawRect(trim, frame.topLeft - Offset(s * 0.012f, s * 0.012f), Size(half * 2 + s * 0.024f, tall + s * 0.024f))
        drawRect(palette.ink.faded(fade), frame.topLeft, frame.size)
        // Curtains, drawn back a little to each side.
        for (side in listOf(-1f, 1f)) {
            val curtain = Path().apply {
                moveTo(cx + side * half, frame.top)
                lineTo(cx + side * half * 0.1f, frame.top)
                quadraticTo(cx + side * half * 0.35f, frame.center.y, cx + side * half * 0.7f, frame.bottom)
                lineTo(cx + side * half, frame.bottom)
                close()
            }
            drawPath(curtain, trim.copy(alpha = trim.alpha * 0.55f))
        }
        drawLine(trim, Offset(cx, frame.top), Offset(cx, frame.bottom), width * 0.6f)
        drawLine(trim, Offset(frame.left, frame.center.y), Offset(frame.right, frame.center.y), width * 0.6f)
    }
    window(x, base - s * 0.74f, w * 0.2f, s * 0.14f)
    window(x - w * 0.6f, base - s * 0.36f, w * 0.2f, s * 0.17f)
    window(x + w * 0.6f, base - s * 0.36f, w * 0.2f, s * 0.17f)
    // The front door, up a step, under its own little roof on two posts.
    val doorTop = base - s * 0.36f
    val door = Path().apply { addRect(Rect(x - w * 0.15f, doorTop, x + w * 0.15f, base - s * 0.03f)) }
    inked(door, lerp(solid, houseDoor(seed), 0.6f).faded(fade), ink, width * 0.7f)
    drawCircle(trim, maxOf(s * 0.006f, 0.8f), Offset(x + w * 0.1f, base - s * 0.18f))
    val step = Path().apply { addRect(Rect(x - w * 0.34f, base - s * 0.03f, x + w * 0.34f, base)) }
    inked(step, lerp(solid, palette.far, 0.3f).faded(fade), ink, width * 0.6f)
    for (side in listOf(-1f, 1f)) {
        val post = x + side * w * 0.31f
        drawLine(trim, Offset(post, base - s * 0.03f), Offset(post, base - s * 0.4f), s * 0.018f)
    }
    val awning = Path().apply {
        moveTo(x - w * 0.4f, base - s * 0.39f)
        lineTo(x, base - s * 0.49f)
        lineTo(x + w * 0.4f, base - s * 0.39f)
        close()
    }
    inked(awning, shingle, ink, width * 0.8f)
}

/** Faded paint jobs an old pickup might have had: teal, red, cream and olive. */
private val TruckPaints = listOf(Color(0xFF6F8F86), Color(0xFF8A4A3A), Color(0xFFB7AE8E), Color(0xFF5E6B4A))
private val Chrome = Color(0xFF9AA0A0)
private val TailLamp = Color(0xFF8A1F1A)
private val DryGrass = Color(0xFF9A8A5A)

/**
 * A pickup left to rust in the weeds: bed, cab and hood, paint faded and rust eating up from the
 * bottom, the front sagging on a flat tyre.
 */
private fun DrawScope.drawTruck(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
    palette: Palette,
    fade: Float,
) {
    val dir = if (seed % 2 == 0) 1f else -1f
    // The front sags a little, sitting down on its flat tyre.
    val tilt = 0.035f
    fun p(dx: Float, dy: Float) = Offset(x + dir * dx * s, base - (dy - tilt * dx) * s)
    val solid = fill.copy(alpha = 1f)
    val paint = lerp(solid, TruckPaints[seed.mod(TruckPaints.size)], 0.32f)
    val rust = lerp(solid, Rust, 0.62f)
    val deep = lerp(rust, Color.Black, 0.45f)
    val dark = lerp(solid, palette.ink, 0.7f)
    val lit = lerp(paint, palette.moon, 0.18f)
    val moon = palette.moon
    // The chassis, and the dark under the body.
    drawPath(
        rounded(listOf(p(-1.27f, 0.2f), p(1.26f, 0.2f), p(1.26f, 0.32f), p(-1.27f, 0.32f)), s * 0.03f),
        dark.faded(fade),
    )
    // Wheel wells, dark, showing through the arches.
    for (cx in WheelsAt) {
        val c = p(cx, 0.28f)
        drawOval(dark.faded(fade), c - Offset(s * 0.25f, s * 0.3f), Size(s * 0.5f, s * 0.5f))
    }
    // The body's side: bed, cab and hood in one panel, with the wheel arches cut out of it.
    val side = Path().apply {
        fun to(o: Offset) = lineTo(o.x, o.y)
        fun quad(c: Offset, e: Offset) = quadraticTo(c.x, c.y, e.x, e.y)
        p(-1.3f, 0.3f).let { moveTo(it.x, it.y) }
        to(p(-1.31f, 0.6f))
        to(p(-0.02f, 0.6f))
        to(p(-0.02f, 0.64f))
        to(p(0.64f, 0.66f))
        quad(p(1.0f, 0.66f), p(1.22f, 0.62f))
        quad(p(1.31f, 0.6f), p(1.31f, 0.5f))
        to(p(1.3f, 0.3f))
        // Along the bottom, front to back, round each arch.
        for (cx in WheelsAt.reversed()) {
            val r = 0.235f
            val top = 0.3f + r * 1.05f
            to(p(cx + r, 0.3f))
            quad(p(cx + r, top), p(cx, top))
            quad(p(cx - r, top), p(cx - r, 0.3f))
        }
        close()
    }
    val cab = rounded(
        listOf(p(-0.02f, 0.62f), p(-0.02f, 0.97f), p(0.43f, 0.98f), p(0.64f, 0.66f), p(0.64f, 0.62f)),
        s * 0.06f,
    )
    val panels = listOf(cab, side)
    for (panel in panels) {
        drawPath(
            panel,
            Brush.verticalGradient(
                listOf(lit, paint, lerp(paint, Color.Black, 0.25f)).map { it.faded(fade) },
                p(0f, 1f).y,
                p(0f, 0.3f).y,
            ),
        )
    }
    // Rust eating up from the bottom and round the arches, and in patches higher up.
    for (panel in panels) {
        clipPath(panel) {
            repeat(16) { k ->
                val cx = -1.3f + k * 0.175f + noise(seed, k) * 0.08f
                val r = 0.07f + noise(seed, k + 20) * 0.09f
                drawPath(
                    lumpy(p(cx, 0.3f + noise(seed, k + 50) * 0.05f), s * r * 1.4f, s * r, seed + k, lumps = 9),
                    rust.faded(fade),
                )
            }
            for (cx in WheelsAt) {
                repeat(8) { k ->
                    val a = PI.toFloat() * (0.08f + k * 0.12f)
                    val c = p(cx + cos(a) * 0.26f, 0.3f + sin(a) * 0.26f)
                    drawPath(
                        lumpy(c, s * (0.045f + noise(seed, k + 75) * 0.035f), s * 0.04f, seed + k + 70, lumps = 8),
                        rust.faded(fade),
                    )
                }
            }
            repeat(3) { k ->
                val cx = -1.05f + k * 0.75f + noise(seed, k + 90) * 0.3f
                val cy = 0.42f + noise(seed, k + 95) * 0.12f
                repeat(5) { j ->
                    val c = p(
                        cx + (noise(seed, k * 9 + j) - 0.5f) * 0.2f,
                        cy + (noise(seed, k * 9 + j + 3) - 0.5f) * 0.08f,
                    )
                    val r = 0.025f + noise(seed, k * 9 + j + 6) * 0.04f
                    drawPath(lumpy(c, s * r * 1.3f, s * r, seed + k * 9 + j, lumps = 8), rust.faded(fade))
                }
                // Here and there it's rusted clean through.
                if (k !=
                    1
                ) {
                    drawPath(lumpy(p(cx, cy), s * 0.022f, s * 0.014f, seed + k + 85, lumps = 7), deep.faded(fade))
                }
            }
            // Rust run down from the seams.
            repeat(7) { k ->
                val sx = -1.2f + k * 0.36f + noise(seed, k + 100) * 0.1f
                drawLine(
                    rust.copy(alpha = 0.55f).faded(fade),
                    p(sx, 0.6f),
                    p(sx + 0.01f, 0.5f - noise(seed, k + 110) * 0.15f),
                    width * 0.5f,
                    StrokeCap.Round,
                )
            }
        }
    }
    // It falls away into shadow on the side away from the moon.
    val clear = light.shadow.copy(alpha = 0f)
    val half = light.shadow.copy(alpha = light.shadow.alpha * 0.35f)
    val shade = Brush.horizontalGradient(
        if (light.fromRight) listOf(light.shadow, half, clear) else listOf(clear, half, light.shadow),
        x - s * 1.4f,
        x + s * 1.4f,
    )
    for (panel in panels) {
        drawPath(panel, shade)
        if (width > 0f) drawPath(panel, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    fun line(color: Color, a: Offset, b: Offset, w: Float) = drawLine(color, a, b, w, StrokeCap.Round)
    val seam = ink.copy(alpha = ink.alpha * 0.8f)
    val shine = moon.copy(alpha = 0.16f).faded(fade)
    // Seams: the bed's rail, the back of the cab, the door, the hood.
    line(seam, p(-1.28f, 0.56f), p(-0.06f, 0.56f), width * 0.5f)
    line(seam, p(-0.02f, 0.6f), p(-0.02f, 0.32f), width * 0.6f)
    line(seam, p(-1.25f, 0.58f), p(-1.25f, 0.33f), width * 0.4f)
    val door = Path().apply {
        p(0.05f, 0.92f).let { moveTo(it.x, it.y) }
        p(0.05f, 0.34f).let { lineTo(it.x, it.y) }
        p(0.6f, 0.34f).let { lineTo(it.x, it.y) }
        p(0.62f, 0.66f).let { lineTo(it.x, it.y) }
    }
    drawPath(door, seam, style = Stroke(width * 0.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    line(ink.copy(alpha = ink.alpha * 0.6f), p(0.66f, 0.62f), p(1.2f, 0.585f), width * 0.4f)
    line(shine, p(0.66f, 0.655f), p(1.2f, 0.615f), width * 0.6f)
    line(shine, p(-1.28f, 0.59f), p(-0.06f, 0.59f), width * 0.6f)
    line(ink, p(0.12f, 0.6f), p(0.2f, 0.6f), width * 0.8f)
    // Stake pockets along the bed's rail, and the fuel cap.
    for (sx in listOf(-1.15f, -0.62f, -0.12f)) {
        drawPath(
            rounded(listOf(p(sx, 0.6f), p(sx + 0.05f, 0.6f), p(sx + 0.05f, 0.575f), p(sx, 0.575f)), s * 0.005f),
            dark.faded(fade),
        )
    }
    drawCircle(ink, s * 0.035f, p(-0.25f, 0.5f))
    drawCircle(lerp(paint, Color.Black, 0.2f).faded(fade), s * 0.025f, p(-0.25f, 0.5f))
    // The window, dark, with a crack across it.
    val window = rounded(listOf(p(0.08f, 0.91f), p(0.4f, 0.92f), p(0.56f, 0.69f), p(0.08f, 0.69f)), s * 0.03f)
    inked(window, lerp(palette.ink, palette.skyBottom, 0.28f).faded(fade), ink, width * 0.5f)
    line(moon.copy(alpha = 0.25f).faded(fade), p(0.28f, 0.88f), p(0.5f, 0.72f), width * 0.5f)
    line(moon.copy(alpha = 0.18f).faded(fade), p(0.3f, 0.78f), p(0.18f, 0.72f), width * 0.4f)
    // The wing mirror on its arm.
    line(ink, p(0.6f, 0.7f), p(0.7f, 0.74f), width * 0.7f)
    drawPath(
        rounded(listOf(p(0.68f, 0.79f), p(0.74f, 0.79f), p(0.74f, 0.69f), p(0.68f, 0.69f)), s * 0.015f),
        dark.faded(fade),
    )
    // Claw marks, long and deliberate, down the door.
    repeat(3) { k ->
        val o = k * 0.06f
        line(ink.copy(alpha = ink.alpha * 0.9f), p(0.22f + o, 0.6f), p(0.34f + o, 0.38f), width * 0.45f)
        line(moon.copy(alpha = 0.12f).faded(fade), p(0.225f + o, 0.597f), p(0.345f + o, 0.377f), width * 0.3f)
    }
    // Bumpers, the grille's edge, a headlamp and a tail lamp.
    val chrome = lerp(solid, Chrome, 0.3f).faded(fade)
    inked(
        rounded(listOf(p(1.2f, 0.27f), p(1.37f, 0.27f), p(1.37f, 0.35f), p(1.2f, 0.35f)), s * 0.03f),
        chrome,
        ink,
        width * 0.6f,
    )
    inked(
        rounded(listOf(p(-1.37f, 0.27f), p(-1.22f, 0.27f), p(-1.22f, 0.34f), p(-1.37f, 0.34f)), s * 0.03f),
        chrome,
        ink,
        width * 0.6f,
    )
    line(ink.copy(alpha = ink.alpha * 0.9f), p(1.3f, 0.36f), p(1.305f, 0.56f), width * 0.9f)
    val lamp = p(1.27f, 0.5f)
    drawCircle(ink, s * 0.06f, lamp)
    drawCircle(lerp(solid, moon, 0.22f).faded(fade), s * 0.045f, lamp)
    drawPath(
        rounded(listOf(p(-1.3f, 0.44f), p(-1.26f, 0.44f), p(-1.26f, 0.55f), p(-1.3f, 0.55f)), s * 0.01f),
        lerp(solid, TailLamp, 0.45f).faded(fade),
    )
    // Flat tyres, bulging out at the bottom with the rims sunk down onto them.
    for (cx in WheelsAt) {
        val c = p(cx, 0.21f)
        fun at(dx: Float, dy: Float) = Offset(c.x + dx * s, c.y + dy * s)
        val tyre = blob(
            listOf(
                at(-0.23f, -0.02f), at(-0.165f, -0.185f), at(0f, -0.23f), at(0.165f, -0.185f), at(0.23f, -0.02f),
                at(0.28f, 0.18f), at(0.22f, 0.23f), at(-0.22f, 0.23f), at(-0.28f, 0.18f),
            ),
        )
        inked(tyre, lerp(solid, palette.ink, 0.45f).faded(fade), ink, width * 0.6f)
        val rim = at(0f, 0.02f)
        drawCircle(lerp(solid, palette.ink, 0.65f).faded(fade), s * 0.15f, rim)
        drawCircle(lerp(solid, Rust, 0.5f).faded(fade), s * 0.115f, rim)
        drawCircle(lerp(solid, Chrome, 0.22f).faded(fade), s * 0.085f, rim)
        drawCircle(dark.faded(fade), s * 0.03f, rim)
        line(moon.copy(alpha = 0.15f).faded(fade), at(-0.05f, -0.04f), at(0.03f, -0.06f), width * 0.5f)
    }
    // Weeds grown up round it, thickest round the wheels.
    val weed = lerp(solid, palette.mid, 0.25f).faded(fade)
    drawWeeds(x, base, s, seed, weed, count = 18, spread = s * 2.9f, fade)
    for (cx in WheelsAt) {
        drawWeeds(p(cx, 0f).x, base, s * 1.3f, seed + (cx * 10).toInt(), weed, count = 6, spread = s * 0.5f, fade)
    }
}

/** Where a pickup's wheels sit along it, back and front, as a fraction of its height. */
private val WheelsAt = listOf(-0.84f, 0.88f)

/** Tufts of long grass, [count] of them spread across [spread] at [x], with a dry stalk here and there. */
private fun DrawScope.drawWeeds(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    color: Color,
    count: Int,
    spread: Float,
    fade: Float,
) {
    val dry = lerp(color, DryGrass.faded(fade), 0.25f)
    repeat(count) { k ->
        val bx = x + (noise(seed, k + 40) - 0.5f) * spread
        val h = s * (0.12f + noise(seed, k + 60) * 0.22f)
        repeat(4) { b ->
            val lean = (noise(seed, k * 7 + b) - 0.5f) * h * 0.9f
            val root = Offset(bx + (b - 1.5f) * s * 0.025f, base + s * 0.01f)
            val tip = Offset(root.x + lean, base - h * (0.6f + noise(seed, k * 5 + b) * 0.5f))
            val blade =
                limb(root, Offset(root.x + lean * 0.2f, (root.y + tip.y) / 2), tip, s * 0.022f, s * 0.002f, steps = 5)
            drawPath(blade, if ((k + b) % 5 == 0) dry else color)
        }
    }
}

/** A post with a sign board, and a faded notice pinned up under it. */
private fun DrawScope.drawSignpost(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    tone: Color,
    ink: Color,
    width: Float,
    palette: Palette,
    fade: Float,
) {
    val wood = postWood(tone).faded(fade)
    inkedLine(Offset(x, base), Offset(x, base - s), wood, ink, s * 0.07f, width / 2)
    // The board, knocked a little crooked.
    val tilt = (noise(seed, 1) - 0.5f) * 0.12f
    val board = Path().apply {
        moveTo(x - s * 0.4f, base - s * (0.93f + tilt))
        lineTo(x + s * 0.45f, base - s * (0.93f - tilt))
        lineTo(x + s * 0.45f, base - s * (0.7f - tilt))
        lineTo(x - s * 0.4f, base - s * (0.7f + tilt))
        close()
    }
    inked(board, lerp(wood, palette.moon, 0.12f), ink, width)
    repeat(2) { k ->
        val y = base - s * (0.86f - k * 0.08f)
        drawLine(ink.copy(alpha = ink.alpha * 0.5f), Offset(x - s * 0.28f, y), Offset(x + s * 0.3f, y), width * 0.6f)
    }
    // The notice, pale and curling.
    val top = base - s * 0.6f
    drawRect(NoticePaper.copy(alpha = 0.7f * fade), Offset(x - s * 0.15f, top), Size(s * 0.3f, s * 0.22f))
    repeat(3) { k ->
        val y = top + s * (0.06f + k * 0.05f)
        drawLine(palette.ink.copy(alpha = 0.4f * fade), Offset(x - s * 0.11f, y), Offset(x + s * 0.1f, y), width * 0.4f)
    }
}

private val Earth = Color(0xFF4A3826)
private val LogMoss = Color(0xFF5E7040)
private val Stone = Color(0xFF8A8478)

/**
 * A big tree blown down along the ground. At one end its root plate stands up on edge: a wall of
 * earth with the roots running through it and torn off round the rim, and the hole it came out of.
 */
private fun DrawScope.drawFallenTree(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    ink: Color,
    width: Float,
    palette: Palette,
    fade: Float,
) {
    val dir = if (seed % 2 == 0) 1f else -1f
    fun q(dx: Float, dy: Float) = Offset(x + dir * dx * s, base - dy * s)
    val solid = fill.copy(alpha = 1f)
    val bark = lerp(solid, Wood, 0.5f)
    val barkLit = lerp(bark, palette.moon, 0.16f)
    val barkDark = lerp(bark, Color.Black, 0.45f)
    val earth = lerp(solid, Earth, 0.55f)
    val earthDark = lerp(earth, Color.Black, 0.4f)
    val rootWood = lerp(lerp(bark, earth, 0.25f), palette.moon, 0.06f)
    val rootDark = lerp(rootWood, Color.Black, 0.3f)
    // The hole it tore out of the ground.
    val pit = q(2.25f, 0f)
    drawOval(lerp(palette.ink, earth, 0.3f).faded(fade), pit - Offset(s * 0.6f, s * 0.1f), Size(s * 1.2f, s * 0.22f))
    // Dead branches out at the crown end, behind the trunk, each forking once or twice.
    fun branch(fromX: Float, fromY: Float, angle: Float, length: Float, w: Float, k: Int, forks: Int) {
        val a = q(fromX, fromY)
        val e = Offset(a.x - dir * cos(angle) * length * s, a.y - sin(angle) * length * s)
        val control = Offset((a.x + e.x) / 2 + dir * s * 0.05f * (noise(seed, k) - 0.5f), (a.y + e.y) / 2 - s * 0.06f)
        inked(
            limb(a, control, e, w * s, w * s * 0.25f, steps = 8),
            (
                if (k % 2 ==
                    1
                ) {
                    barkDark
                } else {
                    bark
                }
                ).faded(fade),
            ink,
            width * 0.6f,
        )
        repeat(forks) { f ->
            val t = 0.45f + f * 0.25f
            val m = Offset(a.x + (e.x - a.x) * t, a.y + (e.y - a.y) * t)
            val forkAngle = angle + if (f % 2 == 1) 0.6f else -0.5f
            val fe = Offset(m.x - dir * cos(forkAngle) * length * 0.4f * s, m.y - sin(forkAngle) * length * 0.4f * s)
            val fc = Offset((m.x + fe.x) / 2, (m.y + fe.y) / 2 - s * 0.03f)
            inked(limb(m, fc, fe, w * s * 0.5f, w * s * 0.12f, steps = 6), bark.faded(fade), ink, width * 0.5f)
        }
    }
    branch(-1.7f, 0.3f, 1.2f, 0.95f, 0.09f, k = 1, forks = 2)
    branch(-2.2f, 0.22f, 2.0f, 0.7f, 0.07f, k = 2, forks = 2)
    branch(-0.9f, 0.42f, 1.45f, 0.55f, 0.07f, k = 3, forks = 1)
    // The trunk lying along the ground, thick at the butt and thinning to a snapped-off top.
    fun top(t: Float) = 0.98f - 0.62f * t - 0.06f * sin(t * PI.toFloat())
    fun bottom(t: Float) = 0.08f + 0.05f * t
    fun along(t: Float) = 2.0f - 4.7f * t
    val steps = 12
    val trunk = Path().apply {
        q(along(0f), top(0f)).let { moveTo(it.x, it.y) }
        for (i in 1..steps) q(along(i / steps.toFloat()), top(i / steps.toFloat())).let { lineTo(it.x, it.y) }
        // A jagged break where the top snapped off.
        for ((dx, dy) in listOf(-2.72f to 0.3f, -2.66f to 0.24f, -2.76f to 0.19f, -2.68f to 0.15f)) {
            q(dx, dy).let { lineTo(it.x, it.y) }
        }
        for (i in steps downTo 0) q(along(i / steps.toFloat()), bottom(i / steps.toFloat())).let { lineTo(it.x, it.y) }
        close()
    }
    // Round like a log: lit along the top, falling into shadow underneath.
    drawPath(
        trunk,
        Brush.verticalGradient(
            listOf(barkLit, bark, barkDark).map {
                it.faded(fade)
            },
            q(0f, 1f).y,
            q(0f, 0.08f).y,
        ),
    )
    clipPath(trunk) {
        // Bark furrows running its length.
        val furrow = barkDark.copy(alpha = 0.7f).faded(fade)
        repeat(7) { k ->
            val f = 0.2f + k * 0.1f
            var prev: Offset? = null
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val y = bottom(t) + (top(t) - bottom(t)) * f + (noise(seed, k * 13 + i) - 0.5f) * 0.03f
                val pt = q(along(t), y)
                if (prev != null &&
                    noise(seed, k * 17 + i) > 0.25f
                ) {
                    drawLine(furrow, prev, pt, width * 0.45f, StrokeCap.Round)
                }
                prev = pt
            }
        }
        // Moss along the top, where it stays damp.
        val moss = lerp(solid, LogMoss, 0.5f).copy(alpha = 0.85f).faded(fade)
        repeat(6) { k ->
            val t = 0.1f + k * 0.13f + noise(seed, k + 40) * 0.05f
            drawPath(
                lumpy(
                    q(along(t), top(t) - 0.02f),
                    s * (0.18f + noise(seed, k + 45) * 0.15f),
                    s * 0.05f,
                    seed + k,
                    lumps = 9,
                ),
                moss,
            )
        }
    }
    if (width > 0f) drawPath(trunk, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Stubs of branches snapped off along the top.
    repeat(3) { k ->
        val t = 0.3f + k * 0.17f
        val at = q(along(t), top(t) - 0.04f)
        val tip = Offset(at.x - dir * s * 0.12f, at.y - s * (0.18f + noise(seed, k + 5) * 0.1f))
        inked(limb(at, (at + tip) / 2f, tip, s * 0.09f, s * 0.05f, steps = 4), bark.faded(fade), ink, width * 0.6f)
        drawLine(
            barkLit.copy(alpha = 0.9f).faded(fade),
            tip - Offset(s * 0.025f, 0f),
            tip + Offset(s * 0.025f, s * 0.01f),
            width * 0.6f,
            StrokeCap.Round,
        )
    }
    // The root plate: a ragged wall of earth stood up on edge, sunk where it meets the ground.
    val hub = q(2.15f, 0.86f)
    val rim = (0 until PLATE_POINTS).map { k ->
        val a = k * 2 * PI.toFloat() / PLATE_POINTS
        val r = 0.85f + noise(seed, k + 200) * 0.22f + if (k % 3 == 0) 0.16f * noise(seed, k + 205) else 0f
        val px = cos(a) * 0.66f * r
        val py = (sin(a) * r).let { if (it < -0.8f) -0.8f + (it + 0.8f) * 0.25f else it }
        Offset(hub.x + dir * px * s, hub.y - py * s)
    }
    val plate = blob(rim)
    fun root(from: Offset, to: Offset, control: Offset, w0: Float, w1: Float, color: Color) =
        inked(limb(from, control, to, w0, w1), color.faded(fade), ink, width * 0.45f)
    // Roots running out past the earth behind it, drooping where there's nothing left to hold them.
    repeat(16) { k ->
        val a = k / 16f * 2 * PI.toFloat() + noise(seed, k + 400) * 0.3f
        if (sin(a) < -0.55f) return@repeat
        val start = Offset(hub.x + dir * cos(a) * 0.45f * s, hub.y - sin(a) * 0.7f * s)
        val length = (0.25f + noise(seed, k + 410) * 0.45f) * if (sin(a) > 0.7f) 0.6f else 1f
        val w0 = s * (0.04f + noise(seed, k + 430) * 0.07f)
        val mid = Offset(start.x + dir * cos(a) * length * 0.55f * s, start.y - sin(a) * length * 0.75f * s)
        val end = Offset(
            mid.x + dir * cos(a) * length * 0.5f * s,
            minOf(base, mid.y - sin(a) * length * 0.45f * s + length * 0.12f * s),
        )
        val c1 = Offset(
            (start.x + mid.x) / 2 + (noise(seed, k + 415) - 0.5f) * s * 0.15f,
            (start.y + mid.y) / 2 - s * 0.04f,
        )
        root(start, mid, c1, w0, w0 * 0.5f, rootDark)
        root(mid, end, Offset((mid.x + end.x) / 2, (mid.y + end.y) / 2 - s * 0.05f), w0 * 0.5f, s * 0.006f, rootDark)
    }
    drawPath(
        plate,
        Brush.verticalGradient(
            listOf(lerp(earth, palette.moon, 0.1f), earth, earthDark).map { it.faded(fade) },
            hub.y - s * 0.9f,
            hub.y + s * 0.7f,
        ),
    )
    clipPath(plate) {
        // Soft clods, and the odd stone caught up in it.
        repeat(16) { k ->
            val c = Offset(
                hub.x + dir * (noise(seed, k + 300) - 0.5f) * s * 1.1f,
                hub.y + (noise(seed, k + 310) - 0.5f) * s * 1.6f,
            )
            val r = s * (0.03f + noise(seed, k + 320) * 0.05f)
            val color = if (k % 4 != 0) earthDark.copy(alpha = 0.35f) else lerp(solid, Stone, 0.3f)
            drawPath(lumpy(c, r * 1.3f, r, seed + k, lumps = 7), color.faded(fade))
        }
        // Roots spreading out from the butt: a few thick ones, many thinner, forking as they go.
        repeat(14) { k ->
            val main = k < 6
            val a = if (main) {
                k / 6f * 2 * PI.toFloat() + noise(seed, k + 440) * 0.5f
            } else {
                noise(seed, k + 445) * 2 *
                    PI.toFloat()
            }
            val length = if (main) 0.85f + noise(seed, k + 450) * 0.2f else 0.45f + noise(seed, k + 450) * 0.45f
            val mid =
                Offset(hub.x + dir * cos(a + 0.2f) * 0.33f * length * s, hub.y - sin(a + 0.2f) * 0.5f * length * s)
            val end = Offset(hub.x + dir * cos(a) * 0.66f * length * s, hub.y - sin(a) * length * s)
            val w0 = s * if (main) 0.11f + noise(seed, k + 460) * 0.05f else 0.045f + noise(seed, k + 460) * 0.045f
            val bend = Offset((noise(seed, k + 470) - 0.5f) * s * 0.18f, (noise(seed, k + 475) - 0.5f) * s * 0.18f)
            root(hub, mid, (hub + mid) / 2f + bend, w0, w0 * 0.7f, rootWood)
            root(mid, end, (mid + end) / 2f - bend, w0 * 0.7f, s * 0.012f, rootWood)
            if (main) {
                val forkAngle = a + if (k % 2 == 1) 0.6f else -0.6f
                val fe = Offset(mid.x + dir * cos(forkAngle) * 0.3f * s, mid.y - sin(forkAngle) * 0.45f * s)
                root(mid, fe, (mid + fe) / 2f + Offset(bend.y, bend.x), w0 * 0.4f, s * 0.008f, rootWood)
            }
        }
        // Earth still caked over parts of them.
        repeat(9) { k ->
            val c = Offset(
                hub.x + dir * (noise(seed, k + 340) - 0.5f) * s * 0.9f,
                hub.y + (noise(seed, k + 350) - 0.45f) * s * 1.3f,
            )
            val r = s * (0.05f + noise(seed, k + 360) * 0.06f)
            drawPath(
                lumpy(c, r * 1.4f, r, seed + k + 340, lumps = 8),
                lerp(
                    earth,
                    earthDark,
                    noise(seed, k + 370) * 0.6f,
                ).faded(fade),
            )
        }
        // The butt of the trunk, where the roots all knot together.
        drawPath(lumpy(hub, s * 0.12f, s * 0.15f, seed + 7, lumps = 8), lerp(rootWood, Color.Black, 0.25f).faded(fade))
    }
    if (width > 0f) drawPath(plate, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    // Turf still on what used to be the ground's surface, on the trunk's side of it.
    val turf = lerp(solid, palette.mid, 0.3f).faded(fade)
    repeat(7) { k ->
        val a = PI.toFloat() * (0.55f + k * 0.12f)
        val at = Offset(hub.x + dir * cos(a) * 0.62f * 0.9f * s, hub.y - sin(a) * 0.92f * 0.9f * s)
        repeat(3) { b ->
            val lean = (noise(seed, k * 3 + b + 700) - 0.5f) * s * 0.2f - dir * s * 0.08f
            val tip = Offset(at.x + lean, at.y - s * (0.08f + noise(seed, k * 3 + b + 710) * 0.1f))
            drawPath(limb(at, (at + tip) / 2f, tip, s * 0.025f, s * 0.002f, steps = 4), turf)
        }
    }
    // Fine rootlets dangling off the rim.
    repeat(18) { k ->
        val at = rim[k * PLATE_POINTS / 18]
        if (at.y > base - s * 0.08f) return@repeat
        val out = at - hub
        val length = out.getDistance().coerceAtLeast(1f)
        val dx = out.x / length
        val dy = out.y / length
        val reach = s * (0.12f + noise(seed, k + 520) * 0.2f)
        val end = Offset(at.x + dx * reach * 0.6f, minOf(base, at.y + dy * reach * 0.4f + reach * 0.8f))
        val control = Offset(at.x + dx * reach * 0.7f, at.y + dy * reach * 0.3f)
        drawPath(limb(at, control, end, s * 0.018f, s * 0.003f, steps = 6), rootWood.faded(fade))
    }
    // Earth crumbled off it into a heap at its foot.
    repeat(6) { k ->
        val c = q(2.15f + (noise(seed, k + 600) - 0.5f) * 1.2f, 0.03f)
        val r = s * (0.07f + noise(seed, k + 610) * 0.07f)
        inked(
            lumpy(c, r, s * 0.05f, seed + k + 600, lumps = 7, flatBottom = true),
            earth.faded(fade),
            ink,
            width * 0.5f,
        )
    }
}

/** How many points go round a fallen tree's root plate. */
private const val PLATE_POINTS = 30

/** A closed outline through [points], each corner rounded off by [r]. */
private fun rounded(points: List<Offset>, r: Float): Path = Path().apply {
    fun toward(a: Offset, b: Offset): Offset {
        val d = b - a
        val length = d.getDistance()
        if (length == 0f) return a
        return a + d * (minOf(r, length / 2) / length)
    }
    toward(points[0], points[1]).let { moveTo(it.x, it.y) }
    for (i in 1..points.size) {
        val corner = points[i % points.size]
        val inTo = toward(corner, points[i - 1])
        val outOf = toward(corner, points[(i + 1) % points.size])
        lineTo(inTo.x, inTo.y)
        quadraticTo(corner.x, corner.y, outOf.x, outOf.y)
    }
    close()
}

/**
 * A curved shape tapering from [from] wide at [a] to [to] wide at [b], bending through [control]:
 * a root, a branch, a blade of grass.
 */
private fun limb(a: Offset, control: Offset, b: Offset, from: Float, to: Float, steps: Int = 10): Path {
    val left = ArrayList<Offset>(steps + 1)
    val right = ArrayList<Offset>(steps + 1)
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val u = 1 - t
        val at = a * (u * u) + control * (2 * u * t) + b * (t * t)
        val heading = (control - a) * (2 * u) + (b - control) * (2 * t)
        val length = heading.getDistance().takeIf { it > 0f } ?: 1f
        val half = (from + (to - from) * t) / 2
        val normal = Offset(-heading.y / length * half, heading.x / length * half)
        left += at + normal
        right += at - normal
    }
    return Path().apply {
        moveTo(left[0].x, left[0].y)
        for (pt in left.drop(1)) lineTo(pt.x, pt.y)
        for (pt in right.asReversed()) lineTo(pt.x, pt.y)
        close()
    }
}

/** Stones stacked into a little tower, each smaller than the one below. */
private fun DrawScope.drawCairn(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    light: Light,
    ink: Color,
    width: Float,
) {
    var bottom = base
    val sizes = listOf(0.5f, 0.42f, 0.34f, 0.27f, 0.2f)
    sizes.forEachIndexed { k, part ->
        val h = s * part * 0.45f
        val cx = x + (noise(seed, k) - 0.5f) * s * 0.12f
        val stone = lumpy(Offset(cx, bottom - h), s * part, h, seed + k, lumps = 8)
        shaded(stone, lerp(fill, Color.Black, noise(seed, k + 10) * 0.15f), light, cx + s * part * 0.2f, ink, width)
        bottom -= h * 1.8f
    }
}

/** A ring of stones round a dead fire, still smoking a little. */
private fun DrawScope.drawFireRing(
    x: Float,
    base: Float,
    s: Float,
    seed: Int,
    fill: Color,
    ink: Color,
    width: Float,
    palette: Palette,
    t: Float,
    fade: Float,
) {
    val rx = s * 1.9f
    val ry = s * 0.45f
    val centre = Offset(x, base - ry)
    drawOval(palette.ink.copy(alpha = 0.85f * fade), centre - Offset(rx * 0.8f, ry * 0.75f), Size(rx * 1.6f, ry * 1.5f))
    // An ember or two, barely alive.
    repeat(3) { k ->
        val flicker = 0.4f + 0.6f * sin(t * (2f + k) + k * 2.1f).coerceAtLeast(0f)
        val at = centre + Offset((noise(seed, k) - 0.5f) * rx, (noise(seed, k + 3) - 0.5f) * ry * 0.6f)
        drawCircle(Color(0xFFE0642A).copy(alpha = 0.6f * flicker * fade), s * 0.07f, at)
    }
    val stones = 10
    repeat(stones) { k ->
        val angle = k * 2 * PI.toFloat() / stones
        val at = centre + Offset(cos(angle) * rx, sin(angle) * ry)
        val r = s * (0.28f + noise(seed, k + 20) * 0.12f)
        inked(
            lumpy(at, r, r * 0.7f, seed + k, lumps = 7),
            lerp(fill, Color.Black, noise(seed, k) * 0.2f),
            ink,
            width * 0.6f,
        )
    }
    // Thin smoke drifting up.
    repeat(4) { k ->
        val rise = (t * 0.12f + k / 4f) % 1f
        val drift = sin(t * 0.7f + k) * s * 0.4f * rise
        drawCircle(
            lerp(palette.moon, Color.Gray, 0.6f).copy(alpha = 0.14f * (1 - rise) * fade),
            s * (0.3f + rise * 1.1f),
            Offset(x + drift, base - s * (0.6f + rise * 2.0f)),
        )
    }
}
