package app.reportamelo.network

import app.reportamelo.models.ReportSpot
import app.reportamelo.models.SpotsQueryParams
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class MapExplorerServiceTest {

    private lateinit var server: HttpServer
    private var requestedUri: String? = null
    private var response = "[]"

    private val service by lazy {
        // Same client as MapExplorerRepository: the rest of the map comes as MessagePack
        MapExplorerService(
            ServiceClient(
                baseURL = "http://127.0.0.1:${server.address.port}/v1",
                decoderType = DecoderType.MESSAGE_PACK
            )
        )
    }

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requestedUri = exchange.requestURI.toString()
            val bytes = response.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `spots sends the area and decodes the JSON response`() = runBlocking {
        response = """[{"id":"SV-SSC-20261124-26ApigD0YjTEwGQS","lat":13.7264,"lng":-89.1807}]"""

        val spots = service.spots(SpotsQueryParams(lat = 13.7264, lng = -89.1807, radius = 500))

        assertEquals("/v1/map-explorer/spots?lat=13.7264&lng=-89.1807&radius=500&unit=m", requestedUri)
        assertEquals(listOf(ReportSpot("SV-SSC-20261124-26ApigD0YjTEwGQS", 13.7264, -89.1807)), spots)
    }

    @Test
    fun `spots accepts an area without reports`() = runBlocking {
        assertEquals(emptyList<ReportSpot>(), service.spots(SpotsQueryParams(13.7264, -89.1807, 500)))
    }
}
