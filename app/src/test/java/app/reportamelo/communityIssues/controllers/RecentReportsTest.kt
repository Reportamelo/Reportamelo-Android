package app.reportamelo.communityIssues.controllers

import app.reportamelo.models.MapExplorerReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The reports just sent from this device, on the map before the backend lists them. */
class RecentReportsTest {

    private val map = MapExplorerViewModel()

    private fun report(id: String, title: String = "Pothole") = MapExplorerReport(
        id = id,
        lat = 13.7264,
        lng = -89.1807,
        address = "Calle Principal",
        title = title,
        description = "A pothole was reported at this location.",
        severityId = 1,
        statusId = 1,
        issueTypeId = 1,
        matterToSolveId = 1,
        cellIndex = "",
        createdAtRaw = 0L,
        updatedAtRaw = 0L,
        userName = "",
        cityId = "city",
        shareUrl = "",
        reportContainer = "",
        profileId = ""
    )

    private val visibleIds get() = map.visibleReports.value.map { it.id }
    private val visibleTitles get() = map.visibleReports.value.map { it.title }

    @Test
    fun `the report being sent is replaced by the sent one`() {
        map.setReports(listOf(report("old")))

        map.showRecent(report("provisional"))
        assertEquals(listOf("old", "provisional"), visibleIds)

        map.showRecent(report("SV-1"), replacing = "provisional")
        assertEquals(listOf("old", "SV-1"), visibleIds)
    }

    @Test
    fun `a report that could not be sent leaves the map`() {
        map.showRecent(report("provisional"))
        map.removeRecent("provisional")
        assertTrue(visibleIds.isEmpty())
    }

    @Test
    fun `a recent report stays until the backend lists it`() {
        map.showRecent(report("SV-1"))

        // Another load of the map that still doesn't have it
        map.setReports(listOf(report("old")))
        assertEquals(listOf("old", "SV-1"), visibleIds)

        map.setReports(listOf(report("SV-1", title = "From the backend"), report("old")))
        assertEquals(listOf("From the backend", "Pothole"), visibleTitles)

        // From here on the filters of the backend apply to it
        map.setReports(emptyList())
        assertTrue(visibleIds.isEmpty())
    }

    @Test
    fun `only recent reports are updated`() {
        map.updateRecent(report("SV-1"))
        assertTrue(visibleIds.isEmpty())

        map.showRecent(report("SV-1"))
        map.updateRecent(report("SV-1", title = "Big pothole"))
        assertEquals(listOf("Big pothole"), visibleTitles)
    }
}
