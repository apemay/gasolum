/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.route

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import io.github.apemay.gasolum.core.domain.routing.DetourFailure
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.MapViewport
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import io.github.apemay.gasolum.ui.components.StationDetailsSheet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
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
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import java.util.Locale
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.ui.profile.RefuelDialog
import io.github.apemay.gasolum.ui.profile.RefuelViewModel
import io.github.apemay.gasolum.ui.profile.refuelViewModelFactory
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.favoriteLocationId
import io.github.apemay.gasolum.core.domain.favoriteRouteId
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.routing.DetourResult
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
import io.github.apemay.gasolum.ui.components.FieldIcon
import io.github.apemay.gasolum.ui.components.MapPickOverlay
import io.github.apemay.gasolum.ui.components.PlaceDropdown
import io.github.apemay.gasolum.ui.components.PlaceField
import io.github.apemay.gasolum.ui.components.MapControl
import io.github.apemay.gasolum.ui.components.MapAttribution
import io.github.apemay.gasolum.ui.map.CountryMask
import io.github.apemay.gasolum.ui.map.COLOR_VERY_CHEAP
import io.github.apemay.gasolum.ui.map.COLOR_CHEAP
import io.github.apemay.gasolum.ui.map.COLOR_VERY_EXPENSIVE
import io.github.apemay.gasolum.ui.map.COLOR_EXPENSIVE
import io.github.apemay.gasolum.ui.map.COLOR_MID
import io.github.apemay.gasolum.ui.map.COLOR_NEUTRAL
import io.github.apemay.gasolum.ui.map.PIN_VERY_CHEAP
import io.github.apemay.gasolum.ui.map.PIN_CHEAP
import io.github.apemay.gasolum.ui.map.PIN_VERY_EXPENSIVE
import io.github.apemay.gasolum.ui.map.PIN_EXPENSIVE
import io.github.apemay.gasolum.ui.map.PIN_MID
import io.github.apemay.gasolum.ui.map.PIN_NEUTRAL
import io.github.apemay.gasolum.ui.map.markerBitmap
import io.github.apemay.gasolum.ui.map.pinBitmap
import io.github.apemay.gasolum.ui.components.MapControls
import io.github.apemay.gasolum.ui.components.MapZoomControls

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteScreen(
    onBack: (() -> Unit)? = null,
    listMode: Boolean = false,
    onToggleFavorites: (() -> Unit)? = null,
    bar: (@Composable (RouteStatus, Int, Int, Int) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val viewModel: RouteViewModel = viewModel(factory = routeViewModelFactory())
    val state by viewModel.state.collectAsState()
    val refuelViewModel: RefuelViewModel = viewModel(factory = refuelViewModelFactory())
    var refuelStation by remember { mutableStateOf<Station?>(null) }
    val originFavorite = state.origin?.let { point ->
        state.favoriteLocations.any { it.id == favoriteLocationId(point) }
    } == true
    val destinationFavorite = state.destination?.let { point ->
        state.favoriteLocations.any { it.id == favoriteLocationId(point) }
    } == true
    val routeFavorite = state.origin?.let { origin ->
        state.destination?.let { destination ->
            state.favoriteRoutes.any { it.id == favoriteRouteId(origin, destination) }
        }
    } == true
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var focusedField by remember { mutableStateOf<PickMode?>(null) }
    var mapCenter by remember { mutableStateOf<GeoPoint?>(null) }
    var mapZoom by remember { mutableStateOf<Double?>(null) }
    var routeViewport by remember { mutableStateOf<MapViewport?>(null) }
    var routeViewportLoaded by remember { mutableStateOf(false) }
    var lastRouteEndpoints by remember { mutableStateOf<Pair<GeoPoint?, GeoPoint?>?>(null) }
    val navigationState: NavigationStateRepository = remember { GlobalContext.get().get() }
    LaunchedEffect(Unit) {
        routeViewport = navigationState.load().mapViews[MapViewMode.ROUTE]
        routeViewportLoaded = true
    }
    LaunchedEffect(state.origin, state.destination, routeViewportLoaded, state.navigationRestored) {
        if (!routeViewportLoaded || !state.navigationRestored) return@LaunchedEffect
        val current = state.origin to state.destination
        if (lastRouteEndpoints == null) {
            lastRouteEndpoints = current
        } else if (current != lastRouteEndpoints) {
            routeViewport = null
            lastRouteEndpoints = current
        }
    }
    LaunchedEffect(mapCenter, mapZoom) {
        val center = mapCenter ?: return@LaunchedEffect
        val zoom = mapZoom ?: return@LaunchedEffect
        navigationState.saveMapView(MapViewMode.ROUTE.name, center, zoom)
    }
    var resultsFraction by rememberSaveable { mutableFloatStateOf(0f) }
    var originBounds by remember { mutableStateOf<Rect?>(null) }
    var destinationBounds by remember { mutableStateOf<Rect?>(null) }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        viewModel.reloadNavigation()
        viewModel.resumeRouteIfNeeded()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.cancelCalculation() }
    }
    LaunchedEffect(state.origin, state.destination) {
        resultsFraction = 0f
    }

    fun openStationDetails(station: Station) {
        selectedStation = station
        viewModel.calculateStationDetour(station)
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
            PlaceField(
                value = state.originQuery,
                onValueChange = viewModel::onOriginQueryChange,
                placeholder = stringResource(R.string.route_origin),
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { originBounds = it.boundsInRoot() },
                shape = if (focusedField == PickMode.Origin) {
                    RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                } else {
                    RoundedCornerShape(12.dp)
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
                        state.origin?.let { point ->
                            FieldIcon(
                                iconRes = if (originFavorite) R.drawable.ic_favorite_filled
                                else R.drawable.ic_favorite_border,
                                description = stringResource(
                                    if (originFavorite) R.string.station_favorite_remove
                                    else R.string.station_favorite_add,
                                ),
                                onClick = { viewModel.toggleFavoriteLocation(point, state.originQuery) },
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlaceField(
                    value = state.destinationQuery,
                    onValueChange = viewModel::onDestinationQueryChange,
                    placeholder = stringResource(R.string.route_destination),
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { destinationBounds = it.boundsInRoot() },
                    shape = if (focusedField == PickMode.Destination) {
                        RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                    } else {
                        RoundedCornerShape(12.dp)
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
                            state.destination?.let { point ->
                                FieldIcon(
                                    iconRes = if (destinationFavorite) R.drawable.ic_favorite_filled
                                    else R.drawable.ic_favorite_border,
                                    description = stringResource(
                                        if (destinationFavorite) R.string.station_favorite_remove
                                        else R.string.station_favorite_add,
                                    ),
                                    onClick = { viewModel.toggleFavoriteLocation(point, state.destinationQuery) },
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
                        onClick = viewModel::toggleFavoriteRoute,
                        tint = if (routeFavorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        bar?.invoke(state.status, state.progress, state.candidatesDone, state.candidatesTotal)

        val visibleRows = state.visibleRows()
        val panelVisible = !state.pickingOnMap && resultsFraction > 0.01f && visibleRows.isNotEmpty()
        LaunchedEffect(panelVisible) {
            if (panelVisible) viewModel.startListDetours() else viewModel.stopListDetours()
        }
        if (!listMode) {
            PickMap(
                styleUrl = state.mapStyleUrl,
                origin = state.origin,
                destination = state.destination,
                route = state.route,
                stations = emptyList(),
                candidates = visibleRows.map { it.station },
                overLimitStations = state.rows
                    .filter { it.failure == DetourFailure.OVER_LIMIT }
                    .map { "${it.station.id.country.isoCode}:${it.station.id.sourceId}" }
                    .toSet(),
                countries = state.countries,
                fuel = state.fuel,
                priceTiersByCountry = state.priceTiersByCountry,
                onSelectStation = { openStationDetails(it) },
                onTap = { /* only the origin/destination menu changes the route */ },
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
                modifier = Modifier.fillMaxWidth().weight(if (panelVisible) 1f - resultsFraction else 1f),
            )
        }

        if (panelVisible) {
            ResultsPanel(
                state = state,
                fraction = resultsFraction,
                onFractionChange = { resultsFraction = it },
                onCollapse = {
                    resultsFraction = 0f
                },
                onSelect = { openStationDetails(it) },
                modifier = Modifier.weight(resultsFraction),
            )
        }

        if (!panelVisible && !state.pickingOnMap && visibleRows.isNotEmpty()) {
            Surface(
                onClick = {
                    resultsFraction = 0.4f
                },
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -24) {
                                resultsFraction = 0.4f
                            }
                        }
                    },
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.route_results_count, visibleRows.size),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_up),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    selectedStation?.let { station ->
        ModalBottomSheet(
            onDismissRequest = { selectedStation = null },
            sheetState = rememberModalBottomSheetState(),
            dragHandle = null,
        ) {
            val key = "${station.id.country.isoCode}:${station.id.sourceId}"
            StationDetailsSheet(
                station = station,
                fuels = listOf(state.fuel),
                customName = state.favoriteStationNames[key],
                isFavorite = key in state.favoriteStations,
                onToggleFavorite = { viewModel.toggleFavorite(station) },
                detour = state.rows.firstOrNull { it.station.id == station.id }?.detour,
                detourState = state.rows.firstOrNull { it.station.id == station.id }?.state,
                detourFailure = state.rows.firstOrNull { it.station.id == station.id }?.failure,
                activeVehicle = state.activeVehicle,
                osmDetailsEnabled = state.osmFacilitiesEnabled,
                onNavigate = { viewModel.openStation(station) },
                onAddRefuel = { refuelStation = station },
                onDismiss = { selectedStation = null },
            )
        }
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
                    name = favorite.name,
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
    }
}

@Composable
private fun ResultsPanel(
    state: RouteUiState,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onCollapse: () -> Unit,
    onSelect: (Station) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(fraction) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onFractionChange((fraction - dragAmount / 1600f).coerceIn(0.2f, 0.7f))
                    }
                }
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 32.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Text(
                text = stringResource(
                    R.string.route_results_count,
                    state.visibleRows().size,
                ),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f).padding(start = 12.dp),
            )
            IconButton(onClick = onCollapse, modifier = Modifier.size(36.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_down),
                    contentDescription = stringResource(R.string.route_hide_results),
                )
            }
        }
        RouteStatusContent(
            state = state,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RouteStatusContent(
    state: RouteUiState,
    onSelect: (Station) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
    ) {
        state.baseMinutes?.let { minutes ->
            Text(
                stringResource(R.string.route_base, minutes),
                style = MaterialTheme.typography.bodyMedium,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
        val visibleRows = state.visibleRows()
        if (visibleRows.isEmpty()) {
            Text(
                text = stringResource(R.string.route_no_accessible),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }
        visibleRows.take(80).forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(row.station) }
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${row.station.id.country.isoCode} · " +
                            row.station.brand.ifBlank { row.station.city },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    when (row.state) {
                        DetourLoadState.READY -> row.detour?.let { detour ->
                            Text(
                                text = stringResource(
                                    R.string.route_detour,
                                    detour.detourTimeSeconds / 60,
                                    detourDistanceLabel(detour.detourDistanceMetres),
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

                        DetourLoadState.FAILED -> Text(
                            text = failureText(row.failure, row.detour),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        DetourLoadState.UNKNOWN -> Text(
                            text = stringResource(R.string.route_detour_uncalculated),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = row.priceMillesimal?.let { price ->
                        stringResource(R.string.home_price, price / 1000, price % 1000)
                    } ?: stringResource(R.string.home_no_price),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            HorizontalDivider()
        }
        if (state.status == RouteStatus.Error) {
            Text(stringResource((state.error ?: RouteError.Generic).messageRes()))
        }
        Text(
            text = stringResource(R.string.route_osm_notice),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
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
        detourDistanceLabel(detour.detourDistanceMetres),
    )
    else -> stringResource(
        when (failure) {
            DetourFailure.UNREACHABLE -> R.string.route_detour_unreachable
            DetourFailure.OVER_LIMIT -> R.string.route_detour_over_limit
            null -> R.string.route_detour_failed
        },
    )
}

private fun detourDistanceLabel(metres: Int): String =
    if (metres < 1_000) "$metres m" else String.format(Locale.getDefault(), "%.1f km", metres / 1_000.0)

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
    stations: List<DetourResult>,
    candidates: List<Station>,
    overLimitStations: Set<String> = emptySet(),
    countries: Set<Country>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, PriceTiers?>,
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
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSelectStation by rememberUpdatedState(onSelectStation)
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
                val screenPoint = map.projection.toScreenLocation(latLng)
                val feature = map.queryRenderedFeatures(
                    screenPoint,
                    ROUTE_PIN_HIT_LAYER,
                    ROUTE_PIN_LAYER,
                ).firstOrNull()
                val stationId = feature?.let {
                    runCatching { it.getStringProperty(PROPERTY_STATION_ID) }.getOrNull()
                }
                val selected = stationId?.let { currentStationById[it] }
                if (selected != null) {
                    currentOnSelectStation(selected)
                    true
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
                    true
                }
            }
        }
    }

    LaunchedEffect(mapRef, styleUrl) {
        val map = mapRef ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style -> loadedStyle = style }
    }

    LaunchedEffect(
        loadedStyle, origin, destination, route, stations, candidates, overLimitStations,
        countries, fuel, priceTiersByCountry, satellite, primary, onPrimary,
    ) {
        val style = loadedStyle ?: return@LaunchedEffect
        runCatching {
            updatePoints(
                context, style, origin, destination, route, stations, candidates, overLimitStations,
                countries, fuel, priceTiersByCountry, satellite, primary, onPrimary,
            )
        }
    }

    LaunchedEffect(mapRef, origin, destination, candidates, initialCenter, initialZoom) {
        val map = mapRef ?: return@LaunchedEffect
        val bounds = routeBounds(origin, destination, candidates)
        val overview = bounds?.let {
            map.getCameraForLatLngBounds(it, intArrayOf(80, 80, 80, 80))
        }
        routeOverview.value = overview
        when {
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

    Box(modifier = modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (picking) {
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
            )
        }
        if (showRecenter.value && !picking) {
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
                shape = RoundedCornerShape(24.dp),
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
        MapAttribution(satellite = satellite, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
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
        }
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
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
    }
}

private fun updatePoints(
    context: Context,
    style: Style,
    origin: GeoPoint?,
    destination: GeoPoint?,
    route: List<GeoPoint>,
    stations: List<DetourResult>,
    candidates: List<Station>,
    overLimitStations: Set<String>,
    countries: Set<Country>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, PriceTiers?>,
    satellite: Boolean,
    primary: Int,
    onPrimary: Int,
) {
    CountryMask.update(context, style, countries, primary)
    updateSatelliteView(style, satellite)
    updateRouteLine(style, route, primary, onPrimary)
    updateStationPins(
        context = context,
        style = style,
        stations = candidates.ifEmpty { stations.map { it.station } },
        fuel = fuel,
        priceTiersByCountry = priceTiersByCountry,
        overLimitStations = overLimitStations,
    )
    val features = listOfNotNull(
        origin?.let { point(it, "origin") },
        destination?.let { point(it, "destination") },
    )
    if (style.getImage(DESTINATION_ICON) == null) {
        style.addImage(DESTINATION_ICON, markerBitmap(context, R.drawable.ic_flag_checkered))
    }
    if (style.getImage(ORIGIN_ICON) == null) {
        style.addImage(ORIGIN_ICON, markerBitmap(context, R.drawable.ic_origin))
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(SOURCE_ID)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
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
            .withFilter(Expression.eq(Expression.get(PROPERTY_KIND), Expression.literal("destination")))
            .withProperties(
                PropertyFactory.iconImage(DESTINATION_ICON),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
            ),
    )
}


private fun updateStationPins(
    context: android.content.Context,
    style: Style,
    stations: List<Station>,
    fuel: FuelType,
    priceTiersByCountry: Map<Country, PriceTiers?>,
    overLimitStations: Set<String> = emptySet(),
) {
    val images = listOf(
        PIN_VERY_CHEAP to COLOR_VERY_CHEAP,
        PIN_CHEAP to COLOR_CHEAP,
        PIN_MID to COLOR_MID,
        PIN_EXPENSIVE to COLOR_EXPENSIVE,
        PIN_VERY_EXPENSIVE to COLOR_VERY_EXPENSIVE,
        PIN_NEUTRAL to COLOR_NEUTRAL,
    )
    images.forEach { (id, color) ->
        runCatching { style.addImage(id, pinBitmap(context, color)) }
        runCatching { style.addImage("${id}_over", pinBitmap(context, color, striped = true)) }
    }
    val features = stations.distinctBy { "${it.id.country.isoCode}:${it.id.sourceId}" }.map { station ->
        val price = station.priceOf(fuel)?.price?.value
        val tiers = priceTiersByCountry[station.id.country]
        val tier = if (price == null || tiers == null) -1 else tiers.tierFor(price)
        Feature.fromGeometry(
            Point.fromLngLat(station.location.longitude, station.location.latitude),
        ).apply {
            addStringProperty(PROPERTY_STATION_ID, "${station.id.country.isoCode}:${station.id.sourceId}")
            addNumberProperty(PROPERTY_TIER, tier)
            addNumberProperty(
                PROPERTY_OVER_LIMIT,
                if ("${station.id.country.isoCode}:${station.id.sourceId}" in overLimitStations) 1 else 0,
            )
        }
    }
    val collection = FeatureCollection.fromFeatures(features)
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_PIN_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(ROUTE_PIN_SOURCE, collection))
    fun iconExpression(striped: Boolean): Expression {
        fun image(id: String) = if (striped) "${id}_over" else id
        return Expression.match(
            Expression.get(PROPERTY_TIER),
            Expression.literal(0), Expression.literal(image(PIN_VERY_CHEAP)),
            Expression.literal(1), Expression.literal(image(PIN_CHEAP)),
            Expression.literal(2), Expression.literal(image(PIN_MID)),
            Expression.literal(3), Expression.literal(image(PIN_EXPENSIVE)),
            Expression.literal(4), Expression.literal(image(PIN_VERY_EXPENSIVE)),
            Expression.literal(image(PIN_NEUTRAL)),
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
                PropertyFactory.iconSize(0.72f),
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
                PropertyFactory.iconSize(0.72f),
            ),
    )
    style.addLayer(
        CircleLayer(ROUTE_PIN_HIT_LAYER, ROUTE_PIN_SOURCE).withProperties(
            PropertyFactory.circleRadius(22f),
            PropertyFactory.circleOpacity(0f),
            PropertyFactory.circleColor(0x00000000),
        ),
    )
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

private fun updateRouteLine(style: Style, route: List<GeoPoint>, primary: Int, onPrimary: Int) {
    val feature = if (route.size >= 2) {
        Feature.fromGeometry(
            LineString.fromLngLats(route.map { Point.fromLngLat(it.longitude, it.latitude) }),
        )
    } else {
        null
    }
    val collection = FeatureCollection.fromFeatures(listOfNotNull(feature))
    val existing = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE)
    if (existing != null) {
        existing.setGeoJson(collection)
        return
    }
    style.addSource(GeoJsonSource(ROUTE_SOURCE, collection))
    style.addLayer(
        LineLayer(ROUTE_CASING_LAYER, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(onPrimary),
            PropertyFactory.lineWidth(7f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer(ROUTE_LINE_LAYER, ROUTE_SOURCE).withProperties(
            PropertyFactory.lineColor(primary),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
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
            koin.get(),
        ) as T
    }
}

private const val SOURCE_ID = "route-points"
private const val ROUTE_SOURCE = "route-line"
private const val ROUTE_LINE_LAYER = "route-line-layer"
private const val ROUTE_CASING_LAYER = "route-line-casing"
private const val ORIGIN_LAYER = "route-origin"
private const val DESTINATION_LAYER = "route-destination"
private const val DESTINATION_ICON = "route-destination-flag"
private const val ORIGIN_ICON = "route-origin-target"
private const val SATELLITE_SOURCE = "satellite"
private const val SATELLITE_LAYER = "satellite-layer"
private const val ROUTE_PIN_SOURCE = "route-pin-source"
private const val ROUTE_PIN_LAYER = "route-pin-layer"
private const val ROUTE_PIN_HIT_LAYER = "route-pin-hit-layer"
private const val ROUTE_PIN_OVER_LIMIT_LAYER = "route-pin-over-limit-layer"
private const val PROPERTY_STATION_ID = "stationId"
private const val PROPERTY_OVER_LIMIT = "overLimit"
private const val PROPERTY_TIER = "tier"
private const val SATELLITE_URL =
    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
private const val PROPERTY_KIND = "kind"

