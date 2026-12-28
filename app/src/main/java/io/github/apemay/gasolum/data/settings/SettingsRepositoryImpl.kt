/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.apemay.gasolum.core.domain.AppSettings
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DiscountRule
import io.github.apemay.gasolum.core.domain.FavoriteLocation
import io.github.apemay.gasolum.core.domain.FavoriteRoute
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.MapTheme
import io.github.apemay.gasolum.core.domain.OpenFilter
import io.github.apemay.gasolum.core.domain.ThemeMode
import io.github.apemay.gasolum.core.domain.VehicleProfile
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.routing.RoutingPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepositoryImpl(private val context: Context) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { it.toSettings() }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { preferences ->
            val updated = transform(preferences.toSettings())
            preferences[INTERVAL] = updated.refreshIntervalMinutes
            preferences[WIFI_ONLY] = updated.wifiOnlyUpdates
            preferences[SPAIN_URL] = updated.spainUrl.orEmpty()
            preferences[FRANCE_URL] = updated.franceUrl.orEmpty()
            preferences[PORTUGAL_URL] = updated.portugalUrl.orEmpty()
            preferences[ITALY_URL] = updated.italyUrl.orEmpty()
            preferences[ITALY_STATIONS_URL] = updated.italyStationsUrl.orEmpty()
            preferences[SLOVENIA_URL] = updated.sloveniaUrl.orEmpty()
            preferences[CROATIA_URL] = updated.croatiaUrl.orEmpty()
            preferences[MAP_STYLE] = updated.mapStyleUrl.orEmpty()
            preferences[COUNTRIES] = updated.countries.map { it.isoCode }.toSet()
            preferences[FAVORITES] = updated.favoriteStations
            preferences[FAVORITE_LOCATIONS] = Json.encodeToString(updated.favoriteLocations)
            preferences[FAVORITE_ROUTES] = Json.encodeToString(updated.favoriteRoutes)
            preferences[FAVORITE_STATION_NAMES] = Json.encodeToString(updated.favoriteStationNames)
            preferences[OPEN_ONLY] = updated.openFilter == OpenFilter.OPEN
            preferences[OPEN_FILTER] = updated.openFilter.name
            preferences[FAVORITES_ONLY] = updated.favoritesOnly
            preferences[AUTO_BACKUP] = updated.autoBackupEnabled
            preferences[AUTO_BACKUP_INTERVAL] = updated.autoBackupIntervalDays
            preferences[AUTO_BACKUP_FOLDER] = updated.autoBackupFolderUri.orEmpty()
            preferences[LAST_AUTO_BACKUP] = updated.lastAutoBackupAt ?: 0L
            preferences[COUNTRY] = updated.countries.firstOrNull()?.isoCode ?: Country.ES.isoCode
            preferences[FUELS] = updated.fuels.joinToString(",") { it.id }
            preferences[RADIUS] = updated.radiusKm
            preferences[THEME] = updated.themeMode.name
            preferences[LANGUAGE] = updated.languageTag.orEmpty()
            preferences[ONLINE_SEARCH] = updated.onlineSearch
            preferences[SEARCH_ONLY_COUNTRIES] = updated.searchOnlySelectedCountries
            preferences[ONBOARDING] = updated.onboardingDone
            preferences[APP_TOUR_COMPLETED] = updated.appTourCompleted
            preferences[MAP_THEME] = updated.mapTheme.name
            preferences[DYNAMIC_COLOR] = updated.useDynamicColor
            preferences[ROUTE_RADIUS] = updated.routeRadiusKm
            preferences[ROUTE_DETOUR] = updated.routeMaxDetourMinutes
            preferences[ROUTE_DETOUR_COUNT] = updated.routeDetourCount
            preferences[SHOW_LONG_ROUTE_WARNING] = updated.showLongRouteWarning
            preferences[ROUTE_PREFERENCES] = Json.encodeToString(updated.routingPreferences)
            preferences[HIDE_UNREACHABLE] = updated.hideUnreachableStations
            preferences[HIDE_OVER_LIMIT] = updated.hideOverLimitStations
            preferences[OSM_FACILITIES] = updated.osmFacilitiesEnabled
            preferences[PRICE_RANKING_ALL_COUNTRIES] = updated.priceRankingAllCountries
            preferences[SHOW_MAP_PRICES] = updated.showMapPrices
            preferences[MAP_PRICE_FILTER] = updated.mapPriceFilterFraction
            preferences[ROUTE_PRICE_FILTER] = updated.routePriceFilterFraction
            preferences[SHOW_BRAND_LOGOS] = updated.showBrandLogos
            preferences[VEHICLES] = Json.encodeToString(updated.vehicles)
            preferences[ACTIVE_VEHICLE_ID] = updated.activeVehicleId.orEmpty()
            preferences[DISCOUNTS_ENABLED] = updated.discountsEnabled
            preferences[DISCOUNT_RULES] = Json.encodeToString(updated.discountRules)
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val vehicles = this[VEHICLES]?.let { raw ->
            runCatching { Json.decodeFromString<List<VehicleProfile>>(raw) }.getOrNull()
        } ?: emptyList()
        val discountRules = this[DISCOUNT_RULES]?.let { raw ->
            runCatching { Json.decodeFromString<List<DiscountRule>>(raw) }.getOrNull()
        } ?: emptyList()
        val storedActiveId = this[ACTIVE_VEHICLE_ID]?.takeIf { it.isNotBlank() }
        return AppSettings(
        refreshIntervalMinutes = this[INTERVAL] ?: AppSettings.DEFAULT_INTERVAL_MINUTES,
        wifiOnlyUpdates = this[WIFI_ONLY] ?: false,
        spainUrl = this[SPAIN_URL]?.takeIf { it.isNotBlank() },
        franceUrl = this[FRANCE_URL]?.takeIf { it.isNotBlank() },
        portugalUrl = this[PORTUGAL_URL]?.takeIf { it.isNotBlank() },
        italyUrl = this[ITALY_URL]?.takeIf { it.isNotBlank() },
        italyStationsUrl = this[ITALY_STATIONS_URL]?.takeIf { it.isNotBlank() },
        sloveniaUrl = this[SLOVENIA_URL]?.takeIf { it.isNotBlank() },
        croatiaUrl = this[CROATIA_URL]?.takeIf { it.isNotBlank() },
        mapStyleUrl = this[MAP_STYLE]?.takeIf { it.isNotBlank() },
        countries = (this[COUNTRIES]?.mapNotNull { iso ->
            Country.entries.firstOrNull { it.isoCode == iso }
        }?.takeIf { it.isNotEmpty() }
            ?: listOfNotNull(Country.entries.firstOrNull { it.isoCode == this[COUNTRY] })
            .takeIf { it.isNotEmpty() }
            ?: emptyList()).toSet(),
        favoriteStations = this[FAVORITES] ?: emptySet(),
        favoriteLocations = this[FAVORITE_LOCATIONS]?.let { raw ->
            runCatching { Json.decodeFromString<List<FavoriteLocation>>(raw) }.getOrNull()
        } ?: emptyList(),
        favoriteRoutes = this[FAVORITE_ROUTES]?.let { raw ->
            runCatching { Json.decodeFromString<List<FavoriteRoute>>(raw) }.getOrNull()
        } ?: emptyList(),
        favoriteStationNames = this[FAVORITE_STATION_NAMES]?.let { raw ->
            runCatching { Json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
        } ?: emptyMap(),
        openFilter = when (this[OPEN_FILTER]) {
            "OPEN" -> OpenFilter.OPEN
            "CLOSED" -> OpenFilter.CLOSED
            "ALL" -> OpenFilter.ALL
            else -> if (this[OPEN_ONLY] == true) OpenFilter.OPEN else OpenFilter.ALL
        },
        favoritesOnly = this[FAVORITES_ONLY] ?: false,
        autoBackupEnabled = this[AUTO_BACKUP] ?: false,
        autoBackupIntervalDays = this[AUTO_BACKUP_INTERVAL] ?: 7,
        autoBackupFolderUri = this[AUTO_BACKUP_FOLDER]?.takeIf { it.isNotBlank() },
        lastAutoBackupAt = this[LAST_AUTO_BACKUP]?.takeIf { it > 0 }, 
        fuels = this[FUELS]
            ?.split(",")
            ?.mapNotNull(FuelType::fromId)
            ?.takeIf { it.isNotEmpty() }
            ?: emptyList(),
        radiusKm = this[RADIUS]?.takeIf { it in AppSettings.RADIUS_OPTIONS }
            ?: AppSettings.DEFAULT_RADIUS_KM,
        themeMode = ThemeMode.entries.firstOrNull { it.name == this[THEME] } ?: ThemeMode.SYSTEM,
        languageTag = this[LANGUAGE]?.takeIf { it.isNotBlank() },
        onlineSearch = this[ONLINE_SEARCH] ?: true,
        searchOnlySelectedCountries = this[SEARCH_ONLY_COUNTRIES] ?: true,
        osmFacilitiesEnabled = this[OSM_FACILITIES] ?: false,
        priceRankingAllCountries = this[PRICE_RANKING_ALL_COUNTRIES] ?: false,
        showMapPrices = this[SHOW_MAP_PRICES] ?: false,
        mapPriceFilterFraction = (this[MAP_PRICE_FILTER] ?: 1f).coerceIn(0f, 1f),
        routePriceFilterFraction = (this[ROUTE_PRICE_FILTER] ?: 1f).coerceIn(0f, 1f),
        showBrandLogos = this[SHOW_BRAND_LOGOS] ?: true,
        onboardingDone = this[ONBOARDING] ?: false,
        appTourCompleted = this[APP_TOUR_COMPLETED] ?: false,
        useDynamicColor = this[DYNAMIC_COLOR] ?: false,
        routeRadiusKm = this[ROUTE_RADIUS] ?: 5,
        routeMaxDetourMinutes = this[ROUTE_DETOUR] ?: 5,
        routeDetourCount = this[ROUTE_DETOUR_COUNT]
            ?.takeIf { it in AppSettings.ROUTE_DETOUR_COUNT_OPTIONS }
            ?: 25,
        showLongRouteWarning = this[SHOW_LONG_ROUTE_WARNING] ?: true,
        routingPreferences = this[ROUTE_PREFERENCES]?.let { raw ->
            runCatching { Json.decodeFromString<RoutingPreferences>(raw) }.getOrNull()
        } ?: RoutingPreferences(),
        hideUnreachableStations = this[HIDE_UNREACHABLE] ?: true,
        hideOverLimitStations = this[HIDE_OVER_LIMIT] ?: false,
        mapTheme = when (this[MAP_THEME]) {
            "LIGHT" -> MapTheme.DAY
            "DARK" -> MapTheme.NIGHT
            else -> MapTheme.entries.firstOrNull { it.name == this[MAP_THEME] } ?: MapTheme.AUTO
        },
        vehicles = vehicles,
        activeVehicleId = storedActiveId?.takeIf { id -> vehicles.any { it.id == id } }
            ?: vehicles.firstOrNull()?.id,
        discountsEnabled = this[DISCOUNTS_ENABLED] ?: false,
        discountRules = discountRules,
    )
    }

    private companion object {
        val INTERVAL = intPreferencesKey("refresh_interval_minutes")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_updates")
        val SPAIN_URL = stringPreferencesKey("url_spain")
        val FRANCE_URL = stringPreferencesKey("url_france")
        val PORTUGAL_URL = stringPreferencesKey("url_portugal")
        val ITALY_URL = stringPreferencesKey("url_italy")
        val ITALY_STATIONS_URL = stringPreferencesKey("url_italy_stations")
        val SLOVENIA_URL = stringPreferencesKey("url_slovenia")
        val CROATIA_URL = stringPreferencesKey("url_croatia")
        val MAP_STYLE = stringPreferencesKey("map_style_url")
        val COUNTRIES = stringSetPreferencesKey("countries")
        val FAVORITES = stringSetPreferencesKey("favorite_stations")
        val FAVORITE_LOCATIONS = stringPreferencesKey("favorite_locations")
        val FAVORITE_ROUTES = stringPreferencesKey("favorite_routes")
        val FAVORITE_STATION_NAMES = stringPreferencesKey("favorite_station_names")
        val OPEN_ONLY = booleanPreferencesKey("open_only")
        val OPEN_FILTER = stringPreferencesKey("open_filter")
        val FAVORITES_ONLY = booleanPreferencesKey("favorites_only")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val AUTO_BACKUP_INTERVAL = intPreferencesKey("auto_backup_interval_days")
        val AUTO_BACKUP_FOLDER = stringPreferencesKey("auto_backup_folder")
        val LAST_AUTO_BACKUP = longPreferencesKey("last_auto_backup_at")
        val COUNTRY = stringPreferencesKey("country")
        val FUELS = stringPreferencesKey("fuels")
        val RADIUS = intPreferencesKey("radius_km")
        val THEME = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language_tag")
        val ONLINE_SEARCH = booleanPreferencesKey("online_search")
        val SEARCH_ONLY_COUNTRIES = booleanPreferencesKey("search_only_selected_countries")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val APP_TOUR_COMPLETED = booleanPreferencesKey("app_tour_completed")
        val MAP_THEME = stringPreferencesKey("map_theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ROUTE_RADIUS = intPreferencesKey("route_radius_km")
        val ROUTE_DETOUR = intPreferencesKey("route_max_detour")
        val ROUTE_DETOUR_COUNT = intPreferencesKey("route_detour_count")
        val SHOW_LONG_ROUTE_WARNING = booleanPreferencesKey("show_long_route_warning")
        val ROUTE_PREFERENCES = stringPreferencesKey("routing_preferences")
        val HIDE_UNREACHABLE = booleanPreferencesKey("hide_unreachable_stations")
        val HIDE_OVER_LIMIT = booleanPreferencesKey("hide_over_limit_stations")
        val OSM_FACILITIES = booleanPreferencesKey("osm_facilities_enabled")
        val PRICE_RANKING_ALL_COUNTRIES = booleanPreferencesKey("price_ranking_all_countries")
        val SHOW_MAP_PRICES = booleanPreferencesKey("show_map_prices")
        val MAP_PRICE_FILTER = floatPreferencesKey("map_price_filter_fraction")
        val ROUTE_PRICE_FILTER = floatPreferencesKey("route_price_filter_fraction")
        val SHOW_BRAND_LOGOS = booleanPreferencesKey("show_brand_logos")
        val VEHICLES = stringPreferencesKey("vehicles")
        val ACTIVE_VEHICLE_ID = stringPreferencesKey("active_vehicle_id")
        val DISCOUNTS_ENABLED = booleanPreferencesKey("discounts_enabled")
        val DISCOUNT_RULES = stringPreferencesKey("discount_rules")
    }
}
