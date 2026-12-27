/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val PRICE_ARCHIVE_SCHEMA = 1

/** Manifest of the public, data-only price archive branch. */
@Serializable
data class PriceArchiveManifest(
    val schema: Int = PRICE_ARCHIVE_SCHEMA,
    val generatedAt: String,
    val countries: Map<String, PriceArchiveCountry>,
)

@Serializable
data class PriceArchiveCountry(
    val source: String,
    val licence: String,
    val latest: String,
    val latestSha256: String,
    val generatedAt: String,
    val sourceUpdatedAt: String? = null,
    /**
     * Date of the official data represented by this build. It is the source
     * data date (not the archive job time) so the app can show the real
     * fallback freshness.
     */
    val verifiedAt: String? = null,
    val stationCount: Int,
    /** Fuel id → path (relative to the archive root) of its rolling history file. */
    val history: Map<String, String> = emptyMap(),
)

/** Full current snapshot. Station metadata is included for the current-price fallback. */
@Serializable
data class PriceArchiveSnapshot(
    val schema: Int = PRICE_ARCHIVE_SCHEMA,
    val country: String,
    val generatedAt: String,
    val source: String,
    val licence: String,
    val stations: List<PriceArchiveStation>,
)

@Serializable
data class PriceArchiveStation(
    val id: String,
    val brand: String,
    val name: String? = null,
    val address: String,
    val city: String,
    val province: String? = null,
    val postalCode: String? = null,
    val regionId: String? = null,
    val latitude: Double,
    val longitude: Double,
    val is24h: Boolean = false,
    val openingHours: String? = null,
    /** Fuel id → price in thousandths of a euro. */
    val prices: Map<String, Int> = emptyMap(),
)

/** Rolling per-fuel history: station id → date (yyyy-MM-dd) → price in thousandths. */
@Serializable
data class PriceArchiveHistory(
    val schema: Int = PRICE_ARCHIVE_SCHEMA,
    val country: String,
    val fuel: String,
    val generatedAt: String,
    val days: List<String>,
    val stations: Map<String, Map<String, Int>>,
)

object PriceArchiveCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = false
    }

    fun encodeManifest(value: PriceArchiveManifest): String = json.encodeToString(value)
    fun decodeManifest(text: String): PriceArchiveManifest = json.decodeFromString(text)

    fun encodeSnapshot(value: PriceArchiveSnapshot): String = json.encodeToString(value)
    fun decodeSnapshot(text: String): PriceArchiveSnapshot = json.decodeFromString(text)

    fun encodeHistory(value: PriceArchiveHistory): String = json.encodeToString(value)
    fun decodeHistory(text: String): PriceArchiveHistory = json.decodeFromString(text)

    fun toStations(snapshot: PriceArchiveSnapshot): List<Station> {
        val country = Country.entries.firstOrNull { it.isoCode == snapshot.country } ?: return emptyList()
        return snapshot.stations.mapNotNull { row ->
            val id = row.id.trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val prices = row.prices.mapNotNull { (fuelId, millesimal) ->
                val fuel = FuelType.fromId(fuelId) ?: return@mapNotNull null
                if (millesimal <= 0) return@mapNotNull null
                FuelPrice(
                    fuel = fuel,
                    price = PriceMillesimal(millesimal),
                    unit = fuel.defaultPriceUnit,
                )
            }
            Station(
                id = StationId(country, id),
                brand = row.brand,
                name = row.name,
                address = row.address,
                city = row.city,
                province = row.province,
                postalCode = row.postalCode,
                regionId = row.regionId,
                location = GeoPoint(row.latitude, row.longitude),
                is24h = row.is24h,
                openingHours = row.openingHours,
                prices = prices,
            )
        }
    }
}
