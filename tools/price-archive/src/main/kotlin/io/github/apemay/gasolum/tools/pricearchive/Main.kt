/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.tools.pricearchive

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.FuelType
import io.github.apemay.gasolum.core.domain.PriceRequest
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.parsers.HttpPriceSource
import io.github.apemay.gasolum.core.parsers.PriceArchiveCodec
import io.github.apemay.gasolum.core.parsers.PriceArchiveCountry
import io.github.apemay.gasolum.core.parsers.PriceArchiveHistory
import io.github.apemay.gasolum.core.parsers.PriceArchiveManifest
import io.github.apemay.gasolum.core.parsers.PriceArchiveSnapshot
import io.github.apemay.gasolum.core.parsers.PriceArchiveStation
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPOutputStream

private const val ARCHIVE_USER_AGENT =
    "GasolumPriceArchive/1 (+https://github.com/apemay/gasolum)"
private const val HISTORY_DAYS = 30

private data class SourceInfo(
    val source: String,
    val licence: String,
    val minimumStations: Int,
)

private val SOURCES = mapOf(
    Country.ES to SourceInfo("MITECO (Spain)", "CC BY 4.0", 5_000),
    Country.FR to SourceInfo("Roulez-Éco (France)", "Licence Ouverte 2.0", 5_000),
    Country.IT to SourceInfo("MIMIT (Italy)", "IODL 2.0", 5_000),
)

private val DATE = DateTimeFormatter.ISO_LOCAL_DATE

fun main(args: Array<String>) = runBlocking {
    val out = argument(args, "--out")?.let(::File)
        ?: error("Usage: --out <directory>")
    out.mkdirs()

    val client = HttpClient(CIO) {
        install(UserAgent) { agent = ARCHIVE_USER_AGENT }
        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 120_000
            requestTimeoutMillis = 300_000
        }
    }
    try {
        val manifestFile = File(out, "manifest.json")
        val previous = if (manifestFile.exists()) {
            runCatching { PriceArchiveCodec.decodeManifest(manifestFile.readText()) }.getOrNull()
        } else {
            null
        }
        val countries = (previous?.countries ?: emptyMap()).toMutableMap()
        val now = Instant.now()

        for (country in listOf(Country.ES, Country.FR, Country.IT)) {
            val info = SOURCES.getValue(country)
            val outcome = HttpPriceSource(country, client, ARCHIVE_USER_AGENT).fetch(PriceRequest())
            val fetched = outcome as? FetchOutcome.Fetched
            require(fetched != null && fetched.stations.isNotEmpty()) {
                "Official source for $country failed or returned no stations"
            }
            require(fetched.stations.size >= info.minimumStations) {
                "Official source for $country returned only ${fetched.stations.size} stations"
            }

            val snapshot = PriceArchiveSnapshot(
                country = country.isoCode,
                generatedAt = now.toString(),
                source = info.source,
                licence = info.licence,
                stations = fetched.stations.map(::toArchiveStation),
            )
            val iso = country.isoCode.lowercase()
            val latestFile = File(out, "countries/$iso/latest.json.gz")
            latestFile.parentFile.mkdirs()
            val latestBytes = gzip(PriceArchiveCodec.encodeSnapshot(snapshot))
            latestFile.writeBytes(latestBytes)

            val historyDir = File(out, "countries/$iso/history")
            historyDir.mkdirs()
            // The fallback file must expose the real data date, not the time
            // the archive job happened to run. Spain's dump date and the
            // newest official price dates are available in officialUpdatedAt.
            val dataInstant = java.time.Instant.ofEpochMilli(
                (fetched.freshness.officialUpdatedAt ?: fetched.freshness.verifiedAt)
                    .toEpochMilliseconds(),
            )
            val dataDate = dataInstant.atZone(ZoneId.of("Europe/Madrid")).toLocalDate()
            val dataDateKey = dataDate.format(DATE)
            updateFuelHistory(historyDir, country, fetched.stations, dataDate, dataDateKey, now)
            val history = historyDir.listFiles { file -> file.isFile && file.name.endsWith(".json.gz") }
                .orEmpty()
                .sortedBy { it.name }
                .associate { file -> file.name.removeSuffix(".json.gz") to "countries/$iso/history/${file.name}" }

            countries[country.isoCode] = PriceArchiveCountry(
                source = info.source,
                licence = info.licence,
                latest = "countries/$iso/latest.json.gz",
                latestSha256 = sha256(latestBytes),
                generatedAt = now.toString(),
                sourceUpdatedAt = fetched.freshness.officialUpdatedAt?.toString(),
                verifiedAt = dataInstant.toString(),
                stationCount = fetched.stations.size,
                history = history,
            )
            println("${country.isoCode}: ${fetched.stations.size} stations, ${history.size} history files")
        }

        manifestFile.writeText(
            PriceArchiveCodec.encodeManifest(
                PriceArchiveManifest(generatedAt = now.toString(), countries = countries),
            ),
        )
        println("Wrote ${manifestFile.absolutePath}")
    } finally {
        client.close()
    }
}

private fun updateFuelHistory(
    historyDir: File,
    country: Country,
    stations: List<Station>,
    today: LocalDate,
    dateKey: String,
    now: Instant,
) {
    val byFuel = stations.flatMap { station ->
        station.prices.map { price -> station.id.sourceId to price }
    }.groupBy({ it.second.fuel }, { it })
    for ((fuel, rows) in byFuel) {
        val file = File(historyDir, "${fuel.id}.json.gz")
        val old = if (file.exists()) {
            runCatching {
                PriceArchiveCodec.decodeHistory(gunzip(file.readBytes()))
            }.getOrNull()
        } else {
            null
        }
        val days = (old?.days.orEmpty() + dateKey)
            .distinct()
            .sorted()
            .takeLast(HISTORY_DAYS)
        val daySet = days.toSet()
        val history = mutableMapOf<String, MutableMap<String, Int>>()
        old?.stations?.forEach { (stationId, values) ->
            val kept = values.filterKeys { it in daySet }.toMutableMap()
            if (kept.isNotEmpty()) history[stationId] = kept
        }
        rows.forEach { (stationId, price) ->
            history.getOrPut(stationId) { mutableMapOf() }[dateKey] = price.price.value
        }
        val pruned = history.mapValues { (_, values) -> values.toMap() }
            .filterValues { it.isNotEmpty() }
        file.writeBytes(
            gzip(
                PriceArchiveCodec.encodeHistory(
                    PriceArchiveHistory(
                        country = country.isoCode,
                        fuel = fuel.id,
                        generatedAt = now.toString(),
                        days = days,
                        stations = pruned,
                    ),
                ),
            ),
        )
    }
}

private fun toArchiveStation(station: Station): PriceArchiveStation = PriceArchiveStation(
    id = station.id.sourceId,
    brand = station.brand,
    name = station.name,
    address = station.address,
    city = station.city,
    province = station.province,
    postalCode = station.postalCode,
    regionId = station.regionId,
    latitude = station.location.latitude,
    longitude = station.location.longitude,
    is24h = station.is24h,
    openingHours = station.openingHours,
    prices = station.prices.associate { it.fuel.id to it.price.value },
)

private fun argument(args: Array<String>, name: String): String? {
    val index = args.indexOf(name)
    return if (index >= 0) args.getOrNull(index + 1) else null
}

private fun gzip(text: String): ByteArray {
    val output = ByteArrayOutputStream()
    GZIPOutputStream(output).use { it.write(text.toByteArray(Charsets.UTF_8)) }
    return output.toByteArray()
}

private fun gunzip(bytes: ByteArray): String =
    java.util.zip.GZIPInputStream(bytes.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }

private fun sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
