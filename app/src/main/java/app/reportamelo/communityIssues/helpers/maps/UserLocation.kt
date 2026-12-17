package app.reportamelo.communityIssues.helpers.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import app.reportamelo.models.Coordinate
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

private const val MaxLocationAgeMillis = 30_000L
private const val LocationTimeoutMillis = 10_000L

/** Precise or approximate: either one is enough to center the map. */
fun Context.hasLocationPermission(): Boolean =
    listOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ).any {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

/**
 * Device location: a fix from the last seconds if there is one, otherwise a fresh one, otherwise
 * the last known. [onResult] gets `null` when none is available (no permission, location turned
 * off, no signal) and always runs on the main thread.
 */
@SuppressLint("MissingPermission")
fun requestUserLocation(context: Context, onResult: (Coordinate?) -> Unit) {
    if (!context.hasLocationPermission()) {
        onResult(null)
        return
    }
    val client = LocationServices.getFusedLocationProviderClient(context)
    val request = CurrentLocationRequest.Builder()
        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
        .setMaxUpdateAgeMillis(MaxLocationAgeMillis)
        .setDurationMillis(LocationTimeoutMillis)
        .build()

    client.getCurrentLocation(request, null).addOnCompleteListener { current ->
        val location = if (current.isSuccessful) current.result else null
        if (location != null) {
            onResult(Coordinate(lat = location.latitude, lng = location.longitude))
        } else {
            client.lastLocation.addOnCompleteListener { last ->
                val lastKnown = if (last.isSuccessful) last.result else null
                onResult(lastKnown?.let { Coordinate(lat = it.latitude, lng = it.longitude) })
            }
        }
    }
}
