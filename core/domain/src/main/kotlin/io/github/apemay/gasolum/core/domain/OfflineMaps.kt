/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.domain

import kotlin.time.Instant

/** Downloadable region from the static catalogue (official Geofabrik extracts). */
data class OfflineRegion(
    val id: String,
    val name: String,
    val country: Country,
    val pbfUrl: String,
    val approxSizeMb: Int,
)

/** Region already installed on the device. */
data class InstalledRegion(
    val regionId: String,
    val name: String,
    val installedAt: Instant,
    val placeCount: Int,
    val bytes: Long,
)

/** Result of the offline address search. */
data class PlaceResult(
    val id: Long,
    val name: String,
    val city: String?,
    val kind: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String? = null,
) {
    val point: GeoPoint get() = GeoPoint(latitude, longitude)
}

interface GeocodingRepository {
    suspend fun search(
        query: String,
        limit: Int = 20,
        near: GeoPoint? = null,
    ): List<PlaceResult>

    suspend fun placeCount(): Int

    suspend fun clear()
}

interface OfflineRegionStore {
    suspend fun installed(): List<InstalledRegion>

    suspend fun save(region: InstalledRegion)

    suspend fun remove(regionId: String)
}

/**
 * Catalogue of Geofabrik extracts. Static on purpose: there is no own server
 * and no lists to keep updated in real time. The `-latest` URLs are updated
 * daily on Geofabrik.
 */
object OfflineRegionCatalog {

    private const val GEOFABRIK = "https://download.geofabrik.de"

    private fun spain(id: String, name: String, path: String, sizeMb: Int) = OfflineRegion(
        id = "es-$id",
        name = name,
        country = Country.ES,
        pbfUrl = "$GEOFABRIK/europe/spain/$path-latest.osm.pbf",
        approxSizeMb = sizeMb,
    )

    private fun france(id: String, name: String, sizeMb: Int) = OfflineRegion(
        id = "fr-$id",
        name = name,
        country = Country.FR,
        pbfUrl = "$GEOFABRIK/europe/france/$id-latest.osm.pbf",
        approxSizeMb = sizeMb,
    )

    val regions: List<OfflineRegion> = listOf(
        spain("madrid", "Madrid", "madrid", 86),
        spain("andalucia", "Andalucía", "andalucia", 199),
        spain("cataluna", "Cataluña", "cataluna", 275),
        spain("valencia", "Comunidad Valenciana", "valencia", 180),
        spain("galicia", "Galicia", "galicia", 130),
        spain("castilla-y-leon", "Castilla y León", "castilla-y-leon", 190),
        spain("castilla-la-mancha", "Castilla-La Mancha", "castilla-la-mancha", 175),
        spain("murcia", "Murcia", "murcia", 70),
        spain("aragon", "Aragón", "aragon", 120),
        spain("pais-vasco", "País Vasco", "pais-vasco", 60),
        spain("navarra", "Navarra", "navarra", 45),
        spain("la-rioja", "La Rioja", "la-rioja", 25),
        spain("asturias", "Asturias", "asturias", 55),
        spain("cantabria", "Cantabria", "cantabria", 45),
        spain("extremadura", "Extremadura", "extremadura", 100),
        spain("islas-baleares", "Islas Baleares", "islas-baleares", 40),
        OfflineRegion(
            id = "es-canarias",
            name = "Canarias",
            country = Country.ES,
            pbfUrl = "$GEOFABRIK/africa/canary-islands/canary-islands-latest.osm.pbf",
            approxSizeMb = 45,
        ),
        spain("ceuta", "Ceuta", "ceuta", 3),
        spain("melilla", "Melilla", "melilla", 3),
        OfflineRegion(
            id = "pt-portugal",
            name = "Portugal",
            country = Country.PT,
            pbfUrl = "$GEOFABRIK/europe/portugal/portugal-latest.osm.pbf",
            approxSizeMb = 430,
        ),
        france("ile-de-france", "Île-de-France", 341),
        france("rhone-alpes", "Rhône-Alpes", 535),
        france("provence-alpes-cote-d-azur", "Provence-Alpes-Côte d’Azur", 375),
        france("midi-pyrenees", "Midi-Pyrénées", 349),
        france("aquitaine", "Aquitaine", 300),
        france("bretagne", "Bretagne", 220),
        france("languedoc-roussillon", "Languedoc-Roussillon", 250),
    )

    fun byId(id: String): OfflineRegion? = regions.firstOrNull { it.id == id }
}
