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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt
import kotlin.time.Instant

/** Parser for the MZOE monitoring system (Croatia). */
object CroatiaPriceParser {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val fuelKinds = mapOf(
        1 to FuelType.GASOLINE_95_PREMIUM,
        2 to FuelType.GASOLINE_95_E5,
        5 to FuelType.GASOLINE_100,
        6 to FuelType.GASOLINE_100,
        7 to FuelType.DIESEL_PREMIUM,
        8 to FuelType.DIESEL_A,
        9 to FuelType.LPG,
        11 to FuelType.DIESEL_B,
    )

    fun parse(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val data = json.decodeFromString<MzoeData>(payload.decodeToString())
        val kindByFuel = data.gorivos.mapNotNull { fuel ->
            fuel.vrsta_goriva_id?.let { fuel.id to it }
        }.toMap()
        val brands = data.obvezniks.associate { it.id to it.naziv }
        val total = data.postajas.size
        val stations = data.postajas.mapIndexedNotNull { index, station ->
            if ((index + 1) % 500 == 0 || index == total - 1) onProgress(index + 1, total)
            val latitude = station.long.number() ?: return@mapIndexedNotNull null
            val longitude = station.lat.number() ?: return@mapIndexedNotNull null
            if (latitude !in 42.3..46.6 || longitude !in 13.4..19.5) return@mapIndexedNotNull null
            val prices = station.cjenici.mapNotNull { price ->
                val kind = kindByFuel[price.gorivo_id] ?: return@mapNotNull null
                val fuel = fuelKinds[kind] ?: return@mapNotNull null
                val value = price.cijena.number() ?: return@mapNotNull null
                if (value <= 0.3 || value > 4.0) return@mapNotNull null
                FuelPrice(
                    fuel = fuel,
                    price = PriceMillesimal((value * 1000).roundToInt()),
                    unit = fuel.defaultPriceUnit,
                    officialUpdatedAt = null,
                )
            }.groupBy { it.fuel }.map { (_, values) -> values.minBy { it.price.value } }
            val brand = brands[station.obveznik_id]
                ?.replace(Regex("\\s*(d\\.d\\.|d\\.o\\.o\\.|d\\.o\\.o|j\\.d\\.o\\.o\\.)\\s*$", RegexOption.IGNORE_CASE), "")
                ?.trim()
                .orEmpty()
            Station(
                id = StationId(Country.HR, station.id.toString()),
                brand = brand,
                name = station.naziv.takeIf { it.isNotBlank() },
                address = station.adresa,
                city = station.mjesto,
                province = null,
                postalCode = null,
                regionId = null,
                location = GeoPoint(latitude, longitude),
                is24h = false,
                openingHours = null,
                prices = prices,
            )
        }
        return ParsedPrices(
            stations = stations,
            freshness = DataFreshness(fetchedAt),
            rows = data.postajas.size,
        )
    }

    private fun JsonElement?.number(): Double? = (this as? JsonPrimitive)?.content?.toDoubleOrNull()

    @Serializable
    private data class MzoeData(
        val postajas: List<MzoeStation> = emptyList(),
        val gorivos: List<MzoeFuel> = emptyList(),
        val obvezniks: List<MzoeOperator> = emptyList(),
    )

    @Serializable
    private data class MzoeStation(
        val id: Int,
        val naziv: String = "",
        val adresa: String = "",
        val mjesto: String = "",
        val obveznik_id: Int = 0,
        val lat: JsonElement? = null,
        @SerialName("long") val long: JsonElement? = null,
        val cjenici: List<MzoePrice> = emptyList(),
    )

    @Serializable
    private data class MzoePrice(
        val cijena: JsonElement? = null,
        val gorivo_id: Int = 0,
    )

    @Serializable
    private data class MzoeFuel(
        val id: Int,
        val vrsta_goriva_id: Int? = null,
    )

    @Serializable
    private data class MzoeOperator(
        val id: Int,
        val naziv: String = "",
    )
}
