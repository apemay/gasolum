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
import kotlin.time.Instant

/**
 * Parser for the two MIMIT CSV files (Italy).
 *
 * The registry (`anagrafica_impianti_attivi.csv`) is joined to the prices
 * (`prezzo_alle_8.csv`) by `idImpianto`. The pipe-delimited files start with a
 * metadata line, and some registry rows contain quoted text or extra separators
 * in the station name, which are reconstructed from the last five columns.
 *
 * Self-service and attended prices share the same fuel code; the cheapest one
 * is kept for each station/fuel pair.
 */
object ItalyPriceParser {

    fun parse(
        pricesPayload: ByteArray,
        stationsPayload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val priceRows = parsePrices(pricesPayload)
        val stationRows = parseStations(stationsPayload)
        val total = priceRows.size + stationRows.size
        var processed = 0
        val pricesById = HashMap<String, MutableMap<FuelType, FuelPrice>>()
        for (row in priceRows) {
            val fields = parseDelimited(row)
            if (fields.size < 5) continue
            val id = fields[0].trim()
            val fuel = ItalyFuelNames.fuelFor(fields[1]) ?: continue
            val price = PriceMillesimal.parse(fields[2], decimalSeparator = '.')
                ?: PriceMillesimal.parse(fields[2], decimalSeparator = ',')
                ?: continue
            val updatedAt = DateTimeParsing.parseSpain(fields[4], Country.IT)
            val perFuel = pricesById.getOrPut(id) { LinkedHashMap() }
            val current = perFuel[fuel]
            if (current == null || price.value < current.price.value) {
                perFuel[fuel] = FuelPrice(fuel, price, fuel.defaultPriceUnit, updatedAt)
            }
            processed++
            if (processed % 500 == 0 || processed == total) onProgress(processed, total)
        }
        val stations = stationRows.mapIndexedNotNull { index, row ->
            val fields = parseDelimited(row)
            if (fields.size < 10) return@mapIndexedNotNull null
            val id = fields[0].trim()
            val gestore = fields[1].trim()
            val bandiera = fields[2].trim()
            val size = fields.size
            val address = fields[size - 5].trim()
            val city = fields[size - 4].trim()
            val province = fields[size - 3].trim()
            val lat = fields[size - 2].trim().toDoubleOrNull() ?: return@mapIndexedNotNull null
            val lon = fields[size - 1].trim().toDoubleOrNull() ?: return@mapIndexedNotNull null
            if (lat !in 35.0..48.0 || lon !in 6.0..19.0) return@mapIndexedNotNull null
            val name = fields.subList(4, size - 5).joinToString(" ").trim().ifEmpty { bandiera.ifBlank { gestore } }
            val prices = pricesById[id]?.values?.toList().orEmpty()
            processed++
            if (processed % 500 == 0 || processed == total) onProgress(processed, total)
            Station(
                id = StationId(Country.IT, id),
                brand = bandiera.ifBlank { gestore },
                name = name.takeIf { it.isNotBlank() },
                address = address,
                city = city,
                province = province.takeIf { it.isNotBlank() },
                postalCode = null,
                regionId = province.takeIf { it.isNotBlank() },
                location = GeoPoint(lat, lon),
                is24h = false,
                openingHours = null,
                prices = prices,
            )
        }
        val official = stations.flatMap { it.prices }.mapNotNull { it.officialUpdatedAt }.maxOrNull()
        return ParsedPrices(
            stations = stations,
            freshness = DataFreshness(fetchedAt, official),
            rows = priceRows.size,
        )
    }

    private fun parsePrices(payload: ByteArray): List<String> =
        payload.decodeToString().lineSequence()
            .map { it.removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .dropWhile { !it.startsWith("idImpianto|") }
            .drop(1)
            .toList()

    private fun parseStations(payload: ByteArray): List<String> =
        payload.decodeToString().lineSequence()
            .map { it.removePrefix("\uFEFF") }
            .filter { it.isNotBlank() }
            .dropWhile { !it.startsWith("idImpianto|") }
            .drop(1)
            .toList()

    private fun parseDelimited(line: String): List<String> {
        val result = ArrayList<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            if (quoted) {
                if (char == '"') {
                    if (index + 1 < line.length && line[index + 1] == '"') {
                        current.append('"')
                        index++
                    } else {
                        quoted = false
                    }
                } else {
                    current.append(char)
                }
            } else {
                when (char) {
                    '"' -> quoted = true
                    '|' -> {
                        result.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(char)
                }
            }
            index++
        }
        result.add(current.toString())
        return result
    }
}

/** Maps MIMIT's brand-specific fuel names to the canonical catalogue. */
object ItalyFuelNames {
    private val exact: Map<String, FuelType> = mapOf(
        "benzina" to FuelType.GASOLINE_95_E5,
        "benzina speciale" to FuelType.GASOLINE_98,
        "benzina speciale 98 ottani" to FuelType.GASOLINE_98,
        "benzina plus 98" to FuelType.GASOLINE_98,
        "benzina energy 98 ottani" to FuelType.GASOLINE_98,
        "benzina 100 ottani" to FuelType.GASOLINE_100,
        "benzina 102 ottani" to FuelType.GASOLINE_100,
        "benzina wr 100" to FuelType.GASOLINE_100,
        "benzina speciale 100 ottani" to FuelType.GASOLINE_100,
        "blue super" to FuelType.GASOLINE_98,
        "hiq perform+" to FuelType.GASOLINE_98,
        "f101" to FuelType.GASOLINE_100,
        "f-101" to FuelType.GASOLINE_100,
        "gasolio" to FuelType.DIESEL_A,
        "gasolio alpino" to FuelType.DIESEL_A,
        "gasolio artico" to FuelType.DIESEL_A,
        "gasolio gelo" to FuelType.DIESEL_A,
        "gasolio speciale" to FuelType.DIESEL_PREMIUM,
        "gasolio premium" to FuelType.DIESEL_PREMIUM,
        "gasolio oro diesel" to FuelType.DIESEL_PREMIUM,
        "gasolio energy d" to FuelType.DIESEL_PREMIUM,
        "gasolio ecoplus" to FuelType.DIESEL_PREMIUM,
        "gasolio prestazionale" to FuelType.DIESEL_PREMIUM,
        "gasolio plus" to FuelType.DIESEL_PREMIUM,
        "blue diesel" to FuelType.DIESEL_PREMIUM,
        "supreme diesel" to FuelType.DIESEL_PREMIUM,
        "hi-q diesel" to FuelType.DIESEL_PREMIUM,
        "hiq diesel" to FuelType.DIESEL_PREMIUM,
        "diesel shell v power" to FuelType.DIESEL_PREMIUM,
        "dieselmax" to FuelType.DIESEL_PREMIUM,
        "s-diesel" to FuelType.DIESEL_PREMIUM,
        "excellium diesel" to FuelType.DIESEL_PREMIUM,
        "gp diesel" to FuelType.DIESEL_PREMIUM,
        "gpl" to FuelType.LPG,
        "metano" to FuelType.CNG,
        "l-gnc" to FuelType.CNG,
        "gnc" to FuelType.CNG,
        "gnl" to FuelType.LNG,
        "hvo" to FuelType.DIESEL_RENEWABLE,
    ).mapKeys { (name, _) -> normalizeKey(name) }

    fun fuelFor(raw: String): FuelType? {
        val key = normalizeKey(raw)
        exact[key]?.let { return it }
        return when {
            key.contains("hvo") || key.contains("rehvo") -> FuelType.DIESEL_RENEWABLE
            key.contains("gpl") -> FuelType.LPG
            key.contains("gnl") -> FuelType.LNG
            key.contains("metano") || key.contains("gnc") -> FuelType.CNG
            key.contains("gasolio") || key.contains("diesel") -> {
                if (listOf(
                        "speciale", "premium", "blue", "blu", "supreme", "excellium", "hi-q", "hiq",
                        "dieselmax", "s-diesel", "plus", "energy", "ecoplus", "prestazionale", "v-power",
                    ).any { key.contains(it) }
                ) FuelType.DIESEL_PREMIUM else FuelType.DIESEL_A
            }
            key.contains("benzina") || key.contains("super") || key.contains("perform") || key.contains("v-power") -> {
                when {
                    key.contains("100") || key.contains("102") || key.contains("wr") || key == "f101" ->
                        FuelType.GASOLINE_100
                    key.contains("98") || key.contains("speciale") || key.contains("premium") ||
                        key.contains("v-power") || key.contains("plus") -> FuelType.GASOLINE_98
                    key.contains("super") && !key.contains("benzina") -> FuelType.GASOLINE_95_E5
                    else -> FuelType.GASOLINE_95_E5
                }
            }
            else -> null
        }
    }
}
