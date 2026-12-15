/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.domain

import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Stored state of a source's last download. */
data class SourceSnapshot(
    val country: Country,
    val fetchedAt: Instant,
    val officialUpdatedAt: Instant?,
    val etag: String?,
    val lastModified: String?,
    val stationCount: Int,
)

interface SnapshotStore {
    suspend fun get(country: Country): SourceSnapshot?

    suspend fun save(snapshot: SourceSnapshot)

    suspend fun clear()
}

/** Result of a refresh as seen from the app. */
sealed interface RefreshReport {
    data object NotModified : RefreshReport

    data class Updated(
        val stations: Int,
        val prices: Int,
        val freshness: DataFreshness,
    ) : RefreshReport

    data class Failed(val reason: String) : RefreshReport
}

/**
 * Downloads, normalizes and stores the prices for a country.
 *
 * If no regions are given, the whole country is replaced; if regions are given
 * (MITECO provinces), only those are updated and the rest of the country is
 * kept.
 */
class RefreshPricesUseCase(
    private val sources: Map<Country, PriceSource>,
    private val stations: StationRepository,
    private val snapshots: SnapshotStore,
) {
    suspend fun refresh(
        country: Country,
        regions: List<String> = emptyList(),
        onProgress: (PriceProgress) -> Unit = {},
    ): RefreshReport = withContext(Dispatchers.Default) {
        val source = sources[country] ?: return@withContext RefreshReport.Failed("No source available for $country")
        val previous = snapshots.get(country)
        val outcome = source.fetch(
            PriceRequest(
                etag = previous?.etag,
                lastModified = previous?.lastModified,
                regions = regions,
                onProgress = onProgress,
            ),
        )
        when (outcome) {
            FetchOutcome.NotModified -> RefreshReport.NotModified
            is FetchOutcome.Failed -> RefreshReport.Failed(outcome.reason)
            is FetchOutcome.Fetched -> {
                if (regions.isEmpty()) {
                    stations.deleteByCountry(country)
                }
                stations.upsertAll(outcome.stations)
                snapshots.save(
                    SourceSnapshot(
                        country = country,
                        fetchedAt = outcome.freshness.fetchedAt,
                        officialUpdatedAt = outcome.freshness.officialUpdatedAt,
                        etag = outcome.etag,
                        lastModified = outcome.lastModified,
                        stationCount = outcome.stations.size,
                    ),
                )
                RefreshReport.Updated(
                    stations = outcome.stations.size,
                    prices = outcome.stations.sumOf { it.prices.size },
                    freshness = outcome.freshness,
                )
            }
        }
    }
}
