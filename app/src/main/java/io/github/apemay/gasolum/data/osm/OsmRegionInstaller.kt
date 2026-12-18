/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.data.osm

import android.content.Context
import android.util.Log
import io.github.apemay.gasolum.core.domain.InstalledRegion
import io.github.apemay.gasolum.core.domain.OfflineRegion
import io.github.apemay.gasolum.core.domain.OfflineRegionStore
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.osm.OsmPbfExtractor
import io.github.apemay.gasolum.data.local.OsmPlaceDao
import io.github.apemay.gasolum.data.local.OsmPlaceEntity
import io.github.apemay.gasolum.data.local.OfflineRegionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.time.Clock

/**
 * Downloads an `.osm.pbf` from Geofabrik, extracts streets and municipalities
 * and indexes them in FTS4. Only **one** region is kept installed at a time:
 * installing another replaces the index (`.pbf` files are large, and so is the index).
 */
class OsmRegionInstaller(
    private val context: Context,
    private val dao: OsmPlaceDao,
    private val userAgent: String,
) : OfflineRegionStore, GeocodingRepository {

    private val extractor = OsmPbfExtractor()

    suspend fun install(
        region: OfflineRegion,
        onProgress: (Int) -> Unit = {},
        onBytes: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): Result<InstalledRegion> =
        withContext(Dispatchers.IO) {
            runCatching {
                val directory = File(context.filesDir, "osm").apply { mkdirs() }
                val pbf = File(directory, "${region.id}.pbf")
                val partial = File(directory, "${region.id}.pbf.part")
                Log.d(TAG, "download start ${region.id} heap=${heap()}")
                download(region.pbfUrl, partial, onProgress, onBytes)
                Log.d(TAG, "download end ${partial.length()} bytes heap=${heap()}")

                if (!partial.renameTo(pbf)) {
                    partial.delete()
                    error("Could not prepare the region file")
                }
                onProgress(DOWNLOAD_WEIGHT)
                Log.d(TAG, "extract start heap=${heap()}")
                val places = extractor.extract(pbf) { progress ->
                    val phaseFraction = (progress.phase - 1 + progress.fraction) / progress.phases
                    val span = 100 - DOWNLOAD_WEIGHT
                    onProgress(DOWNLOAD_WEIGHT + (phaseFraction * span).toInt())
                }
                Log.d(TAG, "extract done heap=${heap()}")
                dao.replacePlaces(
                    places.map {
                        OsmPlaceEntity(
                            name = it.name,
                            city = it.city,
                            kind = it.kind.name,
                            latitude = it.latitude,
                            longitude = it.longitude,
                        )
                    },
                )
                val installed = InstalledRegion(
                    regionId = region.id,
                    name = region.name,
                    installedAt = Clock.System.now(),
                    placeCount = places.size,
                    bytes = pbf.length(),
                )
                dao.saveRegion(
                    OfflineRegionEntity(
                        regionId = installed.regionId,
                        name = installed.name,
                        installedAt = installed.installedAt.toEpochMilliseconds(),
                        placeCount = installed.placeCount,
                        bytes = installed.bytes,
                    ),
                )
                pbf.delete()
                onProgress(100)
                Log.d(TAG, "install done ${places.size} places heap=${heap()}")
                installed
            }.onFailure {
                Log.e(TAG, "install failed for ${region.id}", it)
            }
        }

    private fun heap(): String {
        val runtime = java.lang.Runtime.getRuntime()
        val used = runtime.totalMemory() - runtime.freeMemory()
        return "used=${used / (1024 * 1024)}MB max=${runtime.maxMemory() / (1024 * 1024)}MB"
    }

    private suspend fun download(
        url: String,
        target: File,
        onProgress: (Int) -> Unit,
        onBytes: (Long, Long) -> Unit,
    ) {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code while downloading the region")
            val total = connection.contentLengthLong
            onBytes(0L, total)
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var downloaded = 0L
                    var nextReport = 1L * 1024 * 1024
                    var read = input.read(buffer)
                    while (read >= 0) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded >= nextReport) {
                            onBytes(downloaded, total)
                            nextReport += 1024 * 1024
                        }
                        if (total > 0) onProgress(((downloaded * DOWNLOAD_WEIGHT) / total).toInt())
                        read = input.read(buffer)
                    }
                    onBytes(downloaded, total)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun search(query: String, limit: Int, near: GeoPoint?): List<PlaceResult> {
        val match = toFtsQuery(query) ?: return emptyList()
        return dao.search(match, limit).map {
            PlaceResult(it.id, it.name, it.city, it.kind, it.latitude, it.longitude)
        }
    }

    override suspend fun placeCount(): Int = dao.placeCount()

    override suspend fun clear() = dao.clearAll()

    override suspend fun installed(): List<InstalledRegion> = dao.installedRegions().map {
        InstalledRegion(
            regionId = it.regionId,
            name = it.name,
            installedAt = kotlin.time.Instant.fromEpochMilliseconds(it.installedAt),
            placeCount = it.placeCount,
            bytes = it.bytes,
        )
    }

    override suspend fun save(region: InstalledRegion) {
        dao.saveRegion(
            OfflineRegionEntity(
                regionId = region.regionId,
                name = region.name,
                installedAt = region.installedAt.toEpochMilliseconds(),
                placeCount = region.placeCount,
                bytes = region.bytes,
            ),
        )
    }

    override suspend fun remove(regionId: String) {
        dao.deleteRegion(regionId)
        dao.clearPlaces()
    }

    /** Turns "calle alcala" into `calle* alcala*` and discards anything odd. */
    internal fun toFtsQuery(query: String): String? {
        val tokens = query.lowercase()
            .filter { it.isLetterOrDigit() || it.isWhitespace() }
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    private companion object {
        const val DOWNLOAD_WEIGHT = 70
        const val TAG = "OsmRegionInstaller"
    }
}
