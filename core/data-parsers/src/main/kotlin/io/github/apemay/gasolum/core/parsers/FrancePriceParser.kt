/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.FuelPrice
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PriceMillesimal
import io.github.apemay.gasolum.core.domain.Station
import io.github.apemay.gasolum.core.domain.StationId
import io.github.apemay.gasolum.core.domain.defaultPriceUnit
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.Charset
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import kotlin.time.Instant

/**
 * Parser for the Roulez-Éco ZIP/XML (France).
 *
 * The XML is **ISO-8859-1** (not UTF-8), coordinates are integers multiplied by
 * 100,000, and each `<prix>` carries its own `maj` date. SAX is used so the 12 MB
 * are not loaded into memory.
 */
object FrancePriceParser {

    private val charset: Charset = Charsets.ISO_8859_1

    /** The endpoint returns a ZIP with a single XML inside. */
    fun parseZip(
        payload: ByteArray,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int?) -> Unit = { _, _ -> },
    ): ParsedPrices {
        ZipInputStream(ByteArrayInputStream(payload)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".xml", ignoreCase = true)) {
                    return parseXml(zip, fetchedAt, onProgress)
                }
                entry = zip.nextEntry
            }
        }
        throw IllegalArgumentException("The Roulez-Éco ZIP contains no XML")
    }

    fun parseXml(
        input: InputStream,
        fetchedAt: Instant,
        onProgress: (processed: Int, total: Int?) -> Unit = { _, _ -> },
    ): ParsedPrices {
        val handler = StationHandler(onProgress)
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        }
        val parser = factory.newSAXParser()
        parser.parse(InputSource(InputStreamReader(input, charset)), handler)
        onProgress(handler.stationCount, null)
        val freshness = DataFreshness(
            fetchedAt = fetchedAt,
            officialUpdatedAt = handler.stations.mapNotNull { it.lastOfficialUpdate }.maxOrNull(),
        )
        return ParsedPrices(handler.stations.map { it.build() }, freshness)
    }

    private class StationHandler(
        private val onProgress: (processed: Int, total: Int?) -> Unit,
    ) : DefaultHandler() {
        val stations = mutableListOf<StationBuilder>()
        private var processedStations = 0
        val stationCount: Int get() = processedStations
        private var current: StationBuilder? = null
        private var text = StringBuilder()
        private var capture: String? = null

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            text = StringBuilder()
            when (qName) {
                "pdv" -> {
                    processedStations++
                    if (processedStations % 500 == 0) onProgress(processedStations, null)
                    val id = attributes.getValue("id")?.toLongOrNull()
                    val lat = attributes.getValue("latitude")?.toIntOrNull()
                    val lon = attributes.getValue("longitude")?.toIntOrNull()
                    current = if (id != null && lat != null && lon != null) {
                        StationBuilder(id, lat, lon, attributes.getValue("cp"))
                    } else {
                        null
                    }
                }
                "adresse" -> capture = "address"
                "ville" -> capture = "city"
                "prix" -> current?.let { it.addPrice(attributes) }
                "horaires" -> if (attributes.getValue("automate-24-24") == "1") current?.is24h = true
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (capture != null) text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            val builder = current
            when (qName) {
                "adresse" -> builder?.address = text.toString().trim()
                "ville" -> builder?.city = text.toString().trim()
                "pdv" -> builder?.let { stations.add(it) }
            }
            capture = null
        }
    }

    private class StationBuilder(
        private val id: Long,
        private val lat: Int,
        private val lon: Int,
        private val postalCode: String?,
    ) {
        var address: String = ""
        var city: String = ""
        var is24h: Boolean = false
        var lastOfficialUpdate: Instant? = null
        private val prices = mutableListOf<FuelPrice>()

        fun addPrice(attributes: Attributes) {
            val fuel = attributes.getValue("id")?.toIntOrNull()?.let(FranceFuelIds::fuelFor)
                ?: attributes.getValue("nom")?.let(FranceFuelIds::fuelFor)
                ?: return
            val price = PriceMillesimal.parse(attributes.getValue("valeur"), decimalSeparator = '.') ?: return
            val updatedAt = DateTimeParsing.parseIso(attributes.getValue("maj"), Country.FR)
            val previous = lastOfficialUpdate
            if (updatedAt != null && (previous == null || updatedAt > previous)) {
                lastOfficialUpdate = updatedAt
            }
            prices.add(FuelPrice(fuel, price, fuel.defaultPriceUnit, updatedAt))
        }

        fun build(): Station = Station(
            id = StationId(Country.FR, id.toString()),
            brand = "",
            name = null,
            address = address,
            city = city,
            province = null,
            postalCode = postalCode,
            location = GeoPoint(latitude = lat / 100_000.0, longitude = lon / 100_000.0),
            is24h = is24h,
            openingHours = null,
            prices = prices,
        )
    }
}
