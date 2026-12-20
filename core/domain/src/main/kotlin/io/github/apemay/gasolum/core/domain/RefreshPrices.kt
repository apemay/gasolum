/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.domain

import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
    private val history: PriceHistoryRecorder? = null,
    private val today: () -> LocalDate = { LocalDate.now() },
) {
    /**
     * Refreshes several countries with bounded parallelism. Each country still
     * downloads, parses and stores independently, so a slow source does not
     * block the others.
     */
    suspend fun refreshAll(
        countries: Collection<Country>,
        regions: suspend (Country) -> List<String> = { emptyList() },
        concurrency: Int = 2,
        onProgress: (Country, PriceProgress) -> Unit = { _, _ -> },
    ): Map<Country, RefreshReport> = coroutineScope {
        val limit = Semaphore(concurrency.coerceAtLeast(1))
        val reports = countries.map { country ->
            async(Dispatchers.Default) {
                limit.withPermit {
                    runCatching {
                        refresh(country, regions(country)) { progress ->
                            onProgress(country, progress)
                        }
                    }.getOrElse { error ->
                        if (error is CancellationException) throw error
                        RefreshReport.Failed(error.message ?: "Refresh error")
                    }
                }
            }
        }.awaitAll()
        countries.zip(reports).toMap()
    }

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
                if (outcome.stations.isEmpty()) {
                    // Never turn a buggy/empty upstream response into an empty
                    // country: existing stations must remain usable.
                    return@withContext RefreshReport.Failed("Empty station list")
                }
                if (regions.isEmpty()) {
                    stations.replaceCountry(country, outcome.stations)
                } else {
                    stations.upsertAll(outcome.stations)
                }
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
                try {
                    history?.record(outcome.stations, today())
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // History is best-effort; a failed snapshot must not fail the
                    // price refresh that already succeeded.
                }
                RefreshReport.Updated(
                    stations = outcome.stations.size,
                    prices = outcome.stations.sumOf { it.prices.size },
                    freshness = outcome.freshness,
                )
            }
        }
    }
}
