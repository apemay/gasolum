/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.PriceRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.time.Instant

class HttpPriceSourceTest {

    private val fixedNow = Instant.parse("2026-12-12T15:30:00Z")
    private val testUserAgent = "Gasolum/9.9.9 (+https://github.com/apemay/gasolum)"

    private fun fixture(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream(name)).readBytes()

    private fun clientWith(engine: MockEngine) = HttpClient(engine)

    @Test
    fun `Spain requests the given province and returns stations`() = runBlocking {
        val urls = mutableListOf<String>()
        val engine = MockEngine { request ->
            urls += request.url.toString()
            respond(
                content = fixture("/fixtures/es_provincia.json"),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val source = HttpPriceSource(Country.ES, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(PriceRequest(regions = listOf("28")))

        assertTrue(result is FetchOutcome.Fetched)
        val fetched = result as FetchOutcome.Fetched
        assertEquals(2, fetched.stations.size)
        assertEquals(1, urls.size)
        assertTrue(urls.single().endsWith("/FiltroProvincia/28"), urls.single())
        assertEquals(fixedNow, fetched.freshness.fetchedAt)
    }

    @Test
    fun `Spain uses the national dump when no province is requested`() = runBlocking {
        val urls = mutableListOf<String>()
        val engine = MockEngine { request ->
            urls += request.url.toString()
            respond(fixture("/fixtures/es_provincia.json"), HttpStatusCode.OK)
        }
        val source = HttpPriceSource(Country.ES, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        source.fetch(PriceRequest())

        assertTrue(urls.single().endsWith("/EstacionesTerrestres/"), urls.single())
    }

    @Test
    fun `Spain falls back to the official history when the current dump is empty`() = runBlocking {
        val urls = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            urls += url
            if (url.contains("EstacionesTerrestresHist")) {
                respond(fixture("/fixtures/es_provincia.json"), HttpStatusCode.OK)
            } else {
                respond("""{"ListaEESSPrecio":[]}""", HttpStatusCode.OK)
            }
        }
        val source = HttpPriceSource(Country.ES, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(PriceRequest())

        assertTrue(result is FetchOutcome.Fetched)
        assertEquals(2, (result as FetchOutcome.Fetched).stations.size)
        assertEquals(2, urls.size)
        assertTrue(urls.first().endsWith("/EstacionesTerrestres/"))
        assertTrue(urls.last().contains("/EstacionesTerrestresHist/"))
    }

    @Test
    fun `Spain sends an identifying User-Agent`() = runBlocking {
        var userAgent: String? = null
        val engine = MockEngine { request ->
            userAgent = request.headers[HttpHeaders.UserAgent]
            respond(fixture("/fixtures/es_provincia.json"), HttpStatusCode.OK)
        }
        val source = HttpPriceSource(Country.ES, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        source.fetch(PriceRequest(regions = listOf("28")))

        assertEquals(testUserAgent, userAgent)
    }

    @Test
    fun `France sends validators and handles 304`() = runBlocking {
        var sentLastModified: String? = null
        var sentEtag: String? = null
        var sentUserAgent: String? = null
        val engine = MockEngine {
            sentLastModified = it.headers[HttpHeaders.IfModifiedSince]
            sentEtag = it.headers["If-None-Match"]
            sentUserAgent = it.headers[HttpHeaders.UserAgent]
            respond("", HttpStatusCode.NotModified)
        }
        val source = HttpPriceSource(Country.FR, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(
            PriceRequest(
                etag = "\"abc123\"",
                lastModified = "Sat, 12 Dec 2026 08:15:00 GMT",
            ),
        )

        assertEquals(FetchOutcome.NotModified, result)
        assertEquals("Sat, 12 Dec 2026 08:15:00 GMT", sentLastModified)
        assertEquals("\"abc123\"", sentEtag)
        assertEquals(testUserAgent, sentUserAgent)
    }

    @Test
    fun `France downloads the archive and stores Last-Modified`() = runBlocking {
        val zipped = zipOf(fixture("/fixtures/fr_instantane.xml"))
        val engine = MockEngine {
            respond(
                content = zipped,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.LastModified, "Sat, 12 Dec 2026 08:15:00 GMT"),
            )
        }
        val source = HttpPriceSource(Country.FR, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(PriceRequest())

        assertTrue(result is FetchOutcome.Fetched)
        val fetched = result as FetchOutcome.Fetched
        assertEquals(2, fetched.stations.size)
        assertEquals("Sat, 12 Dec 2026 08:15:00 GMT", fetched.lastModified)
    }

    @Test
    fun `Portugal pages until rows are exhausted`() = runBlocking {
        val requestedPages = mutableListOf<String>()
        val engine = MockEngine { request ->
            val page = request.url.parameters["pagina"]
            requestedPages += page.orEmpty()
            if (page == "1") {
                respond(
                    content = """{"status":true,"resultado":[
                        {"Id":1,"Nome":"A","Preco":"1,500 €","Combustivel":"Gasóleo simples","DataAtualizacao":"2026-12-12 09:00","Latitude":40.1,"Longitude":-7.1,"Quantidade":3},
                        {"Id":1,"Nome":"A","Preco":"1,600 €","Combustivel":"Gasolina simples 95","DataAtualizacao":"2026-12-12 09:00","Latitude":40.1,"Longitude":-7.1,"Quantidade":3}
                    ]}""",
                    status = HttpStatusCode.OK,
                )
            } else {
                respond(
                    content = """{"status":true,"resultado":[
                        {"Id":2,"Nome":"B","Preco":"0,900 €","Combustivel":"GPL Auto","DataAtualizacao":"2026-12-12 09:00","Latitude":40.2,"Longitude":-7.2,"Quantidade":3}
                    ]}""",
                    status = HttpStatusCode.OK,
                )
            }
        }
        val source = HttpPriceSource(Country.PT, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(PriceRequest())

        assertTrue(result is FetchOutcome.Fetched)
        val fetched = result as FetchOutcome.Fetched
        assertEquals(2, fetched.stations.size)
        assertEquals(listOf("1", "2"), requestedPages)
    }

    @Test
    fun `an HTTP error becomes Failed`() = runBlocking {
        val engine = MockEngine { respond("nope", HttpStatusCode.ServiceUnavailable) }
        val source = HttpPriceSource(Country.FR, clientWith(engine), userAgent = testUserAgent, clock = { fixedNow })

        val result = source.fetch(PriceRequest())

        assertTrue(result is FetchOutcome.Failed)
    }

    @Test
    fun `the URL override is respected`() = runBlocking {
        val urls = mutableListOf<String>()
        val engine = MockEngine {
            urls += it.url.toString()
            respond(fixture("/fixtures/es_provincia.json"), HttpStatusCode.OK)
        }
        val source = HttpPriceSource(
            Country.ES,
            clientWith(engine),
            userAgent = testUserAgent,
            overridesProvider = { SourceOverrides(spain = "https://mi.espejo.example/{provinceId}.json") },
            clock = { fixedNow },
        )

        source.fetch(PriceRequest(regions = listOf("28")))

        assertEquals("https://mi.espejo.example/28.json", urls.single())
    }

    private fun zipOf(xml: ByteArray): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("PrixCarburants_instantane.xml"))
            zip.write(xml)
            zip.closeEntry()
        }
    }.toByteArray()
}
