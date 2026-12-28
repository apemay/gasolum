/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FetchOrigin
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.PriceRequest
import io.github.apemay.gasolum.core.domain.PriceProgress
import io.github.apemay.gasolum.core.domain.PriceSource
import io.github.apemay.gasolum.core.domain.Station
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream
import kotlin.time.Clock
import kotlin.time.Instant

/** Custom URLs the user can set in Advanced settings. */
data class SourceOverrides(
    val spain: String? = null,
    val france: String? = null,
    val portugal: String? = null,
    val italyPrices: String? = null,
    val italyStations: String? = null,
    val slovenia: String? = null,
    val croatia: String? = null,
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
    private val userAgent: String,
    private val overridesProvider: suspend () -> SourceOverrides = { SourceOverrides() },
    private val clock: () -> Instant = { Clock.System.now() },
) : PriceSource {

    override suspend fun fetch(request: PriceRequest): FetchOutcome = runCatching {
        when (country) {
            Country.ES -> fetchSpain(request)
            Country.FR -> fetchFrance(request)
            Country.PT -> fetchPortugal(request)
            Country.IT -> fetchItaly(request)
            Country.SI -> fetchSlovenia(request)
            Country.HR -> fetchCroatia(request)
        }
    }.getOrElse { error ->
        FetchOutcome.Failed(error.message ?: "Network error", error)
    }

    private suspend fun fetchSpain(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        val provinces = request.regions.ifEmpty { listOf(null) }
        val stations = mutableListOf<Station>()
        var oldestVerifiedAt = fetchedAt
        var usedHistory = false
        for (province in provinces) {
            val url = if (province == null) {
                SPAIN_NATIONAL
            } else {
                PriceEndpoints.spain(province, overrides.spain)
            }
            val response = get(url)
            if (!response.status.isSuccess()) return failure(response, url)
            val bytes = response.readBodyWithProgress(request)
            var parsed = SpainPriceParser.parse(bytes, fetchedAt) { processed, total ->
                request.onProgress(
                    PriceProgress(
                        bytesRead = bytes.size.toLong(),
                        totalBytes = bytes.size.toLong(),
                        processing = true,
                        processedItems = processed,
                        totalItems = total,
                    ),
                )
            }
            // MITECO sometimes answers with HTTP 200 but an empty
            // ListaEESSPrecio. Fall back to the official yesterday dump instead
            // of treating that as a successful, empty country download.
            if (parsed.stations.isEmpty() && overrides.spain == null) {
                val history = fetchSpainHistory(province, request, fetchedAt)
                if (history != null) {
                    parsed = history
                    usedHistory = true
                }
            }
            oldestVerifiedAt = minOf(oldestVerifiedAt, parsed.freshness.verifiedAt)
            stations += parsed.stations
        }
        return FetchOutcome.Fetched(
            stations = stations,
            freshness = DataFreshness(
                fetchedAt = fetchedAt,
                officialUpdatedAt = null,
                verifiedAt = oldestVerifiedAt,
            ),
            origin = if (usedHistory) FetchOrigin.OFFICIAL_HISTORY else FetchOrigin.OFFICIAL,
        )
    }

    private suspend fun fetchSpainHistory(
        province: String?,
        request: PriceRequest,
        fetchedAt: Instant,
    ): ParsedPrices? {
        val today = java.time.Instant.ofEpochMilli(fetchedAt.toEpochMilliseconds())
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
        val formatter = java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")
        for (daysBack in 1..MAX_HISTORY_DAYS) {
            val date = today.minusDays(daysBack.toLong()).format(formatter)
            val url = PriceEndpoints.spainHistory(date, province)
            val response = get(url)
            if (!response.status.isSuccess()) continue
            val bytes = response.readBodyWithProgress(request)
            val parsed = SpainPriceParser.parse(bytes, fetchedAt) { processed, total ->
                request.onProgress(
                    PriceProgress(
                        bytesRead = bytes.size.toLong(),
                        totalBytes = bytes.size.toLong(),
                        processing = true,
                        processedItems = processed,
                        totalItems = total,
                    ),
                )
            }
            if (parsed.stations.isNotEmpty()) {
                val historyDate = today.minusDays(daysBack.toLong())
                val historyMidnight = historyDate
                    .atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val historyInstant = Instant.fromEpochMilliseconds(historyMidnight)
                return parsed.copy(
                    freshness = DataFreshness(
                        fetchedAt = historyInstant,
                        officialUpdatedAt = null,
                        verifiedAt = historyInstant,
                    ),
                )
            }
        }
        return null
    }

    private suspend fun fetchFrance(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val url = PriceEndpoints.france(overrides.france)
        val response = client.get(url) {
            header(HttpHeaders.UserAgent, userAgent)
            request.etag?.let { header("If-None-Match", it) }
            request.lastModified?.let { header(HttpHeaders.IfModifiedSince, it) }
        }
        if (response.status == HttpStatusCode.NotModified) return FetchOutcome.NotModified
        if (!response.status.isSuccess()) return failure(response, url)

        val fetchedAt = clock()
        val bytes = response.readBodyWithProgress(request)
        val parsed = FrancePriceParser.parseZip(bytes, fetchedAt) { processed, total ->
            request.onProgress(
                PriceProgress(
                    bytesRead = bytes.size.toLong(),
                    totalBytes = bytes.size.toLong(),
                    processing = true,
                    processedItems = processed,
                    totalItems = total,
                ),
            )
        }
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
            val payload = response.readBodyWithProgress(request)
            val parsed = PortugalPriceParser.parse(payload, fetchedAt) { processed, total ->
                request.onProgress(
                    PriceProgress(
                        bytesRead = payload.size.toLong(),
                        totalBytes = payload.size.toLong(),
                        processing = true,
                        processedItems = processed,
                        totalItems = total,
                    ),
                )
            }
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


    private suspend fun fetchItaly(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        val pricesUrl = PriceEndpoints.italyPrices(overrides.italyPrices)
        val pricesResponse = get(pricesUrl)
        if (!pricesResponse.status.isSuccess()) return failure(pricesResponse, pricesUrl)
        val prices = pricesResponse.readBodyWithProgress(request)
        val stationsUrl = PriceEndpoints.italyStations(overrides.italyStations)
        val stationsResponse = get(stationsUrl)
        if (!stationsResponse.status.isSuccess()) return failure(stationsResponse, stationsUrl)
        val stations = stationsResponse.readBodyWithProgress(request)
        val totalBytes = prices.size.toLong() + stations.size.toLong()
        val parsed = ItalyPriceParser.parse(prices, stations, fetchedAt) { processed, total ->
            request.onProgress(
                PriceProgress(
                    bytesRead = totalBytes,
                    totalBytes = totalBytes,
                    processing = true,
                    processedItems = processed,
                    totalItems = total,
                ),
            )
        }
        return FetchOutcome.Fetched(stations = parsed.stations, freshness = parsed.freshness)
    }

    private suspend fun fetchSlovenia(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        var url: String? = PriceEndpoints.slovenia(overrides.slovenia)
        val stations = LinkedHashMap<String, Station>()
        var page = 1
        while (url != null && page <= MAX_PAGES) {
            val response = get(url)
            if (!response.status.isSuccess()) return failure(response, url)
            val payload = response.readBodyWithProgress(request)
            val parsed = SloveniaPriceParser.parsePage(payload, fetchedAt) { processed, total ->
                request.onProgress(
                    PriceProgress(
                        bytesRead = payload.size.toLong(),
                        totalBytes = payload.size.toLong(),
                        processing = true,
                        processedItems = processed,
                        totalItems = total,
                    ),
                )
            }
            for (station in parsed.stations) {
                stations[station.id.sourceId] = station
            }
            request.onProgress(
                PriceProgress(
                    bytesRead = payload.size.toLong(),
                    totalBytes = payload.size.toLong(),
                    processing = true,
                    processedItems = stations.size,
                    totalItems = parsed.count.takeIf { it > 0 } ?: stations.size,
                ),
            )
            url = parsed.next
            page++
        }
        return FetchOutcome.Fetched(
            stations = stations.values.toList(),
            freshness = DataFreshness(fetchedAt),
        )
    }

    private suspend fun fetchCroatia(request: PriceRequest): FetchOutcome {
        val overrides = overridesProvider()
        val fetchedAt = clock()
        val url = PriceEndpoints.croatia(overrides.croatia)
        val response = get(url)
        if (!response.status.isSuccess()) return failure(response, url)
        val payload = response.readBodyWithProgress(request)
        val parsed = CroatiaPriceParser.parse(payload, fetchedAt) { processed, total ->
            request.onProgress(
                PriceProgress(
                    bytesRead = payload.size.toLong(),
                    totalBytes = payload.size.toLong(),
                    processing = true,
                    processedItems = processed,
                    totalItems = total,
                ),
            )
        }
        return FetchOutcome.Fetched(stations = parsed.stations, freshness = parsed.freshness)
    }

    private suspend fun get(url: String): HttpResponse = client.get(url) {
        header(HttpHeaders.UserAgent, userAgent)
    }

    /** Reads the body in chunks so callers receive progress while bytes arrive. */
    private suspend fun HttpResponse.readBodyWithProgress(request: PriceRequest): ByteArray {
        val total = headers[HttpHeaders.ContentLength]?.toLongOrNull()
        if (total != null) {
            request.onProgress(PriceProgress(bytesRead = 0, totalBytes = total))
        }
        val channel = bodyAsChannel()
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var bytesRead = 0L
        var lastReported = 0L
        var lastReportedAt = System.nanoTime()
        while (true) {
            val read = channel.readAvailable(buffer, 0, buffer.size)
            if (read == -1) break
            if (read == 0) continue
            output.write(buffer, 0, read)
            bytesRead += read
            val now = System.nanoTime()
            val enoughBytes = bytesRead - lastReported >= 262_144
            val finished = total != null && bytesRead >= total
            if (finished || (enoughBytes && now - lastReportedAt >= 100_000_000L)) {
                lastReported = bytesRead
                lastReportedAt = now
                request.onProgress(PriceProgress(bytesRead, total))
            }
        }
        request.onProgress(
            PriceProgress(
                bytesRead = bytesRead,
                totalBytes = total ?: bytesRead,
                processing = true,
            ),
        )
        return output.toByteArray()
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
        const val SPAIN_NATIONAL =
            "https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/" +
                "PreciosCarburantes/EstacionesTerrestres/"
        private const val PAGE_SIZE = 20_000
        private const val MAX_PAGES = 100
        private const val MAX_HISTORY_DAYS = 7
    }
}
