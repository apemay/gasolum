/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.search

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotonPlaceSearchTest {
    @Test
    fun `search sends the configured user agent`() = runBlocking {
        var sentUserAgent: String? = null
        val engine = MockEngine { request ->
            sentUserAgent = request.headers[HttpHeaders.UserAgent]
            respond(
                content = """{"features":[]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val userAgent = "Gasolum/9.9.9 (+https://github.com/apemay/gasolum)"
        val search = PhotonPlaceSearch(HttpClient(engine), userAgent)

        search.search("Valencia", limit = 5)

        assertEquals(userAgent, sentUserAgent)
    }
    @Test
    fun `parses house numbers and country code`() = runBlocking {
        val engine = MockEngine {
            respond(
                content = """
                    {"features":[{"type":"Feature","properties":{
                        "osm_type":"N","osm_id":1,"osm_key":"place","osm_value":"house",
                        "street":"Calle Mayor","housenumber":"12","city":"Valencia",
                        "countrycode":"ES"
                    },"geometry":{"type":"Point","coordinates":[-0.37,39.47]}}]}
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val search = PhotonPlaceSearch(
            HttpClient(engine),
            "Gasolum/9.9.9 (+https://github.com/apemay/gasolum)",
        )

        val result = search.search("Calle Mayor 12, Valencia", limit = 5).single()

        assertEquals("Calle Mayor, 12", result.name)
        assertEquals("Valencia", result.city)
        assertEquals("ES", result.countryCode)
    }

}
