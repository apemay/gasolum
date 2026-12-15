// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.navigation

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.apemay.gasolum.core.domain.GeoPoint
import kotlinx.coroutines.flow.first

private val Context.navigationDataStore: DataStore<Preferences> by preferencesDataStore(name = "navigation_state")

data class MapViewport(
    val center: GeoPoint? = null,
    val zoom: Double? = null,
)

enum class MapViewMode { EXPLORE, NEARBY, ROUTE }

data class NavigationState(
    val homeQuery: String = "",
    val homeCenter: GeoPoint? = null,
    val originQuery: String = "",
    val origin: GeoPoint? = null,
    val destinationQuery: String = "",
    val destination: GeoPoint? = null,
    val lastMode: String = "NEARBY",
    val mapViews: Map<MapViewMode, MapViewport> = emptyMap(),
)

/** Persists the last Location search and Route endpoints across app restarts. */
class NavigationStateRepository(private val context: Context) {

    suspend fun load(): NavigationState {
        val preferences = context.navigationDataStore.data.first()
        return NavigationState(
            homeQuery = preferences[HOME_QUERY].orEmpty(),
            homeCenter = point(preferences[HOME_LAT], preferences[HOME_LON]),
            originQuery = preferences[ORIGIN_QUERY].orEmpty(),
            origin = point(preferences[ORIGIN_LAT], preferences[ORIGIN_LON]),
            destinationQuery = preferences[DESTINATION_QUERY].orEmpty(),
            destination = point(preferences[DESTINATION_LAT], preferences[DESTINATION_LON]),
            lastMode = preferences[LAST_MODE] ?: "NEARBY",
            mapViews = mapOf(
                MapViewMode.EXPLORE to viewport(
                    preferences[EXPLORE_LAT], preferences[EXPLORE_LON], preferences[EXPLORE_ZOOM],
                ),
                MapViewMode.NEARBY to viewport(
                    preferences[NEARBY_LAT], preferences[NEARBY_LON], preferences[NEARBY_ZOOM],
                ),
                MapViewMode.ROUTE to viewport(
                    preferences[ROUTE_LAT], preferences[ROUTE_LON], preferences[ROUTE_ZOOM],
                ),
            ),
        )
    }

    suspend fun saveHome(query: String, center: GeoPoint?) {
        context.navigationDataStore.edit { preferences ->
            preferences[HOME_QUERY] = query
            preferences[HOME_LAT] = center?.latitude ?: NO_VALUE
            preferences[HOME_LON] = center?.longitude ?: NO_VALUE
        }
    }

    suspend fun saveLastMode(mode: String) {
        context.navigationDataStore.edit { preferences ->
            preferences[LAST_MODE] = mode
        }
    }

    suspend fun saveRoute(
        originQuery: String,
        origin: GeoPoint?,
        destinationQuery: String,
        destination: GeoPoint?,
    ) {
        context.navigationDataStore.edit { preferences ->
            preferences[ORIGIN_QUERY] = originQuery
            preferences[ORIGIN_LAT] = origin?.latitude ?: NO_VALUE
            preferences[ORIGIN_LON] = origin?.longitude ?: NO_VALUE
            preferences[DESTINATION_QUERY] = destinationQuery
            preferences[DESTINATION_LAT] = destination?.latitude ?: NO_VALUE
            preferences[DESTINATION_LON] = destination?.longitude ?: NO_VALUE
        }
    }

    suspend fun clearMapView(mode: String) {
        val key = runCatching { MapViewMode.valueOf(mode) }.getOrDefault(MapViewMode.NEARBY)
        context.navigationDataStore.edit { preferences ->
            when (key) {
                MapViewMode.EXPLORE -> {
                    preferences.remove(EXPLORE_LAT)
                    preferences.remove(EXPLORE_LON)
                    preferences.remove(EXPLORE_ZOOM)
                }
                MapViewMode.NEARBY -> {
                    preferences.remove(NEARBY_LAT)
                    preferences.remove(NEARBY_LON)
                    preferences.remove(NEARBY_ZOOM)
                }
                MapViewMode.ROUTE -> {
                    preferences.remove(ROUTE_LAT)
                    preferences.remove(ROUTE_LON)
                    preferences.remove(ROUTE_ZOOM)
                }
            }
        }
    }

    suspend fun saveMapView(mode: String, center: GeoPoint, zoom: Double) {
        context.navigationDataStore.edit { preferences ->
            val key = runCatching { MapViewMode.valueOf(mode) }.getOrDefault(MapViewMode.NEARBY)
            when (key) {
                MapViewMode.EXPLORE -> {
                    preferences[EXPLORE_LAT] = center.latitude
                    preferences[EXPLORE_LON] = center.longitude
                    preferences[EXPLORE_ZOOM] = zoom.toFloat()
                }
                MapViewMode.NEARBY -> {
                    preferences[NEARBY_LAT] = center.latitude
                    preferences[NEARBY_LON] = center.longitude
                    preferences[NEARBY_ZOOM] = zoom.toFloat()
                }
                MapViewMode.ROUTE -> {
                    preferences[ROUTE_LAT] = center.latitude
                    preferences[ROUTE_LON] = center.longitude
                    preferences[ROUTE_ZOOM] = zoom.toFloat()
                }
            }
        }
    }

    suspend fun saveMapViews(views: Map<MapViewMode, MapViewport>) {
        context.navigationDataStore.edit { preferences ->
            views[MapViewMode.EXPLORE]?.let { view ->
                view.center?.let {
                    preferences[EXPLORE_LAT] = it.latitude
                    preferences[EXPLORE_LON] = it.longitude
                }
                view.zoom?.let { preferences[EXPLORE_ZOOM] = it.toFloat() }
            }
            views[MapViewMode.NEARBY]?.let { view ->
                view.center?.let {
                    preferences[NEARBY_LAT] = it.latitude
                    preferences[NEARBY_LON] = it.longitude
                }
                view.zoom?.let { preferences[NEARBY_ZOOM] = it.toFloat() }
            }
            views[MapViewMode.ROUTE]?.let { view ->
                view.center?.let {
                    preferences[ROUTE_LAT] = it.latitude
                    preferences[ROUTE_LON] = it.longitude
                }
                view.zoom?.let { preferences[ROUTE_ZOOM] = it.toFloat() }
            }
        }
    }

    private fun viewport(lat: Double?, lon: Double?, zoom: Float?): MapViewport =
        MapViewport(point(lat, lon), zoom?.toDouble())

    private fun point(lat: Double?, lon: Double?): GeoPoint? =
        if (lat != null && lon != null && !lat.isNaN() && !lon.isNaN()) GeoPoint(lat, lon) else null

    private companion object {
        const val NO_VALUE = Double.NaN
        val HOME_QUERY = stringPreferencesKey("home_query")
        val HOME_LAT = doublePreferencesKey("home_lat")
        val HOME_LON = doublePreferencesKey("home_lon")
        val ORIGIN_QUERY = stringPreferencesKey("origin_query")
        val ORIGIN_LAT = doublePreferencesKey("origin_lat")
        val ORIGIN_LON = doublePreferencesKey("origin_lon")
        val DESTINATION_QUERY = stringPreferencesKey("destination_query")
        val DESTINATION_LAT = doublePreferencesKey("destination_lat")
        val DESTINATION_LON = doublePreferencesKey("destination_lon")
        val LAST_MODE = stringPreferencesKey("last_mode")
        val EXPLORE_LAT = doublePreferencesKey("explore_lat")
        val EXPLORE_LON = doublePreferencesKey("explore_lon")
        val EXPLORE_ZOOM = floatPreferencesKey("explore_zoom")
        val NEARBY_LAT = doublePreferencesKey("nearby_lat")
        val NEARBY_LON = doublePreferencesKey("nearby_lon")
        val NEARBY_ZOOM = floatPreferencesKey("nearby_zoom")
        val ROUTE_LAT = doublePreferencesKey("route_lat")
        val ROUTE_LON = doublePreferencesKey("route_lon")
        val ROUTE_ZOOM = floatPreferencesKey("route_zoom")
    }
}
