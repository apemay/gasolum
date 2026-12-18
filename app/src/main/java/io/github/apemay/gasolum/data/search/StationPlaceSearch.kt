// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.search

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.data.local.StationDao

/**
 * Searches the municipalities and addresses of the stations that are already
 * stored. Works from the first price refresh, without any offline map.
 */
class StationPlaceSearch(private val dao: StationDao) {

    suspend fun search(
        query: String,
        limit: Int,
        countries: Set<Country>? = null,
    ): List<PlaceResult> {
        val like = "%" + query.trim().replace("%", "\\%").replace("_", "\\_") + "%"
        val rows = if (countries == null) {
            dao.searchPlaceAggregates(like, limit)
        } else {
            dao.searchPlaceAggregates(like, limit, countries.map { it.isoCode })
        }
        return rows.map { row ->
            PlaceResult(
                id = (row.name + (row.province ?: "")).hashCode().toLong(),
                name = row.name,
                city = row.province,
                kind = "CITY",
                latitude = row.latitude,
                longitude = row.longitude,
                countryCode = row.country,
            )
        }
    }
}
