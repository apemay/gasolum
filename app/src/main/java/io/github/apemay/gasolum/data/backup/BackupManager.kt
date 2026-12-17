/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.ThemeMode
import io.github.apemay.gasolum.data.navigation.MapViewMode
import io.github.apemay.gasolum.data.navigation.MapViewport
import io.github.apemay.gasolum.data.refuel.RefuelRepository
import io.github.apemay.gasolum.core.domain.PriceUnit
import io.github.apemay.gasolum.core.domain.RefuelEntry
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.core.domain.GeoPoint
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SettingsBackup(
    val app: String = "gasolum",
    val version: Int = 6,
    val createdAt: String,
    val settings: SettingsBackupData,
    val navigation: NavigationBackupData? = null,
    val refuelings: List<BackupRefuel>? = null,
)

@Serializable
data class BackupVehicle(
    val id: String,
    val name: String,
    val fuelId: String,
    val consumptionPer100Km: Double? = null,
    val tankAmount: Double? = null,
    val usualFillAmount: Double? = null,
    val referencePriceMillesimal: Int? = null,
)

@Serializable
data class BackupRefuel(
    val id: Long = 0,
    val vehicleId: String? = null,
    val filledAt: Long,
    val stationKey: String,
    val stationName: String,
    val brand: String,
    val address: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val fuelId: String,
    val priceMillesimal: Int,
    val quantityMilli: Long,
    val unit: String,
    val totalCents: Long,
    val referencePriceMillesimal: Int? = null,
    val notes: String? = null,
)

@Serializable
data class BackupPoint(val latitude: Double, val longitude: Double)

@Serializable
data class BackupMapView(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double? = null,
)

@Serializable
data class NavigationBackupData(
    val lastMode: String? = null,
    val homeQuery: String = "",
    val homeCenter: BackupPoint? = null,
    val originQuery: String = "",
    val origin: BackupPoint? = null,
    val destinationQuery: String = "",
    val destination: BackupPoint? = null,
    val homeAutoLocate: Boolean? = null,
    val exploreView: BackupMapView? = null,
    val nearbyView: BackupMapView? = null,
    val routeView: BackupMapView? = null,
)

@Serializable
data class SettingsBackupData(
    val languageTag: String? = null,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val mapTheme: String = MapTheme.AUTO.name,
    val useDynamicColor: Boolean = false,
    val refreshIntervalMinutes: Int = AppSettings.DEFAULT_INTERVAL_MINUTES,
    val wifiOnlyUpdates: Boolean = false,
    val onlineSearch: Boolean = true,
    val osmFacilitiesEnabled: Boolean = false,
    val priceRankingAllCountries: Boolean = false,
    val spainUrl: String? = null,
    val franceUrl: String? = null,
    val portugalUrl: String? = null,
    val italyUrl: String? = null,
    val italyStationsUrl: String? = null,
    val sloveniaUrl: String? = null,
    val croatiaUrl: String? = null,
    val mapStyleUrl: String? = null,
    val countries: List<String> = emptyList(),
    val fuels: List<String> = emptyList(),
    val radiusKm: Int = AppSettings.DEFAULT_RADIUS_KM,
    val favoriteStations: List<String> = emptyList(),
    val favoriteLocations: List<FavoriteLocation> = emptyList(),
    val favoriteRoutes: List<FavoriteRoute> = emptyList(),
    val favoriteStationNames: Map<String, String> = emptyMap(),
    val openFilter: String = OpenFilter.ALL.name,
    val favoritesOnly: Boolean = false,
    val routeRadiusKm: Int = 5,
    val routeMaxDetourMinutes: Int = 5,
    val routeDetourCount: Int = 10,
    val hideUnreachableStations: Boolean = true,
    val hideOverLimitStations: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val autoBackupIntervalDays: Int = 7,
    val autoBackupFolderUri: String? = null,
    val lastAutoBackupAt: Long? = null,
    val vehicles: List<BackupVehicle>? = null,
    val activeVehicleId: String? = null,
    val onboardingDone: Boolean? = null,
    val appTourCompleted: Boolean? = null,
    val discountsEnabled: Boolean? = null,
    val discountRules: List<DiscountRule>? = null,
)

class BackupManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val navigation: NavigationStateRepository,
    private val refuels: RefuelRepository,
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val nameFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")

    fun suggestedName(now: ZonedDateTime = ZonedDateTime.now()): String =
        "gasolum-${nameFormat.format(now)}.json"

    suspend fun export(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val nav = navigation.load()
            val payload = json.encodeToString(
                SettingsBackup(
                    createdAt = java.time.Instant.now().toString(),
                    settings = settings.current().toBackupData(),
                    refuelings = refuels.all().map { it.toBackupRefuel() },
                    navigation = NavigationBackupData(
                        lastMode = nav.lastMode,
                        homeQuery = nav.homeQuery,
                        homeCenter = nav.homeCenter?.toBackupPoint(),
                        originQuery = nav.originQuery,
                        origin = nav.origin?.toBackupPoint(),
                        destinationQuery = nav.destinationQuery,
                        destination = nav.destination?.toBackupPoint(),
                        homeAutoLocate = nav.homeAutoLocate,
                        nearbyView = nav.mapViews[MapViewMode.NEARBY]?.toBackupView(),
                        routeView = nav.mapViews[MapViewMode.ROUTE]?.toBackupView(),
                    ),
                ),
            )
            context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                output.write(payload.toByteArray(Charsets.UTF_8))
            } ?: error("No se pudo abrir el destino")
        }
    }

    suspend fun restore(uri: Uri): Result<AppSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("No se pudo leer el archivo")
            val backup = json.decodeFromString<SettingsBackup>(raw)
            require(backup.app == "gasolum") { "El archivo no es una copia de Gasolum" }
            val data = backup.settings
            settings.update { current ->
                current.copy(
                    languageTag = data.languageTag,
                    themeMode = ThemeMode.entries.firstOrNull { it.name == data.themeMode } ?: current.themeMode,
                    mapTheme = MapTheme.entries.firstOrNull { it.name == data.mapTheme } ?: current.mapTheme,
                    useDynamicColor = data.useDynamicColor,
                    refreshIntervalMinutes = data.refreshIntervalMinutes
                        .takeIf { it in AppSettings.INTERVAL_OPTIONS } ?: current.refreshIntervalMinutes,
                    wifiOnlyUpdates = data.wifiOnlyUpdates,
                    onlineSearch = data.onlineSearch,
                    osmFacilitiesEnabled = data.osmFacilitiesEnabled,
                    priceRankingAllCountries = data.priceRankingAllCountries,
                    spainUrl = data.spainUrl,
                    franceUrl = data.franceUrl,
                    portugalUrl = data.portugalUrl,
                    italyUrl = data.italyUrl,
                    italyStationsUrl = data.italyStationsUrl,
                    sloveniaUrl = data.sloveniaUrl,
                    croatiaUrl = data.croatiaUrl,
                    mapStyleUrl = data.mapStyleUrl,
                    countries = data.countries.mapNotNull { iso ->
                        Country.entries.firstOrNull { it.isoCode == iso }
                    }.takeIf { it.isNotEmpty() }?.toSet() ?: current.countries,
                    fuels = data.fuels.mapNotNull(FuelType::fromId)
                        .takeIf { it.isNotEmpty() } ?: current.fuels,
                    radiusKm = data.radiusKm
                        .takeIf { it in AppSettings.RADIUS_OPTIONS } ?: current.radiusKm,
                    favoriteStations = data.favoriteStations.toSet(),
                    favoriteLocations = data.favoriteLocations,
                    favoriteRoutes = data.favoriteRoutes,
                    favoriteStationNames = data.favoriteStationNames,
                    openFilter = OpenFilter.entries.firstOrNull { it.name == data.openFilter }
                        ?: OpenFilter.ALL,
                    favoritesOnly = data.favoritesOnly && data.favoriteStations.isNotEmpty(),
                    routeRadiusKm = data.routeRadiusKm.takeIf { it > 0 } ?: current.routeRadiusKm,
                    routeMaxDetourMinutes = data.routeMaxDetourMinutes.coerceAtLeast(0),
                    routeDetourCount = data.routeDetourCount
                        .takeIf { it in AppSettings.ROUTE_DETOUR_COUNT_OPTIONS }
                        ?: current.routeDetourCount,
                    hideUnreachableStations = data.hideUnreachableStations,
                    hideOverLimitStations = data.hideOverLimitStations,
                    autoBackupEnabled = data.autoBackupEnabled,
                    autoBackupIntervalDays = data.autoBackupIntervalDays
                        .takeIf { it in AppSettings.BACKUP_INTERVAL_OPTIONS }
                        ?: current.autoBackupIntervalDays,
                    autoBackupFolderUri = if (backup.version >= 4) {
                        val saved = data.autoBackupFolderUri
                        if (saved == null) {
                            null
                        } else {
                            val permitted = context.contentResolver.persistedUriPermissions.any { permission ->
                                permission.uri.toString() == saved && permission.isWritePermission
                            }
                            if (permitted) saved else current.autoBackupFolderUri
                        }
                    } else {
                        current.autoBackupFolderUri
                    },
                    lastAutoBackupAt = if (backup.version >= 4) {
                        data.lastAutoBackupAt
                    } else {
                        current.lastAutoBackupAt
                    },
                    vehicles = data.vehicles?.let { vehicles ->
                        vehicles.mapNotNull { it.toDomainOrNull() }
                    } ?: current.vehicles,
                    activeVehicleId = if (data.vehicles != null) data.activeVehicleId else current.activeVehicleId,
                    onboardingDone = data.onboardingDone ?: current.onboardingDone,
                    appTourCompleted = data.appTourCompleted ?: current.appTourCompleted,
                    discountsEnabled = data.discountsEnabled ?: current.discountsEnabled,
                    discountRules = data.discountRules ?: current.discountRules,
                ).let { restored ->
                    val active = restored.activeVehicle
                    if (active == null) restored else restored.withPrimaryFuel(active.fuel)
                        .copy(activeVehicleId = active.id)
                }
            }
            backup.navigation?.let { nav ->
                navigation.saveHome(nav.homeQuery, nav.homeCenter?.toGeoPoint())
                navigation.saveRoute(
                    originQuery = nav.originQuery,
                    origin = nav.origin?.toGeoPoint(),
                    destinationQuery = nav.destinationQuery,
                    destination = nav.destination?.toGeoPoint(),
                )
                val lastMode = nav.lastMode?.let { if (it == "EXPLORE") "NEARBY" else it }
                lastMode?.let { navigation.saveLastMode(it) }
                val legacyExplore = nav.exploreView
                val nearby = if (nav.lastMode == "EXPLORE" && legacyExplore != null) {
                    legacyExplore
                } else {
                    nav.nearbyView ?: legacyExplore
                }
                navigation.saveMapViews(
                    buildMap {
                        nearby?.let { put(MapViewMode.NEARBY, it.toViewport()) }
                        nav.routeView?.let { put(MapViewMode.ROUTE, it.toViewport()) }
                    },
                )
            }
            backup.refuelings?.let { rows ->
                refuels.replaceAll(rows.mapNotNull { it.toDomainOrNull() })
            }
            settings.current()
        }
    }

    private fun GeoPoint.toBackupPoint() = BackupPoint(latitude, longitude)

    private fun BackupPoint.toGeoPoint() = GeoPoint(latitude, longitude)

    private fun MapViewport.toBackupView(): BackupMapView? = center?.let {
        BackupMapView(it.latitude, it.longitude, zoom)
    }

    private fun BackupMapView.toViewport() = MapViewport(GeoPoint(latitude, longitude), zoom)

    suspend fun setFolder(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            settings.update { it.copy(autoBackupFolderUri = uri.toString()) }
        }
    }

    suspend fun autoBackupIfNeeded(): Result<Unit>? = withContext(Dispatchers.IO) {
        val current = settings.current()
        if (!current.autoBackupEnabled) return@withContext null
        val folder = current.autoBackupFolderUri ?: return@withContext null
        val intervalMs = current.autoBackupIntervalDays.coerceAtLeast(1) * 24L * 60L * 60L * 1000L
        val now = System.currentTimeMillis()
        val last = current.lastAutoBackupAt ?: 0L
        if (now - last < intervalMs) return@withContext null
        runCatching {
            val tree = Uri.parse(folder)
            val dir = DocumentFile.fromTreeUri(context, tree) ?: error("Carpeta no disponible")
            val name = suggestedName()
            val file = dir.createFile("application/json", name) ?: error("No se pudo crear el archivo")
            export(file.uri).getOrThrow()
            settings.update { it.copy(lastAutoBackupAt = now) }
        }
    }

    private fun AppSettings.toBackupData() = SettingsBackupData(
        languageTag = languageTag,
        themeMode = themeMode.name,
        mapTheme = mapTheme.name,
        useDynamicColor = useDynamicColor,
        refreshIntervalMinutes = refreshIntervalMinutes,
        wifiOnlyUpdates = wifiOnlyUpdates,
        onlineSearch = onlineSearch,
        osmFacilitiesEnabled = osmFacilitiesEnabled,
        priceRankingAllCountries = priceRankingAllCountries,
        spainUrl = spainUrl,
        franceUrl = franceUrl,
        portugalUrl = portugalUrl,
        italyUrl = italyUrl,
        italyStationsUrl = italyStationsUrl,
        sloveniaUrl = sloveniaUrl,
        croatiaUrl = croatiaUrl,
        mapStyleUrl = mapStyleUrl,
        countries = countries.map { it.isoCode },
        fuels = fuels.map { it.id },
        radiusKm = radiusKm,
        favoriteStations = favoriteStations.toList(),
        favoriteLocations = favoriteLocations,
        favoriteRoutes = favoriteRoutes,
        favoriteStationNames = favoriteStationNames,
        openFilter = openFilter.name,
        favoritesOnly = favoritesOnly,
        routeRadiusKm = routeRadiusKm,
        routeMaxDetourMinutes = routeMaxDetourMinutes,
        routeDetourCount = routeDetourCount,
        hideUnreachableStations = hideUnreachableStations,
        hideOverLimitStations = hideOverLimitStations,
        autoBackupEnabled = autoBackupEnabled,
        autoBackupIntervalDays = autoBackupIntervalDays,
        autoBackupFolderUri = autoBackupFolderUri,
        lastAutoBackupAt = lastAutoBackupAt,
        vehicles = vehicles.map { it.toBackupVehicle() },
        activeVehicleId = activeVehicleId,
        onboardingDone = onboardingDone,
        appTourCompleted = appTourCompleted,
        discountsEnabled = discountsEnabled,
        discountRules = discountRules,
    )
}

private fun VehicleProfile.toBackupVehicle() = BackupVehicle(
    id = id,
    name = name,
    fuelId = fuel.id,
    consumptionPer100Km = consumptionPer100Km,
    tankAmount = tankAmount,
    usualFillAmount = usualFillAmount,
    referencePriceMillesimal = referencePriceMillesimal,
)

private fun BackupVehicle.toDomainOrNull(): VehicleProfile? {
    val fuel = FuelType.fromId(fuelId) ?: return null
    return VehicleProfile(
        id = id,
        name = name,
        fuel = fuel,
        consumptionPer100Km = consumptionPer100Km,
        tankAmount = tankAmount,
        usualFillAmount = usualFillAmount,
        referencePriceMillesimal = referencePriceMillesimal,
    )
}

private fun RefuelEntry.toBackupRefuel() = BackupRefuel(
    id = id,
    vehicleId = vehicleId,
    filledAt = filledAt,
    stationKey = stationKey,
    stationName = stationName,
    brand = brand,
    address = address,
    city = city,
    latitude = latitude,
    longitude = longitude,
    fuelId = fuel.id,
    priceMillesimal = priceMillesimal,
    quantityMilli = quantityMilli,
    unit = unit.name,
    totalCents = totalCents,
    referencePriceMillesimal = referencePriceMillesimal,
    notes = notes,
)

private fun BackupRefuel.toDomainOrNull(): RefuelEntry? {
    val fuel = FuelType.fromId(fuelId) ?: return null
    val priceUnit = runCatching { PriceUnit.valueOf(unit) }.getOrNull() ?: return null
    return RefuelEntry(
        id = id,
        vehicleId = vehicleId,
        filledAt = filledAt,
        stationKey = stationKey,
        stationName = stationName,
        brand = brand,
        address = address,
        city = city,
        latitude = latitude,
        longitude = longitude,
        fuel = fuel,
        priceMillesimal = priceMillesimal,
        quantityMilli = quantityMilli,
        unit = priceUnit,
        totalCents = totalCents,
        referencePriceMillesimal = referencePriceMillesimal,
        notes = notes,
    )
}
