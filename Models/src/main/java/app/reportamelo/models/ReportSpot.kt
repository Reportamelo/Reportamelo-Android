package app.reportamelo.models

import kotlinx.serialization.Serializable

/** A place where something is already reported, without the details of the report. */
@Serializable
data class ReportSpot(
    val id: String,
    val lat: Double,
    val lng: Double
) {
    val coordinate: Coordinate
        get() = Coordinate(lat, lng)
}
