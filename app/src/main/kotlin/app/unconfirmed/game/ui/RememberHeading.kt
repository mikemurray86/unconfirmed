package app.unconfirmed.game.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** How much of each new reading to take. Lower is steadier but slower to follow a turn. */
private const val SMOOTHING = 0.15f

/**
 * The smallest turn passed on, in degrees: a few pixels of the scene, too little to see as a jump,
 * but enough to ignore the jitter of a phone held still.
 */
private const val MIN_TURN_DEGREES = 0.25

/** Below this, the back of the phone is pointing too far up or down to give a heading. */
private const val MIN_LEVEL = 0.45f

/**
 * Which way the player is facing, clockwise from north, from the phone's rotation sensor. Held up
 * like a camera, it's the way the back of the phone points. Held flat, it's the way the top points.
 * Only listens while the screen is resumed. Phones with no rotation sensor fall back to
 * [fallbackDegrees], normally the GPS direction of travel, and null means nobody knows yet.
 */
@Composable
fun rememberHeading(fallbackDegrees: Double?): Double? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val sensors = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val rotation = remember { sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    var heading by remember { mutableStateOf<Double?>(null) }
    val display = remember { ContextCompat.getDisplayOrDefault(context) }

    DisposableEffect(lifecycle, rotation) {
        if (rotation == null) return@DisposableEffect onDispose {}
        val matrix = FloatArray(9)
        // Smoothed as a direction, not an angle, so turning through north doesn't spin it round.
        var east = 0f
        var north = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                // Columns of the matrix are the phone's axes in world terms: x east, y north, z up.
                var x = -matrix[2]
                var y = -matrix[5]
                if (hypot(x, y) < MIN_LEVEL) {
                    // Flat, it's the top of the screen that points the way, and with the phone on
                    // its side that's one of the phone's long edges rather than its top.
                    val (right, up) = screenUp(display.rotation)
                    x = right * matrix[0] + up * matrix[1]
                    y = right * matrix[3] + up * matrix[4]
                }
                val length = hypot(x, y).takeIf { it > 0f } ?: return
                east += (x / length - east) * SMOOTHING
                north += (y / length - north) * SMOOTHING
                val next = (Math.toDegrees(atan2(east, north).toDouble()) + 360.0) % 360.0
                // A phone held still still twitches by a hair. Only a real turn is passed on, so
                // the screen isn't rebuilt and redrawn for changes nobody could see.
                val last = heading
                if (last == null || abs(turnDegrees(last, next)) >= MIN_TURN_DEGREES) heading = next
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME ->
                    sensors.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
                Lifecycle.Event.ON_PAUSE -> sensors.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            sensors.unregisterListener(listener)
        }
    }
    return if (rotation == null) fallbackDegrees else heading
}

/**
 * Whether this device can tell which way it's facing. Older and cheaper tablets, like early Fire
 * tablets, have only an accelerometer and no rotation sensor.
 */
@Composable
fun rememberHasRotationSensor(): Boolean {
    val context = LocalContext.current
    return remember {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    }
}

/**
 * Which way the top of the screen points, in the phone's own axes, as how much of its right edge
 * and how much of its top edge, for the display's [rotation].
 */
private fun screenUp(rotation: Int): Pair<Float, Float> = when (rotation) {
    Surface.ROTATION_90 -> 1f to 0f
    Surface.ROTATION_180 -> 0f to -1f
    Surface.ROTATION_270 -> -1f to 0f
    else -> 0f to 1f
}

/** The signed turn from [from] to [to], in degrees from -180 to 180. */
fun turnDegrees(from: Double, to: Double): Double {
    val diff = (to - from) % 360.0
    return when {
        diff > 180.0 -> diff - 360.0
        diff < -180.0 -> diff + 360.0
        else -> diff
    }
}
