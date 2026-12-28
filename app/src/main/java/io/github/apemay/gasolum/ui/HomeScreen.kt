// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.favoriteLocationDisplayName
import io.github.apemay.gasolum.core.domain.favoriteLocationId
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.PriceReferenceSource
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationOpenState
import io.github.apemay.gasolum.core.domain.stationOpening
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.ui.home.HomeStatus
import io.github.apemay.gasolum.ui.home.HomeUiState
import io.github.apemay.gasolum.ui.home.HomeViewModel
import io.github.apemay.gasolum.ui.home.StationSort
import io.github.apemay.gasolum.ui.components.DiscountQuickButton
import io.github.apemay.gasolum.ui.components.DiscountRuleDialog
import io.github.apemay.gasolum.ui.components.FieldIcon
import io.github.apemay.gasolum.ui.components.DetourProgressBar
import io.github.apemay.gasolum.ui.components.PriceRefreshBar
import io.github.apemay.gasolum.ui.components.PriceLegendSheet
import io.github.apemay.gasolum.ui.components.MapPickOverlay
import io.github.apemay.gasolum.ui.components.StationDetailsModal
import io.github.apemay.gasolum.ui.components.StationDetailsSheet
import io.github.apemay.gasolum.ui.components.StationMiniBar
import io.github.apemay.gasolum.ui.components.DetourCountSelector
import io.github.apemay.gasolum.ui.components.FavoriteKind
import io.github.apemay.gasolum.ui.components.FavoriteRenameDialog
import io.github.apemay.gasolum.ui.components.FavoriteRenameTarget
import io.github.apemay.gasolum.ui.components.FavoriteRemovalDialog
import io.github.apemay.gasolum.ui.components.StationRow
import io.github.apemay.gasolum.ui.components.rememberFavoriteRemovalController
import io.github.apemay.gasolum.ui.settings.SettingsViewModel
import io.github.apemay.gasolum.ui.tour.HomeTour
import io.github.apemay.gasolum.ui.tour.HomeTourStep
import io.github.apemay.gasolum.ui.settings.RouteAvoidanceOptions
import io.github.apemay.gasolum.ui.settings.SwitchRow
import io.github.apemay.gasolum.ui.settings.settingsViewModelFactory
import io.github.apemay.gasolum.ui.components.PlaceDropdown
import io.github.apemay.gasolum.ui.components.PlaceField
import io.github.apemay.gasolum.ui.map.StationMapView
import io.github.apemay.gasolum.ui.map.priceFilterRange
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import io.github.apemay.gasolum.ui.route.RouteScreen
import io.github.apemay.gasolum.ui.profile.RefuelDialog
import io.github.apemay.gasolum.ui.profile.RefuelViewModel
import io.github.apemay.gasolum.ui.profile.refuelViewModelFactory
import io.github.apemay.gasolum.ui.route.RouteStatus
import kotlinx.coroutines.delay
import org.koin.core.context.GlobalContext
import java.util.Locale
import kotlinx.coroutines.launch
import io.github.apemay.gasolum.ui.countryLabel
import io.github.apemay.gasolum.ui.fuelUnitSuffix

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenFuels: () -> Unit,
    onOpenUser: () -> Unit,
    onOpenDiscounts: () -> Unit = {},
    appTourCompleted: Boolean = true,
    tourTrigger: Int = 0,
    onTourCompleted: () -> Unit = {},
    onTourTriggerConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: HomeViewModel = viewModel(factory = homeViewModelFactory())
    val state by viewModel.state.collectAsState()
    val settingsViewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val refuelViewModel: RefuelViewModel = viewModel(factory = refuelViewModelFactory())
    var showMap by rememberSaveable { mutableStateOf(true) }
    var showTour by rememberSaveable { mutableStateOf(false) }
    val tourTargets = remember { mutableStateMapOf<HomeTourStep, Rect>() }
    var showRouteList by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var mapPriceFilter by remember { mutableFloatStateOf(state.mapPriceFilterFraction) }
    LaunchedEffect(state.mapPriceFilterFraction) {
        mapPriceFilter = state.mapPriceFilterFraction
    }
    val navigationState: NavigationStateRepository = remember { GlobalContext.get().get() }
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(HomeMode.NEARBY) }
    var mapViews by remember { mutableStateOf(emptyMap<MapViewMode, GeoPoint>()) }
    var initialZooms by remember { mutableStateOf(emptyMap<MapViewMode, Double>()) }
    LaunchedEffect(appTourCompleted) {
        if (!appTourCompleted) showTour = true
    }
    LaunchedEffect(tourTrigger) {
        if (tourTrigger > 0) {
            showTour = true
            onTourTriggerConsumed()
        }
    }
    LaunchedEffect(Unit) {
        val saved = navigationState.load()
        val savedMode = runCatching { HomeMode.valueOf(saved.lastMode) }.getOrDefault(HomeMode.NEARBY)
        mode = savedMode
        mapViews = saved.mapViews.mapValues { it.value.center }.filterValues { it != null }
            .mapValues { it.value!! }
        initialZooms = saved.mapViews.mapValues { it.value.zoom }.filterValues { it != null }
            .mapValues { it.value!! }
        viewModel.reloadNavigation()
    }
    var selected by remember { mutableStateOf<Station?>(null) }
    var stationSheetVisible by remember { mutableStateOf(false) }
    var stationSheetPeekHeight by remember { mutableStateOf<Dp?>(null) }
    var routeDetourBusy by remember { mutableStateOf(false) }
    var discountStation by remember { mutableStateOf<Station?>(null) }
    var renameTarget by remember { mutableStateOf<FavoriteRenameTarget?>(null) }
    var refuelStation by remember { mutableStateOf<Station?>(null) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var pickingOnMap by remember { mutableStateOf(false) }
    var mapCenter by remember { mutableStateOf<io.github.apemay.gasolum.core.domain.GeoPoint?>(null) }
    var mapFocus by remember { mutableStateOf<Station?>(null) }
    var mapZoom by remember { mutableStateOf<Double?>(null) }
    var mapBounds by remember { mutableStateOf<LatLngBounds?>(null) }
    var searchFocused by remember { mutableStateOf(false) }
    var searchBounds by remember { mutableStateOf<Rect?>(null) }
    val primaryFuel = state.activeVehicle?.fuel ?: state.fuels.firstOrNull() ?: FuelType.DIESEL_A
    val selectedStation = selected?.let { current ->
        state.stations.firstOrNull { it.id == current.id } ?: current
    }
    val selectedStationKey = selectedStation?.let {
        "${it.id.country.isoCode}:${it.id.sourceId}"
    }
    val homePriceRange = remember(state.stations, primaryFuel) {
        priceFilterRange(state.stations.mapNotNull { it.priceOf(primaryFuel)?.price?.value })
    }
    val homePriceCap = homePriceRange?.cap(mapPriceFilter)
    val homePriceFilteredStations = remember(
        state.stations,
        primaryFuel,
        homePriceCap,
        selectedStationKey,
    ) {
        if (homePriceCap == null) {
            state.stations
        } else {
            state.stations.filter { station ->
                val key = "${station.id.country.isoCode}:${station.id.sourceId}"
                key == selectedStationKey ||
                    station.priceOf(primaryFuel)?.price?.value?.let { it <= homePriceCap } == true
            }
        }
    }
    // The selected station must survive every list/map filter until deselected.
    val homeMappedStations = remember(homePriceFilteredStations, selectedStation) {
        if (selectedStation != null &&
            homePriceFilteredStations.none { it.id == selectedStation.id }
        ) {
            homePriceFilteredStations + selectedStation
        } else {
            homePriceFilteredStations
        }
    }
    val listedStations = remember(
        homeMappedStations,
        mapBounds,
        state.center,
        selectedStation,
    ) {
        val shown = displayedStations(homeMappedStations, mapBounds, state.center)
        if (selectedStation != null && shown.none { it.id == selectedStation.id }) {
            shown + selectedStation
        } else {
            shown
        }
    }
    val stationMiniBarVisible = selectedStation != null && !stationSheetVisible
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshIfStale()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val density = LocalDensity.current
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(density)
    val selectedSheetBottomPadding = if (stationSheetVisible) {
        stationSheetPeekHeight?.let { peekHeight ->
            with(density) {
                (peekHeight.toPx() - navigationBarBottom).coerceAtLeast(0f).toDp()
            }
        } ?: 0.dp
    } else {
        0.dp
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val favoriteRemoval = rememberFavoriteRemovalController(snackbarHostState, scope)
    val favoritesEmptyMessage = stringResource(R.string.station_favorites_empty)
    LaunchedEffect(mode, mapCenter, mapZoom) {
        if (mode == HomeMode.ROUTE) return@LaunchedEffect
        val center = mapCenter ?: return@LaunchedEffect
        val zoom = mapZoom ?: return@LaunchedEffect
        delay(400)
        navigationState.saveMapView(mode.name, center, zoom)
    }

    fun closeSearchDropdown() {
        searchFocused = false
        focusManager.clearFocus()
        keyboard?.hide()
    }

    fun toggleFavoriteFilter() {
        if (state.favoriteStations.isEmpty()) {
            scope.launch {
                snackbarHostState.showSnackbar(favoritesEmptyMessage)
            }
        } else {
            viewModel.toggleFavoritesOnly()
        }
    }
    fun toggleStationFavorite(station: Station) {
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        if (key in state.favoriteStations) {
            favoriteRemoval.removeFavoriteStation(key)
        } else {
            viewModel.toggleFavorite(station)
        }
    }

    fun openStationDetails(station: Station) {
        selected = station
        stationSheetVisible = true
        stationSheetPeekHeight = null
    }

    fun showStationOnMap(station: Station) {
        val viewMode = MapViewMode.valueOf(mode.name)
        mapViews = mapViews + (viewMode to station.location)
        initialZooms = initialZooms + (viewMode to 15.0)
        mapCenter = station.location
        mapZoom = 15.0
        mapFocus = station
        showMap = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> viewModel.onLocationPermissionResult(granted) }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding(),
            ) {
                ModeBar(
                    mode = mode,
                    onOpenUser = onOpenUser,
                    onModeChange = { newMode ->
                        closeSearchDropdown()
                        pickingOnMap = false
                        selected = null
                        stationSheetVisible = false
                        if (mode != HomeMode.ROUTE) {
                            val oldModeView = MapViewMode.valueOf(mode.name)
                            mapCenter?.let { center ->
                                mapZoom?.let { zoom ->
                                    mapViews = mapViews + (oldModeView to center)
                                    initialZooms = initialZooms + (oldModeView to zoom)
                                    scope.launch {
                                        navigationState.saveMapView(oldModeView.name, center, zoom)
                                    }
                                }
                            }
                        }
                        if (newMode != HomeMode.ROUTE) showRouteList = false
                        val newModeView = MapViewMode.valueOf(newMode.name)
                        mapCenter = mapViews[newModeView]
                        mapZoom = initialZooms[newModeView]
                        mode = newMode
                        scope.launch { navigationState.saveLastMode(newMode.name) }
                    },
                    onOpenSettings = {
                        closeSearchDropdown()
                        onOpenSettings()
                    },
                    onTourTarget = { step, bounds -> tourTargets[step] = bounds },
                )
                if (mode == HomeMode.NEARBY) {
                    val centerFavorite = state.center?.let { point ->
                        state.favoriteLocations.firstOrNull { it.id == favoriteLocationId(point) }
                    }
                    HomeHeader(
                        state = state,
                        onQueryChange = { query -> viewModel.onSearchQueryChange(query, mapCenter) },
                        onClearQuery = { viewModel.onSearchQueryChange("", mapCenter) },
                        isFavorite = centerFavorite != null,
                        onToggleFavorite = {
                            state.center?.let { point ->
                                val id = favoriteLocationId(point)
                                if (state.favoriteLocations.any { it.id == id }) {
                                    favoriteRemoval.removeFavoriteLocation(id)
                                } else {
                                    viewModel.toggleFavoriteLocation(point, state.searchQuery)
                                }
                            }
                        },
                        onRenameFavorite = centerFavorite?.let { favorite ->
                            {
                                renameTarget = FavoriteRenameTarget(
                                    kind = FavoriteKind.Location,
                                    id = favorite.id,
                                    officialName = favorite.name,
                                    currentName = favorite.customName.orEmpty(),
                                )
                            }
                        },
                        active = searchFocused,
                        onFocusChanged = { focused ->
                            if (focused) {
                                // Tapping the field while picking on the map cancels
                                // the picker and reopens the dropdown.
                                pickingOnMap = false
                                searchFocused = true
                            }
                        },
                        onBounds = { searchBounds = it },
                        onPickOnMap = {
                            closeSearchDropdown()
                            showMap = true
                            pickingOnMap = true
                        },
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            if (mode == HomeMode.ROUTE) {
                RouteScreen(
                    onBack = null,
                    listMode = showRouteList,
                    onToggleFavorites = { toggleFavoriteFilter() },
                    onShowRouteMap = { showRouteList = false },
                    verifiedAtMillisByCountry = state.verifiedAtMillisByCountry,
                    onDetourBusyChanged = { routeDetourBusy = it },
                    bar = { status, progress, done, total, visibleStations ->
                        val busy = status == RouteStatus.Downloading || status == RouteStatus.Calculating
                        CommonBar(
                            fuels = state.fuels,
                            onOpenFuels = onOpenFuels,
                            status = when (status) {
                                RouteStatus.Downloading -> stringResource(
                                    R.string.route_downloading,
                                    progress,
                                )
                                RouteStatus.Calculating -> stringResource(R.string.route_calculating)
                                else -> null
                            },
                            busy = busy,
                            stationCount = visibleStations,
                            showMap = !showRouteList,
                            onToggleView = { showRouteList = !showRouteList },
                            onOpenFilters = {
                                closeSearchDropdown()
                                filtersOpen = true
                            },
                            discountsEnabled = state.discountsEnabled,
                            onDiscountClick = {
                                if (state.discountRules.isEmpty()) {
                                    onOpenDiscounts()
                                } else {
                                    viewModel.setDiscountsEnabled(!state.discountsEnabled)
                                }
                            },
                            onTourTarget = { step, bounds -> tourTargets[step] = bounds },
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                CommonBar(
                    fuels = state.fuels,
                    onOpenFuels = onOpenFuels,
                    status = null,
                    stationCount = listedStations.size,
                    showMap = showMap,
                    onToggleView = { showMap = !showMap },
                    onOpenFilters = {
                        closeSearchDropdown()
                        filtersOpen = true
                    },
                    discountsEnabled = state.discountsEnabled,
                    onDiscountClick = {
                        if (state.discountRules.isEmpty()) {
                            onOpenDiscounts()
                        } else {
                            viewModel.setDiscountsEnabled(!state.discountsEnabled)
                        }
                    },
                    onTourTarget = { step, bounds -> tourTargets[step] = bounds },
                )
                val movedFromSelection = mapCenter?.let { current ->
                    state.center == null || GeoMath.distanceMetres(current, state.center!!) > 200
                } == true
                val showSearchArea = showMap && mode == HomeMode.NEARBY &&
                    !pickingOnMap && !searchFocused && movedFromSelection
                Box(modifier = Modifier.weight(1f)) {
                    // Keep the map mounted while the list is shown so switching back does not
                    // recreate the MapView or rebuild all of its markers.
                    StationMapView(
                        stations = homeMappedStations,
                        styleUrl = state.mapStyleUrl,
                        center = state.center,
                        fuels = listOfNotNull(state.activeVehicle?.fuel) +
                            state.fuels.filterNot { it == state.activeVehicle?.fuel },
                        priceTiersByCountry = state.priceTiersByCountry,
                        countries = state.countries,
                        radiusMetres = state.center?.let { state.radiusKm * 1000 },
                        showPrices = state.showMapPrices,
                        showBrandLogos = state.showBrandLogos,
                        selectedStationKey = selectedStationKey,
                        onSelectStation = { openStationDetails(it) },
                        onMapTap = { /* only explicit search / pick-on-map changes the center */ },
                        initialCenter = mapViews[MapViewMode.valueOf(mode.name)],
                        initialZoom = initialZooms[MapViewMode.valueOf(mode.name)],
                        focus = mapFocus?.location,
                        onFocusConsumed = { mapFocus = null },
                        favoritesOnly = state.favoritesOnly,
                        onToggleFavorites = { toggleFavoriteFilter() },
                        onOpenLegend = { showLegend = true },
                        priceFilterRange = homePriceRange,
                        priceFilterFraction = mapPriceFilter,
                        onPriceFilterChange = { mapPriceFilter = it },
                        onPriceFilterChangeFinished = {
                            settingsViewModel.setMapPriceFilter(mapPriceFilter)
                        },
                        priceFilterUnit = fuelUnitSuffix(primaryFuel.defaultPriceUnit),
                        interactive = showMap,
                        bottomContentPadding = if (stationMiniBarVisible) 80.dp else 0.dp,
                        selectedStationBottomPadding = selectedSheetBottomPadding,
                        onCenterChanged = { mapCenter = it },
                        onCameraChanged = { point, zoom ->
                            mapCenter = point
                            mapZoom = zoom
                        },
                        onVisibleRegionChanged = { mapBounds = it },
                        myLocation = state.userLocation,
                        onRequestLocation = {
                            if (!state.hasLocationPermission) {
                                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (showMap && pickingOnMap) {
                        MapPickOverlay(
                            iconRes = R.drawable.ic_origin,
                            confirmLabel = stringResource(R.string.route_confirm_location),
                            onConfirm = {
                                mapCenter?.let(viewModel::setCenter)
                                pickingOnMap = false
                            },
                            onCancel = { pickingOnMap = false },
                            bottomPadding = if (stationMiniBarVisible) 80.dp else 0.dp,
                        )
                    }
                    if (!showMap) {
                        Surface(
                            modifier = Modifier.matchParentSize(),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            StationList(
                                state = state,
                                stations = listedStations,
                                center = state.center ?: state.userLocation,
                                sort = state.sort,
                                onSort = viewModel::setSort,
                                onSelect = { openStationDetails(it) },
                                onNavigate = viewModel::openStation,
                                onShowOnMap = { showStationOnMap(it) },
                                onToggleFavorite = { toggleStationFavorite(it) },
                                bottomContentPadding = if (stationMiniBarVisible) 80.dp else 0.dp,
                            )
                        }
                    }
                    if (showSearchArea) {
                        Surface(
                            onClick = { mapCenter?.let(viewModel::setCenter) },
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.search_this_area),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    selectedStation
                        ?.takeIf { !stationSheetVisible }
                        ?.let { station ->
                            StationMiniBar(
                                station = station,
                                fuels = state.fuels,
                                customName = state.favoriteStationNames[
                                    "${station.id.country.isoCode}:${station.id.sourceId}"
                                ],
                                showBrandLogos = state.showBrandLogos,
                                onExpand = {
                                    stationSheetPeekHeight = null
                                    stationSheetVisible = true
                                },
                                onDismiss = {
                                    selected = null
                                    stationSheetVisible = false
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                }
            }
            AnimatedVisibility(
                visible = state.priceRefresh.running,
                enter = expandVertically(expandFrom = Alignment.Bottom) +
                    slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) +
                    slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                PriceRefreshBar(state = state.priceRefresh)
            }
            AnimatedVisibility(
                visible = mode == HomeMode.ROUTE && routeDetourBusy,
                enter = expandVertically(expandFrom = Alignment.Bottom) +
                    slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Bottom) +
                    slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                DetourProgressBar()
            }
        }
    }

        val bounds = searchBounds
        if (searchFocused && bounds != null && !pickingOnMap) {
            val topPx = bounds.bottom.roundToInt()
            val leftPx = bounds.left.roundToInt()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, topPx) }
                    .zIndex(1f)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                        closeSearchDropdown()
                    },
            )
            PlaceDropdown(
                results = state.searchResults,
                favorites = state.favoriteLocations,
                onFavoriteSelected = { favorite ->
                    viewModel.onPlaceSelected(
                        PlaceResult(
                            id = 0,
                            name = favoriteLocationDisplayName(favorite.customName, favorite.name),
                            city = null,
                            kind = "favorite",
                            latitude = favorite.latitude,
                            longitude = favorite.longitude,
                        ),
                    )
                    closeSearchDropdown()
                },
                onMyLocation = {
                    closeSearchDropdown()
                    if (state.hasLocationPermission) {
                        viewModel.useCurrentLocation()
                    } else {
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                onPickOnMap = {
                    closeSearchDropdown()
                    showMap = true
                    pickingOnMap = true
                },
                onSelect = { place ->
                    viewModel.onPlaceSelected(place)
                    closeSearchDropdown()
                },
                shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                modifier = Modifier
                    .offset { IntOffset(leftPx, topPx) }
                    .width(with(density) { bounds.width.toDp() })
                    .zIndex(2f),
            )
        }
        if (filtersOpen) {
            SearchConditionsPanel(
                state = state,
                route = mode == HomeMode.ROUTE,
                onClose = { filtersOpen = false },
                onRadius = viewModel::setRadius,
                onOpenFilter = viewModel::setOpenFilter,
                onRouteRadius = viewModel::setRouteRadius,
                onRouteDetour = viewModel::setRouteMaxDetour,
                onRouteDetourCount = viewModel::setRouteDetourCount,
                onRoutePreferences = viewModel::setRoutingPreferences,
                onHideOverLimit = viewModel::setHideOverLimit,
            )
        }
    }

    selectedStation
        ?.takeIf { stationSheetVisible }
        ?.let { station ->
            StationDetailsModal(
                onDismissRequest = { stationSheetVisible = false },
                onPeekHeightChanged = { stationSheetPeekHeight = it },
            ) { showDetails ->
                val key = "${station.id.country.isoCode}:${station.id.sourceId}"
                StationDetailsSheet(
                    station = station,
                    fuels = state.fuels,
                    customName = state.favoriteStationNames[key],
                    isFavorite = key in state.favoriteStations,
                    onToggleFavorite = {
                        val wasFavorite = key in state.favoriteStations
                        toggleStationFavorite(station)
                        if (wasFavorite) {
                            selected = null
                            stationSheetVisible = false
                        }
                    },
                    onRenameFavorite = {
                        renameTarget = FavoriteRenameTarget(
                            kind = FavoriteKind.Station,
                            id = key,
                            officialName = station.officialName(),
                            currentName = state.favoriteStationNames[key].orEmpty(),
                        )
                    },
                    center = state.center ?: state.userLocation,
                    verifiedAtMillis = state.verifiedAtMillisByCountry[station.id.country],
                    onShowOnMap = {
                        showStationOnMap(station)
                        stationSheetVisible = false
                    },
                    activeVehicle = state.activeVehicle,
                    osmDetailsEnabled = state.osmFacilitiesEnabled,
                    showBrandLogos = state.showBrandLogos,
                    onNavigate = { viewModel.openStation(station) },
                    onAddRefuel = { refuelStation = station },
                    onConfigureDiscount = {
                        selected = null
                        stationSheetVisible = false
                        discountStation = station
                    },
                    referenceSource = if (state.center != null || state.userLocation != null) {
                        PriceReferenceSource.Radius(state.radiusKm * 1000)
                    } else {
                        PriceReferenceSource.Country
                    },
                    showDetails = showDetails,
                    onDismiss = { stationSheetVisible = false },
                )
            }
        }

    discountStation?.let { station ->
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        DiscountRuleDialog(
            initial = state.discountRules.firstOrNull { it.stationKey == key },
            stationKey = key,
            stationName = station.officialName(),
            stationBrand = station.brand,
            existingRules = state.discountRules,
            discountsEnabled = state.discountsEnabled,
            onDismiss = { discountStation = null },
            onSave = { rule ->
                settingsViewModel.saveDiscountRule(rule)
                discountStation = null
            },
        )
    }

    refuelStation?.let { station ->
        RefuelDialog(
            station = station,
            vehicles = state.vehicles,
            activeVehicle = state.activeVehicle,
            onDismiss = { refuelStation = null },
            onSave = { entry ->
                refuelViewModel.add(entry)
                refuelStation = null
            },
        )
    }

    if (state.wifiWarning) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissWifiWarning,
            title = { Text(stringResource(R.string.wifi_warning_title)) },
            text = { Text(stringResource(R.string.wifi_warning_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.refresh(force = true) }) {
                    Text(stringResource(R.string.wifi_warning_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissWifiWarning) {
                    Text(stringResource(R.string.wifi_warning_cancel))
                }
            },
        )
    }

    if (showLocationDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            confirmButton = {
                TextButton(onClick = { showLocationDialog = false }) {
                    Text(stringResource(R.string.common_close))
                }
            },
            text = { Text(stringResource(R.string.home_no_location_permission)) },
        )
    }

    if (showLegend) {
        PriceLegendSheet(onDismiss = { showLegend = false })
    }

    FavoriteRemovalDialog(favoriteRemoval)
    FavoriteRenameDialog(
        target = renameTarget,
        onDismiss = { renameTarget = null },
        onSave = { target, name ->
            favoriteRemoval.renameFavorite(target, name)
            if (target.kind == FavoriteKind.Location) {
                val display = name.trim().ifEmpty { target.officialName }
                state.center?.let { center ->
                    if (favoriteLocationId(center) == target.id) {
                        viewModel.setSelectedLocationName(display)
                    }
                }
            }
            renameTarget = null
        },
    )
    if (showTour) {
        HomeTour(
            targets = tourTargets,
            onComplete = {
                showTour = false
                onTourCompleted()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SearchConditionsPanel(
    state: HomeUiState,
    route: Boolean,
    onClose: () -> Unit,
    onRadius: (Int) -> Unit,
    onOpenFilter: (OpenFilter) -> Unit,
    onRouteRadius: (Int) -> Unit,
    onRouteDetour: (Int) -> Unit,
    onRouteDetourCount: (Int) -> Unit,
    onRoutePreferences: (RoutingPreferences) -> Unit,
    onHideOverLimit: (Boolean) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (route) Modifier.fillMaxHeight() else Modifier.heightIn(max = 420.dp))
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp, bottom = 2.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .align(Alignment.CenterHorizontally),
            )
            Text(
                text = stringResource(
                    if (route) R.string.route_conditions_title else R.string.search_conditions_title,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            if (route) {
                Text(
                    text = stringResource(R.string.settings_route_radius),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                SegmentedOptions(
                    options = listOf("1", "3", "5", "10", "25").map { it to it },
                    selected = state.routeRadiusKm.toString(),
                    onSelect = { onRouteRadius(it.toInt()) },
                )
                Text(
                    text = stringResource(R.string.settings_route_detour_minutes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                SegmentedOptions(
                    options = listOf(
                        "1" to "1",
                        "3" to "3",
                        "5" to "5",
                        "10" to "10",
                        "0" to stringResource(R.string.settings_route_all),
                    ),
                    selected = state.routeMaxDetourMinutes.toString(),
                    onSelect = { onRouteDetour(it.toInt()) },
                )
                DetourCountSelector(
                    selected = state.routeDetourCount,
                    onSelect = onRouteDetourCount,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalPadding = 0.dp,
                )
                RouteAvoidanceOptions(
                    preferences = state.routingPreferences,
                    onPreferencesChange = onRoutePreferences,
                    horizontalPadding = 0.dp,
                )
                SwitchRow(
                    title = stringResource(R.string.settings_hide_over_limit),
                    summary = stringResource(R.string.settings_hide_over_limit_summary),
                    checked = state.hideOverLimitStations,
                    onCheckedChange = onHideOverLimit,
                    horizontalPadding = 0.dp,
                )
            } else {
                Text(
                    text = stringResource(R.string.settings_radius_km),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                SegmentedOptions(
                    options = AppSettings.RADIUS_OPTIONS.map { it.toString() to it.toString() },
                    selected = state.radiusKm.toString(),
                    onSelect = { onRadius(it.toInt()) },
                )
            }
            Text(
                text = stringResource(R.string.station_status_filter),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            )
            SegmentedOptions(
                options = listOf(
                    OpenFilter.ALL.name to stringResource(R.string.open_filter_all),
                    OpenFilter.OPEN.name to stringResource(R.string.open_filter_open),
                    OpenFilter.CLOSED.name to stringResource(R.string.open_filter_closed),
                ),
                selected = state.openFilter.name,
                onSelect = { value -> onOpenFilter(OpenFilter.valueOf(value)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SegmentedOptions(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (id, label) ->
            SegmentedButton(
                selected = id == selected,
                onClick = { onSelect(id) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {},
                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

@Composable
private fun HomeHeader(
    state: HomeUiState,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onRenameFavorite: (() -> Unit)? = null,
    active: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onBounds: (Rect) -> Unit,
    onPickOnMap: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(top = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlaceField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = stringResource(R.string.search_hint),
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { onBounds(it.boundsInRoot()) },
                    shape = if (active) {
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    } else {
                        MaterialTheme.shapes.medium
                    },
                    onFocusChange = onFocusChanged,
                    leading = {
                        Icon(
                            painter = painterResource(R.drawable.ic_origin),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            if (state.placeSelected && state.center != null) {
                                if (isFavorite && onRenameFavorite != null) {
                                    FieldIcon(
                                        iconRes = R.drawable.ic_edit,
                                        description = stringResource(R.string.profile_rename_edit),
                                        onClick = onRenameFavorite,
                                    )
                                }
                                FieldIcon(
                                    iconRes = if (isFavorite) R.drawable.ic_favorite_filled
                                    else R.drawable.ic_favorite_border,
                                    description = stringResource(
                                        if (isFavorite) R.string.station_favorite_remove
                                        else R.string.station_favorite_add,
                                    ),
                                    onClick = onToggleFavorite,
                                )
                            }
                            if (state.searchQuery.isNotEmpty()) {
                                FieldIcon(
                                    iconRes = R.drawable.ic_close,
                                    description = stringResource(R.string.search_clear),
                                    onClick = onClearQuery,
                                )
                            }
                        }
                    },
                )
            }
            if (state.searching) {
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            } else if (!active && !state.placeSelected && state.searchQuery.length >= 2 && state.searchResults.isEmpty()) {
                Text(
                    text = stringResource(R.string.search_no_results),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CommonBar(
    fuels: List<FuelType>,
    onOpenFuels: () -> Unit,
    status: String?,
    onOpenFilters: () -> Unit,
    discountsEnabled: Boolean = false,
    onDiscountClick: (() -> Unit)? = null,
    busy: Boolean = false,
    stationCount: Int? = null,
    showMap: Boolean = true,
    onToggleView: (() -> Unit)? = null,
    onTourTarget: (HomeTourStep, Rect) -> Unit = { _, _ -> },
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.onGloballyPositioned {
                onTourTarget(HomeTourStep.CONTROLS, it.boundsInRoot())
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onOpenFilters) {
                Icon(
                    painter = painterResource(R.drawable.ic_tune),
                    contentDescription = stringResource(R.string.search_conditions),
                )
            }
            fuels.firstOrNull()?.let { primaryFuel ->
                val extra = fuels.size - 1
                AssistChip(
                    onClick = onOpenFuels,
                    shape = MaterialTheme.shapes.small,
                    label = {
                        Row {
                            Text(
                                text = fuelLabel(primaryFuel),
                                maxLines = 1,
                            )
                            if (extra > 0) {
                                Text(
                                    text = " +$extra",
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                )
            }
            onDiscountClick?.let { click ->
                DiscountQuickButton(
                    enabled = discountsEnabled,
                    onClick = click,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        if (stationCount != null && onToggleView != null && !busy) {
            Surface(
                onClick = onToggleView,
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.height(32.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(if (showMap) R.drawable.ic_list else R.drawable.ic_map),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (showMap) {
                            stringResource(R.string.station_list_count, stationCount)
                        } else {
                            stringResource(R.string.station_map_view)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 5.dp),
                        maxLines = 1,
                    )
                }
            }
        }
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
        }
        status?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                modifier = Modifier.padding(start = if (busy) 6.dp else 0.dp),
            )
        }
    }
}

private fun displayedStations(
    stations: List<Station>,
    bounds: LatLngBounds?,
    center: GeoPoint?,
): List<Station> {
    if (center != null || bounds == null) return stations
    return stations.filter { station ->
        bounds.contains(LatLng(station.location.latitude, station.location.longitude))
    }
}

@Composable
private fun StationList(
    state: HomeUiState,
    stations: List<Station>,
    center: GeoPoint?,
    sort: StationSort,
    onSort: (StationSort) -> Unit,
    onSelect: (Station) -> Unit,
    onNavigate: (Station) -> Unit,
    onShowOnMap: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 12.dp,
            top = 12.dp,
            end = 12.dp,
            bottom = 12.dp + bottomContentPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(32.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.sort_by),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CompactSortRow(
                    options = listOf(
                        StationSort.PRICE to stringResource(R.string.sort_price),
                        StationSort.DISTANCE to stringResource(R.string.sort_distance),
                        StationSort.NAME to stringResource(R.string.sort_name),
                    ),
                    selected = sort,
                    onSelect = onSort,
                    modifier = Modifier.weight(1f).height(30.dp),
                )
            }
        }
        items(stations.take(200)) { station ->
            StationRow(
                station = station,
                fuels = state.fuels,
                center = center,
                showCountryCode = state.countries.size > 1,
                onClick = { onSelect(station) },
                onNavigate = { onNavigate(station) },
                onShowOnMap = { onShowOnMap(station) },
                isFavorite = "${station.id.country.isoCode}:${station.id.sourceId}" in state.favoriteStations,
                verifiedAtMillis = state.verifiedAtMillisByCountry[station.id.country],
                onToggleFavorite = { onToggleFavorite(station) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        if (stations.isEmpty()) {
            item { Text(stringResource(R.string.home_empty), modifier = Modifier.padding(8.dp)) }
        }
    }
}

@Composable
internal fun CompactSortRow(
    options: List<Pair<StationSort, String>>,
    selected: StationSort,
    onSelect: (StationSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (option, label) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        if (option == selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    )
                    .clickable { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (option == selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun homeViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val koin = GlobalContext.get()
        return HomeViewModel(
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
            koin.get(),
        ) as T
    }
}

private enum class HomeMode { NEARBY, ROUTE }

@Composable
private fun ModeBar(
    mode: HomeMode,
    onOpenUser: () -> Unit,
    onModeChange: (HomeMode) -> Unit,
    onOpenSettings: () -> Unit,
    onTourTarget: (HomeTourStep, Rect) -> Unit = { _, _ -> },
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(38.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraLarge)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ModeTab(
                icon = {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = stringResource(R.string.mode_nearby),
                active = mode == HomeMode.NEARBY,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned {
                        onTourTarget(HomeTourStep.LOCATION, it.boundsInRoot())
                    },
                onClick = { onModeChange(HomeMode.NEARBY) },
            )
            ModeTab(
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_route),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = stringResource(R.string.mode_route),
                active = mode == HomeMode.ROUTE,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .onGloballyPositioned {
                        onTourTarget(HomeTourStep.ROUTE, it.boundsInRoot())
                    },
                onClick = { onModeChange(HomeMode.ROUTE) },
            )
        }
        IconButton(
            onClick = onOpenUser,
            modifier = Modifier
                .size(38.dp)
                .onGloballyPositioned {
                    onTourTarget(HomeTourStep.ACCOUNT, it.boundsInRoot())
                },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_person),
                contentDescription = stringResource(R.string.profile_title),
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = stringResource(R.string.settings_title),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ModeTab(
    icon: @Composable () -> Unit,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides if (active) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                icon()
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}
