package app.reportamelo.communityIssues.helpers.maps

import app.reportamelo.models.Coordinate
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.SphericalUtil
import com.google.maps.android.compose.CameraPositionState

fun Coordinate.toLatLng(): LatLng = LatLng(lat, lng)

/** Distance in meters. Unlike [distance], it doesn't need the Android framework (unit tests). */
fun Coordinate.distanceTo(other: Coordinate): Double =
    SphericalUtil.computeDistanceBetween(toLatLng(), other.toLatLng())

/** The circle of the map whose spots are requested. */
class SpotsArea(val center: Coordinate, radius: Double) {

    /** In meters. Out of these limits the endpoint answers with an empty list. */
    val radius: Double = radius.coerceIn(MIN_RADIUS, MAX_RADIUS)

    /** A wider area, so that small movements of the map don't need another request. */
    val widened: SpotsArea
        get() = SpotsArea(center, maxOf(radius * 2, WIDENED_MIN_RADIUS))

    operator fun contains(other: SpotsArea): Boolean =
        center.distanceTo(other.center) + other.radius <= radius

    companion object {
        const val MIN_RADIUS = 100.0
        const val MAX_RADIUS = 3_000.0
        private const val WIDENED_MIN_RADIUS = 500.0
    }
}

/** The circle that covers what the map is showing, corners included. Null until the map is ready. */
fun CameraPositionState.visibleSpotsArea(): SpotsArea? {
    val region = projection?.visibleRegion ?: return null
    val center = position.target
    val radius = listOf(region.farLeft, region.farRight, region.nearLeft, region.nearRight)
        .maxOf { corner -> SphericalUtil.computeDistanceBetween(center, corner) }
    return SpotsArea(Coordinate(center.latitude, center.longitude), radius)
}
