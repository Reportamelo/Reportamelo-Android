package app.reportamelo.models

import kotlinx.serialization.Serializable

@Serializable
data class SpotsQueryParams(
    val lat: Double,
    val lng: Double,
    val radius: Int,
    val unit: String = "m"
)
