package app.reportamelo.communityIssues.controllers

import app.reportamelo.commons.utils.*
import app.reportamelo.models.Coordinate
import app.reportamelo.communityIssues.datamodel.*

import app.reportamelo.commons.*
import app.reportamelo.models.*

import app.reportamelo.repository.*
import app.reportamelo.network.services.*
import app.reportamelo.network.*

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
// import app.reportamelo.models.*

// import app.reportamelo.network.services.*
// import app.reportamelo.repository.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.helpers.MapFocusRequest
import app.reportamelo.communityIssues.helpers.localized


data class IssueMarker(
    val id: String,
    val title: String,
    val description: String,
    val status: Int,
    val coordinate: Coordinate
)

class MapExplorerViewModel : ViewModel() {
    companion object {
        val shared = MapExplorerViewModel()

        /** Acercamiento usado al enfocar un reporte concreto. Espejo de iOS `openInMaps`. */
        const val FOCUS_LATITUDE_DELTA = 0.000392298826163122953
        const val FOCUS_LONGITUDE_DELTA = 0.0003914447804127257768
    }

    var authViewModel: AuthViewModel? = null
    var settings: SettingsStore? = null

    private val _reports = MutableStateFlow<List<MapExplorerReport>>(emptyList())
    val reports: StateFlow<List<MapExplorerReport>> = _reports.asStateFlow()

    /** Sent from this device and not listed by the backend yet: it waits for them to be validated. */
    private val recentReports = mutableListOf<MapExplorerReport>()

    private val _visibleReports = MutableStateFlow<List<MapExplorerReport>>(emptyList())

    /** What the map shows: the reports of the backend plus the ones just sent from this device. */
    val visibleReports: StateFlow<List<MapExplorerReport>> = _visibleReports.asStateFlow()

    /** Once the backend lists a report it is no longer a recent one, and its filters apply to it. */
    internal fun setReports(reports: List<MapExplorerReport>) {
        val listedIds = reports.mapTo(HashSet()) { it.id }
        recentReports.removeAll { it.id in listedIds }
        _reports.value = reports
        refreshVisibleReports()
    }

    /**
     * Shows a report on the map before the backend lists it.
     *
     * @param replacing id it had while it was being sent.
     */
    fun showRecent(report: MapExplorerReport, replacing: String? = null) {
        recentReports.removeAll { it.id == report.id || it.id == replacing }
        recentReports.add(report)
        refreshVisibleReports()
    }

    /** Only the recent ones: the rest are updated by the backend. */
    fun updateRecent(report: MapExplorerReport) {
        val index = recentReports.indexOfFirst { it.id == report.id }
        if (index == -1) return
        recentReports[index] = report
        refreshVisibleReports()
    }

    fun removeRecent(id: String) {
        if (recentReports.removeAll { it.id == id }) refreshVisibleReports()
    }

    private fun refreshVisibleReports() {
        _visibleReports.value = _reports.value + recentReports
    }

    private val _hasCenteredOnUser = MutableStateFlow(false)
    val hasCenteredOnUser: StateFlow<Boolean> = _hasCenteredOnUser.asStateFlow()

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    private val _selectedStatuses = MutableStateFlow<Set<IssueStatus>>(IssueStatus.values().toSet())
    val selectedStatuses: StateFlow<Set<IssueStatus>> = _selectedStatuses.asStateFlow()

    private val _searchMarker = MutableStateFlow<IssueMarker?>(null)
    val searchMarker: StateFlow<IssueMarker?> = _searchMarker.asStateFlow()

    private val _showSearchOverlay = MutableStateFlow(false)
    val showSearchOverlay: StateFlow<Boolean> = _showSearchOverlay.asStateFlow()

    private val _showUserProfileOverlay = MutableStateFlow(false)
    val showUserProfileOverlay: StateFlow<Boolean> = _showUserProfileOverlay.asStateFlow()

    private val _showDetailView = MutableStateFlow(false)
    val showDetailView: StateFlow<Boolean> = _showDetailView.asStateFlow()

    private val _isPresented = MutableStateFlow(false)
    val isPresented: StateFlow<Boolean> = _isPresented.asStateFlow()

    private val _selectedPlaceID = MutableStateFlow<String?>(null)
    val selectedPlaceID: StateFlow<String?> = _selectedPlaceID.asStateFlow()

    private val _expandedItem = MutableStateFlow<MapExplorerReport?>(null)
    val expandedItem: StateFlow<MapExplorerReport?> = _expandedItem.asStateFlow()

    private val _selection = MutableStateFlow<IssueStatus?>(null)
    val selectionState: StateFlow<IssueStatus?> = _selection.asStateFlow()
    var selection: IssueStatus?
        get() = _selection.value
        set(value) {
            _selection.value = value
            viewModelScope.launch {
                loadReports()
            }
        }

    fun updateSelection(value: IssueStatus?) {
        selection = value
    }

    private val _isSearchExpanded = MutableStateFlow(false)
    val isSearchExpanded: StateFlow<Boolean> = _isSearchExpanded.asStateFlow()

    fun setSearchExpanded(expanded: Boolean) {
        _isSearchExpanded.value = expanded
    }

    private val _isSearchActivated = MutableStateFlow(false)
    val isSearchActivated: StateFlow<Boolean> = _isSearchActivated.asStateFlow()

    fun setSearchActivated(activated: Boolean) {
        _isSearchActivated.value = activated
    }

    fun setExpandedItem(report: MapExplorerReport?) {
        _expandedItem.value = report
    }

    fun setSelectedPlaceID(placeId: String?) {
        _selectedPlaceID.value = placeId
    }

    fun setShowUserProfileOverlay(show: Boolean) {
        _showUserProfileOverlay.value = show
    }

    fun setShowSearchOverlay(show: Boolean) {
        _showSearchOverlay.value = show
    }

    fun clearSearchedReportOverview() {
        _searchedReportOverview.value = null
    }

    // Statuses instead of titles (unlike iOS): the localized title is resolved in the UI
    private val _searchItems = MutableStateFlow(
        listOf(
            IssueStatus.CONFIRMED,
            IssueStatus.IN_PROGRESS,
            IssueStatus.FIXED,
            IssueStatus.PETITION_TO_SIGN,
            IssueStatus.ASSIGNED
        )
    )
    val searchItems: StateFlow<List<IssueStatus>> = _searchItems.asStateFlow()

    private val _isAwaitingLocation = MutableStateFlow(false)
    val isAwaitingLocation: StateFlow<Boolean> = _isAwaitingLocation.asStateFlow()

    private var currentFetchID = UUID.randomUUID()

    private val _searchedReportOverview = MutableStateFlow<MapExplorerReport?>(null)
    val searchedReportOverview: StateFlow<MapExplorerReport?> = _searchedReportOverview.asStateFlow()

    suspend fun loadReports() {
        val authVm = authViewModel ?: return
        val fetchID = UUID.randomUUID()
        currentFetchID = fetchID

        val selectedStatus = selection
        val statusIds = if (selectedStatus == null) {
            listOf(
                IssueStatus.CONFIRMED.identifier,
                IssueStatus.IN_PROGRESS.identifier,
                IssueStatus.FIXED.identifier,
                IssueStatus.PETITION_TO_SIGN.identifier,
                IssueStatus.ASSIGNED.identifier
            )
        } else {
            listOf(selectedStatus.identifier)
        }

        val currentCenter = authVm.cameraPosition.value.center
        val query = MapExplorerQueryParams(
            lat = currentCenter.lat,
            lng = currentCenter.lng,
            radius = 600,
            issueTypeIds = listOf(1),
            severityIds = listOf(1),
            statusIds = statusIds
        )

        try {
            val fetchedReports = MapExplorerRepository.reportsByLocation(
                query = query,
                cityId = authVm.selectedCity.value?.cityId ?: "1"
            )
            if (currentFetchID == fetchID) {
                setReports(fetchedReports)
            }
        } catch (e: Exception) {
            handleException(e)
        }
    }

    suspend fun loadReportsWith(coordinates: Coordinate) {
        val fetchID = UUID.randomUUID()
        currentFetchID = fetchID

        val selectedStatus = selection
        val statusIds = if (selectedStatus == null) {
            IssueStatus.values().map { it.identifier }
        } else {
            listOf(selectedStatus.identifier)
        }

        try {
            val query = MapExplorerQueryParams(
                lat = coordinates.lat,
                lng = coordinates.lng,
                radius = 300,
                issueTypeIds = IssueTypes.values().map { it.identifier },
                severityIds = Severity.values().map { it.identifier },
                statusIds = statusIds
            )

            val fetchedReports = MapExplorerRepository.reportsByLocation(
                query = query,
                cityId = authViewModel?.selectedCity?.value?.cityId ?: "1"
            )
            if (currentFetchID == fetchID) {
                setReports(fetchedReports)
            }
        } catch (e: Exception) {
            handleException(e)
        }
    }

    /**
     * Enfoca el mapa interno en un reporte pedido desde otro tab (acción "Open in Maps").
     *
     * El reporte puede estar fuera del viewport o excluido por los filtros activos, así que
     * se carga explícitamente en vez de buscarlo entre los que el mapa ya tiene; su detalle
     * se muestra por encima de los filtros, que no se tocan.
     *
     * Devuelve el reporte cargado, o `null` si la petición falló.
     */
    suspend fun focusOnReport(request: MapFocusRequest): MapExplorerReport? {
        request.coordinate?.let { coordinate ->
            authViewModel?.setCameraPosition(
                to = coordinate,
                latitudeDelta = FOCUS_LATITUDE_DELTA,
                longitudeDelta = FOCUS_LONGITUDE_DELTA
            )
            loadReportsWith(coordinate)
        }

        return try {
            val report = MapExplorerRepository.report(
                request.reportId,
                CountryCode.SV.name,
                request.cityId.orEmpty()
            )
            if (request.coordinate == null) {
                authViewModel?.setCameraPosition(
                    to = Coordinate(report.lat, report.lng),
                    latitudeDelta = FOCUS_LATITUDE_DELTA,
                    longitudeDelta = FOCUS_LONGITUDE_DELTA
                )
            }
            report
        } catch (e: Exception) {
            handleException(e)
            null
        }
    }

    suspend fun searchReport(id: String) {
        try {
            val result = MapExplorerRepository.report(id, CountryCode.SV.name, "")
            _searchedReportOverview.value = result
            authViewModel?.setCameraPosition(
                to = Coordinate(result.lat, result.lng),
                latitudeDelta = 0.009,
                longitudeDelta = 0.009
            )
        } catch (e: Exception) {
            _searchedReportOverview.value = null
            handleException(e)
        }
    }

    fun updateSearchText(text: String) {
        _searchText.value = text
    }

    fun performSearch(targetCoordinate: Coordinate? = null, title: String = localized(R.string.result, "Result")) {
        val coordinate = targetCoordinate
            ?: authViewModel?.cameraPosition?.value?.center
            ?: Coordinate(MapCameraRegion.DEFAULT_LATITUDE, MapCameraRegion.DEFAULT_LONGITUDE)
        _searchMarker.value = IssueMarker(
            id = UUID.randomUUID().toString(),
            title = title,
            description = "",
            status = 1,
            coordinate = coordinate
        )
        authViewModel?.setCameraPosition(
            to = coordinate,
            latitudeDelta = if (targetCoordinate != null) 0.009769149244501563 else 0.03,
            longitudeDelta = if (targetCoordinate != null) 0.006849679212379556 else 0.03
        )
        if (targetCoordinate != null) {
            viewModelScope.launch {
                loadReportsWith(coordinate)
            }
        }
    }

    fun applySuggestion(suggestion: String, coordinate: Coordinate? = null) {
        _searchText.value = suggestion
        _showSearchOverlay.value = false
        performSearch(targetCoordinate = coordinate, title = suggestion.ifEmpty { localized(R.string.result, "Result") })
    }

    fun centerMapOnUserLocation(userLocation: Coordinate? = null) {
        val authVm = authViewModel ?: return
        val location = userLocation
            ?: authVm.selectedCity.value?.coordinates
            ?: Coordinate(13.69, -89.19)
        _isAwaitingLocation.value = false
        _hasCenteredOnUser.value = true
        authVm.setCameraPosition(
            to = location,
            latitudeDelta = 0.0082,
            longitudeDelta = 0.0082
        )

        viewModelScope.launch {
            loadReportsWith(location)
        }
    }

    fun handleMapMovement(center: Coordinate) {
        viewModelScope.launch {
            delay(550)
            // Reverse geocoding / region check after camera movement settles
        }
    }

    private fun handleException(e: Exception) {
        when (e) {
            is CommonIntercommunicationErrors.InvalidPetition -> android.util.Log.e("MapExplorerViewModel", "Invalid request (${e.message})")
            is CommonIntercommunicationErrors.NotFound -> android.util.Log.e("MapExplorerViewModel", "Reports not found")
            is CommonIntercommunicationErrors.ServerError -> android.util.Log.e("MapExplorerViewModel", "Server error (${e.message})")
            is CommonIntercommunicationErrors.NetworkError -> android.util.Log.e("MapExplorerViewModel", "Network error: ${e.message}")
            else -> android.util.Log.e("MapExplorerViewModel", "An unexpected error occurred: ${e.message}")
        }
    }
}
