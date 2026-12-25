package app.reportamelo.network

import app.reportamelo.commons.CreationMode
import app.reportamelo.models.Report
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

class ReportsServiceTest {

    private lateinit var server: HttpServer
    private var sent = JsonObject(emptyMap())

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            sent = Json.parseToJsonElement(exchange.requestBody.bufferedReader().readText()).jsonObject
            val bytes = "{}".toByteArray()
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

    private fun create(mode: CreationMode?) = runBlocking {
        val service = ReportsService(ServiceClient(baseURL = "http://127.0.0.1:${server.address.port}/v1"))
        // Only the request matters: the answer of the test server isn't a real one
        runCatching { service.createReport(Report(creationMode = mode), emptyMap()) }
        sent["creationMode"]
    }

    @Test
    fun `tells the backend how the report was created`() {
        assertEquals(JsonPrimitive("express"), create(CreationMode.EXPRESS))
        assertEquals(JsonPrimitive("full"), create(CreationMode.FULL))
        assertEquals(JsonNull, create(null))
    }
}
