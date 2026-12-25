package app.reportamelo.communityIssues.ui.screens.tabs

import android.Manifest
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddRoad
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.House
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NaturePeople
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import androidx.core.app.ActivityCompat
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import app.reportamelo.commons.IssueStatus
import app.reportamelo.commons.IssueTypes
import app.reportamelo.communityIssues.LocalAuthViewModel
import app.reportamelo.communityIssues.LocalDeepLinkRouter
import app.reportamelo.communityIssues.LocalSettingsStore
import app.reportamelo.communityIssues.controllers.MapExplorerViewModel
import app.reportamelo.communityIssues.controllers.QuickReportLauncher
import app.reportamelo.communityIssues.datamodel.AuthViewModel
import app.reportamelo.communityIssues.datamodel.SettingsStore
import app.reportamelo.communityIssues.helpers.DeepLinkPlaceholderReport
import app.reportamelo.communityIssues.helpers.DeepLinkRouter
import app.reportamelo.communityIssues.helpers.MapFocusCoordinator
import app.reportamelo.communityIssues.helpers.maps.SearchCompleter
import app.reportamelo.communityIssues.helpers.maps.hasLocationPermission
import app.reportamelo.communityIssues.helpers.maps.rememberMapStyleOptions
import app.reportamelo.communityIssues.helpers.maps.requestUserLocation
import app.reportamelo.communityIssues.ui.components.BasicInformationView
import app.reportamelo.communityIssues.ui.components.CustomTabBar
import app.reportamelo.communityIssues.ui.components.DetailView
import app.reportamelo.communityIssues.ui.components.DetailsHeader
import app.reportamelo.communityIssues.ui.components.LocationPermissionAlert
import app.reportamelo.communityIssues.ui.components.SearchSuggestion
import app.reportamelo.communityIssues.ui.components.SuggestionsResultList
import app.reportamelo.communityIssues.ui.components.appSettingsIntent
import app.reportamelo.communityIssues.ui.components.quickreport.QuickReportSheet
import app.reportamelo.communityIssues.ui.screens.animations.skeleton
import app.reportamelo.communityIssues.ui.screens.modals.UserProfileScreen
import app.reportamelo.communityIssues.ui.screens.subviews.color
import app.reportamelo.communityIssues.ui.screens.subviews.titleRes
import app.reportamelo.communityIssues.ui.theme.Dimensions
import app.reportamelo.models.Coordinate
import app.reportamelo.models.MapExplorerReport
import app.reportamelo.services.SubscriptionManager
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.maps.android.clustering.Cluster
import com.google.maps.android.clustering.ClusterItem
import com.google.maps.android.clustering.ClusterManager
import com.google.maps.android.clustering.view.DefaultClusterRenderer
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.clustering.Clustering
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.R
import app.reportamelo.communityIssues.ui.screens.excludingTabBar
import app.reportamelo.communityIssues.helpers.DisableNavigationBarScrim
import app.reportamelo.communityIssues.ui.icons.Playground
import app.reportamelo.communityIssues.ui.icons.Road
import app.reportamelo.communityIssues.ui.icons.WaterEc

// Max shadow blur (6dp) + max vertical offset (2dp) of ReportAnnotationView
private val MarkerShadowMargin = 8.dp

// Reports closer than about half this distance (dp, per axis) are grouped into a cluster. The
// unselected annotation is 28dp wide, so markers that would overlap end up in the same cluster
// while the ones a few blocks apart stay individual.
private const val ClusterMaxDistance = 60

// Padding around the reports when a cluster tap zooms to them. newLatLngBounds only takes a
// uniform padding, so it has to clear the add-report FAB in the bottom-right corner (56dp + the
// Scaffold's 16dp margin, minus the map's bottom contentPadding) plus the radius of a selected
// marker (25dp): otherwise a report on that edge ends up under the FAB.
private val ClusterBoundsPadding = 56.dp + 16.dp - Dimensions.ThemeSpacing * 2 + 25.dp

// The location button stacks above the add-report FAB that TabBarView's Scaffold draws (56dp, 16dp
// from the edges), with the same size and gap as in Google Maps
private val FabMargin = 16.dp
private val LocationButtonBottomPadding = FabMargin + 56.dp + 20.dp

// The icons of the reports are 28dp wide, plus some room for the finger
private val ReportTouchRadius = 30.dp

private val REPORT_ID_REGEX =Regex("^[a-zA-Z]{2}-[a-zA-Z]{2,3}-\\d{8}-[a-zA-Z0-9]{16}$")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapExplorerView(
    modifier: Modifier = Modifier,
    controller: MapExplorerViewModel = MapExplorerViewModel.shared,
    appState: AuthViewModel = LocalAuthViewModel.current,
    settings: SettingsStore = LocalSettingsStore.current,
    router: DeepLinkRouter = LocalDeepLinkRouter.current,
    quickReport: QuickReportLauncher = viewModel(factory = QuickReportLauncher.Factory)
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val searchCompleter = remember(context) { SearchCompleter(context) }

    val cameraRegion by appState.cameraPosition.collectAsState()
    val reports by controller.visibleReports.collectAsState()
    val quickReportState by quickReport.state.collectAsState()
    val searchMarker by controller.searchMarker.collectAsState()
    val searchItems by controller.searchItems.collectAsState()
    val selection by controller.selectionState.collectAsState()
    val searchText by controller.searchText.collectAsState()
    val isSearchExpanded by controller.isSearchExpanded.collectAsState()
    val searchedReportOverview by controller.searchedReportOverview.collectAsState()
    val selectedPlaceID by controller.selectedPlaceID.collectAsState()
    val expandedItem by controller.expandedItem.collectAsState()
    val showUserProfileOverlay by controller.showUserProfileOverlay.collectAsState()
    val routerIsPresented by router.isPresented.collectAsState()
    val routerReport by router.report.collectAsState()
    val routerIsLoading by router.isLoading.collectAsState()
    val isGuestUser by appState.isGuestUser.collectAsState()
    val userProfile by appState.userProfile.collectAsState()
    val rawSuggestions by searchCompleter.suggestions.collectAsState()
    val isPro by SubscriptionManager.isPro.collectAsState()

    var showLocationAlert by remember { mutableStateOf(false) }
    // Reports currently grouped into a cluster marker (not drawn individually)
    var clusteredReportIds by remember { mutableStateOf(emptySet<String>()) }

    var hasLocationPermission by remember { mutableStateOf(context.hasLocationPermission()) }
    var isLocating by remember { mutableStateOf(false) }

    // Saveable: switching tabs disposes this screen and NavHost restores the camera where the
    // user left it (center and zoom), like the iOS TabView keeping the Map alive.
    val cameraPositionState = rememberCameraPositionState {
        position = cameraRegion.toGoogleCameraPosition()
    }
    // Version of AuthViewModel.cameraPosition the camera already reflects. Also saveable, so a
    // restored camera is not dragged back to a request it had already applied.
    var appliedCameraVersion by rememberSaveable { mutableIntStateOf(appState.cameraPositionVersion) }

    // Move the camera only when AuthViewModel.cameraPosition receives a new request (city change,
    // onboarding). Pans and zooms don't update it, so re-applying a stale value on every return to
    // this tab would throw the user back to the initial city.
    LaunchedEffect(cameraRegion) {
        val requestedVersion = appState.cameraPositionVersion
        if (requestedVersion == appliedCameraVersion) return@LaunchedEffect
        appliedCameraVersion = requestedVersion

        val targetCameraPosition = cameraRegion.toGoogleCameraPosition()
        val currentTarget = cameraPositionState.position.target
        val latDiff = abs(currentTarget.latitude - targetCameraPosition.target.latitude)
        val lngDiff = abs(currentTarget.longitude - targetCameraPosition.target.longitude)
        val zoomDiff = abs(cameraPositionState.position.zoom - targetCameraPosition.zoom)

        if (latDiff > 1e-6 || lngDiff > 1e-6 || zoomDiff > 0.05f) {
            cameraPositionState.position = targetCameraPosition
            try {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newCameraPosition(targetCameraPosition),
                    durationMs = 400
                )
            } catch (_: Exception) {
                cameraPositionState.position = targetCameraPosition
            }
        }
    }

    val locationUnavailableMessage = stringResource(R.string.could_not_get_your_location)
    val centerOnUserLocation: () -> Unit = {
        if (!isLocating) {
            isLocating = true
            requestUserLocation(context) { location ->
                // Canceled with the screen: a fix arriving after leaving the tab moves nothing
                coroutineScope.launch {
                    isLocating = false
                    if (location == null) {
                        Toast.makeText(context, locationUnavailableMessage, Toast.LENGTH_LONG).show()
                        return@launch
                    }
                    controller.centerMapOnUserLocation(location)
                    // Animated here and marked as applied: a second tap from the same spot requests
                    // an equal region, which would not relaunch the effect above
                    appliedCameraVersion = appState.cameraPositionVersion
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newCameraPosition(
                            appState.cameraPosition.value.toGoogleCameraPosition()
                        ),
                        durationMs = 400
                    )
                }
            }
        }
    }

    val activity = LocalActivity.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasLocationPermission = context.hasLocationPermission()
        if (hasLocationPermission) {
            centerOnUserLocation()
        } else if (
            activity == null || !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        ) {
            // Android no longer shows the request: only the app's settings can grant it
            showLocationAlert = true
        }
    }
    val appSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasLocationPermission = context.hasLocationPermission()
        if (hasLocationPermission) centerOnUserLocation()
    }

    // Equivalent to iOS .task { controller.authViewModel = appState; controller.settings = settings; await controller.loadReports() }
    LaunchedEffect(appState, settings) {
        controller.authViewModel = appState
        controller.settings = settings
        appState.checkStatus()
        controller.loadReports()
    }

    // Equivalent to iOS .onMapCameraChange(frequency: .onEnd)
    var wasMovingByGesture by remember { mutableStateOf(false) }
    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving) {
            if (cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE) {
                wasMovingByGesture = true
            }
        } else if (wasMovingByGesture) {
            wasMovingByGesture = false
            val center = cameraPositionState.position.target
            controller.handleMapMovement(Coordinate(lat = center.latitude, lng = center.longitude))

            val bounds = cameraPositionState.projection?.visibleRegion?.latLngBounds
            if (bounds != null) {
                val latDelta = abs(bounds.northeast.latitude - bounds.southwest.latitude)
                val lngDelta = abs(bounds.northeast.longitude - bounds.southwest.longitude)
                appState.updateCameraSpan(latitudeDelta = latDelta, longitudeDelta = lngDelta)
            }

            if (settings.saveLastLocation) {
                appState.updateLastLocation(
                    latitude = center.latitude,
                    longitude = center.longitude
                )
            }
        }
    }

    // Acción "Open in Maps" desde Mis reportes (otro tab). El evento es de un solo consumo:
    // una rotación recompone esta pantalla pero no vuelve a mover la cámara.
    LaunchedEffect(controller) {
        MapFocusCoordinator.shared.requests.collect { request ->
            controller.focusOnReport(request)?.let { focusedReport ->
                router.report.value = focusedReport
                router.isPresented.value = true
            }
        }
    }

    // Equivalent to iOS .onChange(of: controller.searchText)
    LaunchedEffect(searchText) {
        if (REPORT_ID_REGEX.matches(searchText)) {
            controller.searchReport(searchText)
        } else {
            controller.clearSearchedReportOverview()
            searchCompleter.update(
                query = searchText,
                center = cameraRegion.center,
                countryCode = settings.countryCode
            )
        }
    }

    BackHandler(enabled = isSearchExpanded) {
        controller.setSearchExpanded(false)
    }

    val isDarkTheme = isSystemInDarkTheme()
    val mapStyleOptions = rememberMapStyleOptions(isDarkTheme = isDarkTheme)
    val mapProperties = remember(hasLocationPermission, mapStyleOptions) {
        MapProperties(
            isMyLocationEnabled = hasLocationPermission,
            mapStyleOptions = mapStyleOptions
        )
    }

    val reportTouchRadius = with(LocalDensity.current) { ReportTouchRadius.toPx() }
    // Whether a place of the map is under the icon of a report
    val isOnReport: (LatLng) -> Boolean = { place ->
        val projection = cameraPositionState.projection
        val point = projection?.toScreenLocation(place)
        point != null && reports.any { report ->
            val icon = projection.toScreenLocation(LatLng(report.lat, report.lng))
            hypot((point.x - icon.x).toFloat(), (point.y - icon.y).toFloat()) <= reportTouchRadius
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val topMapPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            // Match the dark style's base color so the map doesn't flash white before tiles load
            googleMapOptionsFactory = {
                GoogleMapOptions().apply {
                    // Create the map already at the camera: otherwise its first frames render the
                    // default (0, 0) world view before the state applies, a jump across continents
                    camera(cameraPositionState.position)
                    if (isDarkTheme) backgroundColor(0xFF242F3E.toInt())
                }
            },
            properties = mapProperties,
            uiSettings = MapUiSettings(
                myLocationButtonEnabled = false,
                zoomControlsEnabled = false,
                compassEnabled = true
            ),
            // No SDK controls live at the bottom (compass is top-left, zoom/location are off) and
            // our location button and the FAB sit bottom-right, away from the bottom-left Google logo:
            // only a small margin
            contentPadding = PaddingValues(top = topMapPadding, start = 32.dp, bottom = Dimensions.ThemeSpacing * 2),
            onMapLongClick = { place ->
                // A press on an existing report doesn't create another one
                if (!isOnReport(place) &&
                    quickReport.longPress(Coordinate(lat = place.latitude, lng = place.longitude))
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        ) {
            ReportClusters(
                reports = reports,
                selectedPlaceID = selectedPlaceID,
                cameraPositionState = cameraPositionState,
                onReportClick = { report ->
                    controller.setExpandedItem(report)
                    controller.setSelectedPlaceID(report.id)
                },
                onClusteredReportIdsChange = { clusteredReportIds = it }
            )

            // Outside the clustering: the searched place is never grouped with reports
            searchMarker?.let { marker ->
                Marker(
                    state = MarkerState(
                        position = LatLng(marker.coordinate.lat, marker.coordinate.lng)
                    ),
                    title = marker.title,
                    snippet = marker.description.ifEmpty { null }
                )
            }

            // It gives way to the icon of the report as soon as it is sent
            quickReportState.pressedPlace
                ?.takeIf { place -> reports.none { it.lat == place.lat && it.lng == place.lng } }
                ?.let { place ->
                    key(place) {
                        Marker(state = remember { MarkerState(position = LatLng(place.lat, place.lng)) })
                    }
                }
        }

        if (quickReportState.isChecking) {
            val checkingDescription = stringResource(R.string.looking_up_the_address)
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = checkingDescription },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shadowElevation = 4.dp
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(Dimensions.ThemeSpacing * 4)
                )
            }
        }

        // Pulse of the selected report, drawn over the map (see PulseRingsOverlay). Hidden while the
        // report is grouped into a cluster: the rings would pulse around the cluster's count.
        reports.firstOrNull {
            it.id == selectedPlaceID && it.id !in clusteredReportIds
        }?.let { selectedReport ->
            PulseRingsOverlay(
                cameraPositionState = cameraPositionState,
                center = LatLng(selectedReport.lat, selectedReport.lng),
                tint = IssueStatus.fromIdentifier(selectedReport.statusId).color,
                size = 80.dp,
                markerSize = 50.dp
            )
        }

        // Top CustomTabBar inset matching iOS safeAreaInset(edge: .top)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp)
                .zIndex(30f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Equivalent to iOS IssueStatus.title: the localized titles are resolved here
            val searchTitles = searchItems.map { stringResource(it.titleRes) }
            CustomTabBar(
                items = searchTitles,
                searchHint = stringResource(R.string.reports_petitions_places),
                selection = selection?.let { stringResource(it.titleRes) } ?: "",
                onSelectionChange = { title ->
                    controller.updateSelection(searchItems.getOrNull(searchTitles.indexOf(title)))
                },
                searchText = searchText,
                onSearchTextChange = { controller.updateSearchText(it) },
                isSearchExpanded = isSearchExpanded,
                onSearchExpandedChange = { controller.setSearchExpanded(it) },
                onSearchActivated = { controller.setSearchActivated(it) }
            )
        }

        // Center on the user's location, where Google Maps users look for it. Neutral colors keep
        // the add-report FAB below as the primary action.
        AnimatedVisibility(
            visible = !isSearchExpanded,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = FabMargin, bottom = LocationButtonBottomPadding)
        ) {
            FloatingActionButton(
                modifier = Modifier.testTag("map_location_button"),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    hasLocationPermission = context.hasLocationPermission()
                    if (hasLocationPermission) {
                        centerOnUserLocation()
                    } else {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            ) {
                if (isLocating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = stringResource(R.string.center_on_user_location)
                    )
                }
            }
        }

        // Search Expanded Overlay: ReportOverviewList or SuggestionsResultList
        AnimatedVisibility(
            visible = isSearchExpanded,
            enter = scaleIn(
                initialScale = 0.95f,
                transformOrigin = TransformOrigin(0.5f, 0f),
                animationSpec = spring(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = scaleOut(
                targetScale = 0.95f,
                transformOrigin = TransformOrigin(0.5f, 0f)
            ) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                // TabBarView already reserves the navigation bar; only the part of the keyboard
                // rising above it pushes the overlay
                .windowInsetsPadding(WindowInsets.ime.excludingTabBar())
                .padding(top = 68.dp, start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            val overviewReport = searchedReportOverview
            val overlayShape = RoundedCornerShape(Dimensions.ThemeRadius * 2)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (overviewReport != null) {
                            Modifier.heightIn(max = 450.dp)
                        } else {
                            Modifier.fillMaxSize()
                        }
                    )
                    .shadow(
                        elevation = 16.dp,
                        shape = overlayShape
                    )
                    .clip(overlayShape),
                shape = overlayShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                border = BorderStroke(
                    0.5.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                tonalElevation = 6.dp
            ) {
                if (overviewReport != null) {
                    ReportOverviewList(
                        report = overviewReport,
                        onShowMoreDetails = {
                            coroutineScope.launch {
                                controller.setSearchExpanded(false)
                                delay(128)
                                router.report.value = overviewReport
                                router.activeTab.value = 1
                                router.isPresented.value = true
                            }
                        }
                    )
                } else {
                    val uiSuggestions = remember(rawSuggestions) {
                        rawSuggestions.map { item ->
                            SearchSuggestion(
                                id = item.id,
                                title = item.title,
                                subtitle = item.subtitle
                            )
                        }
                    }
                    SuggestionsResultList(
                        searchText = searchText,
                        suggestions = uiSuggestions,
                        onSuggestionSelected = { selected ->
                            val matching = rawSuggestions.firstOrNull { it.id == selected.id }
                            controller.setSearchExpanded(false)
                            coroutineScope.launch {
                                val targetCoordinate = matching?.resolvedCoordinate
                                    ?: matching?.let { searchCompleter.resolveCoordinate(it) }
                                controller.applySuggestion(
                                    suggestion = selected.title,
                                    coordinate = targetCoordinate
                                )
                            }
                        },
                        isPaidUser = isPro
                    )
                }
            }
        }
    }

    // Sheet for selected map report (equivalent to .sheet(item: $controller.expandedItem))
    expandedItem?.let { selectedReport ->
        ModalBottomSheet(
            onDismissRequest = { controller.setExpandedItem(null) }
        ) {
            DisableNavigationBarScrim()
            DetailView(
                report = selectedReport,
                onDismiss = { controller.setExpandedItem(null) }
            )
        }
    }

    // Sheet for deep-linked or overview-selected report. Equivalent to iOS
    // .sheet(isPresented: $router.isPresented) { DetailView(report:).skeleton(isRedacted: router.isLoading) }
    if (routerIsPresented) {
        ModalBottomSheet(
            onDismissRequest = { router.isPresented.value = false }
        ) {
            DisableNavigationBarScrim()
            DetailView(
                modifier = Modifier.skeleton(isRedacted = routerIsLoading || routerReport == null),
                report = routerReport ?: DeepLinkPlaceholderReport,
                onDismiss = { router.isPresented.value = false }
            )
        }
    }

    // Full-screen overlay for UserProfile
    if (showUserProfileOverlay) {
        ModalBottomSheet(
            onDismissRequest = { controller.setShowUserProfileOverlay(false) }
        ) {
            DisableNavigationBarScrim()
            UserProfileScreen(
                authViewModel = appState,
                onDismiss = { controller.setShowUserProfileOverlay(false) },
                onLogout = {
                    controller.setShowUserProfileOverlay(false)
                    appState.logout()
                }
            )
        }
    }

    // Popup of a long press on the map, to report a problem there without filling in the form
    quickReportState.presented?.let { report ->
        key(report) {
            QuickReportSheet(
                controller = report,
                form = quickReportState.form,
                onOpenForm = quickReport::openForm,
                onCloseForm = quickReport::closeForm,
                onLocationPermissionResult = { hasLocationPermission = context.hasLocationPermission() },
                onClose = quickReport::close
            )
        }
    }

    if (quickReportState.showReportLimit) {
        ReportLimitSheet(onAnswer = quickReport::answerLimit)
    }

    if (quickReportState.showOutOfBounds) {
        AlertDialog(
            onDismissRequest = quickReport::dismissOutOfBounds,
            title = { Text(stringResource(R.string.out_of_bounds)) },
            text = { Text(stringResource(R.string.this_country_is_not_supported_at_the_moment)) },
            confirmButton = {
                TextButton(onClick = quickReport::dismissOutOfBounds) { Text("OK") }
            }
        )
    }

    // Location Permission Alert matching iOS .alert("Location Permission", isPresented: $showLocationAlert)
    if (showLocationAlert) {
        LocationPermissionAlert(
            onOpenSettings = { appSettingsLauncher.launch(context.appSettingsIntent()) },
            onDismiss = { showLocationAlert = false }
        )
    }
}

// Equivalent to iOS MapExplorerView.annotationView(_:), grouping the reports that overlap.
// Uses Clustering with a custom ClusterManager renderer instead of the clusterContent /
// clusterItemContent overload: that renderer anchors icons at their bottom edge, which would
// put the circle above the report and away from PulseRingsOverlay.
@OptIn(MapsComposeExperimentalApi::class)
@Composable
@GoogleMapComposable
private fun ReportClusters(
    reports: List<MapExplorerReport>,
    selectedPlaceID: String?,
    cameraPositionState: CameraPositionState,
    onReportClick: (MapExplorerReport) -> Unit,
    onClusteredReportIdsChange: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    val parentView = LocalView.current as ViewGroup
    val compositionContext = rememberCompositionContext()
    val iconRenderer = remember(parentView, compositionContext) {
        MarkerIconRenderer(parentView, compositionContext)
    }
    val coroutineScope = rememberCoroutineScope()
    val clusterBoundsPadding = with(LocalDensity.current) { ClusterBoundsPadding.roundToPx() }
    val currentReports by rememberUpdatedState(reports)
    val currentOnReportClick by rememberUpdatedState(onReportClick)
    val currentOnClusteredReportIdsChange by rememberUpdatedState(onClusteredReportIdsChange)

    var clusterManager by remember { mutableStateOf<ClusterManager<ReportClusterItem>?>(null) }
    var renderer by remember { mutableStateOf<ReportClusterRenderer?>(null) }
    var maxZoom by remember { mutableFloatStateOf(21f) }

    // A marker keeps the report it was created with: resolve the latest one by id
    fun latestReport(item: ReportClusterItem): MapExplorerReport =
        currentReports.firstOrNull { it.id == item.report.id } ?: item.report

    MapEffect(iconRenderer) { map ->
        val manager = ClusterManager<ReportClusterItem>(context, map)
        val reportRenderer = ReportClusterRenderer(context, map, manager, iconRenderer)
        reportRenderer.onClusteredReportIdsChange = { currentOnClusteredReportIdsChange(it) }
        manager.renderer = reportRenderer
        manager.algorithm.maxDistanceBetweenClusteredItems = ClusterMaxDistance

        manager.setOnClusterItemClickListener { item ->
            currentOnReportClick(latestReport(item))
            true
        }
        manager.setOnClusterClickListener { cluster ->
            val zoom = cameraPositionState.position.zoom
            val positions = cluster.items.map { it.position }
            if (zoom >= maxZoom) {
                // Already at the closest zoom and still grouped (same or almost the same
                // location): open one of its reports so they don't become unreachable
                cluster.items.firstOrNull()?.let { currentOnReportClick(latestReport(it)) }
            } else {
                val update = if (positions.all { it == positions.first() }) {
                    CameraUpdateFactory.newLatLngZoom(cluster.position, minOf(zoom + 2f, maxZoom))
                } else {
                    val bounds = LatLngBounds.builder().apply { positions.forEach(::include) }.build()
                    CameraUpdateFactory.newLatLngBounds(bounds, clusterBoundsPadding)
                }
                coroutineScope.launch {
                    try {
                        cameraPositionState.animate(update = update, durationMs = 400)
                    } catch (_: Exception) {
                        // Interrupted by a gesture, or the map has no size yet
                    }
                }
            }
            true
        }

        maxZoom = map.maxZoomLevel
        renderer = reportRenderer
        clusterManager = manager
    }

    // Equivalent to iOS .animation(.easeInOut(duration: 0.25), value: isSelected). The icons are
    // static bitmaps, so each frame of the transition re-renders the markers that change size.
    LaunchedEffect(renderer, selectedPlaceID) {
        val reportRenderer = renderer ?: return@LaunchedEffect
        // Start from what the markers show, so an interrupted transition doesn't jump
        val initialProgress = reportRenderer.selectionProgressSnapshot()
        val reportIds = initialProgress.keys + listOfNotNull(selectedPlaceID)
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = 250, easing = EaseInOut)
        ) { fraction, _ ->
            reportIds.forEach { reportId ->
                val start = initialProgress[reportId] ?: 0f
                val end = if (reportId == selectedPlaceID) 1f else 0f
                reportRenderer.setSelectionProgress(reportId, start + (end - start) * fraction)
            }
        }
    }

    val items = remember(reports) { reports.map(::ReportClusterItem) }
    clusterManager?.let { manager ->
        Clustering(items = items, clusterManager = manager)
    }
}

// Identity is the report id plus what its marker shows: an unchanged report keeps its marker
// across reloads (filter, city, refresh) while an edited one (moved, new type) is re-rendered.
// With the id alone the renderer would consider the clusters unchanged and keep the stale marker.
private class ReportClusterItem(val report: MapExplorerReport) : ClusterItem {
    private val position = LatLng(report.lat, report.lng)

    override fun getPosition(): LatLng = position
    override fun getTitle(): String = report.title
    override fun getSnippet(): String? = null

    // Null keeps the marker's z-index: ReportClusterRenderer raises the selected one
    override fun getZIndex(): Float? = null

    override fun equals(other: Any?): Boolean =
        other is ReportClusterItem &&
            other.report.id == report.id &&
            other.position == position &&
            other.report.issueTypeId == report.issueTypeId &&
            other.report.title == report.title

    override fun hashCode(): Int = report.id.hashCode()
}

// Draws the report annotations and the cluster circles, centered on their location
private class ReportClusterRenderer(
    private val context: Context,
    map: com.google.android.gms.maps.GoogleMap,
    private val manager: ClusterManager<ReportClusterItem>,
    private val iconRenderer: MarkerIconRenderer
) : DefaultClusterRenderer<ReportClusterItem>(context, map, manager) {

    var onClusteredReportIdsChange: (Set<String>) -> Unit = {}

    // Selection progress (0 -> 1) of the markers that are selected or animating
    private val selectionProgress = mutableMapOf<String, Float>()
    private val itemIcons = mutableMapOf<Pair<Int, Boolean>, BitmapDescriptor>()
    private val clusterIcons = mutableMapOf<Int, BitmapDescriptor>()

    init {
        // Any two overlapping reports are grouped; the default (4) leaves small piles overlapping
        minClusterSize = 2
    }

    override fun onBeforeClusterItemRendered(item: ReportClusterItem, markerOptions: MarkerOptions) {
        super.onBeforeClusterItemRendered(item, markerOptions)
        val progress = selectionProgress[item.report.id] ?: 0f
        markerOptions
            .icon(itemIcon(item.report, progress))
            .anchor(0.5f, 0.5f)
            .zIndex(itemZIndex(progress))
    }

    override fun onBeforeClusterRendered(cluster: Cluster<ReportClusterItem>, markerOptions: MarkerOptions) {
        super.onBeforeClusterRendered(cluster, markerOptions)
        markerOptions
            .anchor(0.5f, 0.5f)
            .title(clusterTitle(cluster))
    }

    // A reused marker keeps its old title: refresh it so TalkBack reads the current count
    override fun onClusterUpdated(cluster: Cluster<ReportClusterItem>, marker: Marker) {
        super.onClusterUpdated(cluster, marker)
        marker.title = clusterTitle(cluster)
    }

    // The marker title is what TalkBack announces: without it a cluster is just "Map Marker".
    // The cluster click listener consumes the tap, so no info window shows this title.
    private fun clusterTitle(cluster: Cluster<ReportClusterItem>): String =
        context.resources.getQuantityString(R.plurals.reports_in_cluster, cluster.size, cluster.size)

    override fun getDescriptorForCluster(cluster: Cluster<ReportClusterItem>): BitmapDescriptor {
        // Counts above 99 share the "99+" icon
        val count = cluster.size.coerceAtMost(100)
        return clusterIcons.getOrPut(count) {
            iconRenderer.render { ClusterAnnotationView(count = count) }
        }
    }

    override fun onClustersChanged(clusters: Set<Cluster<ReportClusterItem>>) {
        super.onClustersChanged(clusters)
        onClusteredReportIdsChange(
            clusters
                .filter { shouldRenderAsCluster(it) }
                .flatMapTo(mutableSetOf()) { cluster -> cluster.items.map { it.report.id } }
        )
    }

    fun selectionProgressSnapshot(): Map<String, Float> = selectionProgress.toMap()

    fun setSelectionProgress(reportId: String, progress: Float) {
        if (progress > 0f) selectionProgress[reportId] = progress else selectionProgress.remove(reportId)
        // No marker while the report is grouped: it gets the progress when it's drawn again
        val marker = manager.markerCollection.markers
            .firstOrNull { getClusterItem(it)?.report?.id == reportId } ?: return
        marker.setIcon(itemIcon(getClusterItem(marker).report, progress))
        marker.zIndex = itemZIndex(progress)
    }

    private fun itemZIndex(progress: Float): Float = if (progress > 0f) 1f else 0f

    private fun itemIcon(report: MapExplorerReport, progress: Float): BitmapDescriptor {
        val render = {
            iconRenderer.render { ReportAnnotationView(report = report, selectionProgress = progress) }
        }
        // Only the resting sizes repeat; the frames of a selection transition are drawn once
        return when (progress) {
            0f, 1f -> itemIcons.getOrPut(report.issueTypeId to (progress == 1f), render)
            else -> render()
        }
    }
}

// Rasterizes Compose content into a marker icon, like MarkerComposable does: the view is attached
// just long enough to compose, measure and draw into a bitmap.
private class MarkerIconRenderer(
    private val parent: ViewGroup,
    private val compositionContext: CompositionContext
) {
    private val layoutCanvas = android.graphics.Canvas()

    fun render(content: @Composable () -> Unit): BitmapDescriptor {
        val view = ComposeView(parent.context).apply {
            setParentCompositionContext(compositionContext)
            setContent(content)
        }
        parent.addView(view)
        try {
            // ComposeView lays out its nodes in the draw pass: draw once to trigger it
            view.draw(layoutCanvas)
            view.measure(
                View.MeasureSpec.makeMeasureSpec(parent.width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(parent.height, View.MeasureSpec.AT_MOST)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            val bitmap = createBitmap(
                view.measuredWidth.coerceAtLeast(1),
                view.measuredHeight.coerceAtLeast(1)
            ).applyCanvas { view.draw(this) }
            return BitmapDescriptorFactory.fromBitmap(bitmap)
        } finally {
            parent.removeView(view)
        }
    }
}

// Counterpart of iOS PulseRingView for map markers. A marker icon is a static bitmap and
// animating map shapes forces the whole map to re-render every frame, so the rings are
// drawn on a Compose canvas above the map, following the marker's screen position.
// The animated values are only read in the draw phase: no recomposition per frame.
@Composable
private fun PulseRingsOverlay(
    modifier: Modifier = Modifier,
    cameraPositionState: CameraPositionState,
    center: LatLng,
    tint: Color,
    size: Dp,
    markerSize: Dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PulseRingTransition")
    val rings = List(3) { index ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2500, easing = EaseInOut),
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(index * 200, StartOffsetType.Delay)
            ),
            label = "PulseRingProgress"
        )
    }
    val markerCutout = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Reading the position redraws the rings while the camera moves
        cameraPositionState.position
        val point = cameraPositionState.projection?.toScreenLocation(center) ?: return@Canvas
        val ringCenter = Offset(point.x.toFloat(), point.y.toFloat())
        val maxRadius = size.toPx()

        // The canvas sits above the map, so cut the marker out to keep the rings behind it
        markerCutout.reset()
        markerCutout.addOval(Rect(center = ringCenter, radius = markerSize.toPx() / 2))

        clipPath(markerCutout, clipOp = ClipOp.Difference) {
            rings.forEach { ring ->
                // scaleEffect 0 -> 2 over a ring of diameter `size`, opacity 0.4 -> 0
                val progress = ring.value
                drawCircle(
                    color = tint.copy(alpha = 0.4f * (1f - progress)),
                    radius = maxRadius * progress,
                    center = ringCenter
                )
            }
        }
    }
}

// Maps out icons
@Composable
private fun ReportAnnotationView(
    modifier: Modifier = Modifier,
    report: MapExplorerReport,
    selectionProgress: Float
) {
    val iconVector: ImageVector = remember(report.issueTypeId) {
        when (IssueTypes.fromIdentifier(report.issueTypeId)) {
            IssueTypes.ALL -> Icons.Default.MoreHoriz
            IssueTypes.ROAD -> Road
            IssueTypes.PUBLIC_SPACE -> Playground
            IssueTypes.BUILDING -> Icons.Default.LocationCity
            IssueTypes.PUBLIC_SERVICE -> WaterEc
            IssueTypes.HEALTH_AND_SANITATION -> Icons.Default.HealthAndSafety
            IssueTypes.ENVIRONMENT -> Icons.Default.Recycling
            IssueTypes.SECURITY -> Icons.Default.Security
            IssueTypes.EDUCATION -> Icons.Default.AddRoad
            IssueTypes.URBAN_DEVELOPMENT -> Icons.Default.House
            IssueTypes.CONTRAVENTIONS -> Icons.Default.Diversity3
            IssueTypes.OTHER -> Icons.Default.MoreHoriz
        }
    }

    val circleSize = lerp(28.dp, 50.dp, selectionProgress)
    val iconPadding = lerp(3.dp, 8.dp, selectionProgress)

    Box(
        // The icon is rasterized to a bitmap of this size: the margin leaves room for the shadow
        // (blur + offset) so it isn't cut off at the edges. Symmetric, so the anchor (0.5, 0.5)
        // still lands on the center of the circle.
        modifier = modifier
            .padding(MarkerShadowMargin)
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                // The selected marker rises: a larger, softer shadow
                .markerShadow(
                    blur = lerp(3.dp, 6.dp, selectionProgress),
                    offsetY = lerp(1.dp, 2.dp, selectionProgress)
                )
                .clip(CircleShape)
                .background(Color.White)
                .padding(iconPadding),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = report.title,
                tint = Color.Black,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

// Cluster marker: same white circle and shadow as ReportAnnotationView, with the report count.
// Grows slightly with the count and caps the label at "99+".
@Composable
private fun ClusterAnnotationView(
    modifier: Modifier = Modifier,
    count: Int
) {
    val label = if (count > 99) "99+" else count.toString()
    val circleSize = when {
        count < 10 -> 34.dp
        count < 100 -> 38.dp
        else -> 44.dp
    }
    // Sized in dp: the circle is fixed, so the system font scale must not overflow it
    val fontSize = with(LocalDensity.current) { (if (count < 100) 14.dp else 13.dp).toSp() }

    Box(
        modifier = modifier.padding(MarkerShadowMargin),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(circleSize)
                .markerShadow(blur = 4.dp, offsetY = 1.5.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = Color.Black,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// Modifier.shadow relies on RenderNode elevation, which the software bitmap canvas marker icons
// are rasterized into ignores. Paint.setShadowLayer does render there, so the shadow is drawn by
// hand behind the circle.
private fun Modifier.markerShadow(blur: Dp, offsetY: Dp): Modifier = drawWithCache {
    val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        setShadowLayer(blur.toPx(), 0f, offsetY.toPx(), Color.Black.copy(alpha = 0.35f).toArgb())
    }
    onDrawBehind {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawCircle(center.x, center.y, size.minDimension / 2, shadowPaint)
        }
    }
}

@Composable
private fun ReportOverviewList(
    modifier: Modifier = Modifier,
    report: MapExplorerReport,
    onShowMoreDetails: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        DetailsHeader(title = report.title, description = report.description)

        BasicInformationView(report = report)

        Button(
            onClick = onShowMoreDetails,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.show_more_details),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
}
