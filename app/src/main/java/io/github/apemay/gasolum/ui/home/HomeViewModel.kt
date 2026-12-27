// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountEngine
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.favoriteLocationId
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.MapStyle
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.data.refresh.PriceRefreshManager
import io.github.apemay.gasolum.data.refresh.PriceRefreshUiState
import io.github.apemay.gasolum.core.domain.RefreshReport
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.StationOpenState
import io.github.apemay.gasolum.core.domain.stationOpening
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.data.location.AndroidLocationProvider
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.data.network.ConnectivityChecker
import io.github.apemay.gasolum.data.routing.NavigatorHandoff
import io.github.apemay.gasolum.data.theme.SystemThemeResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.ExperimentalTime

enum class HomeStatus { Idle, Loading, Updated, NotModified, Error }

enum class StationSort { PRICE, DISTANCE, NAME, DETOUR }

data class HomeUiState(
    val countries: Set<Country> = setOf(Country.ES),
    val fuels: List<FuelType> = listOf(FuelType.DIESEL_A),
    val radiusKm: Int = AppSettings.DEFAULT_RADIUS_KM,
    val mapStyleUrl: String = AppSettings.DEFAULT_MAP_STYLE,
    val center: GeoPoint? = null,
    val userLocation: GeoPoint? = null,
    val hasLocationPermission: Boolean = false,
    val stations: List<Station> = emptyList(),
    val priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>> = emptyMap(),
    val status: HomeStatus = HomeStatus.Idle,
    val priceRefresh: PriceRefreshUiState = PriceRefreshUiState(),
    val updatedStations: Int = 0,
    val updatedPrices: Int = 0,
    val verifiedAgeMinutesByCountry: Map<Country, Long?> = emptyMap(),
    val searchQuery: String = "",
    val searchResults: List<PlaceResult> = emptyList(),
    val searching: Boolean = false,
    val placeSelected: Boolean = false,
    val wifiWarning: Boolean = false,
    val routeRadiusKm: Int = 5,
    val routeMaxDetourMinutes: Int = 5,
    val routeDetourCount: Int = 25,
    val routingPreferences: RoutingPreferences = RoutingPreferences(),
    val hideOverLimitStations: Boolean = false,
    val favoriteStations: Set<String> = emptySet(),
    val favoriteStationNames: Map<String, String> = emptyMap(),
    val favoriteLocations: List<FavoriteLocation> = emptyList(),
    val sort: StationSort = StationSort.PRICE,
    val favoritesOnly: Boolean = false,
    val openFilter: OpenFilter = OpenFilter.ALL,
    val vehicles: List<VehicleProfile> = emptyList(),
    val activeVehicle: VehicleProfile? = null,
    val osmFacilitiesEnabled: Boolean = false,
    val priceRankingAllCountries: Boolean = false,
    val showMapPrices: Boolean = false,
    val mapPriceFilterFraction: Float = 1f,
    val showBrandLogos: Boolean = true,
    val discountsEnabled: Boolean = false,
    val discountRules: List<DiscountRule> = emptyList(),
)

@OptIn(ExperimentalTime::class)
class HomeViewModel(
    private val priceRefresher: PriceRefreshManager,
    private val stations: StationRepository,
    private val locationProvider: AndroidLocationProvider,
    private val snapshots: SnapshotStore,
    private val settingsRepository: SettingsRepository,
    private val geocoding: GeocodingRepository,
    private val connectivity: ConnectivityChecker,
    private val themeResolver: SystemThemeResolver,
    private val navigationState: NavigationStateRepository,
    private val navigator: NavigatorHandoff,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState(hasLocationPermission = locationProvider.hasPermission()))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var loadGeneration = 0
    private var autoRefreshChecked = false
    private var staleCheckRunning = false


    init {
        observeSettings()
        observePriceRefresh()
        watchAutomaticMapTheme()
        loadList()
        restoreAndPersist()
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun restoreAndPersist() {
        viewModelScope.launch {
            val saved = navigationState.load()
            if (saved.homeQuery.isNotBlank() || saved.homeCenter != null) {
                _state.update {
                    it.copy(
                        searchQuery = saved.homeQuery,
                        center = saved.homeCenter,
                        placeSelected = saved.homeCenter != null,
                    )
                }
                loadList()
            }
            if (saved.homeCenter == null && saved.homeAutoLocate && _state.value.hasLocationPermission) {
                resolveLocation()
            } else if (_state.value.hasLocationPermission) {
                resolveUserLocation()
            }
            _state
                .map { it.searchQuery to it.center }
                .distinctUntilChanged()
                .debounce(400)
                .collect { (query, center) -> navigationState.saveHome(query, center) }
        }
    }

    fun toggleFavoritesOnly() {
        if (_state.value.favoriteStations.isEmpty()) return
        viewModelScope.launch {
            settingsRepository.update { it.copy(favoritesOnly = !it.favoritesOnly) }
        }
    }

    fun setOpenFilter(filter: OpenFilter) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(openFilter = filter) }
        }
    }

    fun setSort(sort: StationSort) {
        _state.update { it.copy(sort = sort) }
        loadList()
    }

    fun setRadius(radiusKm: Int) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(radiusKm = radiusKm) }
        }
    }

    fun toggleFuel(fuel: FuelType) {
        viewModelScope.launch {
            settingsRepository.update { settings ->
                val current = settings.fuels
                if (fuel in current && current.size > 1 && settings.vehicles.any { it.fuel == fuel }) {
                    return@update settings
                }
                val updated = when {
                    fuel in current && current.size > 1 -> current - fuel
                    fuel !in current -> current + fuel
                    else -> current
                }
                settings.copy(fuels = updated)
            }
        }
    }

    fun toggleCountry(country: Country) {
        viewModelScope.launch {
            settingsRepository.update { settings ->
                val current = settings.countries
                settings.copy(
                    countries = when {
                        country in current && current.size > 1 -> current - country
                        country !in current -> current + country
                        else -> current
                    },
                )
            }
        }
    }

    fun setRouteRadius(km: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(routeRadiusKm = km) } }
    }

    fun setRouteMaxDetour(minutes: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(routeMaxDetourMinutes = minutes) } }
    }

    fun setRouteDetourCount(count: Int) {
        viewModelScope.launch { settingsRepository.update { it.copy(routeDetourCount = count) } }
    }

    fun setRoutingPreferences(preferences: RoutingPreferences) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(routingPreferences = preferences) }
        }
    }

    fun setHideOverLimit(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.update { it.copy(hideOverLimitStations = enabled) } }
    }

    fun toggleFavoriteLocation(point: GeoPoint, name: String) {
        val id = favoriteLocationId(point)
        val label = name.ifBlank {
            String.format(java.util.Locale.getDefault(), "%.5f, %.5f", point.latitude, point.longitude)
        }
        viewModelScope.launch {
            settingsRepository.update { settings ->
                val exists = settings.favoriteLocations.any { it.id == id }
                settings.copy(
                    favoriteLocations = if (exists) {
                        settings.favoriteLocations.filterNot { it.id == id }
                    } else {
                        settings.favoriteLocations + FavoriteLocation(
                            id = id,
                            name = label,
                            latitude = point.latitude,
                            longitude = point.longitude,
                        )
                    },
                )
            }
        }
    }

    fun toggleFavorite(station: Station) {
        val key = "${station.id.country.isoCode}:${station.id.sourceId}"
        viewModelScope.launch {
            settingsRepository.update { settings ->
                val next = if (key in settings.favoriteStations) {
                    settings.favoriteStations - key
                } else {
                    settings.favoriteStations + key
                }
                settings.copy(
                    favoriteStations = next,
                    favoriteStationNames = if (key in next) {
                        settings.favoriteStationNames
                    } else {
                        settings.favoriteStationNames - key
                    },
                )
            }
        }
    }

    fun openStation(station: Station) {
        navigator.openStation(station.location, station.brand.ifBlank { station.city })
    }

    fun dismissWifiWarning() {
        _state.update { it.copy(wifiWarning = false) }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasLocationPermission = granted) }
        if (granted) resolveLocation() else loadList()
    }

    fun reloadNavigation() {
        viewModelScope.launch {
            val saved = navigationState.load()
            val current = _state.value
            if (current.searchQuery != saved.homeQuery || current.center != saved.homeCenter) {
                _state.update {
                    it.copy(
                        searchQuery = saved.homeQuery,
                        center = saved.homeCenter,
                        searchResults = emptyList(),
                        placeSelected = saved.homeCenter != null,
                    )
                }
                loadList()
            }
        }
    }

    fun useCurrentLocation() {
        viewModelScope.launch {
            val point = locationProvider.currentLocation()
            if (point != null) {
                _state.update {
                    it.copy(
                        userLocation = point,
                        center = point,
                        searchQuery = String.format(java.util.Locale.getDefault(), "%.5f, %.5f", point.latitude, point.longitude),
                        searchResults = emptyList(),
                        placeSelected = true,
                    )
                }
                loadList()
            }
        }
    }

    fun clearCenter() {
        _state.update { it.copy(center = null) }
        loadList()
    }

    fun onSearchQueryChange(query: String, near: GeoPoint? = null) {
        _state.update {
            it.copy(
                searchQuery = query,
                searchResults = emptyList(),
                searching = query.length >= 2,
                placeSelected = false,
            )
        }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(center = null) }
            viewModelScope.launch { navigationState.saveHomeAutoLocate(false) }
            loadList()
            return
        }
        if (query.length < 2) return
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val results = geocoding.search(
                query = query,
                limit = 8,
                near = near ?: _state.value.userLocation ?: _state.value.center,
            )
            if (_state.value.searchQuery == query) {
                _state.update { it.copy(searchResults = results, searching = false) }
            }
        }
    }

    /** Updates the label of the already-selected location (e.g. after rename). */
    fun setSelectedLocationName(name: String) {
        _state.update { if (it.placeSelected) it.copy(searchQuery = name) else it }
    }

    fun setCenter(point: GeoPoint) {
        _state.update {
            it.copy(
                center = point,
                searchQuery = String.format(java.util.Locale.getDefault(), "%.5f, %.5f", point.latitude, point.longitude),
                searchResults = emptyList(),
                placeSelected = true,
            )
        }
        loadList()
    }

    fun clearPlace() {
        searchJob?.cancel()
        _state.update {
            it.copy(center = null, searchQuery = "", searchResults = emptyList(), placeSelected = false)
        }
        viewModelScope.launch { navigationState.saveHomeAutoLocate(false) }
        loadList()
    }

    fun onMapTap(point: GeoPoint) {
        val label = String.format(java.util.Locale.getDefault(), "%.5f, %.5f", point.latitude, point.longitude)
        _state.update {
            it.copy(
                center = point,
                searchQuery = label,
                searchResults = emptyList(),
                placeSelected = true,
            )
        }
        loadList()
    }

    fun onPlaceSelected(place: PlaceResult) {
        _state.update {
            it.copy(
                center = place.point,
                searchQuery = place.name,
                searchResults = emptyList(),
                placeSelected = true,
            )
        }
        loadList()
    }

    fun setDiscountsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(discountsEnabled = enabled) }
        }
    }

    fun refresh(force: Boolean = false) {
        if (_state.value.status == HomeStatus.Loading) return
        val startedAt = System.nanoTime()
        viewModelScope.launch {
            val settings = settingsRepository.current()
            if (!force && settings.wifiOnlyUpdates && !connectivity.isOnWifi()) {
                _state.update { it.copy(wifiWarning = true) }
                return@launch
            }
            _state.update { it.copy(status = HomeStatus.Loading, wifiWarning = false) }
            val current = _state.value
            var updatedStations = 0
            var updatedPrices = 0
            var anyUpdated = false
            var anyFailed = false
            val countries = current.countries.toList()
            val regionsByCountry = countries.associateWith { country ->
                if (country == Country.ES) regionsToRefresh(current) else emptyList()
            }
            val reports = priceRefresher.refreshAll(
                countries = countries,
                regions = { country -> regionsByCountry[country].orEmpty() },
                concurrency = REFRESH_PARALLELISM,
            )
            for ((country, report) in reports) {
                Log.d(
                    "HomeViewModel",
                    "refresh $country regions=${regionsByCountry[country]} took " +
                        "${(System.nanoTime() - startedAt) / 1_000_000} ms -> $report",
                )
                when (report) {
                    RefreshReport.NotModified -> Unit
                    is RefreshReport.Failed -> anyFailed = true
                    is RefreshReport.Updated -> {
                        anyUpdated = true
                        updatedStations += report.stations
                        updatedPrices += report.prices
                    }
                }
            }
            when {
                anyUpdated -> {
                    _state.update {
                        it.copy(
                            status = HomeStatus.Updated,
                            updatedStations = updatedStations,
                            updatedPrices = updatedPrices,
                        )
                    }
                    loadList()
                }
                anyFailed -> _state.update { it.copy(status = HomeStatus.Error) }
                else -> _state.update { it.copy(status = HomeStatus.NotModified) }
            }
        }
    }

    private fun watchAutomaticMapTheme() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000)
                val settings = settingsRepository.current()
                if (settings.mapTheme != MapTheme.AUTO) continue
                val resolved = MapStyle.resolve(settings, themeResolver.isSystemDark())
                _state.update {
                    if (it.mapStyleUrl == resolved) it else it.copy(mapStyleUrl = resolved)
                }
            }
        }
    }

    private fun observePriceRefresh() {
        viewModelScope.launch {
            priceRefresher.state.collect { progress ->
                _state.update { it.copy(priceRefresh = progress) }
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val previous = _state.value
                var filtersChanged = previous.countries != settings.countries ||
                    previous.fuels != settings.fuels ||
                    previous.radiusKm != settings.radiusKm
                filtersChanged = filtersChanged ||
                    previous.favoritesOnly != settings.favoritesOnly ||
                    previous.openFilter != settings.openFilter ||
                    previous.priceRankingAllCountries != settings.priceRankingAllCountries ||
                    previous.discountsEnabled != settings.discountsEnabled ||
                    previous.discountRules != settings.discountRules
                val favoritesChanged = previous.favoriteStations != settings.favoriteStations
                if (settings.favoritesOnly && settings.favoriteStations.isEmpty()) {
                    settingsRepository.update { it.copy(favoritesOnly = false) }
                }
                _state.update {
                    it.copy(
                        countries = settings.countries,
                        fuels = settings.fuels,
                        radiusKm = settings.radiusKm,
                        favoritesOnly = settings.favoritesOnly,
                        openFilter = settings.openFilter,
                        routeRadiusKm = settings.routeRadiusKm,
                        routeMaxDetourMinutes = settings.routeMaxDetourMinutes,
                        routeDetourCount = settings.routeDetourCount,
                        routingPreferences = settings.routingPreferences,
                        hideOverLimitStations = settings.hideOverLimitStations,
                        favoriteStations = settings.favoriteStations,
                        favoriteStationNames = settings.favoriteStationNames,
                        favoriteLocations = settings.favoriteLocations,
                        mapStyleUrl = MapStyle.resolve(settings, themeResolver.isSystemDark()),
                        vehicles = settings.vehicles,
                        activeVehicle = settings.activeVehicle,
                        osmFacilitiesEnabled = settings.osmFacilitiesEnabled,
                        priceRankingAllCountries = settings.priceRankingAllCountries,
                        showMapPrices = settings.showMapPrices,
                        mapPriceFilterFraction = settings.mapPriceFilterFraction,
                        showBrandLogos = settings.showBrandLogos,
                        discountsEnabled = settings.discountsEnabled,
                        discountRules = settings.discountRules,
                    )
                }
                if (filtersChanged || favoritesChanged) loadList()
                if ((settings.countries - previous.countries).isNotEmpty()) {
                    refresh()
                }
                if (!autoRefreshChecked) {
                    autoRefreshChecked = true
                    refreshIfStale()
                }
            }
        }
    }

    /** Called when the app comes to the foreground; checks freshness without blocking the UI. */
    fun refreshIfStale() {
        if (staleCheckRunning || _state.value.status == HomeStatus.Loading) return
        if (priceRefresher.state.value.running) return
        staleCheckRunning = true
        viewModelScope.launch {
            try {
                maybeAutoRefresh(settingsRepository.current())
            } finally {
                staleCheckRunning = false
            }
        }
    }

    private suspend fun maybeAutoRefresh(settings: AppSettings) {
        if (priceRefresher.state.value.running) return
        if (!connectivity.isOnline()) return
        val now = kotlin.time.Clock.System.now()
        val stale = settings.countries.any { country ->
            val snapshot = snapshots.get(country)
            val timestamp = snapshot?.lastAttemptAt
            val ageMinutes = timestamp?.let { (now - it).inWholeMinutes }
            // A zero-station snapshot comes from a bad upstream response and
            // must never prevent the next automatic retry. Snapshots from
            // before attempt timestamps were stored are refreshed once, but
            // retries are then limited by the configured interval even when
            // the last attempt failed.
            snapshot == null || snapshot.stationCount == 0 || snapshot.lastAttemptAt == null ||
                ageMinutes == null || ageMinutes >= settings.refreshIntervalMinutes
        }
        if (!stale) return
        refresh()
    }

    private suspend fun regionsToRefresh(state: HomeUiState): List<String> {
        val point = state.center ?: state.userLocation
        if (point != null) {
            val near = stations.regionsNear(point, REGION_RADIUS_METRES, Country.ES)
            if (near.isNotEmpty()) return near.take(MAX_REGIONS)
        }
        return stations.regionsFor(Country.ES).take(MAX_REGIONS)
    }

    private fun resolveLocation() {
        viewModelScope.launch {
            val point = locationProvider.currentLocation()
            if (point != null) {
                _state.update { it.copy(userLocation = point, center = point) }
                loadList()
            }
        }
    }

    /** Loads the position for the permanent map marker without moving the list. */
    private fun resolveUserLocation() {
        viewModelScope.launch {
            val point = locationProvider.currentLocation()
            if (point != null) {
                _state.update { it.copy(userLocation = point) }
            }
        }
    }

    private fun loadList() {
        val generation = ++loadGeneration
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val current = _state.value
            val settings = settingsRepository.current()
            // All ranking, sorting and discount matching can touch thousands of
            // stations. Keep that work off the main thread so changing a
            // discount cannot freeze the account screen.
            val loaded = withContext(Dispatchers.Default) {
                val rawAll = if (current.center != null) {
                    stations.nearby(current.center, current.radiusKm * 1000)
                        .filter { station -> station.id.country in current.countries }
                } else {
                    stations.allFor(current.countries)
                }
                val activeDiscounts = settings.discountsEnabled &&
                    settings.discountRules.any { it.enabled }
                val all = if (activeDiscounts) DiscountEngine.applyAll(rawAll, settings) else rawAll
                val filtered = all
                    .filter { station -> station.prices.any { it.fuel in current.fuels } }
                    .filter { station ->
                        !current.favoritesOnly || "${station.id.country.isoCode}:${station.id.sourceId}" in current.favoriteStations
                    }
                    .filter { station ->
                        when (current.openFilter) {
                            OpenFilter.ALL -> true
                            OpenFilter.OPEN -> stationOpening(station).state == StationOpenState.OPEN
                            OpenFilter.CLOSED -> stationOpening(station).state == StationOpenState.CLOSED
                        }
                    }
                val primary = current.activeVehicle?.fuel ?: current.fuels.firstOrNull() ?: FuelType.DIESEL_A
                val sorted = when (current.sort) {
                    StationSort.PRICE -> filtered.sortedWith(
                        compareBy(
                            { station: Station -> station.priceOf(primary)?.price?.value ?: Int.MAX_VALUE },
                            { station: Station -> station.brand.ifBlank { station.city } },
                        ),
                    )
                    StationSort.DISTANCE -> filtered.sortedBy { station ->
                        current.center?.let { GeoMath.distanceMetres(it, station.location) } ?: Double.MAX_VALUE
                    }
                    StationSort.NAME -> filtered.sortedBy { station ->
                        station.brand.ifBlank { station.city }.lowercase()
                    }
                    StationSort.DETOUR -> filtered.sortedWith(
                        compareBy(
                            { station: Station -> station.priceOf(primary)?.price?.value ?: Int.MAX_VALUE },
                            { station: Station -> station.brand.ifBlank { station.city } },
                        ),
                    )
                }
                val priceFuels = listOfNotNull(current.activeVehicle?.fuel) +
                    current.fuels.filterNot { it == current.activeVehicle?.fuel }
                val tiersByCountry = if (!activeDiscounts) {
                    if (current.priceRankingAllCountries) {
                        val global = priceFuels.associateWith { fuel ->
                            runCatching { stations.priceTiers(current.countries, fuel) }.getOrNull()
                        }
                        current.countries.associateWith { global }
                    } else {
                        current.countries.associateWith { country ->
                            priceFuels.associateWith { fuel ->
                                runCatching { stations.priceTiers(country, fuel) }.getOrNull()
                            }
                        }
                    }
                } else {
                    val allForTiers = if (current.center == null) {
                        all
                    } else {
                        DiscountEngine.applyAll(stations.allFor(current.countries), settings)
                    }
                    if (current.priceRankingAllCountries) {
                        val global = priceFuels.associateWith { fuel ->
                            PriceTiers.fromPrices(
                                allForTiers.mapNotNull { station -> station.priceOf(fuel)?.price?.value },
                            )
                        }
                        current.countries.associateWith { global }
                    } else {
                        current.countries.associateWith { country ->
                            val countryStations = allForTiers.filter { it.id.country == country }
                            priceFuels.associateWith { fuel ->
                                PriceTiers.fromPrices(
                                    countryStations.mapNotNull { station -> station.priceOf(fuel)?.price?.value },
                                )
                            }
                        }
                    }
                }
                val now = kotlin.time.Clock.System.now()
                val verifiedAgeByCountry = current.countries.associateWith { country ->
                    snapshots.get(country)?.verifiedAt?.let { (now - it).inWholeMinutes }
                }
                LoadedList(
                    stations = sorted,
                    tiers = tiersByCountry,
                    verifiedAgeByCountry = verifiedAgeByCountry,
                )
            }
            if (!isActive || generation != loadGeneration) return@launch
            _state.update {
                it.copy(
                    stations = loaded.stations,
                    priceTiersByCountry = loaded.tiers,
                    verifiedAgeMinutesByCountry = loaded.verifiedAgeByCountry,
                )
            }
        }
    }

    private data class LoadedList(
        val stations: List<Station>,
        val tiers: Map<Country, Map<FuelType, PriceTiers?>>,
        val verifiedAgeByCountry: Map<Country, Long?>,
    )

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
        const val REGION_RADIUS_METRES = 80_000
        const val MAX_REGIONS = 4
        const val REFRESH_PARALLELISM = 2
    }
}
