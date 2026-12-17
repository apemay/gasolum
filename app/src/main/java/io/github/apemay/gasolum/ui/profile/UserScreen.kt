// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.apemay.gasolum.R
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.favoriteDisplayName
import io.github.apemay.gasolum.core.domain.officialName
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.data.routing.NavigatorHandoff
import io.github.apemay.gasolum.ui.components.BackButton
import io.github.apemay.gasolum.ui.components.StationDetailsSheet
import io.github.apemay.gasolum.ui.settings.SettingsViewModel
import io.github.apemay.gasolum.ui.fuelLabel
import io.github.apemay.gasolum.ui.settings.settingsViewModelFactory
import io.github.apemay.gasolum.ui.settings.VehicleDialog
import java.util.Locale
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

private enum class ProfileSection { Favorites, Refuelings }
private enum class FavoriteSection { Stations, Locations, Routes }
private enum class Endpoint { Origin, Destination }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScreen(
    onBack: () -> Unit,
    startInRefuelings: Boolean = false,
    onOpenVehicles: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: SettingsViewModel = viewModel(factory = settingsViewModelFactory())
    val state by viewModel.state.collectAsState()
    val refuelViewModel: RefuelViewModel = viewModel(factory = refuelViewModelFactory())
    val refuelEntries by refuelViewModel.entries.collectAsState()
    val navigationState = remember { GlobalContext.get().get<NavigationStateRepository>() }
    val navigator = remember { GlobalContext.get().get<NavigatorHandoff>() }
    val scope = rememberCoroutineScope()
    var sectionName by rememberSaveable {
        mutableStateOf(
            if (startInRefuelings) ProfileSection.Refuelings.name else ProfileSection.Favorites.name,
        )
    }
    var favoriteSectionName by rememberSaveable { mutableStateOf(FavoriteSection.Stations.name) }
    var selectedStation by remember { mutableStateOf<Station?>(null) }
    var refuelStation by remember { mutableStateOf<Station?>(null) }
    var refuelEditing by remember { mutableStateOf<RefuelEntry?>(null) }
    var refuelDeleting by remember { mutableStateOf<RefuelEntry?>(null) }
    var refuelDuplicate by remember { mutableStateOf<RefuelEntry?>(null) }
    var addingVehicle by remember { mutableStateOf(false) }
    var pendingRemoval by remember { mutableStateOf<(() -> Unit)?>(null) }
    var renameTarget by remember { mutableStateOf<RenameTarget?>(null) }
    var renameText by remember { mutableStateOf("") }
    val section = runCatching { ProfileSection.valueOf(sectionName) }.getOrDefault(ProfileSection.Favorites)
    val favoriteSection = runCatching { FavoriteSection.valueOf(favoriteSectionName) }
        .getOrDefault(FavoriteSection.Stations)
    val snackbarHostState = remember { SnackbarHostState() }
    val removedMessage = stringResource(R.string.profile_removed_favorite)
    val undoMessage = stringResource(R.string.profile_undo)

    fun showRemovedSnackbar(undo: () -> Unit) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = removedMessage,
                actionLabel = undoMessage,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    fun requestFavoriteRemoval(
        customName: String?,
        remove: () -> Unit,
        undo: () -> Unit,
    ) {
        val execute = {
            remove()
            showRemovedSnackbar(undo)
        }
        if (!customName.isNullOrBlank()) {
            pendingRemoval = execute
        } else {
            execute()
        }
    }


    fun openLocation(place: FavoriteLocation) {
        scope.launch {
            navigationState.saveHome(place.name, GeoPoint(place.latitude, place.longitude))
            navigationState.saveLastMode("NEARBY")
            onBack()
        }
    }

    fun openRoute(route: FavoriteRoute) {
        scope.launch {
            navigationState.saveRoute(
                originQuery = route.originName,
                origin = GeoPoint(route.originLatitude, route.originLongitude),
                destinationQuery = route.destinationName,
                destination = GeoPoint(route.destinationLatitude, route.destinationLongitude),
            )
            navigationState.clearMapView(MapViewMode.ROUTE.name)
            navigationState.saveLastMode("ROUTE")
            onBack()
        }
    }

    fun useAsEndpoint(place: FavoriteLocation, endpoint: Endpoint) {
        scope.launch {
            val saved = navigationState.load()
            val point = GeoPoint(place.latitude, place.longitude)
            navigationState.saveRoute(
                originQuery = if (endpoint == Endpoint.Origin) place.name else saved.originQuery,
                origin = if (endpoint == Endpoint.Origin) point else saved.origin,
                destinationQuery = if (endpoint == Endpoint.Destination) place.name else saved.destinationQuery,
                destination = if (endpoint == Endpoint.Destination) point else saved.destination,
            )
            navigationState.clearMapView(MapViewMode.ROUTE.name)
            navigationState.saveLastMode("ROUTE")
            onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProfileTab(
                label = stringResource(R.string.profile_tab_favorites),
                iconRes = R.drawable.ic_favorite_filled,
                active = section == ProfileSection.Favorites,
                modifier = Modifier.weight(1f),
                onClick = { sectionName = ProfileSection.Favorites.name },
            )
            ProfileTab(
                label = stringResource(R.string.profile_tab_refuelings),
                iconRes = R.drawable.ic_local_gas_station,
                active = section == ProfileSection.Refuelings,
                modifier = Modifier.weight(1f),
                onClick = { sectionName = ProfileSection.Refuelings.name },
            )
        }

        if (section == ProfileSection.Refuelings) {
            RefuelHistoryTab(
                entries = refuelEntries,
                vehicles = state.settings.vehicles,
                onAddVehicle = { addingVehicle = true },
                onManageVehicles = onOpenVehicles,
                onDuplicate = { refuelDuplicate = it },
                onEdit = { refuelEditing = it },
                onDelete = { refuelDeleting = it },
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryTab(
                    label = stringResource(R.string.profile_favorites_stations),
                    active = favoriteSection == FavoriteSection.Stations,
                    modifier = Modifier.weight(1f),
                    onClick = { favoriteSectionName = FavoriteSection.Stations.name },
                )
                CategoryTab(
                    label = stringResource(R.string.profile_favorites_locations),
                    active = favoriteSection == FavoriteSection.Locations,
                    modifier = Modifier.weight(1f),
                    onClick = { favoriteSectionName = FavoriteSection.Locations.name },
                )
                CategoryTab(
                    label = stringResource(R.string.profile_favorites_routes),
                    active = favoriteSection == FavoriteSection.Routes,
                    modifier = Modifier.weight(1f),
                    onClick = { favoriteSectionName = FavoriteSection.Routes.name },
                )
            }

            when (favoriteSection) {
                FavoriteSection.Stations -> {
                    if (state.favoriteStationDetails.isEmpty()) {
                        EmptyFavorites(stringResource(R.string.profile_no_favorite_stations))
                    } else {
                        state.favoriteStationDetails.forEach { station ->
                            val key = "${station.id.country.isoCode}:${station.id.sourceId}"
                            val officialName = station.officialName()
                            val customName = state.settings.favoriteStationNames[key]
                            val fuel = state.settings.fuels.firstOrNull { station.priceOf(it) != null }
                                ?: station.prices.firstOrNull()?.fuel
                            val price = fuel?.let(station::priceOf)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedStation = station }
                                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = favoriteDisplayName(customName, officialName),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        RenameButton {
                                            renameTarget = RenameTarget(
                                                kind = FavoriteKind.Station,
                                                id = key,
                                                officialName = officialName,
                                                currentName = customName.orEmpty(),
                                            )
                                            renameText = customName.orEmpty()
                                        }
                                        if (fuel != null && price != null) {
                                            FuelPriceChip(fuel, price)
                                        }
                                    }
                                    Text(
                                        text = station.address.ifBlank { station.city },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                SmallAction(
                                    iconRes = R.drawable.ic_directions,
                                    description = stringResource(R.string.station_directions),
                                    highlighted = true,
                                    onClick = {
                                        navigator.openStation(
                                            station.location,
                                            station.officialName(),
                                        )
                                    },
                                )
                                VerticalDivider(
                                    modifier = Modifier.height(20.dp).padding(horizontal = 3.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                )
                                RemoveButton {
                                    requestFavoriteRemoval(
                                        customName = customName,
                                        remove = { viewModel.removeFavoriteStation(key) },
                                        undo = { viewModel.restoreFavoriteStation(key, customName) },
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
                FavoriteSection.Locations -> {
                    if (state.settings.favoriteLocations.isEmpty()) {
                        EmptyFavorites(stringResource(R.string.profile_no_favorite_locations))
                    } else {
                        state.settings.favoriteLocations.forEach { place ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = favoriteDisplayName(place.customName, place.name),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        RenameButton {
                                            renameTarget = RenameTarget(
                                                kind = FavoriteKind.Location,
                                                id = place.id,
                                                officialName = place.name,
                                                currentName = place.customName.orEmpty(),
                                            )
                                            renameText = place.customName.orEmpty()
                                        }
                                    }
                                    Text(
                                        text = "%.5f, %.5f".format(place.latitude, place.longitude),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LocationAction(
                                    description = stringResource(R.string.profile_open_location),
                                    onClick = { openLocation(place) },
                                )
                                VerticalDivider(
                                    modifier = Modifier.height(20.dp).padding(horizontal = 3.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                )
                                SmallAction(
                                    iconRes = R.drawable.ic_origin,
                                    description = stringResource(R.string.profile_use_origin),
                                    onClick = { useAsEndpoint(place, Endpoint.Origin) },
                                )
                                SmallAction(
                                    iconRes = R.drawable.ic_flag_checkered,
                                    description = stringResource(R.string.profile_use_destination),
                                    onClick = { useAsEndpoint(place, Endpoint.Destination) },
                                )
                                VerticalDivider(
                                    modifier = Modifier.height(20.dp).padding(horizontal = 3.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                )
                                RemoveButton {
                                    requestFavoriteRemoval(
                                        customName = place.customName,
                                        remove = { viewModel.removeFavoriteLocation(place.id) },
                                        undo = { viewModel.restoreFavoriteLocation(place) },
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
                FavoriteSection.Routes -> {
                    if (state.settings.favoriteRoutes.isEmpty()) {
                        EmptyFavorites(stringResource(R.string.profile_no_favorite_routes))
                    } else {
                        state.settings.favoriteRoutes.forEach { route ->
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val officialName = "${route.originName} → ${route.destinationName}"
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = favoriteDisplayName(route.customName, officialName),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        RenameButton {
                                            renameTarget = RenameTarget(
                                                kind = FavoriteKind.Route,
                                                id = route.id,
                                                officialName = officialName,
                                                currentName = route.customName.orEmpty(),
                                            )
                                            renameText = route.customName.orEmpty()
                                        }
                                    }
                                }
                                SmallAction(
                                    iconRes = R.drawable.ic_route,
                                    description = stringResource(R.string.profile_open_route),
                                    onClick = { openRoute(route) },
                                )
                                VerticalDivider(
                                    modifier = Modifier.height(20.dp).padding(horizontal = 3.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                )
                                RemoveButton {
                                    requestFavoriteRemoval(
                                        customName = route.customName,
                                        remove = { viewModel.removeFavoriteRoute(route.id) },
                                        undo = { viewModel.restoreFavoriteRoute(route) },
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    pendingRemoval?.let { remove ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = {
                Text(
                    text = stringResource(R.string.profile_remove_title),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            text = { Text(stringResource(R.string.profile_remove_confirmation)) },
            confirmButton = {
                TextButton(onClick = {
                    remove()
                    pendingRemoval = null
                }) {
                    Text(stringResource(R.string.profile_remove_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(stringResource(R.string.route_cancel_pick))
                }
            },
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.profile_rename_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.profile_rename_official, target.officialName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text(stringResource(R.string.profile_rename_label)) },
                        singleLine = true,
                        supportingText = {
                            Text(stringResource(R.string.profile_rename_helper))
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when (target.kind) {
                        FavoriteKind.Station -> viewModel.renameFavoriteStation(target.id, renameText)
                        FavoriteKind.Location -> viewModel.renameFavoriteLocation(target.id, renameText)
                        FavoriteKind.Route -> viewModel.renameFavoriteRoute(target.id, renameText)
                    }
                    renameTarget = null
                }) {
                    Text(stringResource(R.string.profile_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.profile_rename_cancel))
                }
            },
        )
    }

    selectedStation?.let { station ->
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        ModalBottomSheet(
            onDismissRequest = { selectedStation = null },
            sheetState = rememberModalBottomSheetState(),
            dragHandle = null,
        ) {
            val customName = state.settings.favoriteStationNames[key]
            StationDetailsSheet(
                station = station,
                fuels = state.settings.fuels,
                customName = customName,
                isFavorite = true,
                activeVehicle = state.settings.activeVehicle,
                osmDetailsEnabled = state.settings.osmFacilitiesEnabled,
                onToggleFavorite = {
                    selectedStation = null
                    requestFavoriteRemoval(
                        customName = customName,
                        remove = { viewModel.removeFavoriteStation(key) },
                        undo = { viewModel.restoreFavoriteStation(key, customName) },
                    )
                },
                onNavigate = {
                    navigator.openStation(
                        station.location,
                        station.officialName(),
                    )
                },
                onAddRefuel = { refuelStation = station },
                onDismiss = { selectedStation = null },
            )
        }
    }
    refuelStation?.let { station ->
        RefuelDialog(
            station = station,
            vehicles = state.settings.vehicles,
            activeVehicle = state.settings.activeVehicle,
            onDismiss = { refuelStation = null },
            onSave = { entry ->
                refuelViewModel.add(entry)
                refuelStation = null
            },
        )
    }

    refuelEditing?.let { entry ->
        RefuelDialog(
            initial = entry,
            vehicles = state.settings.vehicles,
            activeVehicle = state.settings.activeVehicle,
            onDismiss = { refuelEditing = null },
            onSave = { updated ->
                refuelViewModel.update(updated)
                refuelEditing = null
            },
        )
    }

    refuelDuplicate?.let { entry ->
        RefuelDialog(
            initial = entry,
            duplicate = true,
            vehicles = state.settings.vehicles,
            activeVehicle = state.settings.activeVehicle,
            onDismiss = { refuelDuplicate = null },
            onSave = { copied ->
                refuelViewModel.add(copied)
                refuelDuplicate = null
            },
        )
    }

    refuelDeleting?.let { entry ->
        AlertDialog(
            onDismissRequest = { refuelDeleting = null },
            title = { Text(stringResource(R.string.refuel_delete_title)) },
            text = { Text(stringResource(R.string.refuel_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        refuelViewModel.delete(entry)
                        refuelDeleting = null
                    },
                ) {
                    Text(stringResource(R.string.refuel_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { refuelDeleting = null }) {
                    Text(stringResource(R.string.refuel_cancel))
                }
            },
        )
    }
    if (addingVehicle) {
        VehicleDialog(
            initial = null,
            settings = state.settings,
            onDismiss = { addingVehicle = false },
            onSave = { vehicle, makeActive ->
                viewModel.saveVehicle(vehicle, makeActive)
                addingVehicle = false
            },
        )
    }
}

private enum class FavoriteKind { Station, Location, Route }

private data class RenameTarget(
    val kind: FavoriteKind,
    val id: String,
    val officialName: String,
    val currentName: String,
)

@Composable
private fun RenameButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(28.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = stringResource(R.string.profile_rename_edit),
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FuelPriceChip(fuel: FuelType, price: FuelPrice) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(
                text = fuelLabel(fuel),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = priceLabel(price),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun priceLabel(price: FuelPrice): String {
    val value = String.format(Locale.getDefault(), "%.3f", price.price.value / 1000.0)
    val unit = when (price.unit) {
        PriceUnit.LITRE -> "l"
        PriceUnit.KILOGRAM -> "kg"
        PriceUnit.CUBIC_METRE -> "m³"
        PriceUnit.KILOWATT_HOUR -> "kWh"
    }
    return "$value €/$unit"
}

@Composable
private fun ProfileTab(
    label: String,
    iconRes: Int? = null,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        border = if (active) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            iconRes?.let { icon ->
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(start = if (iconRes != null) 6.dp else 0.dp),
            )
        }
    }
}

@Composable
private fun CategoryTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(2.dp)
                .background(
                    if (active) MaterialTheme.colorScheme.primary
                    else androidx.compose.ui.graphics.Color.Transparent,
                    RoundedCornerShape(1.dp),
                ),
        )
    }
}

@Composable
private fun SmallAction(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (highlighted) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
            )
        }
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = if (highlighted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LocationAction(
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_favorite_filled),
            contentDescription = stringResource(R.string.station_favorite_remove),
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun EmptyFavorites(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(16.dp),
    )
}
