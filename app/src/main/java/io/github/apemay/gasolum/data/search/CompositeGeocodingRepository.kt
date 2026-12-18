// SPDX-License-Identifier: GPL-3.0-only
package io.github.apemay.gasolum.data.search

import io.github.apemay.gasolum.core.domain.GeocodingRepository
import io.github.apemay.gasolum.core.domain.OfflineRegionCatalog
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

    override suspend fun search(query: String, limit: Int): List<PlaceResult> {
        val term = query.trim()
        if (term.length < 2) return emptyList()

        val current = settings.current()
        val allowedCountries = if (current.searchOnlySelectedCountries) current.countries else null
        val indexed = if (allowedCountries == null) {
            runCatching { offline.search(term, limit) }.getOrDefault(emptyList())
        } else {
            val installedCountry = runCatching {
                offline.installed().firstOrNull()?.let { OfflineRegionCatalog.byId(it.regionId)?.country }
            }.getOrNull()
            if (installedCountry != null && installedCountry !in allowedCountries) {
                emptyList()
            } else {
                runCatching { offline.search(term, limit) }.getOrDefault(emptyList())
            }
        }
        if (indexed.isNotEmpty()) return indexed

        val towns = runCatching { stations.search(term, limit, allowedCountries) }.getOrDefault(emptyList())
        if (towns.isNotEmpty()) return towns

        if (!current.onlineSearch) return emptyList()
        val online = runCatching { photon.search(term, limit) }.getOrDefault(emptyList())
        if (allowedCountries == null) return online
        val allowedCodes = allowedCountries.map { it.isoCode }.toSet()
        return online.filter { it.countryCode in allowedCodes }
    }

    override suspend fun placeCount(): Int = offline.placeCount()

    override suspend fun clear() = offline.clear()
}
