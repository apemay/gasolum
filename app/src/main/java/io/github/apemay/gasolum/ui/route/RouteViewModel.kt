/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.route

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountEngine
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.favoriteLocationId
import io.github.apemay.gasolum.core.domain.favoriteRouteId
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceTiers
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.MapStyle
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.ui.home.StationSort
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationOpenState
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.core.domain.stationOpening
import io.github.apemay.gasolum.core.domain.routing.CalculateDetoursUseCase
import io.github.apemay.gasolum.core.domain.routing.DetourConfig
import io.github.apemay.gasolum.core.domain.routing.DetourComputation
import io.github.apemay.gasolum.core.domain.routing.DetourFailure
import io.github.apemay.gasolum.core.domain.routing.DetourLoadState
import io.github.apemay.gasolum.core.domain.routing.PreparedDetours
import io.github.apemay.gasolum.core.domain.routing.DetourResult
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.core.domain.routing.RoutingError
import io.github.apemay.gasolum.data.location.AndroidLocationProvider
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.data.routing.CachedRouteRow
import io.github.apemay.gasolum.data.routing.NavigatorHandoff
import io.github.apemay.gasolum.data.routing.RouteCacheIdentity
import io.github.apemay.gasolum.data.routing.RouteCacheSnapshot
import io.github.apemay.gasolum.data.routing.RouteCacheStore
import io.github.apemay.gasolum.data.routing.SegmentManager
import io.github.apemay.gasolum.data.theme.SystemThemeResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PickMode { Origin, Destination }

enum class RouteStatus { Idle, Downloading, Calculating, Ready, Error }

enum class RouteError { NoLocation, NoRoute, NoMapData, Generic }

private data class RouteConfigKey(
    val radiusKm: Int,
    val maxDetourMinutes: Int,
    val routingPreferences: RoutingPreferences,
)

data class RouteStation(
    val station: Station,
    val priceMillesimal: Int?,
    val detour: DetourResult? = null,
    val state: DetourLoadState = DetourLoadState.UNKNOWN,
    val failure: DetourFailure? = null,
    val hidden: Boolean = false,
)

data class RouteUiState(
    val countries: Set<Country> = setOf(Country.ES),
    val fuel: FuelType = FuelType.DIESEL_A,
    val mapStyleUrl: String = "https://tiles.openfreemap.org/styles/liberty",
    val origin: GeoPoint? = null,
    val destination: GeoPoint? = null,
    val pickMode: PickMode = PickMode.Destination,
    val status: RouteStatus = RouteStatus.Idle,
    /** True while the detour queue (not the base route) is being computed. */
    val detouring: Boolean = false,
    val missingTiles: List<String> = emptyList(),
    val progress: Int = 0,
    val rows: List<RouteStation> = emptyList(),
    val hideUnreachable: Boolean = true,
    val hideOverLimit: Boolean = false,
    val priceTiersByCountry: Map<Country, Map<FuelType, PriceTiers?>> = emptyMap(),
    val discountsEnabled: Boolean = false,
    val discountRules: List<DiscountRule> = emptyList(),
    val favoriteStations: Set<String> = emptySet(),
    val favoriteStationNames: Map<String, String> = emptyMap(),
    val favoriteLocations: List<FavoriteLocation> = emptyList(),
    val favoriteRoutes: List<FavoriteRoute> = emptyList(),
    val openFilter: OpenFilter = OpenFilter.ALL,
    val favoritesOnly: Boolean = false,
    val baseMinutes: Int? = null,
    val route: List<GeoPoint> = emptyList(),
    val routeDetourCount: Int = 25,
    /** Increments once per newly launched long route; the UI shows one notice. */
    val longRouteWarningId: Int = 0,
    val sort: StationSort = StationSort.PRICE,
    val error: RouteError? = null,
    val originQuery: String = "",
    val destinationQuery: String = "",
    val originResults: List<PlaceResult> = emptyList(),
    val destinationResults: List<PlaceResult> = emptyList(),
    val userLocation: GeoPoint? = null,
    val pickingOnMap: Boolean = false,
    val candidatesDone: Int = 0,
    val candidatesTotal: Int = 0,
    val navigationRestored: Boolean = false,
    val vehicles: List<VehicleProfile> = emptyList(),
    val activeVehicle: VehicleProfile? = null,
    val osmFacilitiesEnabled: Boolean = false,
    val priceRankingAllCountries: Boolean = false,
    val showMapPrices: Boolean = false,
    val routePriceFilterFraction: Float = 1f,
    val showBrandLogos: Boolean = true,
)

class RouteViewModel(
    private val detours: CalculateDetoursUseCase,
    private val segments: SegmentManager,
    private val stations: StationRepository,
    private val locationProvider: AndroidLocationProvider,
    private val navigator: NavigatorHandoff,
    private val settingsRepository: SettingsRepository,
    private val geocoding: GeocodingRepository,
    private val themeResolver: SystemThemeResolver,
    private val navigationState: NavigationStateRepository,
    private val routeCache: RouteCacheStore,
) : ViewModel() {

    private val _state = MutableStateFlow(RouteUiState())
    private var originJob: Job? = null
    private var destinationJob: Job? = null
    private var routeJob: Job? = null
    private var detourJob: Job? = null
    private var detourTarget: List<String> = emptyList()
    private var routeGeneration = 0
    private var prepared: PreparedDetours? = null
    private var detourGeneration = 0
    private var lastRouteConfig: RouteConfigKey? = null
    private var settingsObserved = false
    private var routeCacheIdentity: RouteCacheIdentity? = null
    private var routeCacheSaveJob: Job? = null
    private var listDetoursRequested = false
    val state: StateFlow<RouteUiState> = _state.asStateFlow()

    init {
        watchAutomaticMapTheme()
        viewModelScope.launch {
            val location = locationProvider.currentLocation()
            _state.update { current ->
                current.copy(
                    userLocation = location,
                    rows = sortRouteRows(
                        current.rows,
                        current.sort,
                        location ?: current.origin,
                    ),
                )
            }
        }
        restoreAndPersist()
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val previous = _state.value
                val config = RouteConfigKey(
                    settings.routeRadiusKm,
                    settings.routeMaxDetourMinutes,
                    settings.routingPreferences,
                )
                val configChanged = lastRouteConfig != null && lastRouteConfig != config
                val fuelChanged = previous.fuel != settings.primaryFuel
                val countriesChanged = previous.countries != settings.countries
                val filtersChanged = previous.openFilter != settings.openFilter
                val rankingChanged = previous.priceRankingAllCountries != settings.priceRankingAllCountries
                val discountsChanged = previous.discountsEnabled != settings.discountsEnabled ||
                    previous.discountRules != settings.discountRules
                _state.update { it.withSettings(settings) }
                lastRouteConfig = config
                if (settingsObserved &&
                    (configChanged || fuelChanged || countriesChanged || filtersChanged ||
                        rankingChanged || discountsChanged) &&
                    previous.origin != null && previous.destination != null
                ) {
                    scheduleRoute()
                }
                settingsObserved = true
            }
        }
    }

    /** Applies every route-relevant and UI settings field without losing rows. */
    private fun RouteUiState.withSettings(settings: AppSettings): RouteUiState = copy(
        countries = settings.countries,
        favoriteStations = settings.favoriteStations,
        favoriteStationNames = settings.favoriteStationNames,
        favoriteLocations = settings.favoriteLocations,
        favoriteRoutes = settings.favoriteRoutes,
        openFilter = settings.openFilter,
        favoritesOnly = settings.favoritesOnly,
        hideUnreachable = settings.hideUnreachableStations,
        hideOverLimit = settings.hideOverLimitStations,
        rows = rows.map { row ->
            when (row.failure) {
                DetourFailure.UNREACHABLE -> row.copy(hidden = settings.hideUnreachableStations)
                DetourFailure.OVER_LIMIT -> row.copy(hidden = settings.hideOverLimitStations)
                null -> row
            }
        },
        mapStyleUrl = MapStyle.resolve(settings, themeResolver.isSystemDark()),
        fuel = settings.primaryFuel,
        vehicles = settings.vehicles,
        activeVehicle = settings.activeVehicle,
        osmFacilitiesEnabled = settings.osmFacilitiesEnabled,
        priceRankingAllCountries = settings.priceRankingAllCountries,
        showMapPrices = settings.showMapPrices,
        routePriceFilterFraction = settings.routePriceFilterFraction,
        showBrandLogos = settings.showBrandLogos,
        discountsEnabled = settings.discountsEnabled,
        discountRules = settings.discountRules,
        routeDetourCount = settings.routeDetourCount,
    )

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun restoreAndPersist() {
        viewModelScope.launch {
            val saved = navigationState.load()
            val settings = settingsRepository.current()
            _state.update {
                it.copy(
                    origin = saved.origin,
                    originQuery = saved.originQuery,
                    destination = saved.destination,
                    destinationQuery = saved.destinationQuery,
                    navigationRestored = false,
                ).withSettings(settings)
            }
            lastRouteConfig = RouteConfigKey(
                settings.routeRadiusKm,
                settings.routeMaxDetourMinutes,
                settings.routingPreferences,
            )
            if (saved.origin != null && saved.destination != null) {
                val identity = routeCache.identity(saved.origin, saved.destination, settings)
                val cached = routeCache.load()
                if (cached != null && cached.identity == identity) {
                    restoreCachedRoute(cached, settings)
                } else {
                    scheduleRoute(notifyLongRoute = true)
                }
            }
            _state.update { it.copy(navigationRestored = true) }
            _state
                .map { listOf(it.originQuery, it.origin, it.destinationQuery, it.destination) }
                .distinctUntilChanged()
                .debounce(400)
                .collect {
                    navigationState.saveRoute(
                        originQuery = _state.value.originQuery,
                        origin = _state.value.origin,
                        destinationQuery = _state.value.destinationQuery,
                        destination = _state.value.destination,
                    )
                }
        }
    }

    private fun restoreCachedRoute(cached: RouteCacheSnapshot, settings: AppSettings) {
        val identity = cached.identity
        val rowsByKey = cached.rows.associateBy { it.stationKey }
        val rows = cached.candidates.map { station ->
            val key = "${station.id.country.isoCode}:${station.id.sourceId}"
            val saved = rowsByKey[key]
            val state = when (saved?.state) {
                null, DetourLoadState.UNKNOWN, DetourLoadState.CALCULATING -> DetourLoadState.UNKNOWN
                else -> saved.state
            }
            val failure = saved?.failure
            RouteStation(
                station = station,
                priceMillesimal = station.priceOf(identity.fuel)?.price?.value,
                detour = saved?.detour,
                state = state,
                failure = failure,
                hidden = when (failure) {
                    DetourFailure.UNREACHABLE -> settings.hideUnreachableStations
                    DetourFailure.OVER_LIMIT -> settings.hideOverLimitStations
                    null -> false
                },
            )
        }
        val sortedRows = sortRouteRows(
            rows,
            _state.value.sort,
            _state.value.userLocation ?: identity.origin,
        )
        val plan = detours.restorePrepared(
            origin = identity.origin,
            destination = identity.destination,
            base = cached.base,
            candidates = cached.candidates,
            fuel = identity.fuel,
            config = DetourConfig(
                maxRadiusMetres = settings.routeRadiusKm * 1_000,
                maxDetourMinutes = if (settings.routeMaxDetourMinutes == 0) {
                    Int.MAX_VALUE
                } else {
                    settings.routeMaxDetourMinutes
                },
                maxCandidates = 0,
                routingPreferences = settings.routingPreferences,
            ),
            cached = rows.mapNotNull { row ->
                val key = row.key()
                when (row.state) {
                    DetourLoadState.READY -> row.detour?.let {
                        key to DetourComputation.Ready(it)
                    }
                    DetourLoadState.FAILED -> when (row.failure) {
                        DetourFailure.UNREACHABLE -> key to DetourComputation.Unreachable
                        DetourFailure.OVER_LIMIT -> row.detour?.let {
                            key to DetourComputation.OverLimit(it)
                        }
                        null -> null
                    }
                    else -> null
                }
            }.toMap(),
        )
        prepared = plan
        routeCacheIdentity = identity
        _state.update {
            it.copy(
                status = RouteStatus.Ready,
                detouring = false,
                route = cached.base.geometry,
                baseMinutes = cached.base.timeSeconds / 60,
                rows = sortedRows,
                priceTiersByCountry = cached.priceTiersByCountry,
                error = null,
                progress = 0,
                candidatesTotal = sortedRows.size,
                candidatesDone = sortedRows.count { row ->
                    row.state == DetourLoadState.READY || row.state == DetourLoadState.FAILED
                },
            )
        }
        listDetoursRequested = false
        val target = initialDetourTarget(sortedRows, settings.routeDetourCount)
        detourTarget = target.map { it.key() }
        val pending = target.any { row ->
            row.state == DetourLoadState.UNKNOWN || row.state == DetourLoadState.CALCULATING
        }
        if (pending) {
            startDetourQueue(plan, target)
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

    fun setActiveField(mode: PickMode) = _state.update { it.copy(pickMode = mode, error = null) }

    fun onOriginQueryChange(query: String, near: GeoPoint? = null) {
        _state.update { it.copy(originQuery = query, originResults = emptyList(), pickMode = PickMode.Origin) }
        if (query.length < 2) return
        originJob?.cancel()
        originJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val results = geocoding.search(
                query = query,
                limit = 6,
                near = near ?: _state.value.userLocation ?: _state.value.origin,
            )
            if (_state.value.originQuery == query) {
                _state.update { it.copy(originResults = results) }
            }
        }
    }

    fun onDestinationQueryChange(query: String, near: GeoPoint? = null) {
        _state.update {
            it.copy(destinationQuery = query, destinationResults = emptyList(), pickMode = PickMode.Destination)
        }
        if (query.length < 2) return
        destinationJob?.cancel()
        destinationJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val results = geocoding.search(
                query = query,
                limit = 6,
                near = near ?: _state.value.userLocation ?: _state.value.origin,
            )
            if (_state.value.destinationQuery == query) {
                _state.update { it.copy(destinationResults = results) }
            }
        }
    }

    /** Reverses the route while keeping the currently selected points. */
    fun swapOriginDestination() {
        val current = _state.value
        if (current.origin == null || current.destination == null) return
        originJob?.cancel()
        destinationJob?.cancel()
        _state.update {
            it.copy(
                origin = it.destination,
                destination = it.origin,
                originQuery = it.destinationQuery,
                destinationQuery = it.originQuery,
                originResults = emptyList(),
                destinationResults = emptyList(),
                error = null,
            )
        }
        scheduleRoute(notifyLongRoute = true)
    }

    fun clearOrigin() {
        originJob?.cancel()
        _state.update {
            it.copy(originQuery = "", origin = null, originResults = emptyList(), error = null)
        }
        scheduleRoute()
    }

    fun clearDestination() {
        destinationJob?.cancel()
        _state.update {
            it.copy(destinationQuery = "", destination = null, destinationResults = emptyList(), error = null)
        }
        scheduleRoute()
    }

    fun setOriginName(name: String) {
        _state.update { if (it.origin != null) it.copy(originQuery = name) else it }
    }

    fun setDestinationName(name: String) {
        _state.update { if (it.destination != null) it.copy(destinationQuery = name) else it }
    }

    fun onOriginPlaceSelected(place: PlaceResult) {
        _state.update {
            it.copy(
                origin = place.point,
                originQuery = place.name,
                originResults = emptyList(),
                pickMode = PickMode.Destination,
            )
        }
        scheduleRoute(notifyLongRoute = true)
    }

    fun onDestinationPlaceSelected(place: PlaceResult) {
        _state.update {
            it.copy(
                destination = place.point,
                destinationQuery = place.name,
                destinationResults = emptyList(),
                pickMode = PickMode.Origin,
            )
        }
        scheduleRoute(notifyLongRoute = true)
    }

    fun onMapTap(point: GeoPoint) {
        val label = String.format(java.util.Locale.getDefault(), "%.5f, %.5f", point.latitude, point.longitude)
        _state.update { current ->
            when (current.pickMode) {
                PickMode.Origin -> current.copy(origin = point, originQuery = label, pickMode = PickMode.Destination)
                PickMode.Destination -> current.copy(
                    destination = point,
                    destinationQuery = label,
                    pickMode = PickMode.Origin,
                )
            }
        }
        scheduleRoute(notifyLongRoute = true)
    }

    fun cancelCalculation() {
        routeGeneration++
        routeJob?.cancel()
        detourJob?.cancel()
        prepared = null
        detourTarget = emptyList()
        detourGeneration++
        if (_state.value.status == RouteStatus.Calculating ||
            _state.value.status == RouteStatus.Downloading
        ) {
            _state.update { it.copy(status = RouteStatus.Idle) }
        }
    }

    suspend fun reloadNavigation() {
        if (!_state.value.navigationRestored) return
        val saved = navigationState.load()
        val current = _state.value
        if (current.origin == saved.origin &&
            current.destination == saved.destination &&
            current.originQuery == saved.originQuery &&
            current.destinationQuery == saved.destinationQuery
        ) {
            return
        }
        _state.update {
            it.copy(
                origin = saved.origin,
                originQuery = saved.originQuery,
                destination = saved.destination,
                destinationQuery = saved.destinationQuery,
                error = null,
                navigationRestored = true,
            )
        }
        if (saved.origin != null && saved.destination != null) {
            scheduleRoute(notifyLongRoute = true)
        }
    }

    fun resumeRouteIfNeeded() {
        val current = _state.value
        if (!current.navigationRestored ||
            current.origin == null ||
            current.destination == null ||
            routeJob?.isActive == true
        ) {
            return
        }
        val needsRoute = current.status == RouteStatus.Idle ||
            (current.status == RouteStatus.Ready && prepared == null)
        if (needsRoute) scheduleRoute(notifyLongRoute = true)
    }

    fun startMapPick(mode: PickMode) {
        _state.update { it.copy(pickMode = mode, pickingOnMap = true, error = null) }
    }

    fun cancelMapPick() {
        _state.update { it.copy(pickingOnMap = false) }
    }

    fun confirmMapPick(point: GeoPoint) {
        val label = "%.5f, %.5f".format(point.latitude, point.longitude)
        _state.update { current ->
            if (current.pickMode == PickMode.Origin) {
                current.copy(origin = point, originQuery = label, pickingOnMap = false)
            } else {
                current.copy(destination = point, destinationQuery = label, pickingOnMap = false)
            }
        }
        scheduleRoute(notifyLongRoute = true)
    }

    fun useCurrentLocation(forDestination: Boolean = false) {
        viewModelScope.launch {
            val point = locationProvider.currentLocation()
            if (point == null) {
                _state.update { it.copy(error = RouteError.NoLocation) }
            } else {
                val label = "%.5f, %.5f".format(point.latitude, point.longitude)
                _state.update {
                    if (forDestination) {
                        it.copy(destination = point, destinationQuery = label, pickMode = PickMode.Origin, error = null)
                    } else {
                        it.copy(origin = point, originQuery = label, pickMode = PickMode.Destination, error = null)
                    }
                }
                scheduleRoute(notifyLongRoute = true)
            }
        }
    }

    private fun scheduleRoute(notifyLongRoute: Boolean = false) {
        routeJob?.cancel()
        detourJob?.cancel()
        routeCacheSaveJob?.cancel()
        prepared = null
        detourTarget = emptyList()
        routeCacheIdentity = null
        detourGeneration++
        val generation = ++routeGeneration
        val current = _state.value
        val origin = current.origin
        val destination = current.destination
        _state.update {
            it.copy(
                status = RouteStatus.Idle,
                detouring = false,
                rows = emptyList(),
                priceTiersByCountry = emptyMap(),
                route = emptyList(),
                baseMinutes = null,
                error = null,
                progress = 0,
                candidatesDone = 0,
                candidatesTotal = 0,
            )
        }
        listDetoursRequested = false
        if (origin == null || destination == null) return
        routeJob = viewModelScope.launch {
            delay(500)
            if (generation != routeGeneration) return@launch
            val latest = _state.value
            val from = latest.origin ?: return@launch
            val to = latest.destination ?: return@launch
            try {
                runRoute(from, to, latest.countries, latest.fuel, notifyLongRoute)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                Log.e("RouteViewModel", "route calculation failed", error)
                if (generation == routeGeneration) {
                    _state.update {
                        it.copy(
                            status = RouteStatus.Error,
                            error = RouteError.Generic,
                            rows = emptyList(),
                            candidatesDone = 0,
                            candidatesTotal = 0,
                        )
                    }
                }
            }
        }
    }

    /** Marks the current long-route notice as handled by the UI. */
    fun consumeLongRouteWarning() {
        if (_state.value.longRouteWarningId != 0) {
            _state.update { it.copy(longRouteWarningId = 0) }
        }
    }

    private fun maybeShowLongRouteWarning(
        origin: GeoPoint,
        destination: GeoPoint,
        warningEnabled: Boolean,
    ) {
        if (!warningEnabled) return
        if (GeoMath.distanceMetres(origin, destination) <= LONG_ROUTE_WARNING_METRES) return
        _state.update { it.copy(longRouteWarningId = it.longRouteWarningId + 1) }
    }

    private suspend fun runRoute(
        origin: GeoPoint,
        destination: GeoPoint,
        countries: Set<Country>,
        fuel: FuelType,
        notifyLongRoute: Boolean,
    ) {
        currentCoroutineContext().ensureActive()
        // The notice must be visible while the base route is still being
        // calculated, so decide it before downloading segments. Internal
        // recalculations caused by a settings change do not announce again.
        if (notifyLongRoute) {
            maybeShowLongRouteWarning(
                origin = origin,
                destination = destination,
                warningEnabled = settingsRepository.current().showLongRouteWarning,
            )
        }
        val missing = segments.tilesFor(origin, destination).filterNot(segments::isInstalled)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(status = RouteStatus.Downloading, progress = 0, error = null) }
            for ((indexTile, tile) in missing.withIndex()) {
                val result = segments.download(tile) { downloaded, total ->
                    val fraction = if (total > 0) downloaded.toDouble() / total else 0.0
                    val percent = (((indexTile + fraction) / missing.size) * 100).toInt()
                    _state.update { it.copy(progress = percent) }
                }
                if (result.isFailure) {
                    _state.update { it.copy(status = RouteStatus.Error, error = RouteError.NoMapData) }
                    return
                }
            }
        }
        currentCoroutineContext().ensureActive()
        val settings = settingsRepository.current()
        routeCacheIdentity = routeCache.identity(origin, destination, settings)
        val config = DetourConfig(
            maxRadiusMetres = settings.routeRadiusKm * 1_000,
            maxDetourMinutes = if (settings.routeMaxDetourMinutes == 0) {
                Int.MAX_VALUE
            } else {
                settings.routeMaxDetourMinutes
            },
            maxCandidates = 0,
            routingPreferences = settings.routingPreferences,
        )
        _state.update {
            it.copy(
                status = RouteStatus.Calculating,
                error = null,
                rows = emptyList(),
                priceTiersByCountry = emptyMap(),
                candidatesDone = 0,
                candidatesTotal = 0,
            )
        }
        currentCoroutineContext().ensureActive()
        var all = stations.allFor(countries)
        var attempts = 0
        while (all.isEmpty() && attempts < 12) {
            delay(1_000)
            all = stations.allFor(countries)
            attempts++
        }
        val activeDiscounts = settings.discountsEnabled &&
            settings.discountRules.any { it.enabled }
        val pricePreparation = withContext(Dispatchers.Default) {
            val pricedAll = if (activeDiscounts) DiscountEngine.applyAll(all, settings) else all
            val filtered = pricedAll
                .filter { station ->
                    when (settings.openFilter) {
                        OpenFilter.ALL -> true
                        OpenFilter.OPEN -> stationOpening(station).state == StationOpenState.OPEN
                        OpenFilter.CLOSED -> stationOpening(station).state == StationOpenState.CLOSED
                    }
                }
            val tiersByCountry = if (!activeDiscounts) {
                if (settings.priceRankingAllCountries) {
                    val global = mapOf(
                        fuel to runCatching { stations.priceTiers(countries, fuel) }.getOrNull(),
                    )
                    countries.associateWith { global }
                } else {
                    countries.associateWith { country ->
                        mapOf(
                            fuel to runCatching { stations.priceTiers(country, fuel) }.getOrNull(),
                        )
                    }
                }
            } else if (settings.priceRankingAllCountries) {
                val global = mapOf(
                    fuel to PriceTiers.fromPrices(
                        pricedAll.mapNotNull { station -> station.priceOf(fuel)?.price?.value },
                    ),
                )
                countries.associateWith { global }
            } else {
                countries.associateWith { country ->
                    mapOf(
                        fuel to PriceTiers.fromPrices(
                            pricedAll
                                .filter { it.id.country == country }
                                .mapNotNull { station -> station.priceOf(fuel)?.price?.value },
                        ),
                    )
                }
            }
            filtered to tiersByCountry
        }
        val filtered = pricePreparation.first
        val tiersByCountry = pricePreparation.second
        _state.update { it.copy(priceTiersByCountry = tiersByCountry) }

        var rows: List<RouteStation> = emptyList()
        val plan = withContext(Dispatchers.Default) {
            detours.prepare(
                origin = origin,
                destination = destination,
                stations = filtered,
                fuel = fuel,
                config = config,
                onBaseRoute = { base ->
                    _state.update {
                        it.copy(route = base.geometry, baseMinutes = base.timeSeconds / 60)
                    }
                },
                onCandidates = { candidates ->
                    rows = candidates
                        .map { station ->
                            RouteStation(
                                station = station,
                                priceMillesimal = station.priceOf(fuel)?.price?.value,
                            )
                        }
                        .let { sortRouteRows(it, _state.value.sort, _state.value.userLocation ?: origin) }
                    _state.update { it.copy(rows = rows, candidatesTotal = rows.size) }
                },
            )
        }
        currentCoroutineContext().ensureActive()
        if (plan == null) {
            _state.update { it.copy(status = RouteStatus.Error, error = RouteError.NoRoute) }
            return
        }
        prepared = plan
        _state.update {
            it.copy(
                status = RouteStatus.Ready,
                rows = rows,
                baseMinutes = plan.base.timeSeconds / 60,
                route = plan.base.geometry,
            )
        }
        persistRouteCache()
        // The user sees the route immediately; calculate the configured
        // number of detours, with favourites always first.
        listDetoursRequested = false
        val targetPriorities = initialDetourTarget(rows, settings.routeDetourCount)
        detourTarget = targetPriorities.map { it.key() }
        if (targetPriorities.isNotEmpty()) {
            startDetourQueue(plan, targetPriorities)
        }
    }

    fun setSort(sort: StationSort) {
        _state.update { current ->
            current.copy(
                sort = sort,
                rows = sortRouteRows(
                    current.rows,
                    sort,
                    current.userLocation ?: current.origin,
                ),
            )
        }
    }

    /**
     * Called when the list is opened or scrolled. The list can be long, so
     * calculate at least every visible row from the top instead of only a
     * fixed batch.
     */
    fun startListDetours(visibleRows: Int = 0) {
        val plan = prepared ?: return
        val targetRows = listDetourTarget(
            rows = _state.value.rows,
            visibleRows = visibleRows,
            count = _state.value.routeDetourCount,
        )
        val keys = targetRows.map { it.key() }
        if (keys == detourTarget) return
        if (targetRows.isEmpty()) {
            stopListDetours()
            return
        }
        detourTarget = keys
        startDetourQueue(plan, targetRows, fromList = true)
    }

    /** Called when the results list is closed. */
    fun stopListDetours() {
        if (!listDetoursRequested) return
        detourJob?.cancel()
        detourJob = null
        detourTarget = emptyList()
        detourGeneration++
        _state.update { state ->
            state.copy(
                detouring = false,
                rows = state.rows.map {
                    if (it.state == DetourLoadState.CALCULATING) {
                        it.copy(state = DetourLoadState.UNKNOWN)
                    } else {
                        it
                    }
                },
            )
        }
        persistRouteCache()
    }

    /** Called when a station card is opened. */
    fun calculateStationDetour(station: Station) {
        val plan = prepared ?: return
        val targetState = _state.value.rows.firstOrNull { it.station.id == station.id }?.state
        if (targetState == null ||
            targetState == DetourLoadState.READY ||
            targetState == DetourLoadState.FAILED
        ) {
            return
        }
        detourJob?.cancel()
        listDetoursRequested = false
        val generation = ++detourGeneration
        _state.update { state ->
            state.copy(
                detouring = true,
                rows = state.rows.map {
                    if (it.state == DetourLoadState.CALCULATING && it.station.id != station.id) {
                        it.copy(state = DetourLoadState.UNKNOWN)
                    } else {
                        it
                    }
                },
            )
        }
        detourJob = viewModelScope.launch {
            try {
                val row = _state.value.rows.firstOrNull { it.station.id == station.id } ?: return@launch
                if (row.state == DetourLoadState.READY || row.state == DetourLoadState.FAILED) return@launch
                markCalculating(station)
                val computation = detours.detourFor(plan, station)
                if (generation != detourGeneration) return@launch
                applyComputation(station, computation)
            } finally {
                if (generation == detourGeneration) {
                    _state.update { it.copy(detouring = false) }
                    persistRouteCache()
                }
            }
        }
    }

    private fun startDetourQueue(
        plan: PreparedDetours,
        stationsToCompute: List<RouteStation>,
        fromList: Boolean = false,
    ) {
        detourJob?.cancel()
        val generation = ++detourGeneration
        val hasPending = stationsToCompute.any { item ->
            val current = _state.value.rows.firstOrNull { it.station.id == item.station.id }
                ?: return@any false
            !current.hidden &&
                current.state != DetourLoadState.READY &&
                current.state != DetourLoadState.FAILED &&
                (!_state.value.favoritesOnly ||
                    "${current.station.id.country.isoCode}:${current.station.id.sourceId}" in
                    _state.value.favoriteStations)
        }
        if (!hasPending) {
            listDetoursRequested = false
            _state.update { it.copy(detouring = false) }
            return
        }
        listDetoursRequested = fromList
        _state.update { state ->
            state.copy(
                detouring = true,
                rows = state.rows.map {
                    if (it.state == DetourLoadState.CALCULATING) {
                        it.copy(state = DetourLoadState.UNKNOWN)
                    } else {
                        it
                    }
                },
            )
        }
        detourJob = viewModelScope.launch {
            try {
                var index = 0
                while (index < stationsToCompute.size) {
                    if (generation != detourGeneration) return@launch
                    val batchLimit = detours.parallelism.coerceAtLeast(1)
                    val batch = mutableListOf<RouteStation>()
                    while (index < stationsToCompute.size && batch.size < batchLimit) {
                        val item = stationsToCompute[index++]
                        val current = _state.value.rows.firstOrNull { it.station.id == item.station.id } ?: continue
                        if (current.hidden || current.state == DetourLoadState.READY ||
                            current.state == DetourLoadState.FAILED ||
                            (_state.value.favoritesOnly &&
                                "${current.station.id.country.isoCode}:${current.station.id.sourceId}" !in
                                _state.value.favoriteStations)
                        ) {
                            continue
                        }
                        batch += item
                    }
                    if (batch.isEmpty()) continue
                    batch.forEach { markCalculating(it.station) }
                    val computations = coroutineScope {
                        batch.map { item ->
                            async { detours.detourFor(plan, item.station) }
                        }.awaitAll()
                    }
                    if (generation != detourGeneration) return@launch
                    batch.zip(computations).forEach { (item, computation) ->
                        applyComputation(item.station, computation)
                    }
                }
            } finally {
                if (generation == detourGeneration) {
                    listDetoursRequested = false
                    _state.update { it.copy(detouring = false) }
                    persistRouteCache()
                }
            }
        }
    }

    private fun persistRouteCache() {
        val identity = routeCacheIdentity ?: return
        val plan = prepared ?: return
        val current = _state.value
        if (current.origin != identity.origin || current.destination != identity.destination) return
        val snapshot = RouteCacheSnapshot(
            identity = identity,
            base = plan.base,
            candidates = plan.candidates,
            rows = current.rows.map { row ->
                CachedRouteRow(
                    stationKey = row.key(),
                    state = row.state,
                    failure = row.failure,
                    detour = row.detour,
                )
            },
            priceTiersByCountry = current.priceTiersByCountry,
        )
        routeCacheSaveJob?.cancel()
        routeCacheSaveJob = viewModelScope.launch(Dispatchers.IO) {
            routeCache.save(snapshot)
        }
    }

    private fun markCalculating(station: Station) {
        _state.update { current ->
            current.copy(
                rows = current.rows.map { row ->
                    if (row.station.id == station.id) {
                        row.copy(state = DetourLoadState.CALCULATING)
                    } else {
                        row
                    }
                },
            )
        }
    }

    private fun applyComputation(station: Station, computation: DetourComputation) {
        _state.update { current ->
            current.copy(
                rows = current.rows.map { row ->
                    if (row.station.id != station.id) return@map row
                    when (computation) {
                        is DetourComputation.Ready -> row.copy(
                            state = DetourLoadState.READY,
                            detour = computation.result,
                            failure = null,
                            hidden = false,
                        )
                        DetourComputation.Unreachable -> row.copy(
                            state = DetourLoadState.FAILED,
                            detour = null,
                            failure = DetourFailure.UNREACHABLE,
                            hidden = current.hideUnreachable,
                        )
                        is DetourComputation.OverLimit -> row.copy(
                            state = DetourLoadState.FAILED,
                            detour = computation.detour,
                            failure = DetourFailure.OVER_LIMIT,
                            hidden = current.hideOverLimit,
                        )
                    }
                },
            )
        }
    }

    private fun initialDetourTarget(
        rows: List<RouteStation>,
        count: Int,
    ): List<RouteStation> {
        if (count == 0 || rows.isEmpty()) return emptyList()
        val favorites = _state.value.favoriteStations
        val ordered = rows.sortedByDescending { it.key() in favorites }
        return if (count == AppSettings.ROUTE_DETOUR_COUNT_ALL) ordered else ordered.take(count)
    }

    private fun listDetourTarget(
        rows: List<RouteStation>,
        visibleRows: Int,
        count: Int,
    ): List<RouteStation> {
        val favorites = _state.value.favoriteStations
        val available = rows.filterNot { it.hidden }.filter { row ->
            !_state.value.favoritesOnly || row.key() in favorites
        }
        val favoriteRows = available.filter { it.key() in favorites }
        val baseLimit = if (count == AppSettings.ROUTE_DETOUR_COUNT_ALL) {
            available.size
        } else {
            maxOf(visibleRows, count).coerceAtMost(available.size)
        }
        return (favoriteRows + available.take(baseLimit)).distinctBy { it.key() }
    }

    private fun sortRouteRows(
        rows: List<RouteStation>,
        sort: StationSort,
        reference: GeoPoint?,
    ): List<RouteStation> = when (sort) {
        StationSort.PRICE -> rows.sortedWith(routeRowOrder)
        StationSort.NAME -> rows.sortedBy { row ->
            row.station.brand.ifBlank { row.station.city }.lowercase()
        }
        StationSort.DISTANCE -> {
            val (pending, resolved) = rows.partition { it.isPending() }
            pending.sortedBy { distanceMetres(reference, it.station) } +
                resolved.sortedBy { distanceMetres(reference, it.station) }
        }
        StationSort.DETOUR -> {
            val (pending, resolved) = rows.partition { it.isPending() }
            val calculated = resolved
                .filter { it.state == DetourLoadState.READY }
                .sortedBy { it.detour?.detourTimeSeconds ?: Int.MAX_VALUE }
            val failed = resolved
                .filter { it.state == DetourLoadState.FAILED }
                .sortedBy { it.detour?.detourTimeSeconds ?: Int.MAX_VALUE }
            pending.sortedBy { distanceMetres(reference, it.station) } + calculated + failed
        }
    }

    private fun distanceMetres(reference: GeoPoint?, station: Station): Double =
        reference?.let { GeoMath.distanceMetres(it, station.location) } ?: Double.MAX_VALUE

    private fun RouteStation.isPending(): Boolean =
        state == DetourLoadState.UNKNOWN || state == DetourLoadState.CALCULATING

    private fun RouteStation.key(): String =
        "${station.id.country.isoCode}:${station.id.sourceId}"

    private companion object {
        const val LONG_ROUTE_WARNING_METRES = 150_000.0
        const val SEARCH_DEBOUNCE_MS = 300L

        val routeRowOrder = compareBy<RouteStation>(
            { it.priceMillesimal ?: Int.MAX_VALUE },
            { it.station.brand.ifBlank { it.station.city } },
        )
    }

    fun toggleFavoritesOnly() {
        if (_state.value.favoriteStations.isEmpty()) return
        viewModelScope.launch {
            settingsRepository.update { it.copy(favoritesOnly = !it.favoritesOnly) }
        }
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

    fun toggleFavoriteRoute() {
        val current = _state.value
        val origin = current.origin ?: return
        val destination = current.destination ?: return
        val id = favoriteRouteId(origin, destination)
        viewModelScope.launch {
            settingsRepository.update { settings ->
                val exists = settings.favoriteRoutes.any { it.id == id }
                settings.copy(
                    favoriteRoutes = if (exists) {
                        settings.favoriteRoutes.filterNot { it.id == id }
                    } else {
                        settings.favoriteRoutes + FavoriteRoute(
                            id = id,
                            originName = current.originQuery.ifBlank { "%.5f, %.5f".format(origin.latitude, origin.longitude) },
                            originLatitude = origin.latitude,
                            originLongitude = origin.longitude,
                            destinationName = current.destinationQuery.ifBlank { "%.5f, %.5f".format(destination.latitude, destination.longitude) },
                            destinationLatitude = destination.latitude,
                            destinationLongitude = destination.longitude,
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

    fun openRouteWithStop(station: Station) {
        val current = _state.value
        val origin = current.origin ?: return
        val destination = current.destination ?: return
        navigator.openRouteWithStop(origin, station.location, destination)
    }

    private fun RoutingError.toUiError(): RouteError = when (this) {
        RoutingError.NoMapData -> RouteError.NoMapData
        RoutingError.NoRouteFound -> RouteError.NoRoute
        is RoutingError.Failure -> RouteError.Generic
    }
}
