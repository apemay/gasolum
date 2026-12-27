/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

/** Download progress for one price request. */
data class PriceProgress(
    val bytesRead: Long = 0,
    val totalBytes: Long? = null,
    val processing: Boolean = false,
    val processedItems: Int? = null,
    val totalItems: Int? = null,
)

/** Price download request. */
data class PriceRequest(
    /** Cache validator returned by the source last time. */
    val etag: String? = null,
    val lastModified: String? = null,
    /**
     * Regions of interest (MITECO province, district…). If empty, the source
     * decides: Spain downloads the national dump and the rest ignore it.
     */
    val regions: List<String> = emptyList(),
    val onProgress: (PriceProgress) -> Unit = {},
)

/** Where the stations returned by a source came from. */
enum class FetchOrigin {
    /** Current data from the official source. */
    OFFICIAL,

    /** An official historical dump used because the current one was empty. */
    OFFICIAL_HISTORY,

    /** The public price-archive branch used as a fallback. */
    ARCHIVE,
}

/** Result of downloading a price source. */
sealed interface FetchOutcome {
    /** The source responded 304 Not Modified. */
    data object NotModified : FetchOutcome

    data class Fetched(
        val stations: List<Station>,
        val freshness: DataFreshness,
        val etag: String? = null,
        val lastModified: String? = null,
        val origin: FetchOrigin = FetchOrigin.OFFICIAL,
    ) : FetchOutcome

    data class Failed(val reason: String, val cause: Throwable? = null) : FetchOutcome
}

interface PriceSource {
    val country: Country

    suspend fun fetch(request: PriceRequest = PriceRequest()): FetchOutcome
}

/** Where the comparison median for a station comes from. */
sealed interface PriceReferenceSource {
    /** Stations in the same country within a straight-line radius of the station. */
    data class Radius(val radiusMetres: Int) : PriceReferenceSource

    /** Stations on the route, identified by their station ids. */
    data class Route(val stationIds: List<StationId>) : PriceReferenceSource

    /** All stations of the same country. */
    data object Country : PriceReferenceSource
}

interface StationRepository {
    suspend fun upsertAll(stations: List<Station>)

    /** Replaces one country atomically; used for a full-country refresh. */
    suspend fun replaceCountry(country: Country, stations: List<Station>) {
        deleteByCountry(country)
        upsertAll(stations)
    }

    suspend fun nearby(center: GeoPoint, radiusMetres: Int, fuel: FuelType? = null): List<Station>

    suspend fun byIds(ids: List<StationId>): List<Station>

    suspend fun deleteByCountry(country: Country)

    /** Provinces/districts present in the database for a country. */
    suspend fun regionsFor(country: Country): List<String>

    /** Provinces/districts with stations within the given radius. */
    suspend fun regionsNear(center: GeoPoint, radiusMetres: Int, country: Country): List<String>

    /** All stored stations for the selected countries (to list without GPS). */
    suspend fun allFor(countries: Set<Country>): List<Station>

    /** Cut points for the three price tiers of a country and fuel (in thousandths). */
    suspend fun priceTiers(country: Country, fuel: FuelType): PriceTiers?

    /** One shared price scale across all selected countries. */
    suspend fun priceTiers(countries: Set<Country>, fuel: FuelType): PriceTiers?

    /**
     * Median of the stored official prices of the same fuel in the requested
     * context, excluding the station itself. Personal discounts are not applied
     * to this reference. Returns null when fewer than [minStations] comparable
     * stations exist, so the UI can avoid a misleading reference.
     */
    suspend fun referencePrice(
        station: Station,
        fuel: FuelType,
        source: PriceReferenceSource,
        minStations: Int = 5,
    ): Int?

    /** Deletes all downloaded data. */
    suspend fun deleteAll()
}
