/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.PriceMillesimal
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Parser for the product-filtered Spanish history service
 * (`EstacionesTerrestresHist/FiltroProvinciaProducto`).
 *
 * It returns only the ID and the price for the requested product; station
 * metadata is already stored locally, so there is no need to parse the full
 * station object for every historical day.
 */
object SpainPriceHistoryParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(payload: ByteArray): Map<String, PriceMillesimal> = parse(payload.decodeToString())

    fun parse(body: String): Map<String, PriceMillesimal> {
        val dump = runCatching {
            json.decodeFromString<HistoryDump>(body)
        }.getOrNull() ?: return emptyMap()
        return dump.stations.mapNotNull { row ->
            val id = row.id?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val price = PriceMillesimal.parse(row.price, decimalSeparator = ',') ?: return@mapNotNull null
            if (price.value <= 0) return@mapNotNull null
            id to price
        }.toMap()
    }

    @Serializable
    private data class HistoryDump(
        @SerialName("ListaEESSPrecio") val stations: List<HistoryStation> = emptyList(),
    )

    @Serializable
    private data class HistoryStation(
        @SerialName("IDEESS") val id: String? = null,
        @SerialName("PrecioProducto") val price: String? = null,
    )
}
