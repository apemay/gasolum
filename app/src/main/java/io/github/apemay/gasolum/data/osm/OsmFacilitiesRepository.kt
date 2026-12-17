/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.osm

import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.OsmStationFacilities
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.data.local.OsmFacilitiesDao
import io.github.apemay.gasolum.data.local.OsmStationFacilitiesEntity
import io.github.apemay.gasolum.data.network.ConnectivityChecker
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Reads the optional OpenStreetMap facility tags for one station through the
 * public Overpass API. It is deliberately on demand and cached in maps.db.
 */
class OsmFacilitiesRepository(
    private val dao: OsmFacilitiesDao,
    private val client: HttpClient,
    private val connectivity: ConnectivityChecker,
) {
    private val mutex = Mutex()

    suspend fun clearCache() = dao.clear()

    suspend fun cacheCount(): Int = dao.count()

    suspend fun facilitiesFor(station: Station): OsmStationFacilities? {
        val key = cacheKey(station)
        val now = System.currentTimeMillis()
        val cached = dao.get(key)
        if (cached != null && now - cached.fetchedAt < TTL_MS) return cached.toDomain()
        if (!connectivity.isOnline()) return cached?.toDomain()

        val fetched = mutex.withLock {
            val fresh = dao.get(key)
            if (fresh != null && System.currentTimeMillis() - fresh.fetchedAt < TTL_MS) {
                fresh.toDomain()
            } else {
                fetch(station, key)?.also { result ->
                    dao.save(result.toEntity())
                    dao.deleteOlderThan(System.currentTimeMillis() - TTL_MS)
                }
            }
        }
        return fetched ?: cached?.toDomain()
    }

    private suspend fun fetch(station: Station, key: String): OsmStationFacilities? = runCatching {
        val query = buildQuery(station.location)
        var root: JsonObject? = null
        for (url in OVERPASS_URLS) {
            val response = withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
                client.get(url) {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                    parameter("data", query)
                }
            } ?: continue
            if (!response.status.isSuccess()) continue
            val parsed = runCatching {
                Json.parseToJsonElement(response.bodyAsText()).jsonObject
            }.getOrNull() ?: continue
            if (parsed["remark"] != null || parsed["elements"] == null) continue
            root = parsed
            break
        }
        val elements = parseElements(root ?: return@runCatching null)
        val fuelStations = elements.filter {
            it.point != null && it.tags["amenity"] == "fuel"
        }
        val nearest = fuelStations.minByOrNull {
            GeoMath.distanceMetres(station.location, it.point!!)
        } ?: return@runCatching OsmStationFacilities(
            stationKey = key,
            matched = false,
            fetchedAt = System.currentTimeMillis(),
        )
        val distance = GeoMath.distanceMetres(station.location, nearest.point!!)
        if (distance > MAX_RADIUS_METRES) {
            return@runCatching OsmStationFacilities(
                stationKey = key,
                matched = false,
                fetchedAt = System.currentTimeMillis(),
            )
        }

        var toilets = false
        var shop = false
        var carWash = false
        var compressedAir = false
        var drinkingWater = false
        var motorhome = false

        for (element in elements) {
            val point = element.point ?: continue
            val isStation = element.id == nearest.id
            if (!isStation && GeoMath.distanceMetres(nearest.point!!, point) > MAX_RADIUS_METRES) {
                continue
            }
            val tags = element.tags
            if (tags.isYes("toilets") || tags["amenity"] == "toilets") toilets = true
            if (!tags["shop"].isNullOrBlank() && tags["shop"]?.lowercase() != "no") shop = true
            if (tags.isYes("car_wash") || tags["amenity"] == "car_wash") carWash = true
            if (tags.isYes("compressed_air") || tags["amenity"] == "compressed_air") compressedAir = true
            if (
                tags.isYes("drinking_water") ||
                tags.isYes("water_point") ||
                tags["amenity"] == "drinking_water" ||
                tags["amenity"] == "water_point"
            ) {
                drinkingWater = true
            }
            if (isStation && tags.isYes("motorhome")) motorhome = true
        }

        OsmStationFacilities(
            stationKey = key,
            matched = true,
            toilets = toilets,
            shop = shop,
            carWash = carWash,
            compressedAir = compressedAir,
            drinkingWater = drinkingWater,
            motorhome = motorhome,
            fetchedAt = System.currentTimeMillis(),
            osmId = nearest.id,
            distanceMetres = distance.toInt(),
        )
    }.getOrNull()

    private fun buildQuery(point: GeoPoint): String {
        val lat = String.format(Locale.US, "%.6f", point.latitude)
        val lon = String.format(Locale.US, "%.6f", point.longitude)
        return """
            [out:json][timeout:15];
            (
              nwr["amenity"="fuel"](around:$MAX_RADIUS_METRES,$lat,$lon);
              nwr["amenity"~"^(toilets|car_wash|compressed_air|drinking_water|water_point)$"](around:$MAX_RADIUS_METRES,$lat,$lon);
              nwr["shop"](around:$MAX_RADIUS_METRES,$lat,$lon);
              nwr["drinking_water"="yes"](around:$MAX_RADIUS_METRES,$lat,$lon);
              nwr["water_point"="yes"](around:$MAX_RADIUS_METRES,$lat,$lon);
            );
            out tags center;
        """.trimIndent()
    }

    private fun parseElements(root: JsonObject): List<OsmElement> {
        val array = root["elements"]?.jsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element.jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val center = obj["center"]?.jsonObject
            val lat = obj["lat"]?.jsonPrimitive?.doubleOrNull
                ?: center?.get("lat")?.jsonPrimitive?.doubleOrNull
            val lon = obj["lon"]?.jsonPrimitive?.doubleOrNull
                ?: center?.get("lon")?.jsonPrimitive?.doubleOrNull
            val point = if (lat != null && lon != null) GeoPoint(lat, lon) else null
            val tags = obj["tags"]?.jsonObject
                ?.mapValues { it.value.jsonPrimitive.content }
                .orEmpty()
            OsmElement(id = "$type/$id", point = point, tags = tags)
        }
    }

    private fun cacheKey(station: Station): String =
        "$CACHE_KEY_VERSION:${station.id.country.isoCode}:${station.id.sourceId}"

    private fun Map<String, String>.isYes(key: String): Boolean =
        this[key]?.lowercase() in setOf("yes", "true", "1", "designated")

    private fun OsmStationFacilities.toEntity() = OsmStationFacilitiesEntity(
        stationKey = stationKey,
        matched = matched,
        toilets = toilets,
        shop = shop,
        carWash = carWash,
        compressedAir = compressedAir,
        drinkingWater = drinkingWater,
        motorhome = motorhome,
        fetchedAt = fetchedAt,
        osmId = osmId,
        distanceMetres = distanceMetres,
    )

    private fun OsmStationFacilitiesEntity.toDomain() = OsmStationFacilities(
        stationKey = stationKey,
        matched = matched,
        toilets = toilets,
        shop = shop,
        carWash = carWash,
        compressedAir = compressedAir,
        drinkingWater = drinkingWater,
        motorhome = motorhome,
        fetchedAt = fetchedAt,
        osmId = osmId,
        distanceMetres = distanceMetres,
    )

    private data class OsmElement(
        val id: String,
        val point: GeoPoint?,
        val tags: Map<String, String>,
    )

    private companion object {
        val OVERPASS_URLS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.atownsend.org.uk/api/interpreter",
            "https://overpass.maprva.org/api/interpreter",
        )
        const val CACHE_KEY_VERSION = "v2"
        const val USER_AGENT = "Gasolum/0.2 (+https://github.com/apemay/gasolum)"
        const val MAX_RADIUS_METRES = 50
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val TTL_MS = 30L * 24L * 60L * 60L * 1000L
    }
}
