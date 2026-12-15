package app.reportamelo.communityIssues.helpers

import app.reportamelo.communityIssues.ui.screens.modals.ProfileDestinations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Port of iOS `ProfileRouter`: lets code outside the profile tab (e.g. a push notification tap)
 * drive the profile's navigation stack. The request stays in [request] until the profile tab's
 * `UserProfileScreen` is on screen and consumes it, so it survives the tab switch.
 */
class ProfileRouter internal constructor() {
    companion object {
        val shared = ProfileRouter()
    }

    /** Where the profile stack must go. `destination == null` means its root. */
    data class Request(val destination: ProfileDestinations?)

    private val _request = MutableStateFlow<Request?>(null)
    val request: StateFlow<Request?> = _request.asStateFlow()

    fun popToRoot() {
        _request.value = Request(destination = null)
    }

    /** Opens [destination] on top of the profile root, closing whatever was open. */
    fun goTo(destination: ProfileDestinations) {
        _request.value = Request(destination)
    }

    fun consume() {
        _request.value = null
    }
}
