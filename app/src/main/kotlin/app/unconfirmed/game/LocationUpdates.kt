package app.unconfirmed.game

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import app.unconfirmed.shared.GeoPoint
import app.unconfirmed.shared.LocationFix
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Every second while walking a case: walking is slow, so more fixes help the tracker see past the
// GPS noise.
private const val UPDATE_INTERVAL_MILLIS = 1_000L
private const val FASTEST_INTERVAL_MILLIS = 500L

// Everywhere else the game only needs to know roughly where the player is, for their state and
// the sky, so a fix every half minute, from Wi-Fi and cell towers where it can, is plenty.
private const val COARSE_INTERVAL_MILLIS = 30_000L
private const val COARSE_FASTEST_INTERVAL_MILLIS = 10_000L

// How long full GPS keeps trying for that first fix before leaving it to the low-power request,
// so a device indoors with no signal doesn't run its GPS the whole time the game is open.
private const val FIRST_FIX_BOOST_MILLIS = 120_000L

/**
 * Foreground location only: updates stop when collection stops. The caller ties collection
 * to the screen being visible, and must already hold the fine location permission. With
 * [precise], it's high-accuracy GPS every second, for walking; without, a low-power fix now and then,
 * with the GPS on only until the first fix.
 */
fun locationUpdates(context: Context, precise: Boolean): Flow<LocationFix> = if (precise) {
    rawLocationUpdates(context, precise = true)
} else {
    channelFlow {
        // A low-power request never turns the GPS on, so where Wi-Fi and cell towers can't place
        // the device (Google's location accuracy turned off, no network location, an emulator) no
        // fix would ever come. Full GPS runs alongside until the first fix from either, then stops.
        val firstFix = launch {
            withTimeoutOrNull(FIRST_FIX_BOOST_MILLIS) {
                send(rawLocationUpdates(context, precise = true).first())
            }
        }
        rawLocationUpdates(context, precise = false).collect { fix ->
            firstFix.cancel()
            send(fix)
        }
    }
}

private fun rawLocationUpdates(context: Context, precise: Boolean): Flow<LocationFix> = if (hasPlayServices(context)) {
    fusedLocationUpdates(context, precise)
} else {
    platformLocationUpdates(context, precise)
}

// Amazon Fire tablets and other devices without Google Play services have no fused provider.
private fun hasPlayServices(context: Context): Boolean =
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

@SuppressLint("MissingPermission")
private fun fusedLocationUpdates(context: Context, precise: Boolean): Flow<LocationFix> = callbackFlow {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val request = if (precise) {
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MILLIS)
            .setMinUpdateIntervalMillis(FASTEST_INTERVAL_MILLIS)
    } else {
        LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, COARSE_INTERVAL_MILLIS)
            .setMinUpdateIntervalMillis(COARSE_FASTEST_INTERVAL_MILLIS)
    }
        .setMinUpdateDistanceMeters(0f)
        .setGranularity(Granularity.GRANULARITY_FINE)
        .build()
    val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach { trySend(it.toFix()) }
        }
    }
    client.requestLocationUpdates(request, callback, Looper.getMainLooper())
    awaitClose { client.removeLocationUpdates(callback) }
}

/**
 * Android's own location service, for devices without Google Play services. It listens to GPS
 * and to the network provider too, since Fire tablets have no GPS and locate by Wi-Fi only.
 * The tracker weighs each fix by its accuracy, so the coarser network fixes can't drag it about.
 */
@SuppressLint("MissingPermission")
private fun platformLocationUpdates(context: Context, precise: Boolean): Flow<LocationFix> = callbackFlow {
    val manager = ContextCompat.getSystemService(context, LocationManager::class.java)
    val available = manager?.allProviders.orEmpty()
        .filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
    // A coarse fix leaves the GPS off when the network provider can give one.
    val providers = if (!precise && LocationManager.NETWORK_PROVIDER in available) {
        listOf(LocationManager.NETWORK_PROVIDER)
    } else {
        available
    }
    val request = if (precise) {
        LocationRequestCompat.Builder(UPDATE_INTERVAL_MILLIS)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            .setMinUpdateIntervalMillis(FASTEST_INTERVAL_MILLIS)
    } else {
        LocationRequestCompat.Builder(COARSE_INTERVAL_MILLIS)
            .setQuality(LocationRequestCompat.QUALITY_BALANCED_POWER_ACCURACY)
            .setMinUpdateIntervalMillis(COARSE_FASTEST_INTERVAL_MILLIS)
    }
        .setMinUpdateDistanceMeters(0f)
        .build()
    val listener = LocationListenerCompat { trySend(it.toFix()) }
    if (manager != null) {
        providers.forEach { provider ->
            LocationManagerCompat.requestLocationUpdates(manager, provider, request, listener, Looper.getMainLooper())
        }
    }
    awaitClose { manager?.let { LocationManagerCompat.removeUpdates(it, listener) } }
}

private fun Location.toFix() = LocationFix(
    point = GeoPoint(latitude, longitude),
    accuracyMeters = if (hasAccuracy()) accuracy.toDouble() else Double.MAX_VALUE,
    timeMillis = time,
    speedMetersPerSecond = if (hasSpeed()) speed.toDouble() else null,
    // Standing still, the bearing is noise, so the map shows no direction.
    bearingDegrees = if (hasBearing() && hasSpeed() && speed >= MIN_HEADING_SPEED) bearing.toDouble() else null,
    // Android 7 never reports speed accuracy, so there it is always null.
    speedAccuracyMetersPerSecond = if (LocationCompat.hasSpeedAccuracy(this)) {
        LocationCompat.getSpeedAccuracyMetersPerSecond(this).toDouble()
    } else {
        null
    },
)

private const val MIN_HEADING_SPEED = 0.5f
