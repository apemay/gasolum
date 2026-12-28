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
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/**
 * Parser for the MITECO JSON dump (Spain).
 *
 * The payload is decoded directly into a DTO instead of a JSON tree: building a
 * full [kotlinx.serialization.json.JsonElement] tree for ~11k stations and 41
 * fields each is one of the main costs of a refresh on a phone.
 *
 * Notes verified against the real API:
 * - prices and coordinates come as text with a **decimal comma**;
 * - an empty price means "not sold";
 * - there is no per-station price date: the JSON's `Fecha` is the dump
 *   generation time. It is kept as [DataFreshness.officialUpdatedAt] so the
 *   fallback archive can record the real data date, while the app's displayed
 *   verification time remains the download time.
 */
object SpainPriceParser {

    private val json = Json { ignoreUnknownKeys = true }
    private val dumpDateFormat = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
    private val spainZone = java.time.ZoneId.of("Europe/Madrid")

    fun parse(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val dump = json.decodeFromString<SpainDump>(payload.decodeToString())
        val entries = dump.stations
        val total = entries.size
        val stations = entries.mapIndexedNotNull { index, entry ->
            val station = runCatching { entry.toStation() }.getOrNull()
            if ((index + 1) % 500 == 0 || index == entries.lastIndex) {
                onProgress(index + 1, total)
            }
            station
        }
        val officialUpdatedAt = dump.generatedAt?.let { value ->
            runCatching {
                Instant.fromEpochMilliseconds(
                    java.time.LocalDateTime.parse(value, dumpDateFormat)
                        .atZone(spainZone)
                        .toInstant()
                        .toEpochMilli(),
                )
            }.getOrNull()
        }
        return ParsedPrices(
            stations,
            DataFreshness(fetchedAt = fetchedAt, officialUpdatedAt = officialUpdatedAt),
        )
    }

    @Serializable
    private data class SpainDump(
        @SerialName("ListaEESSPrecio") val stations: List<SpainStationDto> = emptyList(),
        @SerialName("Fecha") val generatedAt: String? = null,
    )

    @Serializable
    private data class SpainStationDto(
        @SerialName("IDEESS") val id: String? = null,
        @SerialName("Latitud") val latitude: String? = null,
        @SerialName("Longitud (WGS84)") val longitude: String? = null,
        @SerialName("Horario") val hours: String? = null,
        @SerialName("Rótulo") val brand: String? = null,
        @SerialName("Dirección") val address: String? = null,
        @SerialName("Localidad") val city: String? = null,
        @SerialName("Provincia") val province: String? = null,
        @SerialName("C.P.") val postalCode: String? = null,
        @SerialName("IDProvincia") val regionId: String? = null,
        @SerialName("Precio Adblue") val adblue: String? = null,
        @SerialName("Precio Biodiesel") val biodiesel: String? = null,
        @SerialName("Precio Bioetanol") val bioethanol: String? = null,
        @SerialName("Precio Biogas Natural Comprimido") val biogasCng: String? = null,
        @SerialName("Precio Biogas Natural Licuado") val biogasLng: String? = null,
        @SerialName("Precio Diésel Renovable") val dieselRenewable: String? = null,
        @SerialName("Precio Gas Natural Comprimido") val cng: String? = null,
        @SerialName("Precio Gas Natural Licuado") val lng: String? = null,
        @SerialName("Precio Gases licuados del petróleo") val lpg: String? = null,
        @SerialName("Precio Gasoleo A") val dieselA: String? = null,
        @SerialName("Precio Gasoleo B") val dieselB: String? = null,
        @SerialName("Precio Gasoleo C") val dieselC: String? = null,
        @SerialName("Precio Gasoleo Premium") val dieselPremium: String? = null,
        @SerialName("Precio Gasolina 95 E10") val gasoline95E10: String? = null,
        @SerialName("Precio Gasolina 95 E25") val gasoline95E25: String? = null,
        @SerialName("Precio Gasolina 95 E5") val gasoline95E5: String? = null,
        @SerialName("Precio Gasolina 95 E5 Premium") val gasoline95Premium: String? = null,
        @SerialName("Precio Gasolina 95 E85") val gasoline95E85: String? = null,
        @SerialName("Precio Gasolina 98 E10") val gasoline98E10: String? = null,
        @SerialName("Precio Gasolina 98 E5") val gasoline98: String? = null,
        @SerialName("Precio Gasolina Renovable") val gasolineRenewable: String? = null,
        @SerialName("Precio Hidrogeno") val hydrogen: String? = null,
    )

    private fun SpainStationDto.toStation(): Station? {
        val id = id.clean() ?: return null
        val lat = parseCoordinate(latitude) ?: return null
        val lon = parseCoordinate(longitude) ?: return null
        val hours = hours.clean()
        val prices = buildList {
            addPrice(gasoline95E5, FuelType.GASOLINE_95_E5)
            addPrice(gasoline95E10, FuelType.GASOLINE_95_E10)
            addPrice(gasoline95E85, FuelType.GASOLINE_95_E85)
            addPrice(gasoline95E25, FuelType.GASOLINE_95_E25)
            addPrice(gasoline98E10, FuelType.GASOLINE_98_E10)
            addPrice(gasolineRenewable, FuelType.GASOLINE_RENEWABLE)
            addPrice(dieselRenewable, FuelType.DIESEL_RENEWABLE)
            addPrice(gasoline95Premium, FuelType.GASOLINE_95_PREMIUM)
            addPrice(gasoline98, FuelType.GASOLINE_98)
            addPrice(dieselA, FuelType.DIESEL_A)
            addPrice(dieselPremium, FuelType.DIESEL_PREMIUM)
            addPrice(dieselB, FuelType.DIESEL_B)
            addPrice(dieselC, FuelType.DIESEL_C)
            addPrice(lpg, FuelType.LPG)
            addPrice(cng, FuelType.CNG)
            addPrice(lng, FuelType.LNG)
            addPrice(biogasCng, FuelType.BIOGAS_CNG)
            addPrice(biogasLng, FuelType.BIOGAS_LNG)
            addPrice(hydrogen, FuelType.HYDROGEN)
            addPrice(adblue, FuelType.ADBLUE)
            addPrice(biodiesel, FuelType.BIODIESEL)
            addPrice(bioethanol, FuelType.BIOETHANOL)
        }
        return Station(
            id = StationId(Country.ES, id),
            brand = brand.clean().orEmpty(),
            name = null,
            address = address.clean().orEmpty(),
            city = city.clean().orEmpty(),
            province = province.clean(),
            postalCode = postalCode.clean(),
            regionId = regionId.clean(),
            location = GeoPoint(lat, lon),
            is24h = hours?.contains("24H", ignoreCase = true) == true,
            openingHours = hours,
            prices = prices,
        )
    }

    private fun MutableList<FuelPrice>.addPrice(raw: String?, fuel: FuelType) {
        val price = PriceMillesimal.parse(raw, decimalSeparator = ',') ?: return
        add(
            FuelPrice(
                fuel = fuel,
                price = price,
                unit = fuel.defaultPriceUnit,
                officialUpdatedAt = null,
            ),
        )
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun parseCoordinate(raw: String?): Double? =
        raw?.replace(',', '.')?.trim()?.toDoubleOrNull()
}
