package app.reportamelo.repository

import app.reportamelo.models.*
import app.reportamelo.commons.*
import app.reportamelo.network.*
import app.reportamelo.network.MapExplorerService

object MapExplorerRepository {

    var service: MapExplorerService = MapExplorerService(
        ServiceClient(
            baseURL = Apis.apiV1,
            decoderType = DecoderType.MESSAGE_PACK
        )
    )

    // Forwards the whole query, like iOS MapExplorerRepository.listReportsStream(for:): the status
    // filter of the map chips travels in statusIds
    suspend fun reportsByLocation(query: MapExplorerQueryParams, cityId: String): List<MapExplorerReport> {
        return try {
            service.reports(query, mapOf("CountryCode" to "SV", "CityId" to cityId))
        } catch (e: ServiceError.BadRequest) {
            throw CommonIntercommunicationErrors.InvalidPetition(e.response.code)
        } catch (e: Exception) {
            throw CommonIntercommunicationErrors.GenericError(e.message ?: "")
        }
    }

    /** Places already reported around [center]. The endpoint only accepts from 100 to 3000 meters. */
    suspend fun spots(center: Coordinate, radiusMeters: Int): List<ReportSpot> {
        return service.spots(SpotsQueryParams(lat = center.lat, lng = center.lng, radius = radiusMeters))
    }

    suspend fun report(id: String, countryCode: String, cityId: String): MapExplorerReport {
        return try {
            service.report(id, mapOf("CountryCode" to countryCode, "CityId" to cityId))
        } catch (e: ServiceError.BadRequest) {
            throw CommonIntercommunicationErrors.InvalidPetition(e.response.code)
        } catch (e: ServiceError.NotFound) {
            // A shared link to a report that no longer exists (DeepLinkRouter tells the user)
            throw CommonIntercommunicationErrors.NotFound
        } catch (e: ServiceError.ServerError) {
            throw CommonIntercommunicationErrors.ServerError(e.code)
        } catch (e: ServiceError.NetworkError) {
            throw CommonIntercommunicationErrors.NetworkError(e.message ?: "")
        } catch (e: Exception) {
            throw CommonIntercommunicationErrors.GenericError(e.message ?: "")
        }
    }
}
