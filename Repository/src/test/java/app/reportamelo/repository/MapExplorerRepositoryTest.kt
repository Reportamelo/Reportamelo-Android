package app.reportamelo.repository

import app.reportamelo.commons.CommonIntercommunicationErrors
import app.reportamelo.models.Coordinate
import app.reportamelo.models.GenericResponse
import app.reportamelo.models.MapExplorerQueryParams
import app.reportamelo.models.MapExplorerReport
import app.reportamelo.models.ReportSpot
import app.reportamelo.models.SpotsQueryParams
import app.reportamelo.network.MapExplorerService
import app.reportamelo.network.ServiceError
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class MapExplorerRepositoryTest {

    private lateinit var originalService: MapExplorerService

    @Before
    fun setUp() {
        originalService = MapExplorerRepository.service
    }

    @After
    fun tearDown() {
        MapExplorerRepository.service = originalService
    }

    @Test
    fun `reportsByLocation forwards query and headers to MapExplorerService`() = runTest {
        var capturedQuery: MapExplorerQueryParams? = null
        var capturedHeaders: Map<String, String>? = null
        val sampleReport = MapExplorerReport(
            id = "SV-SSC-20260907-Dhly4eZs2nVGJ2gY",
            lat = 13.7269865,
            lng = -89.1809165,
            address = "Area Urbana, Cuscatancingo, San Salvador, El Salvador",
            title = "Baches",
            description = "Baches",
            severityId = 1,
            statusId = 2,
            issueTypeId = 1,
            matterToSolveId = 1,
            cellIndex = "8f6d75db4a21d12",
            createdAtRaw = 1788768837882L,
            updatedAtRaw = 1788768889064L,
            userName = "tests.reportamelo",
            cityId = "577119db-c0d2-474a-98fa-d58c8a7e307f",
            shareUrl = "/Dhly4eZs2nVGJ2gY/report/20260907/SSC/SV/baches",
            reportContainer = "d8dcd05d-71be-45b3-bd65-d50af060c5da",
            profileId = "1eEWAXwkcmYnUog",
            ocl = "65GPRHC+QC",
            observations = "Las imágenes muestran claramente los baches reportados."
        )

        MapExplorerRepository.service = object : MapExplorerService() {
            override suspend fun reports(
                q: MapExplorerQueryParams,
                headers: Map<String, String>
            ): List<MapExplorerReport> {
                capturedQuery = q
                capturedHeaders = headers
                return listOf(sampleReport)
            }
        }

        val query = MapExplorerQueryParams(
            lat = 13.7269865,
            lng = -89.1809165,
            radius = 600,
            issueTypeIds = listOf(1),
            severityIds = listOf(1),
            statusIds = listOf(2, 3)
        )

        val result = MapExplorerRepository.reportsByLocation(
            query = query,
            cityId = "577119db-c0d2-474a-98fa-d58c8a7e307f"
        )

        assertEquals(1, result.size)
        assertEquals(sampleReport, result[0])
        // The status filter of the map chips must reach the service
        assertEquals(query, capturedQuery)
        assertEquals("SV", capturedHeaders?.get("CountryCode"))
        assertEquals("577119db-c0d2-474a-98fa-d58c8a7e307f", capturedHeaders?.get("CityId"))
    }

    @Test(expected = CommonIntercommunicationErrors.InvalidPetition::class)
    fun `reportsByLocation maps BadRequest to InvalidPetition`() = runTest {
        MapExplorerRepository.service = object : MapExplorerService() {
            override suspend fun reports(
                q: MapExplorerQueryParams,
                headers: Map<String, String>
            ): List<MapExplorerReport> {
                throw ServiceError.BadRequest(GenericResponse(message = "Invalid", code = "INVALID_QUERY"))
            }
        }

        MapExplorerRepository.reportsByLocation(
            query = MapExplorerQueryParams(
                lat = 13.7269865,
                lng = -89.1809165,
                radius = 600,
                issueTypeIds = listOf(1),
                severityIds = listOf(1),
                statusIds = emptyList()
            ),
            cityId = "city-1"
        )
    }

    private fun serviceFailingReportWith(error: Exception) = object : MapExplorerService() {
        override suspend fun report(id: String, headers: Map<String, String>): MapExplorerReport {
            throw error
        }
    }

    @Test(expected = CommonIntercommunicationErrors.NotFound::class)
    fun `report maps NotFound so a deep link to a missing report is reported as such`() = runTest {
        MapExplorerRepository.service = serviceFailingReportWith(ServiceError.NotFound)

        MapExplorerRepository.report("SV-SSC-20260906-40nPehqkecslz7GJ", "SV", "")
    }

    @Test(expected = CommonIntercommunicationErrors.InvalidPetition::class)
    fun `report maps BadRequest to InvalidPetition`() = runTest {
        MapExplorerRepository.service = serviceFailingReportWith(
            ServiceError.BadRequest(GenericResponse(message = "Invalid", code = "INVALID_ID"))
        )

        MapExplorerRepository.report("invalid", "SV", "")
    }

    @Test
    fun `report forwards the id and headers to MapExplorerService`() = runTest {
        var capturedId: String? = null
        var capturedHeaders: Map<String, String>? = null
        MapExplorerRepository.service = object : MapExplorerService() {
            override suspend fun report(id: String, headers: Map<String, String>): MapExplorerReport {
                capturedId = id
                capturedHeaders = headers
                throw ServiceError.NotFound
            }
        }

        runCatching { MapExplorerRepository.report("SV-SSC-20260906-40nPehqkecslz7GJ", "SV", "") }

        assertEquals("SV-SSC-20260906-40nPehqkecslz7GJ", capturedId)
        assertEquals("SV", capturedHeaders?.get("CountryCode"))
        assertEquals("", capturedHeaders?.get("CityId"))
    }

    @Test
    fun `spots forwards the area in meters to MapExplorerService`() = runTest {
        var capturedQuery: SpotsQueryParams? = null
        val spot = ReportSpot("SV-SSC-20261124-26ApigD0YjTEwGQS", 13.7264, -89.1807)
        MapExplorerRepository.service = object : MapExplorerService() {
            override suspend fun spots(q: SpotsQueryParams): List<ReportSpot> {
                capturedQuery = q
                return listOf(spot)
            }
        }

        val result = MapExplorerRepository.spots(Coordinate(13.7265, -89.1808), radiusMeters = 500)

        assertEquals(listOf(spot), result)
        assertEquals(SpotsQueryParams(13.7265, -89.1808, 500, unit = "m"), capturedQuery)
    }
}
