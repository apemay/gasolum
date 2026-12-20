/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.osm

import org.openstreetmap.osmosis.osmbinary.Fileformat
import org.openstreetmap.osmosis.osmbinary.Osmformat
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.InflaterInputStream

/**
 * Extracts streets, house-number addresses and places (`place=*`) from an
 * `.osm.pbf` in **three passes**:
 *
 * 1. *ways* with `highway` + `name`: the required node ids are stored;
 * 2. nodes: only coordinates for those ids are kept, and `place` tags are captured;
 * 3. *ways* again: centroid of each street.
 *
 * This way the memory peak is that of a set of ids (tens of MB) instead of the
 * coordinates of every node (hundreds of MB).
 */
class OsmPbfExtractor {

    fun extract(file: File, onProgress: (ExtractionProgress) -> Unit = {}): List<OsmPlace> {
        val requiredNodes = LongHashSet(1 shl 20)
        val totalBytes = file.length().coerceAtLeast(1)
        var ways = 0L

        fun report(phase: Int, bytes: Long, found: Int = 0) {
            onProgress(
                ExtractionProgress(
                    phase = phase,
                    processedWays = ways,
                    placesFound = found,
                    fraction = (bytes.toFloat() / totalBytes).coerceIn(0f, 1f),
                ),
            )
        }

        forEachBlock(file, onBytes = { report(1, it) }) { block ->
            for (group in block.primitivegroupList) {
                for (way in group.waysList) {
                    ways++
                    val isStreet = hasTag(block, way, HIGHWAY) && hasTag(block, way, NAME)
                    val isAddress = hasTag(block, way, ADDR_HOUSENUMBER)
                    if (!isStreet && !isAddress) continue
                    var ref = 0L
                    for (i in 0 until way.refsCount) {
                        ref += way.getRefs(i)
                        requiredNodes.add(ref)
                    }
                }
            }
        }
        report(1, totalBytes)

        val coordinates = LongLongMap(requiredNodes.size)
        val places = ArrayList<OsmPlace>(requiredNodes.size / 4)
        forEachBlock(file, onBytes = { report(2, it, places.size) }) { block ->
            for (group in block.primitivegroupList) {
                decodeDenseNodes(block, group.dense) { id, lat, lon, tags ->
                    if (requiredNodes.contains(id)) {
                        coordinates.put(id, pack(lat, lon))
                    }
                    val place = placeFrom(tags, lat, lon)
                    if (place != null) places.add(place)
                    addressFrom(tags, lat, lon)?.let { places.add(it) }
                }
                for (node in group.nodesList) {
                    val lat = 1e-9 * (block.latOffset + block.granularity * node.lat)
                    val lon = 1e-9 * (block.lonOffset + block.granularity * node.lon)
                    if (requiredNodes.contains(node.id)) coordinates.put(node.id, pack(lat, lon))
                    val tags = if (node.keysCount == 0) {
                        emptyMap()
                    } else {
                        buildMap {
                            for (i in 0 until node.keysCount) {
                                put(str(block, node.getKeys(i)), str(block, node.getVals(i)))
                            }
                        }
                    }
                    val place = placeFrom(tags, lat, lon)
                    if (place != null) places.add(place)
                    addressFrom(tags, lat, lon)?.let { places.add(it) }
                }
            }
        }
        report(2, totalBytes, places.size)

        var streets = 0L
        forEachBlock(file, onBytes = { report(3, it, places.size) }) { block ->
            for (group in block.primitivegroupList) {
                for (way in group.waysList) {
                    if (!hasTag(block, way, HIGHWAY) && !hasTag(block, way, ADDR_HOUSENUMBER)) continue
                    val tags = wayTags(block, way)
                    val centroid = centroid(way, coordinates) ?: continue
                    val name = tags[NAME]
                    if (hasTag(block, way, HIGHWAY) && name != null) {
                        places.add(
                            OsmPlace(
                                name = name,
                                city = tags[ADDR_CITY],
                                kind = PlaceKind.STREET,
                                latitude = centroid.first,
                                longitude = centroid.second,
                            ),
                        )
                        streets++
                    }
                    addressFrom(tags, centroid.first, centroid.second)?.let { places.add(it) }
                }
            }
        }
        report(3, totalBytes, places.size)
        return places.distinctBy { "${it.name.lowercase()}|${it.latitude}|${it.longitude}" }
    }

    internal fun addressFrom(tags: Map<String, String>, lat: Double, lon: Double): OsmPlace? {
        val number = tags[ADDR_HOUSENUMBER] ?: return null
        val street = tags[ADDR_STREET] ?: tags[ADDR_PLACE] ?: return null
        return OsmPlace(
            name = "$street $number",
            city = tags[ADDR_CITY] ?: tags[ADDR_TOWN] ?: tags[ADDR_VILLAGE],
            kind = PlaceKind.ADDRESS,
            latitude = lat,
            longitude = lon,
        )
    }

    private fun placeFrom(tags: Map<String, String>, lat: Double, lon: Double): OsmPlace? {
        val name = tags[NAME] ?: return null
        val place = tags[PLACE] ?: return null
        return OsmPlace(
            name = name,
            city = null,
            kind = when (place) {
                "city" -> PlaceKind.CITY
                "town" -> PlaceKind.TOWN
                "village" -> PlaceKind.VILLAGE
                "hamlet" -> PlaceKind.HAMLET
                "suburb" -> PlaceKind.SUBURB
                "locality" -> PlaceKind.LOCALITY
                "island" -> PlaceKind.ISLAND
                else -> PlaceKind.OTHER
            },
            latitude = lat,
            longitude = lon,
        )
    }

    private fun centroid(way: Osmformat.Way, coordinates: LongLongMap): Pair<Double, Double>? {
        var ref = 0L
        var latSum = 0.0
        var lonSum = 0.0
        var count = 0
        for (i in 0 until way.refsCount) {
            ref += way.getRefs(i)
            val packed = coordinates.get(ref) ?: continue
            val lat = unpackLat(packed)
            val lon = unpackLon(packed)
            latSum += lat
            lonSum += lon
            count++
        }
        if (count == 0) return null
        return (latSum / count) to (lonSum / count)
    }

    private fun decodeDenseNodes(
        block: Osmformat.PrimitiveBlock,
        dense: Osmformat.DenseNodes,
        consumer: (Long, Double, Double, Map<String, String>) -> Unit,
    ) {
        if (dense.idCount == 0) return
        var id = 0L
        var lat = 0L
        var lon = 0L
        var keyIndex = 0
        for (i in 0 until dense.idCount) {
            id += dense.getId(i)
            lat += dense.getLat(i)
            lon += dense.getLon(i)
            val latitude = 1e-9 * (block.latOffset + block.granularity * lat)
            val longitude = 1e-9 * (block.lonOffset + block.granularity * lon)
            var tags: Map<String, String> = emptyMap()
            if (dense.keysValsCount > 0) {
                val map = HashMap<String, String>(4)
                while (keyIndex < dense.keysValsCount && dense.getKeysVals(keyIndex) != 0) {
                    val key = dense.getKeysVals(keyIndex++)
                    val value = dense.getKeysVals(keyIndex++)
                    map[str(block, key)] = str(block, value)
                }
                keyIndex++
                tags = map
            }
            consumer(id, latitude, longitude, tags)
        }
    }

    private fun hasTag(block: Osmformat.PrimitiveBlock, way: Osmformat.Way, key: String): Boolean {
        for (i in 0 until way.keysCount) {
            if (str(block, way.getKeys(i)) == key) return true
        }
        return false
    }

    private fun wayTags(block: Osmformat.PrimitiveBlock, way: Osmformat.Way): Map<String, String> = buildMap {
        for (i in 0 until way.keysCount) {
            put(str(block, way.getKeys(i)), str(block, way.getVals(i)))
        }
    }

    private fun str(block: Osmformat.PrimitiveBlock, index: Int): String =
        block.stringtable.getS(index).toStringUtf8()

    private fun forEachBlock(
        file: File,
        onBytes: (Long) -> Unit = {},
        consumer: (Osmformat.PrimitiveBlock) -> Unit,
    ) {
        val counting = CountingInputStream(FileInputStream(file).buffered(BUFFER_SIZE))
        DataInputStream(counting).use { input ->
            while (true) {
                val headerLength = try {
                    readInt(input)
                } catch (_: EOFException) {
                    return
                }
                val header = Fileformat.BlobHeader.parseFrom(input.readNBytes(headerLength))
                val blob = Fileformat.Blob.parseFrom(input.readNBytes(header.datasize))
                if (header.type != "OSMData") continue
                val data: ByteArray = when {
                    blob.hasRaw() -> blob.raw.toByteArray()
                    blob.hasZlibData() -> InflaterInputStream(blob.zlibData.newInput()).use(InputStream::readBytes)
                    else -> continue
                }
                consumer(Osmformat.PrimitiveBlock.parseFrom(data))
                onBytes(counting.count)
            }
        }
    }

    private fun readInt(input: DataInputStream): Int {
        val b1 = input.read()
        if (b1 < 0) throw EOFException()
        return (b1 shl 24) or (input.readUnsignedByte() shl 16) or
            (input.readUnsignedByte() shl 8) or input.readUnsignedByte()
    }

    private fun pack(lat: Double, lon: Double): Long =
        (((lat * 1e7).toLong()) shl 32) or ((lon * 1e7).toLong() and 0xffffffffL)

    private fun unpackLat(packed: Long): Double = (packed shr 32).toDouble() / 1e7

    private fun unpackLon(packed: Long): Double = (packed and 0xffffffffL).toInt().toDouble() / 1e7

    private companion object {
        const val HIGHWAY = "highway"
        const val NAME = "name"
        const val PLACE = "place"
        const val ADDR_HOUSENUMBER = "addr:housenumber"
        const val ADDR_STREET = "addr:street"
        const val ADDR_PLACE = "addr:place"
        const val ADDR_CITY = "addr:city"
        const val ADDR_TOWN = "addr:town"
        const val ADDR_VILLAGE = "addr:village"
        const val BUFFER_SIZE = 1 shl 16
    }
}

private class CountingInputStream(input: InputStream) : FilterInputStream(input) {
    var count: Long = 0
        private set

    override fun read(): Int = super.read().also { if (it >= 0) count++ }

    override fun read(b: ByteArray, off: Int, len: Int): Int =
        super.read(b, off, len).also { if (it > 0) count += it }
}

/** Long set with open addressing (0 = empty; OSM ids start at 1). */
internal class LongHashSet(expected: Int) {
    private var keys = LongArray(nextPowerOfTwo(expected)) { 0L }
    private var mask = keys.size - 1
    var size: Int = 0
        private set

    fun add(key: Long): Boolean {
        var index = hash(key)
        while (keys[index] != 0L) {
            if (keys[index] == key) return false
            index = (index + 1) and mask
        }
        keys[index] = key
        size++
        if (size * 2 > keys.size) grow()
        return true
    }

    fun contains(key: Long): Boolean {
        var index = hash(key)
        while (keys[index] != 0L) {
            if (keys[index] == key) return true
            index = (index + 1) and mask
        }
        return false
    }

    private fun hash(key: Long): Int = ((key * 0x9E3779B97F4A7C15uL.toLong()) ushr 40).toInt() and mask

    private fun grow() {
        val old = keys
        keys = LongArray(old.size * 2)
        mask = keys.size - 1
        size = 0
        for (key in old) if (key != 0L) add(key)
    }

    private fun nextPowerOfTwo(value: Int): Int {
        var size = 16
        while (size < value.coerceAtLeast(16)) size = size shl 1
        return size
    }
}

/** Long→long map with open addressing. */
internal class LongLongMap(expected: Int) {
    private var keys = LongArray(nextPowerOfTwo(expected.coerceAtLeast(16))) { 0L }
    private var values = LongArray(keys.size)
    private var mask = keys.size - 1
    private var size = 0

    fun put(key: Long, value: Long) {
        var index = hash(key)
        while (keys[index] != 0L) {
            if (keys[index] == key) {
                values[index] = value
                return
            }
            index = (index + 1) and mask
        }
        keys[index] = key
        values[index] = value
        size++
        if (size * 2 > keys.size) grow()
    }

    fun get(key: Long): Long? {
        var index = hash(key)
        while (keys[index] != 0L) {
            if (keys[index] == key) return values[index]
            index = (index + 1) and mask
        }
        return null
    }

    private fun hash(key: Long): Int = ((key * 0x9E3779B97F4A7C15uL.toLong()) ushr 40).toInt() and mask

    private fun grow() {
        val oldKeys = keys
        val oldValues = values
        keys = LongArray(oldKeys.size * 2)
        values = LongArray(oldKeys.size * 2)
        mask = keys.size - 1
        size = 0
        for (i in oldKeys.indices) if (oldKeys[i] != 0L) put(oldKeys[i], oldValues[i])
    }

    private fun nextPowerOfTwo(value: Int): Int {
        var size = 16
        while (size < value) size = size shl 1
        return size
    }
}
