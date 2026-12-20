/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Instant

/** One page of the goriva.si search API. */
data class SloveniaPage(
    val stations: List<Station>,
    val next: String?,
    val count: Int,
)

object SloveniaPriceParser {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val brandPrefixes = listOf(
        "PETROL" to "Petrol",
        "SHELL" to "Shell",
        "MOL" to "MOL",
        "INA" to "INA",
        "OMV" to "OMV",
        "MAXEN" to "Maxen",
        "Q8" to "Q8",
    )

    private val fuelKeys = mapOf(
        "95" to FuelType.GASOLINE_95_E5,
        "dizel" to FuelType.DIESEL_A,
        "98" to FuelType.GASOLINE_98,
        "100" to FuelType.GASOLINE_100,
        "dizel-premium" to FuelType.DIESEL_PREMIUM,
        "avtoplin-lpg" to FuelType.LPG,
        "hvo" to FuelType.DIESEL_RENEWABLE,
        "cng" to FuelType.CNG,
        "lng" to FuelType.LNG,
    )

    fun parsePage(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): SloveniaPage {
        val response = json.decodeFromString<GorivaResponse>(payload.decodeToString())
        val total = response.results.size
        val stations = response.results.mapIndexedNotNull { index, station ->
            if ((index + 1) % 500 == 0 || index == total - 1) onProgress(index + 1, total)
            val lat = station.lat
            val lon = station.lng
            if (lat !in 45.4..46.9 || lon !in 13.3..16.7) return@mapIndexedNotNull null
            val prices = station.prices.mapNotNull { (key, value) ->
                val fuel = fuelKeys[key] ?: return@mapNotNull null
                val price = value?.takeIf { it > 0.0 } ?: return@mapNotNull null
                FuelPrice(
                    fuel = fuel,
                    price = PriceMillesimal((price * 1000).roundToInt()),
                    unit = fuel.defaultPriceUnit,
                    officialUpdatedAt = null,
                )
            }
            Station(
                id = StationId(Country.SI, station.pk.toString()),
                brand = brandFromName(station.name),
                name = station.name.takeIf { it.isNotBlank() },
                address = station.address,
                city = "",
                province = null,
                postalCode = station.zip_code?.takeIf { it.isNotBlank() },
                regionId = null,
                location = GeoPoint(lat, lon),
                is24h = station.open_hours?.contains("00:00-23:59") == true,
                openingHours = station.open_hours?.trim()?.takeIf { it.isNotEmpty() },
                prices = prices,
            )
        }
        return SloveniaPage(stations, response.next, response.count)
    }

    private fun brandFromName(name: String): String {
        val normalized = name.trim().uppercase(Locale.ROOT)
        return brandPrefixes.firstOrNull { (prefix, _) ->
            normalized == prefix || normalized.startsWith("$prefix ")
        }?.second.orEmpty()
    }

    @Serializable
    private data class GorivaResponse(
        val count: Int = 0,
        val next: String? = null,
        val results: List<GorivaStation> = emptyList(),
    )

    @Serializable
    private data class GorivaStation(
        val pk: Long,
        val name: String = "",
        val address: String = "",
        val lat: Double = 0.0,
        val lng: Double = 0.0,
        val prices: Map<String, Double?> = emptyMap(),
        val open_hours: String? = null,
        val zip_code: String? = null,
    )
}
