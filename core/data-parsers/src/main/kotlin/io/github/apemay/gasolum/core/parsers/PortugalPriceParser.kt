/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/**
 * Parser for the DGEG API (Portugal).
 *
 * The response brings **one row per station and fuel**, so it must be grouped by
 * `Id`. Prices with a decimal comma and the `€` symbol, and mixed units (LPG €/L,
 * LNG €/kg, CNG €/m³ and €/kg), which the mapping resolves.
 *
 * It is the most fragile of the three sources: an internal API, with no
 * documentation and no explicit licence.
 */
object PortugalPriceParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val response = json.decodeFromString<DgegResponse>(payload.decodeToString())
        if (!response.status) return ParsedPrices(emptyList(), DataFreshness(fetchedAt))

        val total = response.resultado.size
        val grouped = LinkedHashMap<Long, MutableList<DgegStation>>()
        for ((index, row) in response.resultado.withIndex()) {
            grouped.getOrPut(row.id) { mutableListOf() }.add(row)
            if ((index + 1) % 500 == 0 || index == response.resultado.lastIndex) {
                onProgress(index + 1, total)
            }
        }

        val stations = grouped.values.mapNotNull { rows -> buildStation(rows) }
        val lastUpdate = stations.flatMap { station -> station.prices.mapNotNull { it.officialUpdatedAt } }
            .maxOrNull()
        return ParsedPrices(stations, DataFreshness(fetchedAt, lastUpdate), rows = response.resultado.size)
    }

    private fun buildStation(rows: List<DgegStation>): Station? {
        val first = rows.firstOrNull() ?: return null
        if (first.latitude == 0.0 && first.longitude == 0.0) return null
        val prices = rows.mapNotNull { row ->
            val (fuel, unit) = PortugalFuelNames.fuelFor(row.fuel) ?: return@mapNotNull null
            val price = PriceMillesimal.parse(row.price, decimalSeparator = ',') ?: return@mapNotNull null
            FuelPrice(fuel, price, unit, DateTimeParsing.parseIso(row.updatedAt, Country.PT))
        }
        return Station(
            id = StationId(Country.PT, first.id.toString()),
            brand = first.brand.orEmpty(),
            name = first.name.takeIf { it.isNotBlank() },
            address = first.address.orEmpty(),
            city = first.city.orEmpty(),
            province = first.district,
            postalCode = first.postalCode,
            regionId = first.district,
            location = GeoPoint(first.latitude, first.longitude),
            is24h = false,
            openingHours = null,
            prices = prices,
        )
    }

    @Serializable
    private data class DgegResponse(
        val status: Boolean = false,
        val resultado: List<DgegStation> = emptyList(),
    )

    @Serializable
    private data class DgegStation(
        @SerialName("Id") val id: Long,
        @SerialName("Nome") val name: String = "",
        @SerialName("Marca") val brand: String? = null,
        @SerialName("Combustivel") val fuel: String = "",
        @SerialName("Preco") val price: String = "",
        @SerialName("DataAtualizacao") val updatedAt: String? = null,
        @SerialName("Latitude") val latitude: Double = 0.0,
        @SerialName("Longitude") val longitude: Double = 0.0,
        @SerialName("Morada") val address: String? = null,
        @SerialName("Localidade") val city: String? = null,
        @SerialName("Municipio") val municipio: String? = null,
        @SerialName("Distrito") val district: String? = null,
        @SerialName("CodPostal") val postalCode: String? = null,
    )
}
