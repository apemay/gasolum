/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.content.Context
import io.github.apemay.gasolum.core.domain.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.floor

/**
 * Management of the BRouter `.rd5` segments.
 *
 * The segments are 5°×5° tiles (not administrative regions). The name
 * follows the `W5_N40` pattern, which is computed from the coordinates.
 */
class SegmentManager(
    private val context: Context,
    private val endpoint: String = DEFAULT_ENDPOINT,
) {
    val segmentsDir: File
        get() = File(context.filesDir, "segments").apply { mkdirs() }

    fun tileName(point: GeoPoint): String {
        val lonTile = floor(point.longitude / 5.0).toInt() * 5
        val latTile = floor(point.latitude / 5.0).toInt() * 5
        val lonPrefix = if (lonTile < 0) "W" else "E"
        val latPrefix = if (latTile < 0) "S" else "N"
        return "$lonPrefix${abs(lonTile)}_$latPrefix${abs(latTile)}"
    }

    /** Tiles that cover the rectangle between origin and destination. */
    fun tilesFor(origin: GeoPoint, destination: GeoPoint): List<String> {
        val minLat = minOf(origin.latitude, destination.latitude)
        val maxLat = maxOf(origin.latitude, destination.latitude)
        val minLon = minOf(origin.longitude, destination.longitude)
        val maxLon = maxOf(origin.longitude, destination.longitude)
        val tiles = linkedSetOf<String>()
        var lat = floor(minLat / 5.0) * 5.0
        while (lat <= maxLat) {
            var lon = floor(minLon / 5.0) * 5.0
            while (lon <= maxLon) {
                tiles += tileName(GeoPoint(lat, lon))
                lon += 5.0
            }
            lat += 5.0
        }
        return tiles.toList()
    }

    fun isInstalled(tile: String): Boolean = File(segmentsDir, "$tile.rd5").let { it.exists() && it.length() > 0 }

    fun installedTiles(): List<String> =
        segmentsDir.listFiles { file -> file.name.endsWith(".rd5") }
            ?.map { it.nameWithoutExtension }
            ?.sorted()
            .orEmpty()

    fun installedBytes(): Long =
        installedTiles().sumOf { File(segmentsDir, "$it.rd5").length() }

    fun clearInstalled() {
        segmentsDir.listFiles { file ->
            file.name.endsWith(".rd5") || file.name.endsWith(".rd5.part")
        }?.forEach { it.delete() }
    }

    suspend fun download(tile: String, onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> }): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL("$endpoint$tile.rd5").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Gasolum/0.1 (+https://github.com/apemay/gasolum)")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) error("HTTP $code while downloading $tile")
                    val total = connection.contentLengthLong
                    val target = File(segmentsDir, "$tile.rd5")
                    val partial = File(segmentsDir, "$tile.rd5.part")
                    connection.inputStream.use { input ->
                        partial.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var downloaded = 0L
                            var read = input.read(buffer)
                            while (read >= 0) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                                read = input.read(buffer)
                            }
                        }
                    }
                    if (!partial.renameTo(target)) {
                        partial.delete()
                        error("Could not move segment $tile")
                    }
                } finally {
                    connection.disconnect()
                }
            }
        }

    companion object {
        const val DEFAULT_ENDPOINT = "https://brouter.de/brouter/segments4/"
    }
}
