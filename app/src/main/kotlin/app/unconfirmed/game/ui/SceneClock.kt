package app.unconfirmed.game.ui

import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * The least time between the scene's ticks: about 30 a second, which is plenty for wind and weather.
 * A little under a 30th of a second, so on a 60 Hz screen it's every other frame, evenly.
 */
private const val TICK_NANOS = 30_000_000L

/** With animations turned off, how often the walk is still checked, though nothing sways. */
private const val STILL_TICK_MILLIS = 250L

/**
 * One clock for the scene and everything drawn over it. Each tick moves [seconds] on and runs
 * the [onTick] work in the same frame, so the layers all redraw together, about 30 times a
 * second, rather than each on its own beat. Between ticks nothing is redrawn.
 */
class SceneClock internal constructor(val animated: Boolean) {
    /** Seconds since the scene started, or 0 throughout with animations off. Read it while drawing. */
    var seconds by mutableFloatStateOf(0f)
        private set

    private val ticks = ArrayList<(Float) -> Unit>()

    /** Runs [work] on every tick, given the seconds since the last one, until the returned undo is called. */
    fun onTick(work: (Float) -> Unit): () -> Unit {
        ticks += work
        return { ticks -= work }
    }

    internal fun tick(now: Float, step: Float) {
        if (animated) seconds = now
        ticks.toList().forEach { it(step) }
    }
}

/**
 * A [SceneClock] that runs while it's on screen. With the phone's animations turned off it still
 * ticks a few times a second, so walking moves the scene on, but nothing else moves.
 */
@Composable
fun rememberSceneClock(): SceneClock {
    val context = LocalContext.current
    val clock = remember {
        SceneClock(
            animated = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) != 0f,
        )
    }
    LaunchedEffect(clock) {
        val start = withFrameNanos { it }
        var last = start
        while (isActive) {
            if (clock.animated) {
                // The work is done inside the frame, so whatever it changes is drawn in that frame.
                // It waits frame by frame rather than sleeping, since a sleep of a 30th of a second
                // wakes just after a frame and misses it, so ticks came 20 to 30 times a second,
                // unevenly, and the scene judders. Frames with no tick change nothing, so nothing
                // is redrawn for them.
                withFrameNanos { now ->
                    if (now - last >= TICK_NANOS) {
                        clock.tick((now - start) / 1e9f, ((now - last) / 1e9f).coerceAtMost(0.1f))
                        last = now
                    }
                }
            } else {
                delay(STILL_TICK_MILLIS)
                clock.tick(0f, STILL_TICK_MILLIS / 1000f)
            }
        }
    }
    WatchFrames()
    return clock
}

/**
 * While the scene is on screen, times each frame from start to finish and lightens the scenery for
 * good if this device plainly can't keep up: see [SceneDetail] and [FrameWatch]. A frame's whole
 * time counts, not just how often frames come, since a slow device can keep frames coming while
 * each one arrives late, which is what shows as stutter.
 */
@Composable
private fun WatchFrames() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        if (SceneDetail.light) return@DisposableEffect onDispose {}
        val watch = FrameWatch()
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val seconds = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1e9f
            if (!SceneDetail.light && watch.note(seconds)) SceneDetail.light = true
        }
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
        onDispose { window.removeOnFrameMetricsAvailableListener(listener) }
    }
}

/** Runs [work] on each of [clock]'s ticks while this is on screen. */
@Composable
fun OnSceneTick(clock: SceneClock, work: (Float) -> Unit) {
    val latest by rememberUpdatedState(work)
    DisposableEffect(clock) {
        val stop = clock.onTick { latest(it) }
        onDispose { stop() }
    }
}
