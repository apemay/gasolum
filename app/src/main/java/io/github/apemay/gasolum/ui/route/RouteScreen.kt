/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import io.github.apemay.gasolum.core.domain.routing.DetourFailure
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.MapViewport
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import io.github.apemay.gasolum.ui.components.StationDetailsModal
import io.github.apemay.gasolum.ui.components.StationDetailsSheet
import io.github.apemay.gasolum.ui.CompactSortRow
import io.github.apemay.gasolum.ui.components.StationRow
import io.github.apemay.gasolum.ui.components.rememberFavoriteRemovalController
import io.github.apemay.gasolum.ui.home.StationSort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.ui.profile.RefuelDialog
import io.github.apemay.gasolum.ui.profile.RefuelViewModel
import io.github.apemay.gasolum.ui.settings.SettingsViewModel
import io.github.apemay.gasolum.ui.settings.settingsViewModelFactory
import io.github.apemay.gasolum.ui.profile.refuelViewModelFactory
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.core.domain.PriceReferenceSource
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.favoriteLocationDisplayName
import io.github.apemay.gasolum.core.domain.favoriteLocationId
import io.github.apemay.gasolum.core.domain.favoriteRouteId
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.routing.DetourResult
import io.github.apemay.gasolum.core.domain.routing.routeDifference
import org.koin.core.context.GlobalContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.android.style.sources.RasterSource
import org.maplibre.android.style.sources.TileSet
import android.content.Context
import android.graphics.RectF
import org.maplibre.geojson.Point
import androidx.compose.ui.res.painterResource
import io.github.apemay.gasolum.ui.components.BackButton
import io.github.apemay.gasolum.ui.components.FavoriteKind
import io.github.apemay.gasolum.ui.components.FavoriteRemovalDialog
import io.github.apemay.gasolum.ui.components.FavoriteRenameDialog
import io.github.apemay.gasolum.ui.components.FavoriteRenameTarget
import io.github.apemay.gasolum.ui.components.FieldIcon
import io.github.apemay.gasolum.ui.components.MapPickOverlay
import io.github.apemay.gasolum.ui.components.PlaceDropdown
import io.github.apemay.gasolum.ui.components.PlaceField
import io.github.apemay.gasolum.ui.components.MapControl
import io.github.apemay.gasolum.ui.components.DiscountRuleDialog
import io.github.apemay.gasolum.ui.components.MapAttribution
import io.github.apemay.gasolum.ui.components.StationMiniBar
import io.github.apemay.gasolum.ui.components.PriceLegendSheet
import io.github.apemay.gasolum.ui.map.CountryMask
import io.github.apemay.gasolum.ui.map.PriceFilterRange
import io.github.apemay.gasolum.ui.map.PriceFilterSlider
import io.github.apemay.gasolum.ui.map.PRICE_SLIDER_VERTICAL_OFFSET
import io.github.apemay.gasolum.ui.map.priceFilterRange
import io.github.apemay.gasolum.ui.map.PIN_VERY_CHEAP
import io.github.apemay.gasolum.ui.map.PIN_CHEAP
import io.github.apemay.gasolum.ui.map.PIN_VERY_EXPENSIVE
import io.github.apemay.gasolum.ui.map.PIN_EXPENSIVE
import io.github.apemay.gasolum.ui.map.PIN_MID
import io.github.apemay.gasolum.ui.map.PIN_NEUTRAL
import io.github.apemay.gasolum.ui.map.PIN_VERY_CHEAP_DISCOUNT
import io.github.apemay.gasolum.ui.map.PIN_CHEAP_DISCOUNT
import io.github.apemay.gasolum.ui.map.PIN_MID_DISCOUNT
import io.github.apemay.gasolum.ui.map.PIN_EXPENSIVE_DISCOUNT
import io.github.apemay.gasolum.ui.map.PIN_VERY_EXPENSIVE_DISCOUNT
import io.github.apemay.gasolum.ui.map.PIN_NEUTRAL_DISCOUNT
import io.github.apemay.gasolum.ui.map.BRAND_LOGO_PROPERTY
import io.github.apemay.gasolum.ui.map.addBrandLogoLayer
import io.github.apemay.gasolum.ui.map.addPriceText
import io.github.apemay.gasolum.ui.map.ensurePinImages
import io.github.apemay.gasolum.ui.map.ensurePricePinImages
import io.github.apemay.gasolum.ui.map.COMPACT_PIN_SCALE
import io.github.apemay.gasolum.ui.map.PricePin
import io.github.apemay.gasolum.ui.map.updateLayerVisibility
import io.github.apemay.gasolum.ui.theme.ForestDeep
import io.github.apemay.gasolum.ui.map.updateCurrentLocationMarker
import io.github.apemay.gasolum.ui.map.ensureBrandLogoImages
import io.github.apemay.gasolum.ui.map.routeDestinationMarkerBitmap
import io.github.apemay.gasolum.ui.map.routeEventMarkerBitmap
import io.github.apemay.gasolum.ui.map.routeOriginMarkerBitmap
import io.github.apemay.gasolum.ui.map.selectedPinImageId
import io.github.apemay.gasolum.ui.map.PRICE_PIN_IMAGE_PROPERTY
import io.github.apemay.gasolum.ui.map.PRICE_PIN_SORT_KEY_PROPERTY
import io.github.apemay.gasolum.ui.map.PricePinImageSpec
import io.github.apemay.gasolum.ui.map.ensureBrandPricePinImages
import io.github.apemay.gasolum.ui.map.pricePinImageSpec
import io.github.apemay.gasolum.ui.map.pricePinSortKey
import io.github.apemay.gasolum.ui.map.priceTextProperties
import io.github.apemay.gasolum.ui.map.selectedIconSizeExpression
import io.github.apemay.gasolum.ui.map.selectedTextSizeExpression
import io.github.apemay.gasolum.ui.map.pruneBrandPricePinImages
import io.github.apemay.gasolum.ui.map.SELECTED_STATION_PROPERTY
import io.github.apemay.gasolum.ui.branding.BrandLogos
import io.github.apemay.gasolum.ui.components.MapControls
import io.github.apemay.gasolum.ui.components.MapZoomControls
import io.github.apemay.gasolum.ui.formatDistance
import io.github.apemay.gasolum.ui.formatFuelPrice
import io.github.apemay.gasolum.ui.fuelUnitSuffix

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteScreen(
    onBack: (() -> Unit)? = null,
    listMode: Boolean = false,
    onToggleFavorites: (() -> Unit)? = null,
    onShowRouteMap: (() -> Unit)? = null,
    verifiedAtMillisByCountry: Map<Country, Long?> = emptyMap(),
    onDetourBusyChanged: (Boolean) -> Unit = {},
    bar: (@Composable (RouteStatus, Int, Int, Int, Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val viewModel: RouteViewModel = viewModel(factory = routeViewModelFactory())
    val state by viewModel.state.collectAsState()
    val showMapPrices = state.showMapPrices
    val detouring = state.detouring
    LaunchedEffect(detouring) { onDetourBusyChanged(detouring) }
    DisposableEffect(Unit) { onDispose { onDetourBusyChanged(false) } }
    val settingsViewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val favoriteRemoval = rememberFavoriteRemovalController(snackbarHostState, scope)
    var showLongRouteInfo by remember { mutableStateOf(false) }
    val longRouteWarningMessage = stringResource(R.string.route_long_warning)
    val longRouteMoreInfo = stringResource(R.string.route_long_more_info)
    val refuelViewModel: RefuelViewModel = viewModel(factory = refuelViewModelFactory())
    var refuelStation by remember { mutableStateOf<Station?>(null) }
    val originFavoriteLocation = state.origin?.let { point ->
        state.favoriteLocations.firstOrNull { it.id == favoriteLocationId(point) }
    }
    val destinationFavoriteLocation = state.destination?.let { point ->
        state.favoriteLocations.firstOrNull { it.id == favoriteLocationId(point) }
    }
    val originFavorite = originFavoriteLocation != null
    val destinationFavorite = destinationFavoriteLocation != null
    val routeFavorite = state.origin?.let { origin ->
        state.destination?.let { destination ->
            state.favoriteRoutes.any { it.id == favoriteRouteId(origin, destination) }
        }
    } == true
    LaunchedEffect(state.longRouteWarningId) {
        if (state.longRouteWarningId == 0) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = longRouteWarningMessage,
            actionLabel = longRouteMoreInfo,
            withDismissAction = true,
            duration = SnackbarDuration.Indefinite,
        )
        if (result == SnackbarResult.ActionPerformed) {
            showLongRouteInfo = true
        }
        viewModel.consumeLongRouteWarning()
    }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    // Selection and sheet visibility are separate so closing the sheet keeps
    // the detour preview and the outlined pin on the map.
    var stationSheetVisible by remember { mutableStateOf(false) }
    val freshSelectedStation = selectedStation?.let { current ->
        state.rows.firstOrNull { it.station.id == current.id }?.station ?: current
    }
    val stationMiniBarVisible = freshSelectedStation != null && !stationSheetVisible
    var discountStation by remember { mutableStateOf<Station?>(null) }
    var renameTarget by remember { mutableStateOf<FavoriteRenameTarget?>(null) }
    var focusedField by remember { mutableStateOf<PickMode?>(null) }
    var mapCenter by remember { mutableStateOf<GeoPoint?>(null) }
    var mapZoom by remember { mutableStateOf<Double?>(null) }
    var routeViewport by remember { mutableStateOf<MapViewport?>(null) }
    var routeViewportLoaded by remember { mutableStateOf(false) }
    var showLegend by remember { mutableStateOf(false) }
    var routePriceFilter by remember { mutableFloatStateOf(state.routePriceFilterFraction) }
    LaunchedEffect(state.routePriceFilterFraction) {
        routePriceFilter = state.routePriceFilterFraction
    }
    fun showStationOnMap(station: Station) {
        routeViewport = MapViewport(center = station.location, zoom = 15.0)
        onShowRouteMap?.invoke()
    }

    fun toggleStationFavorite(station: Station) {
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        if (key in state.favoriteStations) {
            favoriteRemoval.removeFavoriteStation(key)
        } else {
            viewModel.toggleFavorite(station)
        }
    }
    var lastRouteEndpoints by remember { mutableStateOf<Pair<GeoPoint?, GeoPoint?>?>(null) }
    val navigationState: NavigationStateRepository = remember { GlobalContext.get().get() }
    LaunchedEffect(Unit) {
        routeViewport = navigationState.load().mapViews[MapViewMode.ROUTE]
        routeViewportLoaded = true
    }
    LaunchedEffect(state.origin, state.destination, routeViewportLoaded, state.navigationRestored) {
        if (!routeViewportLoaded || !state.navigationRestored) return@LaunchedEffect
        val current = state.origin to state.destination
        val previous = lastRouteEndpoints
        if (previous == null) {
            lastRouteEndpoints = current
            return@LaunchedEffect
        }
        if (current == previous) return@LaunchedEffect
        val removedEndpoint = (previous.first != null && current.first == null) ||
            (previous.second != null && current.second == null)
        // Clearing an endpoint must not reset the camera. Keep the view the
        // user is looking at; replacing an endpoint still re-frames the route.
        routeViewport = if (removedEndpoint) {
            mapCenter?.let { MapViewport(center = it, zoom = mapZoom) } ?: routeViewport
        } else {
            null
        }
        lastRouteEndpoints = current
    }
    LaunchedEffect(mapCenter, mapZoom) {
        val center = mapCenter ?: return@LaunchedEffect
        val zoom = mapZoom ?: return@LaunchedEffect
        navigationState.saveMapView(MapViewMode.ROUTE.name, center, zoom)
    }
    var originBounds by remember { mutableStateOf<Rect?>(null) }
    var destinationBounds by remember { mutableStateOf<Rect?>(null) }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state.navigationRestored) {
        if (state.navigationRestored) {
            viewModel.reloadNavigation()
            viewModel.resumeRouteIfNeeded()
        }
    }
    fun openStationDetails(station: Station) {
        // The sheet is opened over the map so the calculated detour and the
        // base route can be compared. If it came from the list, switch back
        // to the map for that preview.
        if (listMode) {
            onShowRouteMap?.invoke()
        }
        routeViewport = null
        selectedStation = station
        stationSheetVisible = true
        viewModel.calculateStationDetour(station)
    }

    LaunchedEffect(state.origin, state.destination) {
        if (selectedStation != null) {
            selectedStation = null
            stationSheetVisible = false
        }
    }

    fun closeDropdown() {
        focusedField = null
        focusManager.clearFocus()
        keyboard?.hide()
    }

    fun pickOnMap(mode: PickMode) {
        focusManager.clearFocus()
        keyboard?.hide()
        focusedField = null
        viewModel.startMapPick(mode)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOffset = it.boundsInRoot().topLeft },
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        onBack?.let { back ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                BackButton(back)
                Text(
                    text = stringResource(R.string.route_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaceField(
                    value = state.originQuery,
                    onValueChange = { query ->
                        viewModel.onOriginQueryChange(query, mapCenter ?: state.userLocation ?: state.origin)
                    },
                    placeholder = stringResource(R.string.route_origin),
                    modifier = Modifier.weight(1f).onGloballyPositioned { originBounds = it.boundsInRoot() },
                    shape = if (focusedField == PickMode.Origin) {
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    } else {
                        MaterialTheme.shapes.medium
                    },
                    onFocus = { viewModel.setActiveField(PickMode.Origin) },
                    onFocusChange = { focused ->
                        if (focused) {
                            viewModel.cancelMapPick()
                            focusedField = PickMode.Origin
                        }
                    },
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
                            originFavoriteLocation?.let { favorite ->
                                FieldIcon(
                                    iconRes = R.drawable.ic_edit,
                                    description = stringResource(R.string.profile_rename_edit),
                                    onClick = {
                                        renameTarget = FavoriteRenameTarget(
                                            kind = FavoriteKind.Location,
                                            id = favorite.id,
                                            officialName = favorite.name,
                                            currentName = favorite.customName.orEmpty(),
                                        )
                                    },
                                )
                            }
                            state.origin?.let { point ->
                                FieldIcon(
                                    iconRes = if (originFavorite) R.drawable.ic_favorite_filled
                                    else R.drawable.ic_favorite_border,
                                    description = stringResource(
                                        if (originFavorite) R.string.station_favorite_remove
                                        else R.string.station_favorite_add,
                                    ),
                                    onClick = {
                                        if (originFavorite) {
                                            favoriteRemoval.removeFavoriteLocation(favoriteLocationId(point))
                                        } else {
                                            viewModel.toggleFavoriteLocation(point, state.originQuery)
                                        }
                                    },
                                )
                            }
                            if (state.originQuery.isNotEmpty()) {
                                FieldIcon(
                                    iconRes = R.drawable.ic_close,
                                    description = stringResource(R.string.search_clear),
                                    onClick = viewModel::clearOrigin,
                                )
                            }
                        }
                    },
                )
                if (state.origin != null && state.destination != null) {
                    FieldIcon(
                        iconRes = R.drawable.ic_swap,
                        description = stringResource(R.string.route_swap_origin_destination),
                        onClick = viewModel::swapOriginDestination,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaceField(
                    value = state.destinationQuery,
                    onValueChange = { query ->
                    viewModel.onDestinationQueryChange(query, mapCenter ?: state.userLocation ?: state.origin)
                },
                    placeholder = stringResource(R.string.route_destination),
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { destinationBounds = it.boundsInRoot() },
                    shape = if (focusedField == PickMode.Destination) {
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    } else {
                        MaterialTheme.shapes.medium
                    },
                    onFocus = { viewModel.setActiveField(PickMode.Destination) },
                    onFocusChange = { focused ->
                        if (focused) {
                            viewModel.cancelMapPick()
                            focusedField = PickMode.Destination
                        }
                    },
                    leading = {
                        Icon(
                            painter = painterResource(R.drawable.ic_flag_checkered),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            destinationFavoriteLocation?.let { favorite ->
                                FieldIcon(
                                    iconRes = R.drawable.ic_edit,
                                    description = stringResource(R.string.profile_rename_edit),
                                    onClick = {
                                        renameTarget = FavoriteRenameTarget(
                                            kind = FavoriteKind.Location,
                                            id = favorite.id,
                                            officialName = favorite.name,
                                            currentName = favorite.customName.orEmpty(),
                                        )
                                    },
                                )
                            }
                            state.destination?.let { point ->
                                FieldIcon(
                                    iconRes = if (destinationFavorite) R.drawable.ic_favorite_filled
                                    else R.drawable.ic_favorite_border,
                                    description = stringResource(
                                        if (destinationFavorite) R.string.station_favorite_remove
                                        else R.string.station_favorite_add,
                                    ),
                                    onClick = {
                                        if (destinationFavorite) {
                                            favoriteRemoval.removeFavoriteLocation(favoriteLocationId(point))
                                        } else {
                                            viewModel.toggleFavoriteLocation(point, state.destinationQuery)
                                        }
                                    },
                                )
                            }
                            if (state.destinationQuery.isNotEmpty()) {
                                FieldIcon(
                                    iconRes = R.drawable.ic_close,
                                    description = stringResource(R.string.search_clear),
                                    onClick = viewModel::clearDestination,
                                )
                            }
                        }
                    },
                )
                if (state.origin != null && state.destination != null) {
                    FieldIcon(
                        iconRes = if (routeFavorite) R.drawable.ic_favorite_filled
                        else R.drawable.ic_favorite_border,
                        description = stringResource(
                            if (routeFavorite) R.string.route_favorite_remove
                            else R.string.route_favorite_add,
                        ),
                        onClick = {
                            if (routeFavorite) {
                                val origin = state.origin
                                val destination = state.destination
                                if (origin != null && destination != null) {
                                    favoriteRemoval.removeFavoriteRoute(
                                        favoriteRouteId(origin, destination),
                                    )
                                }
                            } else {
                                viewModel.toggleFavoriteRoute()
                            }
                        },
                        tint = if (routeFavorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        val routePriceRange = remember(state.rows, state.fuel) {
            priceFilterRange(
                state.rows.mapNotNull { row ->
                    row.priceMillesimal ?: row.station.priceOf(state.fuel)?.price?.value
                },
            )
        }
        val routePriceCap = routePriceRange?.cap(routePriceFilter)
        val selectedRow = selectedStation?.let { current ->
            state.rows.firstOrNull { it.station.id == current.id }
        }
        val visibleRows = state.visibleRows().filter { row ->
            if (row.station.id == selectedStation?.id) {
                true
            } else if (routePriceCap == null) {
                true
            } else {
                val price = row.priceMillesimal ?: row.station.priceOf(state.fuel)?.price?.value
                price != null && price <= routePriceCap
            }
        }.let { rows ->
            if (selectedRow != null && rows.none { it.station.id == selectedRow.station.id }) {
                rows + selectedRow
            } else {
                rows
            }
        }
        val cameraStationKey = state.rows.map {
            "${it.station.id.country.isoCode}:${it.station.id.sourceId}"
        }.sorted()
        bar?.invoke(
            state.status,
            state.progress,
            state.candidatesDone,
            state.candidatesTotal,
            visibleRows.size,
        )
        var listWasOpen by remember { mutableStateOf(false) }
        LaunchedEffect(listMode) {
            if (listMode) {
                viewModel.startListDetours()
                listWasOpen = true
            } else if (listWasOpen) {
                viewModel.stopListDetours()
                listWasOpen = false
            }
        }
        // Keep the route map mounted behind the station list; toggling views must not
        // recreate the MapView and its route/marker layers.
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (listMode) {
                Surface(
                    modifier = Modifier.matchParentSize().zIndex(1f),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    RouteStationList(
                        state = state,
                        rows = visibleRows,
                        onSelect = { openStationDetails(it) },
                        onNavigate = viewModel::openStation,
                        onShowOnMap = { showStationOnMap(it) },
                        onToggleFavorite = { toggleStationFavorite(it) },
                        onSort = viewModel::setSort,
                        onVisibleRows = { viewModel.startListDetours(it) },
                        verifiedAtMillisByCountry = verifiedAtMillisByCountry,
                        bottomContentPadding = if (stationMiniBarVisible) 80.dp else 0.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            PickMap(
                styleUrl = state.mapStyleUrl,
                origin = state.origin,
                destination = state.destination,
                route = state.route,
                detourRoute = selectedStation?.let { current ->
                    state.rows.firstOrNull { it.station.id == current.id }
                        ?.detour
                        ?.routeGeometry
                },
                previewStationKey = selectedStation?.let {
                    "${it.id.country.isoCode}:${it.id.sourceId}"
                },
                stations = emptyList(),
                candidates = (visibleRows.map { it.station } + listOfNotNull(selectedStation))
                    .distinctBy { it.id },
                cameraStationKey = cameraStationKey,
                overLimitStations = visibleRows
                    .filter { it.failure == DetourFailure.OVER_LIMIT }
                    .map { "${it.station.id.country.isoCode}:${it.station.id.sourceId}" }
                    .toSet(),
                countries = state.countries,
                fuel = state.fuel,
                priceTiersByCountry = state.priceTiersByCountry,
                showMapPrices = showMapPrices,
                showBrandLogos = state.showBrandLogos,
                priceFilterRange = routePriceRange,
                priceFilterFraction = routePriceFilter,
                onPriceFilterChange = { routePriceFilter = it },
                onPriceFilterChangeFinished = {
                    settingsViewModel.setRoutePriceFilter(routePriceFilter)
                },
                priceFilterUnit = fuelUnitSuffix(state.fuel.defaultPriceUnit),
                interactive = !listMode,
                bottomContentPadding = if (stationMiniBarVisible) 80.dp else 0.dp,
                onSelectStation = { openStationDetails(it) },
                onTap = {
                    if (selectedStation != null) {
                        selectedStation = null
                        stationSheetVisible = false
                    }
                },
                myLocation = state.userLocation,
                picking = state.pickingOnMap,
                pickTarget = state.pickMode,
                initialCenter = routeViewport?.center,
                initialZoom = routeViewport?.zoom,
                favoritesOnly = state.favoritesOnly,
                onToggleFavorites = onToggleFavorites ?: viewModel::toggleFavoritesOnly,
                onCenterChanged = { mapCenter = it },
                onCameraChanged = { point, zoom ->
                    mapCenter = point
                    mapZoom = zoom
                },
                onConfirm = { mapCenter?.let(viewModel::confirmMapPick) },
                onCancel = viewModel::cancelMapPick,
                onOpenLegend = { showLegend = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (stationMiniBarVisible) {
        StationMiniBar(
            station = freshSelectedStation,
            fuels = listOf(state.fuel),
            customName = "${freshSelectedStation.id.country.isoCode}:${freshSelectedStation.id.sourceId}"
                .let { state.favoriteStationNames[it] },
            showBrandLogos = state.showBrandLogos,
            onExpand = { stationSheetVisible = true },
            onDismiss = {
                selectedStation = null
                stationSheetVisible = false
            },
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }

    if (showLegend) {
        PriceLegendSheet(onDismiss = { showLegend = false })
    }

    freshSelectedStation
        ?.takeIf { stationSheetVisible }
        ?.let { station ->
            StationDetailsModal(
                onDismissRequest = { stationSheetVisible = false },
            ) { showDetails ->
                val key = "${station.id.country.isoCode}:${station.id.sourceId}"
                StationDetailsSheet(
                    station = station,
                    fuels = listOf(state.fuel),
                    customName = state.favoriteStationNames[key],
                    isFavorite = key in state.favoriteStations,
                    onToggleFavorite = {
                        val wasFavorite = key in state.favoriteStations
                        toggleStationFavorite(station)
                        if (wasFavorite) {
                            selectedStation = null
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
                    detour = state.rows.firstOrNull { it.station.id == station.id }?.detour,
                    detourState = state.rows.firstOrNull { it.station.id == station.id }?.state,
                    detourFailure = state.rows.firstOrNull { it.station.id == station.id }?.failure,
                    center = state.userLocation ?: state.origin,
                    referenceSource = if (
                        state.origin != null &&
                        state.destination != null &&
                        state.rows.isNotEmpty()
                    ) {
                        PriceReferenceSource.Route(state.rows.map { it.station.id })
                    } else {
                        PriceReferenceSource.Country
                    },
                    verifiedAtMillis = verifiedAtMillisByCountry[station.id.country],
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
                        stationSheetVisible = false
                        discountStation = station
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

    val activeBounds = when (focusedField) {
        PickMode.Origin -> originBounds
        PickMode.Destination -> destinationBounds
        null -> null
    }
    if (!state.pickingOnMap && focusedField != null && activeBounds != null) {
        val topPx = (activeBounds.bottom - rootOffset.y).roundToInt()
        val leftPx = (activeBounds.left - rootOffset.x).roundToInt()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, topPx) }
                .zIndex(1f)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                    closeDropdown()
                },
        )
        val results = if (focusedField == PickMode.Origin) state.originResults else state.destinationResults
        PlaceDropdown(
            results = results,
            favorites = state.favoriteLocations,
            onFavoriteSelected = { favorite ->
                val place = PlaceResult(
                    id = 0,
                    name = favoriteLocationDisplayName(favorite.customName, favorite.name),
                    city = null,
                    kind = "favorite",
                    latitude = favorite.latitude,
                    longitude = favorite.longitude,
                )
                if (focusedField == PickMode.Origin) {
                    viewModel.onOriginPlaceSelected(place)
                } else {
                    viewModel.onDestinationPlaceSelected(place)
                }
                closeDropdown()
            },
            onMyLocation = {
                val destination = focusedField == PickMode.Destination
                closeDropdown()
                viewModel.useCurrentLocation(forDestination = destination)
            },
            onPickOnMap = { pickOnMap(focusedField ?: PickMode.Origin) },
            onSelect = { place ->
                if (focusedField == PickMode.Origin) {
                    viewModel.onOriginPlaceSelected(place)
                } else {
                    viewModel.onDestinationPlaceSelected(place)
                }
                closeDropdown()
            },
            shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
            modifier = Modifier
                .offset { IntOffset(leftPx, topPx) }
                .width(with(density) { activeBounds.width.toDp() })
                .zIndex(2f),
        )
    }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }
    FavoriteRemovalDialog(favoriteRemoval)
    if (showLongRouteInfo) {
        LongRouteInfoDialog(
            onDismiss = { showLongRouteInfo = false },
            onNeverShowAgain = { settingsViewModel.setShowLongRouteWarning(false) },
        )
    }
    FavoriteRenameDialog(
        target = renameTarget,
        onDismiss = { renameTarget = null },
        onSave = { target, name ->
            favoriteRemoval.renameFavorite(target, name)
            if (target.kind == FavoriteKind.Location) {
                val display = name.trim().ifEmpty { target.officialName }
                if (state.origin?.let { favoriteLocationId(it) } == target.id) {
                    viewModel.setOriginName(display)
                }
                if (state.destination?.let { favoriteLocationId(it) } == target.id) {
                    viewModel.setDestinationName(display)
                }
            }
            renameTarget = null
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LongRouteInfoDialog(
    onDismiss: () -> Unit,
    onNeverShowAgain: () -> Unit,
) {
    var neverShowAgain by remember { mutableStateOf(false) }
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            contentColor = AlertDialogDefaults.textContentColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(R.string.route_long_info_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = AlertDialogDefaults.titleContentColor,
                )
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.route_long_info_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertDialogDefaults.textContentColor,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = neverShowAgain,
                        onCheckedChange = { neverShowAgain = it },
                    )
                    Text(
                        text = stringResource(R.string.route_long_info_never),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Button(
                        onClick = {
                            if (neverShowAgain) onNeverShowAgain()
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.route_long_info_got_it))
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteStationList(
    state: RouteUiState,
    rows: List<RouteStation>,
    onSelect: (Station) -> Unit,
    onNavigate: (Station) -> Unit,
    onShowOnMap: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    verifiedAtMillisByCountry: Map<Country, Long?> = emptyMap(),
    onSort: (StationSort) -> Unit,
    onVisibleRows: (Int) -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val rowKeys = remember(rows) {
        rows.map { "${it.station.id.country.isoCode}:${it.station.id.sourceId}" }
    }
    LaunchedEffect(listState, rowKeys) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                // Item 0 is the sort bar; rows start at index 1.
                if (lastVisible > 0) onVisibleRows(lastVisible)
            }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        val hiddenOverLimit = state.rows.count {
            it.failure == DetourFailure.OVER_LIMIT && it.hidden
        }
        if (state.baseMinutes != null || hiddenOverLimit > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.baseMinutes?.let { minutes ->
                    Text(
                        stringResource(R.string.route_base, minutes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (hiddenOverLimit > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.route_hidden_over_limit,
                            hiddenOverLimit,
                            hiddenOverLimit,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (rows.isEmpty()) {
            Text(
                text = stringResource(R.string.route_no_accessible),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = 12.dp,
                    end = 12.dp,
                    bottom = 12.dp + bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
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
                                StationSort.DETOUR to stringResource(R.string.sort_detour),
                                StationSort.DISTANCE to stringResource(R.string.sort_distance),
                                StationSort.NAME to stringResource(R.string.sort_name),
                            ),
                            selected = state.sort,
                            onSelect = onSort,
                            modifier = Modifier.weight(1f).height(30.dp),
                        )
                    }
                }
                itemsIndexed(
                    items = rows,
                    key = { _, row -> "${row.station.id.country.isoCode}:${row.station.id.sourceId}" },
                ) { _, row ->
                    RouteStationRow(
                        state = state,
                        row = row,
                        onSelect = onSelect,
                        onNavigate = onNavigate,
                        onShowOnMap = onShowOnMap,
                        onToggleFavorite = onToggleFavorite,
                        verifiedAtMillis = verifiedAtMillisByCountry[row.station.id.country],
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        if (state.status == RouteStatus.Error) {
            Text(
                stringResource((state.error ?: RouteError.Generic).messageRes()),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun RouteStationRow(
    state: RouteUiState,
    row: RouteStation,
    onSelect: (Station) -> Unit,
    onNavigate: (Station) -> Unit,
    onShowOnMap: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    verifiedAtMillis: Long? = null,
) {
    val key = "${row.station.id.country.isoCode}:${row.station.id.sourceId}"
    StationRow(
        station = row.station,
        fuels = listOf(state.fuel),
        center = state.userLocation ?: state.origin,
        showCountryCode = state.countries.size > 1,
        onClick = { onSelect(row.station) },
        onNavigate = { onNavigate(row.station) },
        onShowOnMap = { onShowOnMap(row.station) },
        isFavorite = key in state.favoriteStations,
        onToggleFavorite = { onToggleFavorite(row.station) },
        verifiedAtMillis = verifiedAtMillis,
        striped = row.failure == DetourFailure.OVER_LIMIT,
        extraInfo = { RouteDetourLine(row) },
    )
}

@Composable
private fun RouteDetourLine(row: RouteStation) {
    when (row.state) {
        DetourLoadState.READY -> row.detour?.let { detour ->
            Text(
                text = stringResource(
                    R.string.route_detour,
                    detour.detourTimeSeconds / 60,
                    formatDistance(detour.detourDistanceMetres),
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        } ?: Text(
            text = failureText(row.failure, row.detour),
            style = MaterialTheme.typography.bodySmall,
        )

        DetourLoadState.CALCULATING -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(
                text = stringResource(R.string.route_detour_calculating),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        DetourLoadState.FAILED -> {
            val overLimit = row.failure == DetourFailure.OVER_LIMIT && row.detour != null
            Text(
                text = if (overLimit) {
                    stringResource(
                        R.string.route_detour,
                        row.detour!!.detourTimeSeconds / 60,
                        formatDistance(row.detour!!.detourDistanceMetres),
                    )
                } else {
                    failureText(row.failure, row.detour)
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (row.failure == DetourFailure.OVER_LIMIT) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        DetourLoadState.UNKNOWN -> Unit
    }
}

private fun routeBounds(
    origin: GeoPoint?,
    destination: GeoPoint?,
    candidates: List<Station>,
): LatLngBounds? {
    if (origin == null || destination == null) return null
    val builder = LatLngBounds.Builder()
        .include(LatLng(origin.latitude, origin.longitude))
        .include(LatLng(destination.latitude, destination.longitude))
    candidates.forEach { station ->
        builder.include(LatLng(station.location.latitude, station.location.longitude))
    }
    return builder.build()
}

private fun RouteUiState.visibleRows(): List<RouteStation> = rows
    .filterNot { it.hidden }
    .filter { row ->
        !favoritesOnly ||
            "${row.station.id.country.isoCode}:${row.station.id.sourceId}" in favoriteStations
    }

@Composable
private fun failureText(failure: DetourFailure?, detour: DetourResult? = null): String = when {
    failure == DetourFailure.OVER_LIMIT && detour != null -> stringResource(
        R.string.route_detour_over_limit_value,
        detour.detourTimeSeconds / 60,
        formatDistance(detour.detourDistanceMetres),
    )
    else -> stringResource(
        when (failure) {
            DetourFailure.UNREACHABLE -> R.string.route_detour_unreachable
            DetourFailure.OVER_LIMIT -> R.string.route_detour_over_limit
            null -> R.string.route_detour_failed
        },
    )
}


private fun RouteError.messageRes(): Int = when (this) {
    RouteError.NoLocation -> R.string.route_no_location
    RouteError.NoRoute -> R.string.route_no_route
    RouteError.NoMapData -> R.string.route_no_map
    RouteError.Generic -> R.string.home_error
}

@Composable
private fun PickMap(
    styleUrl: String,
    origin: GeoPoint?,
    destination: GeoPoint?,
    route: List<GeoPoint>,
    detourRoute: List<GeoPoint>? = null,
    previewStationKey: String? = null,
    stations: List<DetourResult>,
    candidates: List<Station>,
    cameraStationKey: List<String> = emptyList(),
    overLimitStations: Set<String> = emptySet(),
    countries: Set<Country>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
    showMapPrices: Boolean = false,
    showBrandLogos: Boolean = true,
    priceFilterRange: PriceFilterRange? = null,
    priceFilterFraction: Float = 1f,
    onPriceFilterChange: (Float) -> Unit = {},
    onPriceFilterChangeFinished: () -> Unit = {},
    priceFilterUnit: String = "l",
    interactive: Boolean = true,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    onSelectStation: (Station) -> Unit,
    onTap: (GeoPoint) -> Unit,
    myLocation: GeoPoint?,
    picking: Boolean,
    pickTarget: PickMode,
    initialCenter: GeoPoint? = null,
    initialZoom: Double? = null,
    favoritesOnly: Boolean = false,
    onToggleFavorites: (() -> Unit)? = null,
    onCenterChanged: (GeoPoint) -> Unit,
    onCameraChanged: (GeoPoint, Double) -> Unit = { _, _ -> },
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onOpenLegend: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var satellite by remember { mutableStateOf(false) }
    val routeOverview = remember { mutableStateOf<CameraPosition?>(null) }
    val showRecenter = remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimary = MaterialTheme.colorScheme.onPrimary.toArgb()
    val routeEnd = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        ForestDeep.toArgb()
    } else {
        darkenColor(primary, 0.50f)
    }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSelectStation by rememberUpdatedState(onSelectStation)
    val currentInteractive by rememberUpdatedState(interactive)
    val stationById = remember(stations, candidates) {
        (candidates + stations.map { it.station })
            .associateBy { "${it.id.country.isoCode}:${it.id.sourceId}" }
    }
    val currentStationById by rememberUpdatedState(stationById)
    val mapView = remember {
        MapView(context).apply { onCreate(null) }
    }

    DisposableEffect(Unit) {
        mapView.onStart()
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.addOnCameraIdleListener {
                val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
                val point = GeoPoint(target.latitude, target.longitude)
                val overview = routeOverview.value
                val overviewTarget = overview?.target
                showRecenter.value = overview != null && overviewTarget != null && (
                    GeoMath.distanceMetres(
                        point,
                        GeoPoint(overviewTarget.latitude, overviewTarget.longitude),
                    ) > 150 ||
                        kotlin.math.abs(map.cameraPosition.zoom - overview.zoom) > 0.35
                    )
                onCenterChanged(point)
                onCameraChanged(point, map.cameraPosition.zoom)
            }
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            mapRef = map
            map.addOnMapClickListener { latLng ->
                if (!currentInteractive) return@addOnMapClickListener false
                val screenPoint = map.projection.toScreenLocation(latLng)
                val feature = map.queryRenderedFeatures(screenPoint).firstOrNull { candidate ->
                    runCatching { candidate.getStringProperty(PROPERTY_STATION_ID) }.getOrNull() != null
                }
                val stationId = feature?.let {
                    runCatching { it.getStringProperty(PROPERTY_STATION_ID) }.getOrNull()
                }
                val selected = stationId?.let { currentStationById[it] }
                if (selected != null) {
                    currentOnSelectStation(selected)
                    true
                } else {
                    val nearestOnScreen = currentStationById.values
                        .map { station ->
                            val target = map.projection.toScreenLocation(
                                LatLng(station.location.latitude, station.location.longitude),
                            )
                            val dx = target.x - screenPoint.x
                            val dy = target.y - screenPoint.y
                            station to (dx * dx + dy * dy)
                        }
                        .minByOrNull { it.second }
                    val fallbackRadius = 44f * context.resources.displayMetrics.density
                    if (nearestOnScreen != null &&
                        nearestOnScreen.second <= fallbackRadius * fallbackRadius
                    ) {
                        currentOnSelectStation(nearestOnScreen.first)
                    } else {
                        val click = GeoPoint(latLng.latitude, latLng.longitude)
                        val nearest = currentStationById.values.minByOrNull { station ->
                            GeoMath.distanceMetres(click, station.location)
                        }
                        if (nearest != null && GeoMath.distanceMetres(click, nearest.location) <= 300) {
                            currentOnSelectStation(nearest)
                        } else {
                            currentOnTap(click)
                        }
                    }
                    true
                }
            }
        }
    }

    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style -> loadedStyle = style }
    }

    LaunchedEffect(mapRef, interactive) {
        mapRef?.uiSettings?.setAllGesturesEnabled(interactive)
    }

    LaunchedEffect(
        loadedStyle, origin, destination, route, detourRoute, previewStationKey, stations, candidates, overLimitStations,
        countries, fuel, priceTiersByCountry, satellite, primary, onPrimary, routeEnd,
        showMapPrices, showBrandLogos, myLocation,
    ) {
        val style = loadedStyle ?: return@LaunchedEffect
        runCatching {
            updatePoints(
                context, style, origin, destination, route, detourRoute, previewStationKey, stations, candidates,
                overLimitStations, countries, fuel, priceTiersByCountry, satellite, primary, onPrimary,
                routeEnd, showMapPrices, showBrandLogos, myLocation,
            )
        }
    }

    LaunchedEffect(
        mapRef, origin, destination, cameraStationKey, initialCenter, initialZoom,
        previewStationKey,
    ) {
        val map = mapRef ?: return@LaunchedEffect
        val bounds = routeBounds(origin, destination, candidates)
        val overview = bounds?.let {
            map.getCameraForLatLngBounds(it, intArrayOf(80, 80, 80, 80))
        }
        routeOverview.value = overview
        val selected = previewStationKey?.let { stationById[it] }
        when {
            selected != null -> {
                val bottom = (mapView.height * 0.50f).toDouble().coerceAtLeast(0.0)
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder(map.cameraPosition)
                            .target(
                                LatLng(
                                    selected.location.latitude,
                                    selected.location.longitude,
                                ),
                            )
                            .zoom(maxOf(map.cameraPosition.zoom, 15.0))
                            .padding(0.0, 0.0, 0.0, bottom)
                            .build(),
                    ),
                )
            }
            initialCenter != null -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(initialCenter.latitude, initialCenter.longitude),
                    initialZoom ?: overview?.zoom ?: 10.0,
                ),
            )
            bounds != null -> map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80))
            origin != null -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(origin.latitude, origin.longitude), 10.0),
            )
            destination != null -> map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(LatLng(destination.latitude, destination.longitude), 10.0),
            )
            else -> {
                val point = initialCenter ?: GeoPoint(40.4168, -3.7038)
                map.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(point.latitude, point.longitude),
                        initialZoom ?: 5.0,
                    ),
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (picking && interactive) {
            MapPickOverlay(
                iconRes = if (pickTarget == PickMode.Origin) {
                    R.drawable.ic_origin
                } else {
                    R.drawable.ic_flag_checkered
                },
                confirmLabel = stringResource(
                    if (pickTarget == PickMode.Origin) {
                        R.string.route_confirm_origin
                    } else {
                        R.string.route_confirm_destination
                    },
                ),
                onConfirm = onConfirm,
                onCancel = onCancel,
                bottomPadding = bottomContentPadding,
            )
        }
        if (showRecenter.value && !picking && interactive) {
            Surface(
                onClick = {
                    val bounds = routeBounds(origin, destination, candidates) ?: return@Surface
                    routeOverview.value = mapRef?.getCameraForLatLngBounds(
                        bounds,
                        intArrayOf(80, 80, 80, 80),
                    )
                    mapRef?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 80))
                    showRecenter.value = false
                },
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
                        painter = painterResource(R.drawable.ic_my_location),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.route_center),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        if (interactive) {
            MapAttribution(
                satellite = satellite,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp + bottomContentPadding),
            )
            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MapControl(
                    iconRes = if (satellite) R.drawable.ic_satellite else R.drawable.ic_map,
                    description = stringResource(
                        if (satellite) R.string.map_standard_view
                        else R.string.map_satellite,
                    ),
                ) {
                    satellite = !satellite
                }
                onToggleFavorites?.let { toggle ->
                    MapControl(
                        iconRes = if (favoritesOnly) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border,
                        description = stringResource(R.string.station_favorites_filter),
                        active = favoritesOnly,
                    ) {
                        toggle()
                    }
                }
                MapControl(
                    iconRes = R.drawable.ic_palette,
                    description = stringResource(R.string.legend_title),
                ) {
                    onOpenLegend()
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + bottomContentPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapZoomControls(
                    onZoomIn = { mapRef?.animateCamera(CameraUpdateFactory.zoomIn()) },
                    onZoomOut = { mapRef?.animateCamera(CameraUpdateFactory.zoomOut()) },
                )
                MapControl(R.drawable.ic_my_location, stringResource(R.string.route_use_location)) {
                    val location = myLocation
                    if (location != null) {
                        mapRef?.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(location.latitude, location.longitude),
                                13.0,
                            ),
                        )
                    }
                }
            }
            priceFilterRange?.takeIf { it.hasRange }?.let { range ->
                val compact = maxHeight - bottomContentPadding < 560.dp
                PriceFilterSlider(
                    range = range,
                    fraction = priceFilterFraction,
                    onFractionChange = onPriceFilterChange,
                    onFractionChangeFinished = onPriceFilterChangeFinished,
                    unit = priceFilterUnit,
                    modifier = Modifier
                        .align(if (compact) Alignment.CenterStart else Alignment.CenterEnd)
                        .offset(y = PRICE_SLIDER_VERTICAL_OFFSET)
                        .padding(
                            start = if (compact) 8.dp else 12.dp,
                            end = if (compact) 8.dp else 12.dp,
                            bottom = bottomContentPadding,
                        ),
                    tooltipOnLeft = !compact,
                )
            }
        }
    }
}

private fun updatePoints(
    context: Context,
    style: Style,
    origin: GeoPoint?,
    destination: GeoPoint?,
    route: List<GeoPoint>,
    detourRoute: List<GeoPoint>?,
    previewStationKey: String?,
    stations: List<DetourResult>,
    candidates: List<Station>,
    overLimitStations: Set<String>,
    countries: Set<Country>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
    satellite: Boolean,
    primary: Int,
    onPrimary: Int,
    routeEnd: Int,
    showMapPrices: Boolean,
    showBrandLogos: Boolean,
    myLocation: GeoPoint?,
) {
    CountryMask.update(context, style, countries, primary)
    updateSatelliteView(style, satellite)
    updateRouteLine(style, route, detourRoute, primary, onPrimary, routeEnd)
    updateRouteEventMarkers(context, style, route, detourRoute, origin, destination)
    val pinStations = candidates.ifEmpty { stations.map { it.station } }
    updateStationPins(
        context = context,
        style = style,
        stations = if (previewStationKey != null) {
            pinStations.filter {
                "${it.id.country.isoCode}:${it.id.sourceId}" == previewStationKey
            }
        } else {
            pinStations
        },
        fuel = fuel,
        priceTiersByCountry = priceTiersByCountry,
        overLimitStations = overLimitStations,
        showPrices = showMapPrices,
        showBrandLogos = showBrandLogos,
        selectedStationKey = previewStationKey,
        myLocation = myLocation,
    )
    val features = listOfNotNull(
        origin?.let { point(it, "origin") },
        destination?.let { point(it, "destination") },
    )
    if (style.getImage(DESTINATION_ICON) == null) {
        style.addImage(DESTINATION_ICON, routeDestinationMarkerBitmap(context))
    }
    if (style.getImage(ORIGIN_ICON) == null) {
        style.addImage(ORIGIN_ICON, routeOriginMarkerBitmap(context))
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(SOURCE_ID)
    if (existing != null) {
        existing.setGeoJson(collection)
    } else {
        style.addSource(GeoJsonSource(SOURCE_ID, collection))
        style.addLayer(
            SymbolLayer(ORIGIN_LAYER, SOURCE_ID)
                .withFilter(Expression.eq(Expression.get(PROPERTY_KIND), Expression.literal("origin")))
                .withProperties(
                    PropertyFactory.iconImage(ORIGIN_ICON),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                ),
        )
        style.addLayer(
            SymbolLayer(DESTINATION_LAYER, SOURCE_ID)
                .withFilter(
                    Expression.eq(Expression.get(PROPERTY_KIND), Expression.literal("destination")),
                )
                .withProperties(
                    PropertyFactory.iconImage(DESTINATION_ICON),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                ),
        )
    }
}


private fun updateRouteEventMarkers(
    context: Context,
    style: Style,
    route: List<GeoPoint>,
    detourRoute: List<GeoPoint>?,
    origin: GeoPoint?,
    destination: GeoPoint?,
) {
    val events = buildList {
        if (route.size >= 2 && detourRoute != null && detourRoute.size >= 2) {
            val difference = routeDifference(route, detourRoute)
            if (!difference.fallback && difference.detourOnly.size >= 2) {
                val start = difference.detourOnly.first()
                val end = difference.detourOnly.last()
                if (!isRouteEndpoint(start, origin, destination, route)) {
                    add(routeEventFeature(start, ROUTE_EVENT_SPLIT, mainRouteBearing(route, start)))
                }
                if (!isRouteEndpoint(end, origin, destination, route)) {
                    add(
                        routeEventFeature(
                            end,
                            ROUTE_EVENT_MERGE,
                            (mainRouteBearing(route, end) + 180f) % 360f,
                        ),
                    )
                }
            }
        }
    }
    if (style.getImage(ROUTE_EVENT_SPLIT_ICON) == null) {
        style.addImage(
            ROUTE_EVENT_SPLIT_ICON,
            routeEventMarkerBitmap(
                context = context,
                split = true,
                backgroundColor = ROUTE_DETOUR_MARKER_COLOR,
            ),
        )
    }
    if (style.getImage(ROUTE_EVENT_MERGE_ICON) == null) {
        style.addImage(
            ROUTE_EVENT_MERGE_ICON,
            routeEventMarkerBitmap(
                context = context,
                split = false,
                backgroundColor = ROUTE_EVENT_MERGE_COLOR,
            ),
        )
    }
    val collection = FeatureCollection.fromFeatures(events)
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_EVENT_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(ROUTE_EVENT_SOURCE, collection))
    style.addLayer(
        SymbolLayer(ROUTE_EVENT_SPLIT_LAYER, ROUTE_EVENT_SOURCE)
            .withFilter(
                Expression.eq(
                    Expression.get(PROPERTY_ROUTE_EVENT),
                    Expression.literal(ROUTE_EVENT_SPLIT),
                ),
            )
            .withProperties(
                PropertyFactory.iconImage(ROUTE_EVENT_SPLIT_ICON),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconRotate(Expression.get(PROPERTY_ROUTE_ANGLE)),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
    )
    style.addLayer(
        SymbolLayer(ROUTE_EVENT_MERGE_LAYER, ROUTE_EVENT_SOURCE)
            .withFilter(
                Expression.eq(
                    Expression.get(PROPERTY_ROUTE_EVENT),
                    Expression.literal(ROUTE_EVENT_MERGE),
                ),
            )
            .withProperties(
                PropertyFactory.iconImage(ROUTE_EVENT_MERGE_ICON),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconRotate(Expression.get(PROPERTY_ROUTE_ANGLE)),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
    )
}

private fun routeEventFeature(geoPoint: GeoPoint, kind: String, angle: Float): Feature =
    Feature.fromGeometry(Point.fromLngLat(geoPoint.longitude, geoPoint.latitude)).apply {
        addStringProperty(PROPERTY_ROUTE_EVENT, kind)
        addNumberProperty(PROPERTY_ROUTE_ANGLE, angle)
    }

private fun mainRouteBearing(route: List<GeoPoint>, point: GeoPoint): Float {
    if (route.size < 2) return 0f
    val index = route.indices.minByOrNull { GeoMath.distanceMetres(route[it], point) } ?: 0
    val before = route[(index - 1).coerceAtLeast(0)]
    val after = route[(index + 1).coerceAtMost(route.lastIndex)]
    if (before == after) return 0f
    val lat1 = Math.toRadians(before.latitude)
    val lat2 = Math.toRadians(after.latitude)
    val deltaLon = Math.toRadians(after.longitude - before.longitude)
    val y = sin(deltaLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLon)
    return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
}

private fun isRouteEndpoint(
    point: GeoPoint,
    origin: GeoPoint?,
    destination: GeoPoint?,
    route: List<GeoPoint>,
): Boolean = listOfNotNull(
    origin,
    destination,
    route.firstOrNull(),
    route.lastOrNull(),
).any { GeoMath.distanceMetres(point, it) <= ROUTE_EVENT_ENDPOINT_TOLERANCE_METRES }

private fun updateStationPins(
    context: android.content.Context,
    style: Style,
    stations: List<Station>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>>,
    overLimitStations: Set<String> = emptySet(),
    showPrices: Boolean = false,
    showBrandLogos: Boolean = true,
    selectedStationKey: String? = null,
    myLocation: GeoPoint? = null,
) {
    ensurePinImages(context, style)
    ensureBrandLogoImages(context, style)
    ensurePricePinImages(context, style)
    val brandPriceSpecs = mutableListOf<PricePinImageSpec>()
    val features = stations.distinctBy { "${it.id.country.isoCode}:${it.id.sourceId}" }.map { station ->
        val price = station.priceOf(fuel)?.price?.value
        val discounted = station.priceOf(fuel)?.appliedDiscount != null
        val tiers = priceTiersByCountry[station.id.country]?.get(fuel)
        val tier = if (price == null || tiers == null) -1 else tiers.tierFor(price)
        val stationKey = "${station.id.country.isoCode}:${station.id.sourceId}"
        val sortKey = pricePinSortKey(station.location.latitude, station.location.longitude)
        val selected = stationKey == selectedStationKey
        val brandLogo = if (showBrandLogos) BrandLogos.forBrand(station.brand) else null
        val priceBrand = if (showPrices) brandLogo else null
        val priceSpec = pricePinImageSpec(
            tier = tier,
            discounted = discounted,
            striped = stationKey in overLimitStations,
            selected = selected,
            brand = priceBrand,
        )
        if (priceBrand != null) brandPriceSpecs += priceSpec
        Feature.fromGeometry(
            Point.fromLngLat(station.location.longitude, station.location.latitude),
        ).apply {
            addStringProperty(PROPERTY_STATION_ID, stationKey)
            addStringProperty(PRICE_PIN_IMAGE_PROPERTY, priceSpec.imageId)
            addNumberProperty(PRICE_PIN_SORT_KEY_PROPERTY, sortKey)
            addNumberProperty(PROPERTY_TIER, tier)
            addNumberProperty(PROPERTY_DISCOUNTED, if (discounted) 1 else 0)
            addNumberProperty(
                PROPERTY_OVER_LIMIT,
                if (stationKey in overLimitStations) 1 else 0,
            )
            addNumberProperty(SELECTED_STATION_PROPERTY, if (selected) 1 else 0)
            brandLogo?.let { addStringProperty(BRAND_LOGO_PROPERTY, it.slug) }
            price?.let { addPriceText(this, formatFuelPrice(it)) }
        }
    }
    val neededBrandPriceImages = ensureBrandPricePinImages(context, style, brandPriceSpecs)
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_PIN_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        addBrandLogoLayer(style, ROUTE_PIN_SOURCE, ROUTE_BRAND_LOGO_LAYER, excludeClusters = false)
        addRoutePricePinLayers(style, showPrices)
        pruneBrandPricePinImages(style, neededBrandPriceImages)
        updateCurrentLocationMarker(context, style, myLocation)
        return
    }
    style.addSource(GeoJsonSource(ROUTE_PIN_SOURCE, collection))
    fun iconExpression(striped: Boolean): Expression {
        fun image(id: String, selected: Boolean): String {
            val base = if (striped) "${id}_over" else id
            return if (selected) selectedPinImageId(base) else base
        }
        fun tierExpression(ids: List<String>, selected: Boolean): Expression {
            val args = buildList {
                ids.dropLast(1).forEachIndexed { index, id ->
                    add(Expression.literal(index))
                    add(Expression.literal(image(id, selected)))
                }
                add(Expression.literal(image(ids.last(), selected)))
            }
            return Expression.match(Expression.get(PROPERTY_TIER), *args.toTypedArray())
        }
        fun variant(ids: List<String>): Expression = Expression.match(
            Expression.get(SELECTED_STATION_PROPERTY),
            Expression.literal(1), tierExpression(ids, selected = true),
            tierExpression(ids, selected = false),
        )
        val baseIds = listOf(
            PIN_VERY_CHEAP,
            PIN_CHEAP,
            PIN_MID,
            PIN_EXPENSIVE,
            PIN_VERY_EXPENSIVE,
            PIN_NEUTRAL,
        )
        val discountedIds = listOf(
            PIN_VERY_CHEAP_DISCOUNT,
            PIN_CHEAP_DISCOUNT,
            PIN_MID_DISCOUNT,
            PIN_EXPENSIVE_DISCOUNT,
            PIN_VERY_EXPENSIVE_DISCOUNT,
            PIN_NEUTRAL_DISCOUNT,
        )
        return Expression.match(
            Expression.get(PROPERTY_DISCOUNTED),
            Expression.literal(1), variant(discountedIds),
            variant(baseIds),
        )
    }
    style.addLayer(
        SymbolLayer(ROUTE_PIN_LAYER, ROUTE_PIN_SOURCE)
            .withFilter(Expression.eq(Expression.get(PROPERTY_OVER_LIMIT), Expression.literal(0)))
            .withProperties(
                PropertyFactory.iconImage(iconExpression(false)),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(selectedIconSizeExpression(COMPACT_PIN_SCALE)),
            ),
    )
    style.addLayer(
        SymbolLayer(ROUTE_PIN_OVER_LIMIT_LAYER, ROUTE_PIN_SOURCE)
            .withFilter(Expression.eq(Expression.get(PROPERTY_OVER_LIMIT), Expression.literal(1)))
            .withProperties(
                PropertyFactory.iconImage(iconExpression(true)),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(selectedIconSizeExpression(COMPACT_PIN_SCALE)),
            ),
    )
    style.addLayer(
        CircleLayer(ROUTE_PIN_HIT_LAYER, ROUTE_PIN_SOURCE).withProperties(
            PropertyFactory.circleRadius(22f),
            PropertyFactory.circleOpacity(0f),
            PropertyFactory.circleColor(0x00000000),
        ),
    )
    addBrandLogoLayer(style, ROUTE_PIN_SOURCE, ROUTE_BRAND_LOGO_LAYER, excludeClusters = false)
    addRoutePricePinLayers(style, showPrices)
    updateCurrentLocationMarker(context, style, myLocation)
}

private fun addRoutePricePinLayers(style: Style, showPrices: Boolean) {
    fun addLayer(layerId: String, striped: Boolean, overLimit: Int) {
        if (style.getLayer(layerId) != null) return
        style.addLayer(
            SymbolLayer(layerId, ROUTE_PIN_SOURCE)
                .withFilter(
                    Expression.eq(
                        Expression.get(PROPERTY_OVER_LIMIT),
                        Expression.literal(overLimit),
                    ),
                )
                .withProperties(
                    PropertyFactory.iconImage(Expression.get(PRICE_PIN_IMAGE_PROPERTY)),
                    PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                    PropertyFactory.iconAllowOverlap(true),
                    PropertyFactory.iconIgnorePlacement(true),
                    PropertyFactory.iconSize(selectedIconSizeExpression(PricePin.ICON_SCALE)),
                    PropertyFactory.symbolSortKey(Expression.get(PRICE_PIN_SORT_KEY_PROPERTY)),
                    *priceTextProperties(selectedTextSizeExpression()),
                ),
        )
    }
    addLayer(ROUTE_PIN_PRICE_LAYER, striped = false, overLimit = 0)
    addLayer(ROUTE_PIN_PRICE_OVER_LIMIT_LAYER, striped = true, overLimit = 1)
    updateLayerVisibility(style, ROUTE_PIN_LAYER, !showPrices)
    updateLayerVisibility(style, ROUTE_PIN_OVER_LIMIT_LAYER, !showPrices)
    updateLayerVisibility(style, ROUTE_BRAND_LOGO_LAYER, !showPrices)
    updateLayerVisibility(style, ROUTE_PIN_PRICE_LAYER, showPrices)
    updateLayerVisibility(style, ROUTE_PIN_PRICE_OVER_LIMIT_LAYER, showPrices)
}

private fun updateSatelliteView(style: Style, enabled: Boolean) {
    if (style.getSource(SATELLITE_SOURCE) == null) {
        val tiles = TileSet("satellite", SATELLITE_URL).apply {
            attribution = "Esri, Maxar, Earthstar Geographics"
            minZoom = 0f
            maxZoom = 19f
        }
        style.addSource(RasterSource(SATELLITE_SOURCE, tiles, 256))
        val layer = RasterLayer(SATELLITE_LAYER, SATELLITE_SOURCE)
        val below = style.getLayer(ROUTE_CASING_LAYER)
        if (below != null) {
            style.addLayerBelow(layer, ROUTE_CASING_LAYER)
        } else {
            style.addLayer(layer)
        }
    }
    style.getLayer(SATELLITE_LAYER)?.setProperties(
        PropertyFactory.visibility(if (enabled) Property.VISIBLE else Property.NONE),
    )
}

private fun updateRouteLine(
    style: Style,
    route: List<GeoPoint>,
    detourRoute: List<GeoPoint>?,
    primary: Int,
    onPrimary: Int,
    routeEnd: Int,
) {
    val difference = detourRoute
        ?.takeIf { it.size >= 2 }
        ?.let { routeDifference(route, it) }
    val fallback = difference?.fallback == true
    val splitDifference = difference?.takeIf { !fallback && it.baseOnly.size >= 2 }
    val totalLength = if (splitDifference != null) routeLength(route) else 0.0
    val splitBase = splitDifference != null && totalLength > 0.0
    val prefixLength = if (splitBase) {
        splitDifference.basePrefix.takeIf { it.size >= 2 }?.let(::routeLength) ?: 0.0
    } else {
        0.0
    }
    val suffixLength = if (splitBase) {
        splitDifference.baseSuffix.takeIf { it.size >= 2 }?.let(::routeLength) ?: 0.0
    } else {
        0.0
    }
    val prefixFraction = if (splitBase) (prefixLength / totalLength).toFloat() else 0f
    val suffixStartFraction = if (splitBase) {
        ((totalLength - suffixLength) / totalLength).toFloat()
    } else {
        0f
    }
    val detourGeometry = when {
        difference == null -> null
        fallback -> detourRoute
        else -> difference.detourOnly
    }?.takeIf { it.size >= 2 }
    val features = buildList {
        if (route.size >= 2) {
            if (splitBase) {
                splitDifference.basePrefix.takeIf { it.size >= 2 }?.let {
                    add(routeLineFeature(it, ROUTE_KIND_BASE_PREFIX))
                }
                splitDifference.baseSuffix.takeIf { it.size >= 2 }?.let {
                    add(routeLineFeature(it, ROUTE_KIND_BASE_SUFFIX))
                }
            } else {
                add(
                    routeLineFeature(
                        route,
                        if (fallback) ROUTE_KIND_BASE_FALLBACK else ROUTE_KIND_BASE,
                    ),
                )
            }
        }
        if (difference != null && !fallback && difference.baseOnly.size >= 2) {
            add(routeLineFeature(difference.baseOnly, ROUTE_KIND_SKIPPED))
        }
        // Kept in the main source only so the casing layer still outlines the
        // detour. Its gradient is rendered from ROUTE_DETOUR_SOURCE below.
        detourGeometry?.let { add(routeLineFeature(it, ROUTE_KIND_DETOUR)) }
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        updateRouteDetourSource(style, detourGeometry)
        return
    }
    style.addSource(
        GeoJsonSource(
            ROUTE_SOURCE,
            collection,
            GeoJsonOptions().withLineMetrics(true),
        ),
    )
    style.addLayer(
        LineLayer(ROUTE_CASING_LAYER, ROUTE_SOURCE)
            .withProperties(
                PropertyFactory.lineColor(
                    Expression.switchCase(
                        Expression.eq(
                            Expression.get(PROPERTY_ROUTE_KIND),
                            Expression.literal(ROUTE_KIND_SKIPPED),
                        ),
                        Expression.color(ROUTE_SKIPPED_CASING_COLOR),
                        Expression.color(onPrimary),
                    ),
                ),
                PropertyFactory.lineWidth(7f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    style.addLayer(
        LineLayer(ROUTE_LINE_LAYER, ROUTE_SOURCE)
            .withFilter(routeKindFilter(ROUTE_KIND_BASE))
            .withProperties(
                PropertyFactory.lineColor(primary),
                PropertyFactory.lineGradient(routeGradient(primary, routeEnd)),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    val prefixEndColor = mixColor(primary, routeEnd, prefixFraction)
    val suffixStartColor = mixColor(primary, routeEnd, suffixStartFraction)
    style.addLayer(
        LineLayer(ROUTE_BASE_PREFIX_LAYER, ROUTE_SOURCE)
            .withFilter(routeKindFilter(ROUTE_KIND_BASE_PREFIX))
            .withProperties(
                PropertyFactory.lineColor(primary),
                PropertyFactory.lineGradient(routeGradient(primary, prefixEndColor)),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    style.addLayer(
        LineLayer(ROUTE_BASE_SUFFIX_LAYER, ROUTE_SOURCE)
            .withFilter(routeKindFilter(ROUTE_KIND_BASE_SUFFIX))
            .withProperties(
                PropertyFactory.lineColor(suffixStartColor),
                PropertyFactory.lineGradient(routeGradient(suffixStartColor, routeEnd)),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    style.addLayer(
        LineLayer(ROUTE_BASE_FALLBACK_LAYER, ROUTE_SOURCE)
            .withFilter(routeKindFilter(ROUTE_KIND_BASE_FALLBACK))
            .withProperties(
                PropertyFactory.lineColor(ROUTE_BASE_FALLBACK_COLOR),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    style.addLayer(
        LineLayer(ROUTE_SKIPPED_LAYER, ROUTE_SOURCE)
            .withFilter(routeKindFilter(ROUTE_KIND_SKIPPED))
            .withProperties(
                PropertyFactory.lineColor(ROUTE_SKIPPED_COLOR),
                PropertyFactory.lineWidth(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
    )
    updateRouteDetourSource(style, detourGeometry)
}

/**
 * The detour lives in its own line-metrics source so line-progress spans exactly
 * the detour (0 at the divergence, 1 at the rejoin), not the whole route.
 */
private fun updateRouteDetourSource(style: Style, detour: List<GeoPoint>?) {
    val features = detour?.takeIf { it.size >= 2 }
        ?.let { listOf(routeLineFeature(it, ROUTE_KIND_DETOUR)) }
        ?: emptyList()
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_DETOUR_SOURCE)
    if (existing == null) {
        style.addSource(
            GeoJsonSource(
                ROUTE_DETOUR_SOURCE,
                collection,
                GeoJsonOptions().withLineMetrics(true),
            ),
        )
    } else {
        existing.setGeoJson(collection)
    }
    if (style.getLayer(ROUTE_DETOUR_LAYER) == null) {
        style.addLayer(
            LineLayer(ROUTE_DETOUR_LAYER, ROUTE_DETOUR_SOURCE)
                .withFilter(routeKindFilter(ROUTE_KIND_DETOUR))
                .withProperties(
                    PropertyFactory.lineColor(ROUTE_DETOUR_START),
                    PropertyFactory.lineGradient(
                        routeGradient(ROUTE_DETOUR_START, ROUTE_DETOUR_END),
                    ),
                    PropertyFactory.lineWidth(4f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                ),
        )
    }
}

private fun routeKindFilter(kind: String): Expression =
    Expression.eq(Expression.get(PROPERTY_ROUTE_KIND), Expression.literal(kind))

private fun routeGradient(start: Int, end: Int): Expression =
    Expression.interpolate(
        Expression.linear(),
        Expression.lineProgress(),
        Expression.stop(0, Expression.color(start)),
        Expression.stop(1, Expression.color(end)),
    )

private fun routeLength(points: List<GeoPoint>): Double =
    points.zipWithNext().sumOf { (from, to) -> GeoMath.distanceMetres(from, to) }

private fun mixColor(start: Int, end: Int, fraction: Float): Int {
    val from = Color(start)
    val to = Color(end)
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        from.red + (to.red - from.red) * t,
        from.green + (to.green - from.green) * t,
        from.blue + (to.blue - from.blue) * t,
        from.alpha + (to.alpha - from.alpha) * t,
    ).toArgb()
}

private fun darkenColor(color: Int, amount: Float): Int {
    val value = Color(color)
    val factor = (1f - amount).coerceIn(0f, 1f)
    return Color(
        value.red * factor,
        value.green * factor,
        value.blue * factor,
        value.alpha,
    ).toArgb()
}

private fun routeLineFeature(points: List<GeoPoint>, kind: String): Feature {
    val feature = Feature.fromGeometry(
        LineString.fromLngLats(points.map { Point.fromLngLat(it.longitude, it.latitude) }),
    )
    feature.addStringProperty(PROPERTY_ROUTE_KIND, kind)
    return feature
}

private fun point(geoPoint: GeoPoint, kind: String): Feature {
    val feature = Feature.fromGeometry(Point.fromLngLat(geoPoint.longitude, geoPoint.latitude))
    feature.addStringProperty(PROPERTY_KIND, kind)
    return feature
}

internal fun routeViewModelFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val koin = GlobalContext.get()
        return RouteViewModel(
            koin.get(), koin.get(), koin.get(), koin.get(),
            koin.get(), koin.get(), koin.get(), koin.get(),
            koin.get(), koin.get(),
        ) as T
    }
}

private const val SOURCE_ID = "route-points"
private const val ROUTE_SOURCE = "route-line"
private const val ROUTE_DETOUR_SOURCE = "route-detour-line"
private const val ROUTE_LINE_LAYER = "route-line-layer"
private const val ROUTE_BASE_PREFIX_LAYER = "route-base-prefix-layer"
private const val ROUTE_BASE_SUFFIX_LAYER = "route-base-suffix-layer"
private const val ROUTE_CASING_LAYER = "route-line-casing"
private const val ROUTE_BASE_FALLBACK_LAYER = "route-base-fallback-layer"
private const val ROUTE_SKIPPED_LAYER = "route-skipped-layer"
private const val ROUTE_DETOUR_LAYER = "route-detour-layer"
private const val ROUTE_EVENT_SOURCE = "route-event-source"
private const val ROUTE_EVENT_SPLIT_LAYER = "route-event-split-layer"
private const val ROUTE_EVENT_MERGE_LAYER = "route-event-merge-layer"
private const val ROUTE_EVENT_SPLIT_ICON = "route-event-split"
private const val ROUTE_EVENT_MERGE_ICON = "route-event-merge"
private const val PROPERTY_ROUTE_KIND = "routeKind"
private const val PROPERTY_ROUTE_EVENT = "routeEvent"
private const val PROPERTY_ROUTE_ANGLE = "routeAngle"
private const val ROUTE_EVENT_SPLIT = "split"
private const val ROUTE_EVENT_MERGE = "merge"
private const val ROUTE_EVENT_ENDPOINT_TOLERANCE_METRES = 25.0
private const val ROUTE_KIND_BASE = "base"
private const val ROUTE_KIND_BASE_PREFIX = "base-prefix"
private const val ROUTE_KIND_BASE_SUFFIX = "base-suffix"
private const val ROUTE_KIND_BASE_FALLBACK = "base-fallback"
private const val ROUTE_KIND_SKIPPED = "skipped"
private const val ROUTE_KIND_DETOUR = "detour"
private val ROUTE_DETOUR_START = 0xFFB8DCFF.toInt()
private val ROUTE_DETOUR_END = 0xFF0B2A5E.toInt()
private val ROUTE_DETOUR_MARKER_COLOR = 0xFF2F80ED.toInt()
private val ROUTE_EVENT_MERGE_COLOR = 0xFF2E7D32.toInt()
private val ROUTE_SKIPPED_COLOR = 0xFFBDBDBD.toInt()
private val ROUTE_SKIPPED_CASING_COLOR = 0xFF808080.toInt()
private val ROUTE_BASE_FALLBACK_COLOR = 0xFF8A8A8A.toInt()
private const val ORIGIN_LAYER = "route-origin"
private const val DESTINATION_LAYER = "route-destination"
private const val DESTINATION_ICON = "route-destination-flag"
private const val ORIGIN_ICON = "route-origin-target"
private const val SATELLITE_SOURCE = "satellite"
private const val SATELLITE_LAYER = "satellite-layer"
private const val ROUTE_PIN_SOURCE = "route-pin-source"
private const val ROUTE_PIN_LAYER = "route-pin-layer"
private const val ROUTE_PIN_HIT_LAYER = "route-pin-hit-layer"
private const val ROUTE_BRAND_LOGO_LAYER = "route-brand-logo-layer"
private const val ROUTE_PIN_OVER_LIMIT_LAYER = "route-pin-over-limit-layer"
private const val ROUTE_PIN_PRICE_LAYER = "route-pin-price-layer"
private const val ROUTE_PIN_PRICE_OVER_LIMIT_LAYER = "route-pin-price-over-limit-layer"
private const val PROPERTY_STATION_ID = "stationId"
private const val PROPERTY_OVER_LIMIT = "overLimit"
private const val PROPERTY_DISCOUNTED = "discounted"
private const val PROPERTY_TIER = "tier"
private const val SATELLITE_URL =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
private const val PROPERTY_KIND = "kind"

