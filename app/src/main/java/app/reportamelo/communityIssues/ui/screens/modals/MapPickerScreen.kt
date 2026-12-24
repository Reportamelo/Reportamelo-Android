package app.reportamelo.communityIssues.ui.screens.modals

import androidx.compose.foundation.isSystemInDarkTheme
import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.reportamelo.commons.GeoCodingService
import app.reportamelo.communityIssues.controllers.ReportSpotsController
import app.reportamelo.communityIssues.datamodel.Locator
import app.reportamelo.communityIssues.datamodel.LocatorDAO
import app.reportamelo.communityIssues.datamodel.ReportDataModel
import app.reportamelo.communityIssues.helpers.maps.rememberMapStyleOptions
import app.reportamelo.communityIssues.ui.components.ExistingReportTipOverlay
import app.reportamelo.communityIssues.ui.components.ReportSpotPins
import app.reportamelo.communityIssues.ui.components.TrackPickedPlace
import app.reportamelo.models.Coordinate
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import app.reportamelo.communityIssues.R
import androidx.annotation.StringRes

enum class MapModeOption(val title: String, @StringRes val titleRes: Int, val mapType: MapType) {
    STANDARD("Standard", R.string.standard, MapType.NORMAL),
    IMAGERY("Satellite", R.string.satellite, MapType.SATELLITE),
    HYBRID("Hybrid", R.string.hybrid, MapType.HYBRID)
}

/**
 * Part of the search bar's top margin (20dp) the map's bottom padding gives back, so the Google
 * logo sits close above the bar rather than a full margin away.
 */
private val SearchBarLogoOverlap = 12.dp

/** Keeps the Google logo clear of the screen's rounded bottom corner. */
private val SearchBarLogoInset = 16.dp

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun MapPickerScreen(
    modifier: Modifier = Modifier,
    initialCoordinate: Coordinate,
    spotsController: ReportSpotsController,
    model: ReportDataModel = ReportDataModel.shared,
    onDismiss: () -> Unit,
    onConfirm: (Coordinate, Locator) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    val modelLocator by model.locator.collectAsState()

    var selectedMode by remember { mutableStateOf(MapModeOption.STANDARD) }
    var currentCoordinate by remember { mutableStateOf(initialCoordinate) }
    var locator by remember {
        mutableStateOf(
            if (modelLocator.cityId.isNotEmpty()) {
                modelLocator.copy(lat = initialCoordinate.lat, lng = initialCoordinate.lng)
            } else {
                LocatorDAO.defaultLocator(lat = initialCoordinate.lat, lng = initialCoordinate.lng)
            }
        )
    }
    var searchText by remember { mutableStateOf("") }
    val density = LocalDensity.current
    var searchBarHeightPx by remember { mutableIntStateOf(0) }
    // Read in the search bar's placement lambda, so the keyboard animation only re-places the bar
    val imeInsets = WindowInsets.ime
    val navigationBarInsets = WindowInsets.navigationBars
    var hasUserInteracted by remember { mutableStateOf(false) }

    val initialLatLng = remember { LatLng(initialCoordinate.lat, initialCoordinate.lng) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            LatLng(initialCoordinate.lat, initialCoordinate.lng),
            24f
        )
    }

    val spotsState by spotsController.state.collectAsState()
    TrackPickedPlace(spotsController, cameraPositionState)

    LaunchedEffect(cameraPositionState) {
        snapshotFlow {
            Triple(
                cameraPositionState.isMoving,
                cameraPositionState.cameraMoveStartedReason,
                cameraPositionState.position.target
            )
        }.collect { (isMoving, reason, target) ->
            if (reason == CameraMoveStartedReason.GESTURE) {
                hasUserInteracted = true
            }
            val updatedCoord = Coordinate(target.latitude, target.longitude)
            currentCoordinate = updatedCoord

            val results = FloatArray(1)
            Location.distanceBetween(
                initialLatLng.latitude,
                initialLatLng.longitude,
                target.latitude,
                target.longitude,
                results
            )

            if (hasUserInteracted && results[0] > 0.5f) {
                model.updateCoordinate(updatedCoord)
                model.setDifferentLocation(true)
            }

            if (!isMoving && (hasUserInteracted || results[0] > 0.5f)) {
                model.resolveAddress(context, updatedCoord, debounceMillis = 250L) { resolved ->
                    locator = resolved
                }
            }
        }
    }

    val centerOnUserLocation: () -> Unit = {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        fusedClient.lastLocation.addOnSuccessListener { location ->
            val lat = location?.latitude ?: currentCoordinate.lat
            val lng = location?.longitude ?: currentCoordinate.lng
            coroutineScope.launch {
                hasUserInteracted = true
                val updatedCoord = Coordinate(lat, lng)
                currentCoordinate = updatedCoord
                model.updateCoordinate(updatedCoord)
                model.setDifferentLocation(true)
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 16f)
                )
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            centerOnUserLocation()
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar matching iOS MapPickerView (Circular Close, Centered Title + Subtitle, Orange Check)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.location),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.move_the_map_where_you_want_to_report_the_issue_text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    onClick = {
                        val target = cameraPositionState.position.target
                        val confirmedCoord = Coordinate(target.latitude, target.longitude)
                        val immediateLocator = locator.copy(
                            lat = confirmedCoord.lat,
                            lng = confirmedCoord.lng,
                            cityId = locator.cityId.ifEmpty {
                                LocatorDAO.defaultLocator(
                                    lat = confirmedCoord.lat,
                                    lng = confirmedCoord.lng
                                ).cityId
                            }
                        )
                        onConfirm(confirmedCoord, immediateLocator)
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.confirm_location),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            // Map Mode Segmented Control (Standard | Satellite | Hybrid)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                MapModeOption.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = MapModeOption.entries.size
                        ),
                        icon = {}
                    ) {
                        Text(stringResource(mode.titleRes))
                    }
                }
            }

            // Map Container with Target Reticle, Floating Controls, and Bottom Search Bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.changes.any { it.pressed }) {
                                        hasUserInteracted = true
                                    }
                                }
                            }
                        }
                        .pointerInteropFilter { motionEvent ->
                            if (motionEvent.actionMasked == MotionEvent.ACTION_DOWN ||
                                motionEvent.actionMasked == MotionEvent.ACTION_MOVE
                            ) {
                                hasUserInteracted = true
                            }
                            false
                        }
                ) {
                    val isDarkTheme = isSystemInDarkTheme()
                    val mapStyleOptions = rememberMapStyleOptions(isDarkTheme = isDarkTheme)
                    val mapProperties = remember(selectedMode.mapType, mapStyleOptions) {
                        MapProperties(
                            mapType = selectedMode.mapType,
                            mapStyleOptions = if (selectedMode == MapModeOption.STANDARD) mapStyleOptions else null
                        )
                    }

                    // Clamped: before the first measure the bar reads 0 and padding cannot be negative
                    val searchBarLogoPadding =
                        (with(density) { searchBarHeightPx.toDp() } - SearchBarLogoOverlap).coerceAtLeast(0.dp)
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        // Like iOS, the Google logo sits just above the floating search bar instead
                        // of under it, and inset from the screen's rounded corner. contentPadding
                        // also moves the camera target to the center of the padded area, and the
                        // confirmed location is that target: the padding must stay symmetric so the
                        // target matches the reticle drawn at the center of this Box.
                        contentPadding = PaddingValues(
                            horizontal = SearchBarLogoInset,
                            vertical = searchBarLogoPadding
                        ),
                        // Match the dark style's base color so the map doesn't flash white before tiles load
                        googleMapOptionsFactory = {
                            GoogleMapOptions().apply {
                                if (isDarkTheme) backgroundColor(0xFF242F3E.toInt())
                            }
                        },
                        properties = mapProperties,
                        uiSettings = MapUiSettings(
                            zoomControlsEnabled = false,
                            zoomGesturesEnabled = true,
                            scrollGesturesEnabled = true,
                            myLocationButtonEnabled = false,
                            compassEnabled = true
                        )
                    ) {
                        ReportSpotPins(spots = spotsState.spots)
                    }
                }

                // Centered target reticle icon matching iOS "scope" icon
                Icon(
                    imageVector = Icons.Default.GpsFixed,
                    contentDescription = stringResource(R.string.target_location),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                // Top-right vertical floating pill (Locate, Zoom In, Zoom Out) matching iOS mapControls
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 16.dp, end = 16.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = {
                                val hasFine = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_FINE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                val hasCoarse = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasFine || hasCoarse) {
                                    centerOnUserLocation()
                                } else {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NearMe,
                                contentDescription = stringResource(R.string.current_location),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.width(28.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    cameraPositionState.animate(CameraUpdateFactory.zoomIn())
                                }
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.zoom_in),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.width(28.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )

                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    cameraPositionState.animate(CameraUpdateFactory.zoomOut())
                                }
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = stringResource(R.string.zoom_out),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Bottom floating search bar matching iOS MapPickerView
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // Like iOS, the bar rides on top of the keyboard. The edge-to-edge Dialog
                        // hosting this screen uses SOFT_INPUT_ADJUST_NOTHING, so nothing moves it
                        // for us. An offset, not imePadding: it shifts only where the bar is drawn,
                        // so its measured height (and with it the map's padding and camera target)
                        // stays put. The navigation bar padding below already lifts it that much.
                        .offset {
                            IntOffset(
                                x = 0,
                                y = -(imeInsets.getBottom(this) - navigationBarInsets.getBottom(this))
                                    .coerceAtLeast(0)
                            )
                        }
                        // Measured with its insets and margins: the map reserves this room for the logo
                        .onSizeChanged { searchBarHeightPx = it.height }
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.search_a_place)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search),
                                // Shifts the icon inward within the 48dp slot: more room from the pill edge, less gap to the text
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchText.isNotEmpty()) {
                                // Mirrors the search icon: both icon centers sit 30dp from the pill's edge
                                // (this 48dp button + 6dp, the search icon's 36dp centered in its 48dp slot)
                                IconButton(
                                    onClick = { searchText = "" },
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.clear)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                if (searchText.isNotBlank()) {
                                    coroutineScope.launch {
                                        val coords = withContext(Dispatchers.IO) {
                                            runCatching {
                                                GeoCodingService(context).getCoordinatesFromAddress(searchText)
                                            }.getOrNull()
                                        }
                                        if (coords != null) {
                                            hasUserInteracted = true
                                            val updatedCoord = Coordinate(coords.first, coords.second)
                                            currentCoordinate = updatedCoord
                                            model.updateCoordinate(updatedCoord)
                                            model.setDifferentLocation(true)
                                            cameraPositionState.animate(
                                                CameraUpdateFactory.newLatLngZoom(
                                                    LatLng(coords.first, coords.second),
                                                    16f
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        ),
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    )
                }

                // Last, so that the search bar doesn't cover it on small screens
                ExistingReportTipOverlay(
                    modifier = Modifier.matchParentSize(),
                    isVisible = spotsState.isTipVisible,
                    offset = 24.dp,
                    onClose = spotsController::dismissTip
                )
            }
        }
    }
}
