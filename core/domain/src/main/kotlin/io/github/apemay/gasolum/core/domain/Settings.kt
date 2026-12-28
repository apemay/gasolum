// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.core.domain

import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import kotlinx.coroutines.flow.Flow

/** Light / dark / follow the system. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Appearance of the map tiles. */
enum class MapTheme {
    /** Day between [DAY_START_HOUR] and [NIGHT_START_HOUR), night otherwise. */
    AUTO,

    /** Follows the app/system theme. */
    SYSTEM,
    DAY,
    NIGHT,
}

/** Resolves the map style URL for the current appearance. */
object MapStyle {
    const val LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    const val DARK = "https://tiles.openfreemap.org/styles/dark"
    const val DAY_START_HOUR = 7
    const val NIGHT_START_HOUR = 20

    fun resolve(settings: AppSettings, systemDark: Boolean, hour: Int = java.time.LocalTime.now().hour): String {
        settings.mapStyleUrl?.takeIf { it.isNotBlank() }?.let { return it }
        val dark = when (settings.mapTheme) {
            MapTheme.DAY -> false
            MapTheme.NIGHT -> true
            MapTheme.AUTO -> hour < DAY_START_HOUR || hour >= NIGHT_START_HOUR
            MapTheme.SYSTEM -> when (settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }
        }
        return if (dark) DARK else LIGHT
    }
}

/** Quick filter for the opening state. */
enum class OpenFilter { ALL, OPEN, CLOSED }

/** App settings, persisted in DataStore. */
data class AppSettings(
    val refreshIntervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val wifiOnlyUpdates: Boolean = false,
    val spainUrl: String? = null,
    val franceUrl: String? = null,
    val portugalUrl: String? = null,
    val italyUrl: String? = null,
    val italyStationsUrl: String? = null,
    val sloveniaUrl: String? = null,
    val croatiaUrl: String? = null,
    val mapStyleUrl: String? = null,
    val countries: Set<Country> = emptySet(),
    /** Stable station keys (`ISO:sourceId`) marked as favourites. */
    val favoriteStations: Set<String> = emptySet(),
    val favoriteLocations: List<FavoriteLocation> = emptyList(),
    val favoriteRoutes: List<FavoriteRoute> = emptyList(),
    val favoriteStationNames: Map<String, String> = emptyMap(),
    val openFilter: OpenFilter = OpenFilter.ALL,
    val favoritesOnly: Boolean = false,
    /** Automatic settings backups. */
    val autoBackupEnabled: Boolean = false,
    val autoBackupIntervalDays: Int = 7,
    val autoBackupFolderUri: String? = null,
    val lastAutoBackupAt: Long? = null,
    val radiusKm: Int = DEFAULT_RADIUS_KM,
    val fuels: List<FuelType> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** BCP-47 tag, or `null` to follow the system language. */
    val languageTag: String? = null,
    /** Photon fallback for addresses outside the offline index. */
    val onlineSearch: Boolean = true,
    /**
     * Filters online and offline place results to the countries selected in
     * Settings. Defaults to true; users can disable it to search worldwide.
     */
    val searchOnlySelectedCountries: Boolean = true,
    /** Optional OpenStreetMap facility lookup through Overpass. */
    val osmFacilitiesEnabled: Boolean = false,
    /** False until the welcome flow has been completed. */
    val onboardingDone: Boolean = false,
    /** True once the first-run guided tour has been completed or skipped. */
    val appTourCompleted: Boolean = false,
    /** Material You colours when the system supports them. */
    val useDynamicColor: Boolean = false,
    /** Corridor around the route used to pre-filter stations, in km. */
    val routeRadiusKm: Int = 5,
    /** Maximum accepted detour in minutes; 0 means no limit. */
    val routeMaxDetourMinutes: Int = 5,
    /** Number of station detours calculated automatically while the route is shown. */
    val routeDetourCount: Int = 25,
    /** Show the local-calculation notice when a long route is launched. */
    val showLongRouteWarning: Boolean = true,
    /** Road types and tolls BRouter should avoid for routes and detours. */
    val routingPreferences: RoutingPreferences = RoutingPreferences(),
    /** Hide stations for which no road route exists (e.g. another island). */
    val hideUnreachableStations: Boolean = true,
    /** Hide stations whose detour exceeds the configured maximum. */
    val hideOverLimitStations: Boolean = false,
    /** Map tiles appearance; AUTO follows the app theme. */
    val mapTheme: MapTheme = MapTheme.AUTO,
    /** Use one price colour scale across all selected countries instead of one per country. */
    val priceRankingAllCountries: Boolean = false,
    /** Show the primary fuel final price above each station pin. Off by default. */
    val showMapPrices: Boolean = false,
    /** Fraction of the local price range kept on the home map. 1 means all. */
    val mapPriceFilterFraction: Float = 1f,
    /** Fraction of the local price range kept on the route map. 1 means all. */
    val routePriceFilterFraction: Float = 1f,
    /** Show curated brand logos on pins and station sheets. On by default. */
    val showBrandLogos: Boolean = true,
    /** User vehicles. The active one determines the global primary fuel. */
    val vehicles: List<VehicleProfile> = emptyList(),
    val activeVehicleId: String? = null,
    /** Local fuel discount rules and the global apply switch. */
    val discountsEnabled: Boolean = false,
    val discountRules: List<DiscountRule> = emptyList(),
) {
    val activeVehicle: VehicleProfile?
        get() = vehicles.firstOrNull { it.id == activeVehicleId } ?: vehicles.firstOrNull()

    /** Fuel used for routes, sorting, prices and savings. */
    val primaryFuel: FuelType
        get() = activeVehicle?.fuel ?: fuels.firstOrNull() ?: FuelType.DIESEL_A

    /** Makes [fuel] the global primary fuel, preserving fuels assigned to cars. */
    fun withPrimaryFuel(fuel: FuelType): AppSettings {
        val ordered = (listOf(fuel) + fuels.filterNot { it == fuel }).distinct()
        val protectedFuels = vehicles.map { it.fuel }.toSet() + fuel
        if (ordered.size <= MAX_FUELS) return copy(fuels = ordered)
        val protectedOrdered = ordered.filter { it in protectedFuels }
        val others = ordered.filterNot { it in protectedFuels }
        val target = maxOf(MAX_FUELS, protectedOrdered.size)
        return copy(fuels = (protectedOrdered + others).take(target))
    }

    /** Adds a fuel to the selected list without changing the global primary. */
    fun withFuelAvailable(fuel: FuelType): AppSettings {
        if (fuel in fuels) return this
        val ordered = fuels + fuel
        if (ordered.size <= MAX_FUELS) return copy(fuels = ordered)
        val protectedFuels = vehicles.map { it.fuel }.toSet() + fuel
        val kept = ordered.toMutableList()
        while (kept.size > MAX_FUELS) {
            val removable = kept.indexOfLast { it !in protectedFuels && it != fuels.firstOrNull() }
            if (removable <= 0) break
            kept.removeAt(removable)
        }
        return copy(fuels = kept)
    }

    /** Activates a vehicle and makes its fuel the global primary fuel. */
    fun withActiveVehicle(id: String?): AppSettings {
        val vehicle = vehicles.firstOrNull { it.id == id }
        return if (vehicle == null) {
            copy(activeVehicleId = id, vehicles = vehicles)
        } else {
            withPrimaryFuel(vehicle.fuel).copy(activeVehicleId = vehicle.id)
        }
    }

    fun urlFor(country: Country): String? = when (country) {
        Country.ES -> spainUrl
        Country.FR -> franceUrl
        Country.PT -> portugalUrl
        Country.IT -> italyUrl
        Country.SI -> sloveniaUrl
        Country.HR -> croatiaUrl
    }

    /** Extra source file used by countries whose registry and prices are separate. */
    fun stationsUrlFor(country: Country): String? = when (country) {
        Country.IT -> italyStationsUrl
        else -> null
    }

    fun withUrl(country: Country, url: String?): AppSettings = when (country) {
        Country.ES -> copy(spainUrl = url)
        Country.FR -> copy(franceUrl = url)
        Country.PT -> copy(portugalUrl = url)
        Country.IT -> copy(italyUrl = url)
        Country.SI -> copy(sloveniaUrl = url)
        Country.HR -> copy(croatiaUrl = url)
    }

    fun withStationsUrl(country: Country, url: String?): AppSettings = when (country) {
        Country.IT -> copy(italyStationsUrl = url)
        else -> this
    }

    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 30
        const val DEFAULT_RADIUS_KM = 25
        const val MAX_FUELS = 4
        val INTERVAL_OPTIONS = listOf(15, 30, 60, 120)
        val RADIUS_OPTIONS = listOf(5, 10, 25, 50, 100)
        const val ROUTE_DETOUR_COUNT_ALL = -1
        val ROUTE_DETOUR_COUNT_OPTIONS = listOf(0, 5, 10, 25, 50, ROUTE_DETOUR_COUNT_ALL)
        val BACKUP_INTERVAL_OPTIONS = listOf(1, 3, 7, 30)
        const val DEFAULT_MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
        val LANGUAGES = listOf("en", "es", "pt", "fr", "it", "sl", "hr")
    }
}

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun current(): AppSettings

    suspend fun update(transform: (AppSettings) -> AppSettings)
}
