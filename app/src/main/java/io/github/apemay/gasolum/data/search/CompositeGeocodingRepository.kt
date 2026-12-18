// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.search

import io.github.apemay.gasolum.core.domain.GeoMath
import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.OfflineRegionCatalog
import io.github.apemay.gasolum.core.domain.GeoPoint
import io.github.apemay.gasolum.core.domain.PlaceResult
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.data.osm.OsmRegionInstaller

/**
 * Layered search so the user never needs to download a map to find a town:
 *
 * 1. the FTS4 index of the installed offline map, if there is one;
 * 2. the municipalities and addresses of the stations already stored;
 * 3. Photon (online) when the user keeps that option enabled.
 *
 * The first layer that returns something wins, so it stays cheap and offline
 * by default.
 */
class CompositeGeocodingRepository(
    private val offline: OsmRegionInstaller,
    private val stations: StationPlaceSearch,
    private val photon: PhotonPlaceSearch,
    private val settings: SettingsRepository,
) : GeocodingRepository {

    override suspend fun search(query: String, limit: Int, near: GeoPoint?): List<PlaceResult> {
        val term = query.trim()
        if (term.length < 2) return emptyList()

        val current = settings.current()
        val allowedCountries = if (current.searchOnlySelectedCountries) current.countries else null
        val variants = SearchText.variants(term)
        val offlineAllowed = if (allowedCountries == null) {
            true
        } else {
            val installedCountry = runCatching {
                offline.installed().firstOrNull()?.let { OfflineRegionCatalog.byId(it.regionId)?.country }
            }.getOrNull()
            installedCountry == null || installedCountry in allowedCountries
        }
        for (variant in variants) {
            if (!offlineAllowed) break
            val indexed = runCatching { offline.search(variant, limit) }.getOrDefault(emptyList())
            if (indexed.isNotEmpty()) return indexed
        }
        for (variant in variants) {
            val towns = runCatching {
                stations.search(variant, limit, allowedCountries)
            }.getOrDefault(emptyList())
            if (towns.isNotEmpty()) return towns
        }

        if (!current.onlineSearch) return emptyList()
        val allowedCodes = allowedCountries?.map { it.isoCode }?.toSet()
        // Photon ranks world-wide; ask for a wider set before applying the
        // country filter so a local street outside the top global results is
        // not discarded. The UI still receives at most [limit] items.
        val photonLimit = if (allowedCodes == null) limit else maxOf(limit * 5, 50)
        for (variant in variants) {
            val online = runCatching { photon.search(variant, photonLimit) }.getOrDefault(emptyList())
            val filtered = if (allowedCodes == null) {
                online
            } else {
                online.filter { it.countryCode in allowedCodes }
            }
            if (filtered.isNotEmpty()) {
                val ordered = if (near == null) {
                    filtered
                } else {
                    filtered.sortedBy { GeoMath.distanceMetres(near, it.point) }
                }
                return ordered.take(limit)
            }
        }
        return emptyList()
    }

    override suspend fun placeCount(): Int = offline.placeCount()

    override suspend fun clear() = offline.clear()
}
