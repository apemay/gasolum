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
}
