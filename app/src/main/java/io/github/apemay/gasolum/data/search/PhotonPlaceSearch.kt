// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.search

import io.github.apemay.gasolum.core.domain.PlaceResult
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Online fallback: [Photon](https://photon.komoot.io), a free OpenStreetMap
 * geocoder. Only used when the user keeps the online search enabled.
 */
class PhotonPlaceSearch(
    private val client: HttpClient,
    private val userAgent: String,
) {

    suspend fun search(query: String, limit: Int): List<PlaceResult> {
        val response = client.get("https://photon.komoot.io/api/") {
            header(HttpHeaders.UserAgent, userAgent)
            parameter("q", query)
            parameter("limit", limit)
        }
        if (!response.status.isSuccess()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(response.bodyAsText()).jsonObject }
            .getOrNull() ?: return emptyList()
        val features = root["features"]?.jsonArray ?: return emptyList()
        return features.mapNotNull { element ->
            val feature = element.jsonObject
            val props = feature["properties"]?.jsonObject ?: return@mapNotNull null
            val coordinates = feature["geometry"]?.jsonObject?.get("coordinates")?.jsonArray
                ?: return@mapNotNull null
            if (coordinates.size < 2) return@mapNotNull null
            val name = props["name"]?.jsonPrimitive?.content
            val street = props["street"]?.jsonPrimitive?.content
            val houseNumber = props["housenumber"]?.jsonPrimitive?.content
            val displayName = when {
                !houseNumber.isNullOrBlank() && !street.isNullOrBlank() -> "$street, $houseNumber"
                !name.isNullOrBlank() -> name
                !street.isNullOrBlank() -> street
                else -> return@mapNotNull null
            }
            PlaceResult(
                id = displayName.hashCode().toLong(),
                name = displayName,
                city = props["city"]?.jsonPrimitive?.content,
                kind = props["osm_value"]?.jsonPrimitive?.content ?: "OTHER",
                latitude = coordinates[1].jsonPrimitive.double,
                longitude = coordinates[0].jsonPrimitive.double,
                countryCode = props["countrycode"]?.jsonPrimitive?.content,
            )
        }
    }
}
