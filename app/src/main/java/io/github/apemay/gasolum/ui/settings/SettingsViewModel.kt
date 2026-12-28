/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.ui.settings

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.apemay.gasolum.core.domain.AppSettings
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountEngine
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.ThemeMode
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.core.domain.FetchOrigin
import io.github.apemay.gasolum.core.domain.RefreshReport
import io.github.apemay.gasolum.core.domain.SourceAttemptResult
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.parsers.PriceEndpoints
import io.github.apemay.gasolum.data.backup.BackupManager
import io.github.apemay.gasolum.data.history.PriceHistoryRepository
import io.github.apemay.gasolum.data.refresh.PriceRefreshManager
import io.github.apemay.gasolum.data.local.MapsDatabase
import io.github.apemay.gasolum.data.local.StationsDatabase
import io.github.apemay.gasolum.data.routing.RouteCacheStore
import io.github.apemay.gasolum.data.routing.SegmentManager
import io.github.apemay.gasolum.data.osm.OsmFacilitiesRepository
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.work.PriceRefreshScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File

data class SourceStatusUi(
    val country: Country,
    val selected: Boolean = true,
    val stationCount: Int = 0,
    val lastDownloadAt: Long? = null,
    val lastVerifiedAt: Long? = null,
    val lastAttemptAt: Long? = null,
    val lastAttemptResult: SourceAttemptResult? = null,
    val lastAttemptMessage: String? = null,
    val origin: FetchOrigin? = null,
)

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val drafts: Map<Country, String> = emptyMap(),
    val italyStationsDraft: String = "",
    val mapStyleDraft: String = "",
    val errorCountry: Country? = null,
    val mapStyleError: Boolean = false,
    val italyStationsError: Boolean = false,
    val saved: Boolean = false,
    val updating: Boolean = false,
    val updateMessage: String? = null,
    val backupMessage: String? = null,
    val backupBusy: Boolean = false,
    val favoriteStationDetails: List<Station> = emptyList(),
    val lastPriceUpdateAt: Long? = null,
    val sourceStatuses: List<SourceStatusUi> = emptyList(),
    val priceBytes: Long = 0,
    val searchIndexBytes: Long = 0,
    val servicesBytes: Long = 0,
    val routeSegmentBytes: Long = 0,
)

@OptIn(kotlin.time.ExperimentalTime::class)
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val stations: StationRepository,
    private val snapshots: SnapshotStore,
    private val priceHistory: PriceHistoryRepository,
    private val scheduler: PriceRefreshScheduler,
    private val priceRefresher: PriceRefreshManager,
    private val backupManager: BackupManager,
    private val routeSegments: SegmentManager,
    private val osmFacilities: OsmFacilitiesRepository,
    private val application: Application,
    private val geocoding: GeocodingRepository,
    private val stationsDatabase: StationsDatabase,
    private val mapsDatabase: MapsDatabase,
    private val routeCache: RouteCacheStore,
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { refreshDownloadedDataInfo() }
        viewModelScope.launch {
            priceRefresher.state
                .map { it.running }
                .distinctUntilChanged()
                .collect { running ->
                    if (!running) refreshSourceStatuses(repository.current())
                }
        }
        viewModelScope.launch {
            repository.settings.collect { settings ->
                val ids = settings.favoriteStations.mapNotNull { key ->
                    val parts = key.split(":", limit = 2)
                    if (parts.size != 2) return@mapNotNull null
                    val country = Country.entries.firstOrNull { it.isoCode == parts[0] } ?: return@mapNotNull null
                    StationId(country, parts[1])
                }
                val details = DiscountEngine.applyAll(
                    runCatching { stations.byIds(ids) }.getOrDefault(emptyList()),
                    settings,
                )
                _state.update {
                    it.copy(
                        settings = settings,
                        drafts = Country.entries.associateWith { country ->
                            settings.urlFor(country).orEmpty()
                        },
                        italyStationsDraft = settings.italyStationsUrl.orEmpty(),
                        mapStyleDraft = settings.mapStyleUrl.orEmpty(),
                        favoriteStationDetails = details,
                    )
                }
                refreshSourceStatuses(settings)
            }
        }
    }

    private suspend fun refreshDownloadedDataInfo() {
        val mapsBytes = databaseBytes("maps.db")
        val servicesCount = runCatching { osmFacilities.cacheCount() }.getOrDefault(0)
        val servicesBytes = servicesCount * SERVICE_CACHE_BYTES_PER_ROW
        _state.update {
            it.copy(
                priceBytes = databaseBytes("gasolum.db"),
                searchIndexBytes = (mapsBytes - servicesBytes).coerceAtLeast(0L),
                servicesBytes = servicesBytes,
                routeSegmentBytes = routeSegments.installedBytes(),
            )
        }
    }

    private suspend fun vacuum(database: androidx.room.RoomDatabase) {
        withContext(Dispatchers.IO) {
            runCatching { database.openHelper.writableDatabase.execSQL("VACUUM") }
        }
    }

    private fun databaseBytes(name: String): Long {
        val base = application.getDatabasePath(name)
        return listOf(
            base,
            File("${base.path}-wal"),
            File("${base.path}-shm"),
        ).sumOf { file -> if (file.exists()) file.length() else 0L }
    }

    private suspend fun refreshSourceStatuses(settings: AppSettings) {
        val statuses = Country.entries
            .map { country ->
                val snapshot = runCatching { snapshots.get(country) }.getOrNull()
                SourceStatusUi(
                    country = country,
                    selected = country in settings.countries,
                    stationCount = snapshot?.stationCount ?: 0,
                    lastDownloadAt = snapshot
                        ?.takeIf { it.stationCount > 0 }
                        ?.fetchedAt
                        ?.toEpochMilliseconds(),
                    lastVerifiedAt = snapshot?.verifiedAt?.toEpochMilliseconds(),
                    lastAttemptAt = snapshot?.lastAttemptAt?.toEpochMilliseconds(),
                    lastAttemptResult = snapshot?.lastAttemptResult,
                    lastAttemptMessage = snapshot?.lastAttemptMessage,
                    origin = snapshot?.origin,
                )
            }
        val latest = statuses.filter { it.selected }.mapNotNull { it.lastVerifiedAt }.maxOrNull()
        _state.update { it.copy(lastPriceUpdateAt = latest, sourceStatuses = statuses) }
    }

    /** Called when the per-country status dialog is opened. */
    fun loadSourceStatuses() {
        viewModelScope.launch { refreshSourceStatuses(repository.current()) }
    }

    fun setDiscountsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(discountsEnabled = enabled) }
        }
    }

    fun saveDiscountRule(rule: DiscountRule) {
        viewModelScope.launch {
            repository.update { current ->
                val existing = current.discountRules
                val index = existing.indexOfFirst { it.id == rule.id }
                val updated = if (index >= 0) {
                    existing.toMutableList().also { it[index] = rule }
                } else {
                    existing + rule
                }
                current.copy(discountRules = updated)
            }
        }
    }

    fun setDiscountRuleEnabled(id: String, enabled: Boolean) {
        saveDiscountRuleUpdate { rule ->
            if (rule.id == id) rule.copy(enabled = enabled) else rule
        }
    }

    fun deleteDiscountRule(id: String) {
        viewModelScope.launch {
            repository.update { current ->
                current.copy(discountRules = current.discountRules.filterNot { it.id == id })
            }
        }
    }

    private fun saveDiscountRuleUpdate(transform: (DiscountRule) -> DiscountRule) {
        viewModelScope.launch {
            repository.update { current ->
                current.copy(discountRules = current.discountRules.map(transform))
            }
        }
    }

    fun updateMapStyleDraft(value: String) {
        _state.update { it.copy(mapStyleDraft = value, mapStyleError = false, saved = false) }
    }

    fun updateItalyStationsDraft(value: String) {
        _state.update { it.copy(italyStationsDraft = value, italyStationsError = false, saved = false) }
    }

    fun updateDraft(country: Country, value: String) {
        _state.update { it.copy(drafts = it.drafts + (country to value), errorCountry = null, saved = false) }
    }

    fun setInterval(minutes: Int) = save { it.copy(refreshIntervalMinutes = minutes) }

    fun toggleCountry(country: Country) = save { settings ->
        val current = settings.countries
        settings.copy(
            countries = when {
                country in current && current.size > 1 -> current - country
                country !in current -> current + country
                else -> current
            },
        )
    }

    fun setRadius(radiusKm: Int) = save { it.copy(radiusKm = radiusKm) }

    fun setTheme(mode: ThemeMode) = save { it.copy(themeMode = mode) }

    fun setMapTheme(theme: MapTheme) = save { it.copy(mapTheme = theme) }

    fun setDynamicColor(enabled: Boolean) = save { it.copy(useDynamicColor = enabled) }

    fun setRouteRadius(km: Int) = save { it.copy(routeRadiusKm = km) }

    fun setRouteMaxDetour(minutes: Int) = save { it.copy(routeMaxDetourMinutes = minutes) }

    fun setRouteDetourCount(count: Int) = save { it.copy(routeDetourCount = count) }

    fun setShowLongRouteWarning(enabled: Boolean) = save { it.copy(showLongRouteWarning = enabled) }

    fun setRoutingPreferences(preferences: RoutingPreferences) =
        save { it.copy(routingPreferences = preferences) }

    fun setHideUnreachable(enabled: Boolean) = save { it.copy(hideUnreachableStations = enabled) }

    fun setHideOverLimit(enabled: Boolean) = save { it.copy(hideOverLimitStations = enabled) }

    fun setFuels(fuels: List<FuelType>): Boolean {
        if (fuels.isEmpty()) return false
        if (_state.value.settings.vehicles.any { it.fuel !in fuels }) return false
        save { it.copy(fuels = fuels) }
        return true
    }

    fun saveVehicle(vehicle: VehicleProfile, makeActive: Boolean) {
        save { current ->
            val existing = current.vehicles.any { it.id == vehicle.id }
            val next = if (existing) {
                current.vehicles.map { if (it.id == vehicle.id) vehicle else it }
            } else {
                current.vehicles + vehicle
            }
            val updated = current.copy(vehicles = next).withFuelAvailable(vehicle.fuel)
            when {
                makeActive -> updated.withActiveVehicle(vehicle.id)
                updated.activeVehicle?.id == vehicle.id -> updated.withPrimaryFuel(vehicle.fuel)
                updated.activeVehicle == null -> updated.withActiveVehicle(vehicle.id)
                else -> updated
            }
        }
    }

    fun setActiveVehicle(id: String) {
        save { current ->
            if (current.vehicles.any { it.id == id }) current.withActiveVehicle(id) else current
        }
    }

    fun deleteVehicle(id: String) {
        save { current ->
            val remaining = current.vehicles.filterNot { it.id == id }
            val next = current.copy(vehicles = remaining)
            when {
                remaining.isEmpty() -> next.copy(activeVehicleId = null)
                current.activeVehicle?.id == id -> next.withActiveVehicle(remaining.first().id)
                else -> next
            }
        }
    }

    fun setLanguage(tag: String?) {
        save { it.copy(languageTag = tag) }
        AppCompatDelegate.setApplicationLocales(
            if (tag == null) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            },
        )
    }

    fun setWifiOnly(enabled: Boolean) = save { it.copy(wifiOnlyUpdates = enabled) }

    fun setOnlineSearch(enabled: Boolean) = save { it.copy(onlineSearch = enabled) }

    fun setSearchOnlySelectedCountries(enabled: Boolean) =
        save { it.copy(searchOnlySelectedCountries = enabled) }

    fun setOsmFacilities(enabled: Boolean) = save { it.copy(osmFacilitiesEnabled = enabled) }

    fun setPriceRankingAllCountries(enabled: Boolean) =
        save { it.copy(priceRankingAllCountries = enabled) }

    fun setShowMapPrices(enabled: Boolean) = save { it.copy(showMapPrices = enabled) }

    fun setMapPriceFilter(fraction: Float) =
        save { it.copy(mapPriceFilterFraction = fraction.coerceIn(0f, 1f)) }

    fun setRoutePriceFilter(fraction: Float) =
        save { it.copy(routePriceFilterFraction = fraction.coerceIn(0f, 1f)) }

    fun setShowBrandLogos(enabled: Boolean) = save { it.copy(showBrandLogos = enabled) }

    fun suggestedBackupName(): String = backupManager.suggestedName()

    fun createBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            _state.update { it.copy(backupBusy = true, backupMessage = null) }
            val result = backupManager.export(uri)
            _state.update {
                it.copy(
                    backupBusy = false,
                    backupMessage = if (result.isSuccess) "EXPORTED" else "ERROR",
                )
            }
        }
    }

    fun restoreBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            _state.update { it.copy(backupBusy = true, backupMessage = null) }
            val result = backupManager.restore(uri)
            val restored = result.getOrNull()
            if (restored != null) {
                AppCompatDelegate.setApplicationLocales(
                    if (restored.languageTag == null) {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(restored.languageTag)
                    },
                )
            }
            _state.update {
                it.copy(
                    backupBusy = false,
                    backupMessage = if (result.isSuccess) "RESTORED" else "ERROR",
                )
            }
        }
    }

    fun setAutoBackup(enabled: Boolean) = save { it.copy(autoBackupEnabled = enabled) }

    fun setAutoBackupInterval(days: Int) = save { it.copy(autoBackupIntervalDays = days) }

    fun setAutoBackupFolder(uri: android.net.Uri) {
        viewModelScope.launch {
            _state.update { it.copy(backupBusy = true, backupMessage = null) }
            val result = backupManager.setFolder(uri)
            _state.update {
                it.copy(
                    backupBusy = false,
                    backupMessage = if (result.isSuccess) "FOLDER" else "ERROR",
                )
            }
        }
    }

    fun setOpenFilter(filter: OpenFilter) = save { it.copy(openFilter = filter) }

    fun setFavoritesOnly(enabled: Boolean) = save {
        it.copy(favoritesOnly = enabled && it.favoriteStations.isNotEmpty())
    }

    fun saveUrls(): Boolean {
        val state = _state.value
        val normalized = mutableMapOf<Country, String?>()
        for (country in Country.entries) {
            val raw = state.drafts[country].orEmpty()
            val value = try {
                PriceEndpoints.normalizeOverride(raw)
            } catch (_: IllegalArgumentException) {
                _state.update { it.copy(errorCountry = country) }
                return false
            }
            normalized[country] = value
        }
        val mapStyle = try {
            PriceEndpoints.normalizeOverride(state.mapStyleDraft)
        } catch (_: IllegalArgumentException) {
            _state.update { it.copy(mapStyleError = true) }
            return false
        }
        val italyStations = try {
            PriceEndpoints.normalizeOverride(state.italyStationsDraft)
        } catch (_: IllegalArgumentException) {
            _state.update { it.copy(italyStationsError = true) }
            return false
        }
        save(markSaved = true) { settings ->
            normalized.entries.fold(settings) { acc, (country, url) -> acc.withUrl(country, url) }
                .withStationsUrl(Country.IT, italyStations)
                .copy(mapStyleUrl = mapStyle)
        }
        return true
    }

    fun resetUrls() {
        _state.update {
            it.copy(
                drafts = Country.entries.associateWith { "" },
                italyStationsDraft = "",
                mapStyleDraft = "",
                errorCountry = null,
                mapStyleError = false,
                italyStationsError = false,
            )
        }
        save { settings ->
            Country.entries.fold(settings) { acc, country -> acc.withUrl(country, null) }
                .withStationsUrl(Country.IT, null)
                .copy(mapStyleUrl = null)
        }
    }

    fun updateNow() {
        if (_state.value.updating) return
        _state.update { it.copy(updating = true, updateMessage = null) }
        viewModelScope.launch {
            val settings = repository.current()
            var total = 0
            var updated = false
            var failed = false
            val countries = settings.countries.toList()
            val regionsByCountry = countries.associateWith { country ->
                if (country == Country.ES) stations.regionsFor(country).take(4) else emptyList()
            }
            val reports = priceRefresher.refreshAll(
                countries = countries,
                regions = { country -> regionsByCountry[country].orEmpty() },
                concurrency = 2,
            )
            for (result in reports.values) {
                when (result) {
                    is RefreshReport.Updated -> {
                        updated = true
                        total += result.stations
                    }
                    RefreshReport.NotModified -> Unit
                    is RefreshReport.Failed -> failed = true
                }
            }
            val message = when {
                updated -> "UPDATED:$total"
                failed -> "FAILED"
                else -> "CURRENT"
            }
            _state.update { it.copy(updating = false, updateMessage = message) }
            refreshSourceStatuses(settings)
        }
    }

    fun clearData() {
        viewModelScope.launch {
            stations.deleteAll()
            snapshots.clear()
            priceHistory.clear()
            routeCache.clear()
            vacuum(stationsDatabase)
            _state.update {
                it.copy(updateMessage = null, lastPriceUpdateAt = null, sourceStatuses = emptyList())
            }
            refreshDownloadedDataInfo()
        }
    }

    fun clearSearchIndex() {
        viewModelScope.launch {
            runCatching { geocoding.clear() }
            vacuum(mapsDatabase)
            refreshDownloadedDataInfo()
        }
    }

    fun clearOsmFacilities() {
        viewModelScope.launch {
            runCatching { osmFacilities.clearCache() }
            vacuum(mapsDatabase)
            refreshDownloadedDataInfo()
        }
    }

    fun clearRouteSegments() {
        viewModelScope.launch {
            routeSegments.clearInstalled()
            routeCache.clear()
            refreshDownloadedDataInfo()
        }
    }

    private companion object {
        const val SERVICE_CACHE_BYTES_PER_ROW = 256L
    }

    private fun save(markSaved: Boolean = false, transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            repository.update(transform)
            val current = repository.current()
            scheduler.schedule(current.refreshIntervalMinutes, current.wifiOnlyUpdates)
            _state.update { it.copy(saved = markSaved) }
        }
    }
}
