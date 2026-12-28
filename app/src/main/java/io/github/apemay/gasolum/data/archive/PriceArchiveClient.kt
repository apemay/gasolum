/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.data.archive

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FetchOrigin
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.parsers.PriceArchiveCodec
import io.github.apemay.gasolum.core.parsers.PriceArchiveHistory
import io.github.apemay.gasolum.core.parsers.PriceArchiveManifest
import io.github.apemay.gasolum.data.network.AppUserAgent
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Optional client for the public, data-only `price-archive` branch of the
 * Gasolum repository. Every failure is non-fatal: callers keep the official
 * source or their local data. No API keys or personal data are sent.
 */
class PriceArchiveClient(
    private val client: HttpClient,
    private val userAgent: String = AppUserAgent.value,
    private val baseUrl: String = DEFAULT_BASE_URL,
) {
    @Volatile
    private var cachedManifest: PriceArchiveManifest? = null

    @Volatile
    private var manifestFetchedAt: Long = 0

    private val historyCache = mutableMapOf<String, PriceArchiveHistory>()

    suspend fun latest(country: Country): FetchOutcome? {
        val manifest = manifest() ?: return null
        val entry = manifest.countries[country.isoCode] ?: return null
        val compressed = bytes(entry.latest) ?: return null
        if (!entry.latestSha256.equals(sha256(compressed), ignoreCase = true)) return null
        val snapshot = runCatching {
            PriceArchiveCodec.decodeSnapshot(gunzip(compressed))
        }.getOrNull() ?: return null
        if (snapshot.country != country.isoCode) return null
        val stations = PriceArchiveCodec.toStations(snapshot)
        if (stations.isEmpty()) return null
        val generated = parseInstant(entry.generatedAt) ?: Clock.System.now()
        val source = entry.sourceUpdatedAt?.let(::parseInstant)
        // Prefer the newest official price date recorded by the archive. Older
        // archives may still have a generation-time value in verifiedAt.
        val verified = source ?: entry.verifiedAt?.let(::parseInstant) ?: generated
        return FetchOutcome.Fetched(
            stations = stations,
            freshness = DataFreshness(
                fetchedAt = generated,
                officialUpdatedAt = source,
                verifiedAt = verified,
            ),
            origin = FetchOrigin.ARCHIVE,
        )
    }

    suspend fun history(country: Country, fuel: FuelType): PriceArchiveHistory? {
        val key = "${country.isoCode}:${fuel.id}"
        synchronized(historyCache) { historyCache[key] }?.let { return it }
        val manifest = manifest() ?: return null
        val path = manifest.countries[country.isoCode]?.history?.get(fuel.id) ?: return null
        val compressed = bytes(path) ?: return null
        val history = runCatching {
            PriceArchiveCodec.decodeHistory(gunzip(compressed))
        }.getOrNull() ?: return null
        if (history.country != country.isoCode || history.fuel != fuel.id) return null
        synchronized(historyCache) { historyCache[key] = history }
        return history
    }

    private suspend fun manifest(force: Boolean = false): PriceArchiveManifest? {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!force && manifestFetchedAt != 0L && now - manifestFetchedAt < MANIFEST_TTL_MS) {
            cachedManifest?.let { return it }
        }
        val response = request("manifest.json") ?: return null
        val manifest = runCatching {
            PriceArchiveCodec.decodeManifest(response.bodyAsText())
        }.getOrNull() ?: return null
        cachedManifest = manifest
        manifestFetchedAt = now
        return manifest
    }

    private suspend fun bytes(path: String): ByteArray? {
        val response = request(path) ?: return null
        return runCatching { response.body<ByteArray>() }.getOrNull()
    }

    private suspend fun request(path: String): io.ktor.client.statement.HttpResponse? {
        val response = runCatching {
            client.get("$baseUrl$path") {
                header(HttpHeaders.UserAgent, userAgent)
            }
        }.getOrNull() ?: return null
        return response.takeIf { it.status.isSuccess() }
    }

    private fun parseInstant(value: String): Instant? = runCatching { Instant.parse(value) }.getOrNull()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun gunzip(bytes: ByteArray): String =
        GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private companion object {
        const val DEFAULT_BASE_URL =
            "https://raw.githubusercontent.com/apemay/gasolum/price-archive/"
        const val MANIFEST_TTL_MS = 5 * 60 * 1000L
    }
}
