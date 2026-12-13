/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.PriceRequest
import io.github.apemay.gasolum.core.domain.PriceSource
import io.github.apemay.gasolum.core.domain.Station
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlin.time.Clock
import kotlin.time.Instant

/** Custom URLs the user can set in Advanced settings. */
data class SourceOverrides(
    val spain: String? = null,
    val france: String? = null,
    val portugal: String? = null,
)

/**
 * Downloads the prices from the country's official source and normalizes them.
 *
 * - Spain: one request per province (or the national dump if none is given);
 *   it does not support `304`.
 * - France: ZIP+XML with `If-Modified-Since` and `304`.
 * - Portugal: pagination until `Quantidade` is exhausted.
 */
class HttpPriceSource(
    override val country: Country,
    private val client: HttpClient,
    private val overridesProvider: suspend () -> SourceOverrides = { SourceOverrides() },
    private val userAgent: String = DEFAULT_USER_AGENT,
    private val clock: () -> Instant = { Clock.System.now() },
) : PriceSource {

    override suspend fun fetch(request: PriceRequest): FetchOutcome = runCatching {
        when (country) {
            Country.ES -> fetchSpain(request)
            Country.FR -> fetchFrance(request)
            Country.PT -> fetchPortugal(request)
        }
    }.getOrElse { error ->
        FetchOutcome.Failed(error.message ?: "Network error", error)
    }

    private suspend fun fetchSpain(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        val provinces = request.regions.ifEmpty { listOf(null) }
        val stations = mutableListOf<Station>()
        for (province in provinces) {
            val url = if (province == null) {
                SPAIN_NATIONAL
            } else {
                PriceEndpoints.spain(province, overrides.spain)
            }
            val response = get(url)
            if (!response.status.isSuccess()) return failure(response, url)
            stations += SpainPriceParser.parse(response.bodyAsBytes(), fetchedAt).stations
        }
        return FetchOutcome.Fetched(
            stations = stations,
            freshness = DataFreshness(fetchedAt = fetchedAt, officialUpdatedAt = null),
        )
    }

    private suspend fun fetchFrance(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val url = PriceEndpoints.france(overrides.france)
        val response = client.get(url) {
            header(HttpHeaders.UserAgent, userAgent)
            request.lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
        }
        if (response.status == HttpStatusCode.NotModified) return FetchOutcome.NotModified
        if (!response.status.isSuccess()) return failure(response, url)

        val fetchedAt = clock()
        val parsed = FrancePriceParser.parseZip(response.bodyAsBytes(), fetchedAt)
        return FetchOutcome.Fetched(
            stations = parsed.stations,
            freshness = parsed.freshness,
            etag = response.headers[HttpHeaders.ETag],
            lastModified = response.headers[HttpHeaders.LastModified],
        )
    }

    private suspend fun fetchPortugal(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        val stations = mutableListOf<Station>()
        var page = 1
        var rows = 0
        var total = Int.MAX_VALUE
        while (rows < total && page <= MAX_PAGES) {
            val url = PriceEndpoints.portugal(page, PAGE_SIZE, overrides.portugal)
            val response = get(url)
            if (!response.status.isSuccess()) return failure(response, url)
            val payload = response.bodyAsBytes()
            val parsed = PortugalPriceParser.parse(payload, fetchedAt)
            if (parsed.rows == 0) break
            stations += parsed.stations
            rows += parsed.rows
            total = readTotal(payload) ?: rows
            page++
        }
        return FetchOutcome.Fetched(
            stations = stations,
            freshness = DataFreshness(
                fetchedAt = fetchedAt,
                officialUpdatedAt = stations.flatMap { it.prices }.mapNotNull { it.officialUpdatedAt }.maxOrNull(),
            ),
        )
    }

    private suspend fun get(url: String): HttpResponse = client.get(url) {
        header(HttpHeaders.UserAgent, userAgent)
    }

    private fun failure(response: HttpResponse, url: String): FetchOutcome.Failed = FetchOutcome.Failed(
        "HTTP ${response.status.value} while downloading $url",
    )

    private fun readTotal(payload: ByteArray): Int? = runCatching {
        val json = kotlinx.serialization.json.Json.parseToJsonElement(payload.decodeToString())
        val element = json as? kotlinx.serialization.json.JsonObject ?: return null
        val rows = element["resultado"] as? kotlinx.serialization.json.JsonArray ?: return null
        val first = rows.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: return null
        (first["Quantidade"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
    }.getOrNull()

    companion object {
        const val DEFAULT_USER_AGENT = "Gasolum/0.1.0 (+https://github.com/apemay/gasolum)"
        const val SPAIN_NATIONAL =
            "https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/" +
                "PreciosCarburantes/EstacionesTerrestres/"
        private const val PAGE_SIZE = 20_000
        private const val MAX_PAGES = 10
    }
}
