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
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Instant

/**
 * Parser for the MITECO JSON dump (Spain).
 *
 * Notes verified against the real API:
 * - prices and coordinates come as text with a **decimal comma**;
 * - an empty price means "not sold";
 * - there is no per-station date: the JSON's `Fecha` is the dump generation time,
 *   so freshness is marked as "downloaded", not "updated".
 */
object SpainPriceParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val root = json.parseToJsonElement(payload.decodeToString()).jsonObject
        val entries = root["ListaEESSPrecio"]?.jsonArray ?: return ParsedPrices(emptyList(), DataFreshness(fetchedAt))
        val total = entries.size
        val stations = entries.mapIndexedNotNull { index, element ->
            val station = runCatching { parseStation(element.jsonObject) }.getOrNull()
            if ((index + 1) % 500 == 0 || index == entries.lastIndex) {
                onProgress(index + 1, total)
            }
            station
        }
        return ParsedPrices(stations, DataFreshness(fetchedAt = fetchedAt, officialUpdatedAt = null))
    }

    private fun parseStation(obj: JsonObject): Station? {
        val id = obj.string("IDEESS") ?: return null
        val lat = parseCoordinate(obj.string("Latitud")) ?: return null
        val lon = parseCoordinate(obj.string("Longitud (WGS84)")) ?: return null
        val hours = obj.string("Horario")
        val prices = obj.entries.mapNotNull { (key, value) ->
            if (!key.startsWith("Precio ")) return@mapNotNull null
            val fuel = SpainFuelKeys.fuelFor(key) ?: return@mapNotNull null
            val price = PriceMillesimal.parse(value.jsonPrimitive.contentOrNull, decimalSeparator = ',')
                ?: return@mapNotNull null
            FuelPrice(fuel = fuel, price = price, unit = fuel.defaultPriceUnit, officialUpdatedAt = null)
        }
        return Station(
            id = StationId(Country.ES, id),
            brand = obj.string("Rótulo").orEmpty(),
            name = null,
            address = obj.string("Dirección").orEmpty(),
            city = obj.string("Localidad").orEmpty(),
            province = obj.string("Provincia"),
            postalCode = obj.string("C.P."),
            regionId = obj.string("IDProvincia"),
            location = GeoPoint(lat, lon),
            is24h = hours?.contains("24H", ignoreCase = true) == true,
            openingHours = hours,
            prices = prices,
        )
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun parseCoordinate(raw: String?): Double? =
        raw?.replace(',', '.')?.trim()?.toDoubleOrNull()
}
