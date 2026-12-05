package app.unconfirmed.shared

import java.io.DataInputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One state's outline: rings of alternating longitude and latitude, in degrees. Rings are outer
 * edges and lakes alike, so a point is in the state when it's inside an odd number of them.
 */
class StateShape(val code: String, val rings: List<DoubleArray>) {
    val west = rings.minOf { ring -> ring.evens().min() }
    val east = rings.maxOf { ring -> ring.evens().max() }
    val south = rings.minOf { ring -> ring.odds().min() }
    val north = rings.maxOf { ring -> ring.odds().max() }

    fun contains(lon: Double, lat: Double): Boolean =
        lon in west..east && lat in south..north && rings.count { insideRing(it, lon, lat) } % 2 == 1
}

/**
 * The US states' borders, shipped with the game (see tools/state_borders.py), so the game can say
 * which state the player is in with no geocoder and no connection, on any device.
 */
object StateBorders {
    val shapes: List<StateShape> by lazy { load() }

    /** How far off every border a point can be and still count as in the nearest state. */
    private const val NEAR_METERS = 10_000.0

    /**
     * The two-letter code of the state [point] is in, or null outside the United States. A point
     * just off the simplified coast, on a pier or a small island the borders leave out, counts as
     * in the nearest state.
     */
    fun stateAt(point: GeoPoint): String? {
        // The Aleutians past 180 degrees are stored west of it, as Alaska is one piece.
        val lon = if (point.lon > 0) point.lon - 360 else point.lon
        shapes.firstOrNull { it.contains(lon, point.lat) }?.let { return it.code }
        val metersPerDegreeLat = 111_320.0
        val metersPerDegreeLon = metersPerDegreeLat * cos(point.lat * PI / 180)
        val margin = NEAR_METERS / metersPerDegreeLat * 2
        var best: String? = null
        var bestMeters = NEAR_METERS
        for (shape in shapes) {
            if (lon < shape.west - margin * 3 || lon > shape.east + margin * 3) continue
            if (point.lat < shape.south - margin || point.lat > shape.north + margin) continue
            for (ring in shape.rings) {
                val meters = distanceToRing(ring, lon, point.lat, metersPerDegreeLon, metersPerDegreeLat)
                if (meters < bestMeters) {
                    bestMeters = meters
                    best = shape.code
                }
            }
        }
        return best
    }

    private fun load(): List<StateShape> {
        val stream = StateBorders::class.java.getResourceAsStream("/state_borders.bin")
            ?: error("state_borders.bin is missing. Run tools/state_borders.py")
        return DataInputStream(stream.buffered()).use { input ->
            val magic = ByteArray(4).also(input::readFully)
            check(String(magic, Charsets.US_ASCII) == "USST" && input.readUnsignedByte() == 1) {
                "state_borders.bin isn't a version this game reads"
            }
            List(input.readUnsignedShort()) {
                val code = String(ByteArray(2).also(input::readFully), Charsets.US_ASCII)
                val rings = List(input.readUnsignedShort()) {
                    DoubleArray(input.readUnsignedShort() * 2) { input.readInt() / 1e5 }
                }
                StateShape(code, rings)
            }
        }
    }
}

/**
 * Where each state goes on a map for picking one: the lower 48 in an equal-area projection, with
 * Alaska and Hawaii in insets along the bottom left, as US maps usually show them. Coordinates run
 * from 0 to 1 across, and from 0 to [aspect] down, with north up.
 */
object StateMap {
    class Outline(val code: String, val rings: List<FloatArray>) {
        val left = rings.minOf { ring -> ring.evens().min().toDouble() }.toFloat()
        val right = rings.maxOf { ring -> ring.evens().max().toDouble() }.toFloat()
        val top = rings.minOf { ring -> ring.odds().min().toDouble() }.toFloat()
        val bottom = rings.maxOf { ring -> ring.odds().max().toDouble() }.toFloat()

        fun contains(x: Float, y: Float): Boolean = x in left..right &&
            y in top..bottom &&
            rings.count { insideRing(it.toDoubles(), x.toDouble(), y.toDouble()) } % 2 == 1
    }

    /** The states players can pick from. DC is too small to tap, so it's left off. */
    val outlines: List<Outline> get() = layout.first

    /** How tall the map is for each unit across. */
    val aspect: Float get() = layout.second

    private val layout: Pair<List<Outline>, Float> by lazy { layOut() }

    /**
     * The state at ([x], [y]) on the map, or the nearest within [slop], so small states can be hit
     * with a finger. Null when the tap isn't near any state.
     */
    fun stateAt(x: Float, y: Float, slop: Float): String? {
        outlines.firstOrNull { it.contains(x, y) }?.let { return it.code }
        var best: String? = null
        var bestDistance = slop.toDouble()
        for (outline in outlines) {
            if (x < outline.left - slop || x > outline.right + slop) continue
            if (y < outline.top - slop || y > outline.bottom + slop) continue
            for (ring in outline.rings) {
                val distance = distanceToRing(ring.toDoubles(), x.toDouble(), y.toDouble(), 1.0, 1.0)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = outline.code
                }
            }
        }
        return best
    }

    /** Where a state's label or marker sits: the middle of its bounds. */
    fun centerOf(code: String): Pair<Float, Float>? = outlines.firstOrNull { it.code == code }?.let {
        (it.left + it.right) / 2 to (it.top + it.bottom) / 2
    }

    private fun layOut(): Pair<List<Outline>, Float> {
        val shapes = StateBorders.shapes.filter { it.code in STATE_NAMES }
        val lower48 = Albers(29.5, 45.5, 37.5, -96.0)
        val alaska = Albers(55.0, 65.0, 50.0, -154.0)
        val hawaii = Albers(8.0, 18.0, 3.0, -157.0)
        fun project(shape: StateShape): List<DoubleArray> {
            val albers = when (shape.code) {
                "AK" -> alaska
                "HI" -> hawaii
                else -> lower48
            }
            return shape.rings.map { ring ->
                DoubleArray(ring.size).also { out ->
                    for (i in ring.indices step 2) {
                        val (x, y) = albers.project(ring[i], ring[i + 1])
                        out[i] = x
                        out[i + 1] = -y
                    }
                }
            }
        }

        val projected = shapes.associate { it.code to project(it) }
        val main = projected.filterKeys { it != "AK" && it != "HI" }.values.flatten()
        val mainBox = Box.of(main)
        // Alaska shrinks to about a fifth of the map's width, and Hawaii's islands get a little
        // under a tenth, both tucked under the southwest like on a classroom map.
        val placed = projected.mapValues { (code, rings) ->
            when (code) {
                "AK" -> place(rings, mainBox, width = 0.2, left = 0.0, bottomBelow = 0.08)
                "HI" -> place(rings, mainBox, width = 0.09, left = 0.21, bottomBelow = 0.04)
                else -> rings
            }
        }
        val all = Box.of(placed.values.flatten())
        val scale = 1.0 / all.width
        val outlines = placed.map { (code, rings) ->
            Outline(
                code,
                rings.map { ring ->
                    FloatArray(ring.size) { i ->
                        (if (i % 2 == 0) (ring[i] - all.left) else (ring[i] - all.top)).times(scale).toFloat()
                    }
                },
            )
        }.sortedBy { it.code }
        return outlines to (all.height * scale).toFloat()
    }

    /** Scales [rings] to [width] of [main]'s width, at [left] across, its bottom [bottomBelow] under main's. */
    private fun place(
        rings: List<DoubleArray>,
        main: Box,
        width: Double,
        left: Double,
        bottomBelow: Double,
    ): List<DoubleArray> {
        val box = Box.of(rings)
        val scale = main.width * width / box.width
        val x0 = main.left + main.width * left
        val y1 = main.bottom + main.width * bottomBelow
        return rings.map { ring ->
            DoubleArray(ring.size) { i ->
                if (i % 2 == 0) x0 + (ring[i] - box.left) * scale else y1 - (box.bottom - ring[i]) * scale
            }
        }
    }

    private class Box(val left: Double, val top: Double, val right: Double, val bottom: Double) {
        val width get() = right - left
        val height get() = bottom - top

        companion object {
            fun of(rings: List<DoubleArray>) = Box(
                rings.minOf { it.evens().min() },
                rings.minOf { it.odds().min() },
                rings.maxOf { it.evens().max() },
                rings.maxOf { it.odds().max() },
            )
        }
    }

    /** Albers equal-area conic, on a sphere, which is plenty for a map to tap on. */
    private class Albers(lat1: Double, lat2: Double, lat0: Double, private val lon0: Double) {
        private val n = (sin(lat1.rad) + sin(lat2.rad)) / 2
        private val c = cos(lat1.rad).let { it * it } + 2 * n * sin(lat1.rad)
        private val rho0 = sqrt(c - 2 * n * sin(lat0.rad)) / n

        fun project(lon: Double, lat: Double): Pair<Double, Double> {
            val rho = sqrt(c - 2 * n * sin(lat.rad)) / n
            val theta = n * (lon - lon0).rad
            return rho * sin(theta) to rho0 - rho * cos(theta)
        }

        private val Double.rad get() = this * PI / 180
    }
}

private fun DoubleArray.evens() = filterIndexed { i, _ -> i % 2 == 0 }

private fun DoubleArray.odds() = filterIndexed { i, _ -> i % 2 == 1 }

private fun FloatArray.evens() = filterIndexed { i, _ -> i % 2 == 0 }

private fun FloatArray.odds() = filterIndexed { i, _ -> i % 2 == 1 }

private fun FloatArray.toDoubles() = DoubleArray(size) { this[it].toDouble() }

/** Even-odd test of ([x], [y]) against a ring of alternating x and y. */
private fun insideRing(ring: DoubleArray, x: Double, y: Double): Boolean {
    var inside = false
    var j = ring.size - 2
    for (i in ring.indices step 2) {
        val xi = ring[i]
        val yi = ring[i + 1]
        val xj = ring[j]
        val yj = ring[j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

/** The shortest distance from ([x], [y]) to the edge of [ring], with each axis scaled first. */
private fun distanceToRing(ring: DoubleArray, x: Double, y: Double, scaleX: Double, scaleY: Double): Double {
    var best = Double.MAX_VALUE
    var j = ring.size - 2
    for (i in ring.indices step 2) {
        val ax = (ring[j] - x) * scaleX
        val ay = (ring[j + 1] - y) * scaleY
        val bx = (ring[i] - x) * scaleX
        val by = (ring[i + 1] - y) * scaleY
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else max(0.0, min(1.0, -(ax * dx + ay * dy) / lengthSquared))
        best = min(best, hypot(ax + t * dx, ay + t * dy))
        j = i
    }
    return best
}
