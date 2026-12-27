@file:OptIn(kotlin.time.ExperimentalTime::class)

/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import kotlinx.datetime.Instant

/** Geographic point in WGS84. */
data class GeoPoint(val latitude: Double, val longitude: Double) {
    init {
        require(latitude in -90.0..90.0) { "Latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "Longitude out of range: $longitude" }
    }
}

/** Station identity: country + official source identifier. */
data class StationId(val country: Country, val sourceId: String)

/** Price of a fuel at a station. */
data class FuelPrice(
    val fuel: FuelType,
    val price: PriceMillesimal,
    val unit: PriceUnit,
    /** Date published by the source for that price, if any. */
    val officialUpdatedAt: Instant? = null,
    /** Set only on a projected station when a discount was applied. */
    val appliedDiscount: AppliedDiscount? = null,
)

/** Normalized fuel station. */
data class Station(
    val id: StationId,
    val brand: String,
    val name: String?,
    val address: String,
    val city: String,
    val province: String?,
    val postalCode: String?,
    /** Source province/district code (for partial refreshes). */
    val regionId: String? = null,
    val location: GeoPoint,
    val is24h: Boolean = false,
    val openingHours: String? = null,
    val prices: List<FuelPrice> = emptyList(),
) {
    fun priceOf(fuel: FuelType): FuelPrice? = prices.firstOrNull { it.fuel == fuel }
}

/** Official display name used by the app and favourite renaming. */
fun Station.officialName(): String = brand.ifBlank { name ?: city }

/**
 * Freshness of a source's data. Not all of them publish a per-station date:
 * Spain only provides the global dump date, so the UI must be able to show
 * "downloaded X ago" instead of "updated X ago".
 */
data class DataFreshness(
    val fetchedAt: Instant,
    val officialUpdatedAt: Instant? = null,
    /** When the official snapshot this data represents was last verified. */
    val verifiedAt: Instant = fetchedAt,
) {
    fun effectiveTimestamp(): Instant = officialUpdatedAt ?: fetchedAt
    fun ageSeconds(now: Instant): Long = (now - effectiveTimestamp()).inWholeSeconds
}


/** Cut points (in thousandths of a euro) for the five relative price bands. */
data class PriceTiers(
    val cuts: List<Int>,
) {
    /** 0 = cheapest band, 4 = most expensive band. */
    fun tierFor(price: Int): Int {
        cuts.forEachIndexed { index, cut ->
            if (price <= cut) return index
        }
        return cuts.size
    }

    companion object {
        /** Five equal-population bands; kept in the domain so final prices can be ranked too. */
        fun fromPrices(rawPrices: List<Int>): PriceTiers? {
            val prices = rawPrices.sorted()
            if (prices.isEmpty()) return null
            val last = prices.lastIndex
            val cuts = (1..4).map { part ->
                prices[((prices.size * part) / 5).coerceIn(0, last)]
            }
            return PriceTiers(cuts)
        }
    }
}
