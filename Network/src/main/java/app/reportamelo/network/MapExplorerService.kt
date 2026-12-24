package app.reportamelo.network

import app.reportamelo.commons.Apis
import app.reportamelo.models.MapExplorerQueryParams
import app.reportamelo.models.MapExplorerReport
import app.reportamelo.models.ReportSpot
import app.reportamelo.models.SpotsQueryParams

open class MapExplorerService(
    private val client: ServiceClient = ServiceClient(
        baseURL = Apis.apiV1, 
        decoderType = DecoderType.MESSAGE_PACK
    )
) {
    open suspend fun reports(
        q: MapExplorerQueryParams,
        headers: Map<String, String> = emptyMap()
    ): List<MapExplorerReport> {
        return client.gets(
            path = "map-explorer/reports",
            query = q,
            headers = headers,
            withOAuth = false
        )
    }

    open suspend fun report(
        id: String,
        headers: Map<String, String> = emptyMap()
    ): MapExplorerReport {
        return client.get(
            path = "map-explorer/reports/$id",
            headers = headers,
            withOAuth = false
        )
    }

    /**
     * Places with reports around a point, without their details. It is the only response of the map
     * that comes as JSON: [ServiceClient] picks the decoder from its Content-Type.
     */
    open suspend fun spots(q: SpotsQueryParams): List<ReportSpot> {
        return client.gets(
            path = "map-explorer/spots",
            query = q,
            withOAuth = false
        )
    }
}
