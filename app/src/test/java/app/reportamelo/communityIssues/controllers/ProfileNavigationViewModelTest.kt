package app.reportamelo.communityIssues.controllers

import app.reportamelo.communityIssues.datamodel.Report
import app.reportamelo.communityIssues.datamodel.ReportStates
import app.reportamelo.communityIssues.ui.screens.modals.ProfileDestinations
import app.reportamelo.models.Coordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class ProfileNavigationViewModelTest {

    private val report = Report(
        id = "r-1",
        coordinate = Coordinate(13.7013, -89.2244),
        address = "Av. Principal",
        title = "Bache",
        description = "Bache profundo",
        severityId = 1,
        statusId = 1,
        issueTypeId = 1,
        matterToSolveId = 1,
        cellIndex = "",
        createdAt = Date(0),
        reportState = ReportStates.MODIFYING
    )

    @Test
    fun `starts on the profile root`() {
        assertEquals(ProfileNavigationState(), ProfileNavigationViewModel().state.value)
    }

    @Test
    fun `back closes the wizard first and keeps my reports open`() {
        val navigation = ProfileNavigationViewModel()
        navigation.openDestination(ProfileDestinations.REPORTS)
        navigation.openModify(report)

        navigation.back()

        assertNull(navigation.state.value.reportToModify)
        assertEquals(ProfileDestinations.REPORTS, navigation.state.value.currentDestination)
    }

    @Test
    fun `back closes the timeline before the destination`() {
        val navigation = ProfileNavigationViewModel()
        navigation.openDestination(ProfileDestinations.REPORTS)
        navigation.openTimeline("r-1")

        navigation.back()
        assertNull(navigation.state.value.timelineReportId)
        assertEquals(ProfileDestinations.REPORTS, navigation.state.value.currentDestination)

        navigation.back()
        assertEquals(ProfileNavigationState(), navigation.state.value)
    }

    @Test
    fun `finishing the wizard returns to my reports`() {
        val navigation = ProfileNavigationViewModel()
        navigation.openDestination(ProfileDestinations.REPORTS)
        navigation.openModify(report)

        navigation.closeModify()

        assertEquals(
            ProfileNavigationState(currentDestination = ProfileDestinations.REPORTS),
            navigation.state.value
        )
    }

    @Test
    fun `pop to root drops the whole stack and opens the requested destination`() {
        val navigation = ProfileNavigationViewModel()
        navigation.openDestination(ProfileDestinations.REPORTS)
        navigation.openModify(report)
        navigation.openTimeline("r-1")

        navigation.popToRoot(ProfileDestinations.SETTINGS)

        assertEquals(
            ProfileNavigationState(currentDestination = ProfileDestinations.SETTINGS),
            navigation.state.value
        )
    }
}
