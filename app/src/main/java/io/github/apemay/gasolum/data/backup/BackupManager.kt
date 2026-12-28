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
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import io.github.apemay.gasolum.data.navigation.NavigationStateRepository
import io.github.apemay.gasolum.core.domain.GeoPoint
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import androidx.core.net.toUri

@Serializable
data class SettingsBackup(
    val app: String = "gasolum",
    val version: Int = 8,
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
    val searchOnlySelectedCountries: Boolean = true,
    val osmFacilitiesEnabled: Boolean = false,
    val priceRankingAllCountries: Boolean = false,
    val showMapPrices: Boolean = false,
    val mapPriceFilterFraction: Float = 1f,
    val routePriceFilterFraction: Float = 1f,
    val showBrandLogos: Boolean = true,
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
    val routeDetourCount: Int = 25,
    val showLongRouteWarning: Boolean = true,
    val routingPreferences: RoutingPreferences? = null,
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

    suspend fun restore(
        uri: Uri,
        onboardingDoneOverride: Boolean? = null,
    ): Result<AppSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("No se pudo leer el archivo")
            val root = json.parseToJsonElement(raw).jsonObject
            val presentSettings = (root["settings"] as? JsonObject)?.keys.orEmpty()
            val presentNavigation = (root["navigation"] as? JsonObject)?.keys.orEmpty()
            val backup = json.decodeFromString<SettingsBackup>(raw)
            require(backup.app == "gasolum") { "El archivo no es una copia de Gasolum" }
            val data = backup.settings
            val currentNavigation = navigation.load()
            settings.update { current ->
                val favoriteStations = if ("favoriteStations" in presentSettings) {
                    data.favoriteStations.toSet()
                } else {
                    current.favoriteStations
                }
                current.copy(
                    languageTag = presentSettings.backupValue("languageTag", data.languageTag, current.languageTag),
                    themeMode = if ("themeMode" in presentSettings) {
                        ThemeMode.entries.firstOrNull { it.name == data.themeMode } ?: current.themeMode
                    } else {
                        current.themeMode
                    },
                    mapTheme = if ("mapTheme" in presentSettings) {
                        MapTheme.entries.firstOrNull { it.name == data.mapTheme } ?: current.mapTheme
                    } else {
                        current.mapTheme
                    },
                    useDynamicColor = presentSettings.backupValue("useDynamicColor", data.useDynamicColor, current.useDynamicColor),
                    refreshIntervalMinutes = if ("refreshIntervalMinutes" in presentSettings) {
                        data.refreshIntervalMinutes
                            .takeIf { it in AppSettings.INTERVAL_OPTIONS }
                            ?: current.refreshIntervalMinutes
                    } else {
                        current.refreshIntervalMinutes
                    },
                    wifiOnlyUpdates = presentSettings.backupValue("wifiOnlyUpdates", data.wifiOnlyUpdates, current.wifiOnlyUpdates),
                    onlineSearch = presentSettings.backupValue("onlineSearch", data.onlineSearch, current.onlineSearch),
                    searchOnlySelectedCountries = presentSettings.backupValue(
                        "searchOnlySelectedCountries",
                        data.searchOnlySelectedCountries,
                        current.searchOnlySelectedCountries,
                    ),
                    osmFacilitiesEnabled = presentSettings.backupValue("osmFacilitiesEnabled", data.osmFacilitiesEnabled, current.osmFacilitiesEnabled),
                    priceRankingAllCountries = presentSettings.backupValue("priceRankingAllCountries", data.priceRankingAllCountries, current.priceRankingAllCountries),
                    showMapPrices = presentSettings.backupValue("showMapPrices", data.showMapPrices, current.showMapPrices),
                    mapPriceFilterFraction = if ("mapPriceFilterFraction" in presentSettings) {
                        data.mapPriceFilterFraction.coerceIn(0f, 1f)
                    } else {
                        current.mapPriceFilterFraction
                    },
                    routePriceFilterFraction = if ("routePriceFilterFraction" in presentSettings) {
                        data.routePriceFilterFraction.coerceIn(0f, 1f)
                    } else {
                        current.routePriceFilterFraction
                    },
                    showBrandLogos = presentSettings.backupValue("showBrandLogos", data.showBrandLogos, current.showBrandLogos),
                    showLongRouteWarning = presentSettings.backupValue(
                        "showLongRouteWarning",
                        data.showLongRouteWarning,
                        current.showLongRouteWarning,
                    ),
                    spainUrl = presentSettings.backupValue("spainUrl", data.spainUrl, current.spainUrl),
                    franceUrl = presentSettings.backupValue("franceUrl", data.franceUrl, current.franceUrl),
                    portugalUrl = presentSettings.backupValue("portugalUrl", data.portugalUrl, current.portugalUrl),
                    italyUrl = presentSettings.backupValue("italyUrl", data.italyUrl, current.italyUrl),
                    italyStationsUrl = presentSettings.backupValue("italyStationsUrl", data.italyStationsUrl, current.italyStationsUrl),
                    sloveniaUrl = presentSettings.backupValue("sloveniaUrl", data.sloveniaUrl, current.sloveniaUrl),
                    croatiaUrl = presentSettings.backupValue("croatiaUrl", data.croatiaUrl, current.croatiaUrl),
                    mapStyleUrl = presentSettings.backupValue("mapStyleUrl", data.mapStyleUrl, current.mapStyleUrl),
                    countries = if ("countries" in presentSettings) {
                        data.countries.mapNotNull { iso ->
                            Country.entries.firstOrNull { it.isoCode == iso }
                        }.takeIf { it.isNotEmpty() }?.toSet() ?: current.countries
                    } else {
                        current.countries
                    },
                    fuels = if ("fuels" in presentSettings) {
                        data.fuels.mapNotNull(FuelType::fromId)
                            .takeIf { it.isNotEmpty() } ?: current.fuels
                    } else {
                        current.fuels
                    },
                    radiusKm = if ("radiusKm" in presentSettings) {
                        data.radiusKm
                            .takeIf { it in AppSettings.RADIUS_OPTIONS } ?: current.radiusKm
                    } else {
                        current.radiusKm
                    },
                    favoriteStations = favoriteStations,
                    favoriteLocations = presentSettings.backupValue("favoriteLocations", data.favoriteLocations, current.favoriteLocations),
                    favoriteRoutes = presentSettings.backupValue("favoriteRoutes", data.favoriteRoutes, current.favoriteRoutes),
                    favoriteStationNames = presentSettings.backupValue("favoriteStationNames", data.favoriteStationNames, current.favoriteStationNames),
                    openFilter = if ("openFilter" in presentSettings) {
                        OpenFilter.entries.firstOrNull { it.name == data.openFilter } ?: OpenFilter.ALL
                    } else {
                        current.openFilter
                    },
                    favoritesOnly = if ("favoritesOnly" in presentSettings) {
                        data.favoritesOnly && favoriteStations.isNotEmpty()
                    } else {
                        current.favoritesOnly
                    },
                    routeRadiusKm = if ("routeRadiusKm" in presentSettings) {
                        data.routeRadiusKm.takeIf { it > 0 } ?: current.routeRadiusKm
                    } else {
                        current.routeRadiusKm
                    },
                    routeMaxDetourMinutes = presentSettings.backupValue("routeMaxDetourMinutes", data.routeMaxDetourMinutes.coerceAtLeast(0), current.routeMaxDetourMinutes),
                    routeDetourCount = if ("routeDetourCount" in presentSettings) {
                        data.routeDetourCount
                            .takeIf { it in AppSettings.ROUTE_DETOUR_COUNT_OPTIONS }
                            ?: current.routeDetourCount
                    } else {
                        current.routeDetourCount
                    },
                    routingPreferences = if ("routingPreferences" in presentSettings) {
                        data.routingPreferences ?: current.routingPreferences
                    } else {
                        current.routingPreferences
                    },
                    hideUnreachableStations = presentSettings.backupValue("hideUnreachableStations", data.hideUnreachableStations, current.hideUnreachableStations),
                    hideOverLimitStations = presentSettings.backupValue("hideOverLimitStations", data.hideOverLimitStations, current.hideOverLimitStations),
                    autoBackupEnabled = presentSettings.backupValue("autoBackupEnabled", data.autoBackupEnabled, current.autoBackupEnabled),
                    autoBackupIntervalDays = if ("autoBackupIntervalDays" in presentSettings) {
                        data.autoBackupIntervalDays
                            .takeIf { it in AppSettings.BACKUP_INTERVAL_OPTIONS }
                            ?: current.autoBackupIntervalDays
                    } else {
                        current.autoBackupIntervalDays
                    },
                    autoBackupFolderUri = if (backup.version >= 4 && "autoBackupFolderUri" in presentSettings) {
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
                    lastAutoBackupAt = if (backup.version >= 4 && "lastAutoBackupAt" in presentSettings) {
                        data.lastAutoBackupAt
                    } else {
                        current.lastAutoBackupAt
                    },
                    vehicles = if ("vehicles" in presentSettings && data.vehicles != null) {
                        data.vehicles.mapNotNull { it.toDomainOrNull() }
                    } else {
                        current.vehicles
                    },
                    activeVehicleId = presentSettings.backupValue("activeVehicleId", data.activeVehicleId, current.activeVehicleId),
                    onboardingDone = onboardingDoneOverride
                        ?: presentSettings.backupNullableValue(
                            "onboardingDone",
                            data.onboardingDone,
                            current.onboardingDone,
                        ),
                    appTourCompleted = presentSettings.backupNullableValue("appTourCompleted", data.appTourCompleted, current.appTourCompleted),
                    discountsEnabled = presentSettings.backupNullableValue("discountsEnabled", data.discountsEnabled, current.discountsEnabled),
                    discountRules = presentSettings.backupNullableValue("discountRules", data.discountRules, current.discountRules),
                ).let { restored ->
                    val active = restored.activeVehicle
                    if (active == null) restored else restored.withPrimaryFuel(active.fuel)
                        .copy(activeVehicleId = active.id)
                }
            }
            backup.navigation?.let { nav ->
                navigation.saveHome(
                    query = presentNavigation.backupValue("homeQuery", nav.homeQuery, currentNavigation.homeQuery),
                    center = presentNavigation.backupValue(
                        "homeCenter",
                        nav.homeCenter?.toGeoPoint(),
                        currentNavigation.homeCenter,
                    ),
                )
                navigation.saveRoute(
                    originQuery = presentNavigation.backupValue("originQuery", nav.originQuery, currentNavigation.originQuery),
                    origin = presentNavigation.backupValue(
                        "origin",
                        nav.origin?.toGeoPoint(),
                        currentNavigation.origin,
                    ),
                    destinationQuery = presentNavigation.backupValue(
                        "destinationQuery",
                        nav.destinationQuery,
                        currentNavigation.destinationQuery,
                    ),
                    destination = presentNavigation.backupValue(
                        "destination",
                        nav.destination?.toGeoPoint(),
                        currentNavigation.destination,
                    ),
                )
                if ("lastMode" in presentNavigation) {
                    val lastMode = nav.lastMode?.let { if (it == "EXPLORE") "NEARBY" else it }
                    lastMode?.let { navigation.saveLastMode(it) }
                }
                if ("homeAutoLocate" in presentNavigation && nav.homeAutoLocate != null) {
                    navigation.saveHomeAutoLocate(nav.homeAutoLocate)
                }
                val legacyExplore = nav.exploreView
                val nearby = if (nav.lastMode == "EXPLORE" && legacyExplore != null) {
                    legacyExplore
                } else {
                    nav.nearbyView ?: legacyExplore
                }
                val views = buildMap {
                    nearby?.let { put(MapViewMode.NEARBY, it.toViewport()) }
                    nav.routeView?.let { put(MapViewMode.ROUTE, it.toViewport()) }
                }
                if (views.isNotEmpty()) navigation.saveMapViews(views)
            }
            backup.refuelings?.let { rows ->
                refuels.replaceAll(rows.mapNotNull { it.toDomainOrNull() })
            }
            settings.current()
        }
    }

    private fun <T> Set<String>.backupValue(key: String, value: T, fallback: T): T =
        if (key in this) value else fallback

    private fun <T> Set<String>.backupNullableValue(key: String, value: T?, fallback: T): T =
        if (key in this && value != null) value else fallback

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
            val tree = folder.toUri()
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
        searchOnlySelectedCountries = searchOnlySelectedCountries,
        osmFacilitiesEnabled = osmFacilitiesEnabled,
        priceRankingAllCountries = priceRankingAllCountries,
        showMapPrices = showMapPrices,
        mapPriceFilterFraction = mapPriceFilterFraction,
        routePriceFilterFraction = routePriceFilterFraction,
        showBrandLogos = showBrandLogos,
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
        showLongRouteWarning = showLongRouteWarning,
        routingPreferences = routingPreferences,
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
