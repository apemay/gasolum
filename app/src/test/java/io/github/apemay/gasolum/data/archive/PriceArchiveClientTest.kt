/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.archive

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.parsers.PriceArchiveCodec
import io.github.apemay.gasolum.core.parsers.PriceArchiveCountry
import io.github.apemay.gasolum.core.parsers.PriceArchiveHistory
import io.github.apemay.gasolum.core.parsers.PriceArchiveManifest
import io.github.apemay.gasolum.core.parsers.PriceArchiveSnapshot
import io.github.apemay.gasolum.core.parsers.PriceArchiveStation
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlin.time.Instant

class PriceArchiveClientTest {

    private val snapshot = PriceArchiveSnapshot(
        country = "ES",
        generatedAt = "2026-12-20T10:00:00Z",
        source = "MITECO (Spain)",
        licence = "CC BY 4.0",
        stations = listOf(
            PriceArchiveStation(
                id = "station-1",
                brand = "TEST BRAND",
                address = "Test Address 1",
                city = "Test City",
                latitude = 1.0,
                longitude = 2.0,
                prices = mapOf("gasoline_95_e5" to 1299),
            ),
        ),
    )
    private val snapshotBytes = gzip(PriceArchiveCodec.encodeSnapshot(snapshot))
    private val history = PriceArchiveHistory(
        country = "ES",
        fuel = "gasoline_95_e5",
        generatedAt = "2026-12-20T10:00:00Z",
        days = listOf("2026-12-19", "2026-12-20"),
        stations = mapOf("station-1" to mapOf("2026-12-19" to 1319, "2026-12-20" to 1299)),
    )

    @Test
    fun `reads latest snapshot and history`() = runBlocking {
        val manifest = PriceArchiveManifest(
            generatedAt = "2026-12-20T10:00:00Z",
            countries = mapOf(
                "ES" to PriceArchiveCountry(
                    source = "MITECO (Spain)",
                    licence = "CC BY 4.0",
                    latest = "countries/es/latest.json.gz",
                    latestSha256 = sha256(snapshotBytes),
                    generatedAt = "2026-12-20T10:00:00Z",
                    verifiedAt = "2026-12-19T00:00:00Z",
                    stationCount = 1,
                    history = mapOf("gasoline_95_e5" to "countries/es/history/gasoline_95_e5.json.gz"),
                ),
            ),
        )
        val client = PriceArchiveClient(
            client = HttpClient(MockEngine { request ->
                when {
                    request.url.encodedPath.endsWith("/manifest.json") ->
                        respond(PriceArchiveCodec.encodeManifest(manifest))
                    request.url.encodedPath.endsWith("/latest.json.gz") ->
                        respond(snapshotBytes)
                    request.url.encodedPath.endsWith("/history/gasoline_95_e5.json.gz") ->
                        respond(gzip(PriceArchiveCodec.encodeHistory(history)))
                    else -> respond("missing", HttpStatusCode.NotFound)
                }
            }),
            userAgent = "Gasolum/test",
            baseUrl = "https://archive.test/",
        )

        val outcome = client.latest(Country.ES)

        assertTrue(outcome is FetchOutcome.Fetched)
        val fetched = outcome as FetchOutcome.Fetched
        assertEquals(
            1299,
            fetched.stations.single()
                .priceOf(FuelType.GASOLINE_95_E5)?.price?.value,
        )
        assertEquals(Instant.parse("2026-12-19T00:00:00Z"), fetched.freshness.verifiedAt)
        val stored = client.history(Country.ES, FuelType.GASOLINE_95_E5)
        assertNotNull(stored)
        assertEquals(2, stored?.days?.size)
    }

    @Test
    fun `uses the official source date for fallback freshness`() = runBlocking {
        val manifest = PriceArchiveManifest(
            generatedAt = "2026-12-20T10:00:00Z",
            countries = mapOf(
                "ES" to PriceArchiveCountry(
                    source = "MITECO (Spain)",
                    licence = "CC BY 4.0",
                    latest = "countries/es/latest.json.gz",
                    latestSha256 = sha256(snapshotBytes),
                    generatedAt = "2026-12-20T10:00:00Z",
                    sourceUpdatedAt = "2026-12-18T00:00:00Z",
                    verifiedAt = "2026-12-20T10:00:00Z",
                    stationCount = 1,
                ),
            ),
        )
        val client = PriceArchiveClient(
            client = HttpClient(MockEngine { request ->
                if (request.url.encodedPath.endsWith("/manifest.json")) {
                    respond(PriceArchiveCodec.encodeManifest(manifest))
                } else {
                    respond(snapshotBytes)
                }
            }),
            userAgent = "Gasolum/test",
            baseUrl = "https://archive.test/",
        )

        val outcome = client.latest(Country.ES)

        assertTrue(outcome is FetchOutcome.Fetched)
        val fetched = outcome as FetchOutcome.Fetched
        assertEquals(Instant.parse("2026-12-18T00:00:00Z"), fetched.freshness.verifiedAt)
        assertEquals(Instant.parse("2026-12-18T00:00:00Z"), fetched.freshness.officialUpdatedAt)
        assertEquals(Instant.parse("2026-12-20T10:00:00Z"), fetched.freshness.fetchedAt)
    }

    @Test
    fun `rejects a snapshot whose checksum does not match`() = runBlocking {
        val manifest = PriceArchiveManifest(
            generatedAt = "2026-12-20T10:00:00Z",
            countries = mapOf(
                "ES" to PriceArchiveCountry(
                    source = "MITECO (Spain)",
                    licence = "CC BY 4.0",
                    latest = "countries/es/latest.json.gz",
                    latestSha256 = "bad",
                    generatedAt = "2026-12-20T10:00:00Z",
                    stationCount = 1,
                ),
            ),
        )
        val client = PriceArchiveClient(
            client = HttpClient(MockEngine { request ->
                if (request.url.encodedPath.endsWith("/manifest.json")) {
                    respond(PriceArchiveCodec.encodeManifest(manifest))
                } else {
                    respond(snapshotBytes)
                }
            }),
            userAgent = "Gasolum/test",
            baseUrl = "https://archive.test/",
        )

        assertNull(client.latest(Country.ES))
    }

    private fun gzip(text: String): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return output.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
