/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.core.domain

import kotlin.time.Clock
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
import java.time.ZoneId

/** Outcome recorded for the latest refresh attempt of a country. */
enum class SourceAttemptResult {
    UPDATED,
    NOT_MODIFIED,
    FALLBACK,
    FAILED,
}

/** Stored state of a source's last download and last refresh attempt. */
data class SourceSnapshot(
    val country: Country,
    val fetchedAt: Instant,
    val officialUpdatedAt: Instant?,
    val etag: String?,
    val lastModified: String?,
    val stationCount: Int,
    /** When the official snapshot represented by the current data was verified. */
    val verifiedAt: Instant? = null,
    val lastAttemptAt: Instant? = null,
    val lastAttemptResult: SourceAttemptResult? = null,
    val lastAttemptMessage: String? = null,
    val origin: FetchOrigin? = null,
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
    private val clock: () -> Instant = { Clock.System.now() },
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
                        val message = error.message ?: "Refresh error"
                        recordFailure(country, snapshots.get(country), clock(), message)
                        RefreshReport.Failed(message)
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
        val attemptAt = clock()
        val outcome = try {
            source.fetch(
                PriceRequest(
                    etag = previous?.etag,
                    lastModified = previous?.lastModified,
                    regions = regions,
                    onProgress = onProgress,
                ),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val message = error.message ?: "Network error"
            recordFailure(country, previous, attemptAt, message)
            return@withContext RefreshReport.Failed(message)
        }
        when (outcome) {
            FetchOutcome.NotModified -> {
                val base = previous ?: SourceSnapshot(
                    country = country,
                    fetchedAt = attemptAt,
                    officialUpdatedAt = null,
                    etag = null,
                    lastModified = null,
                    stationCount = 0,
                )
                snapshots.save(
                    base.copy(
                        verifiedAt = if (previous != null) attemptAt else null,
                        lastAttemptAt = attemptAt,
                        lastAttemptResult = SourceAttemptResult.NOT_MODIFIED,
                        lastAttemptMessage = null,
                    ),
                )
                RefreshReport.NotModified
            }
            is FetchOutcome.Failed -> {
                recordFailure(country, previous, attemptAt, outcome.reason)
                RefreshReport.Failed(outcome.reason)
            }
            is FetchOutcome.Fetched -> {
                if (outcome.stations.isEmpty()) {
                    // Never turn a buggy/empty upstream response into an empty
                    // country: existing stations must remain usable.
                    recordFailure(country, previous, attemptAt, "Empty station list")
                    return@withContext RefreshReport.Failed("Empty station list")
                }
                if (regions.isEmpty()) {
                    stations.replaceCountry(country, outcome.stations)
                } else {
                    stations.upsertAll(outcome.stations)
                }
                val fallback = outcome.origin != FetchOrigin.OFFICIAL
                snapshots.save(
                    SourceSnapshot(
                        country = country,
                        fetchedAt = outcome.freshness.fetchedAt,
                        officialUpdatedAt = outcome.freshness.officialUpdatedAt,
                        etag = outcome.etag,
                        lastModified = outcome.lastModified,
                        stationCount = outcome.stations.size,
                        verifiedAt = outcome.freshness.verifiedAt,
                        lastAttemptAt = attemptAt,
                        lastAttemptResult = if (fallback) SourceAttemptResult.FALLBACK else SourceAttemptResult.UPDATED,
                        lastAttemptMessage = null,
                        origin = outcome.origin,
                    ),
                )
                // A fallback snapshot must not be written into today's price
                // history: its prices belong to the date the official source
                // actually represented.
                val historyDay = if (outcome.origin == FetchOrigin.OFFICIAL) {
                    today()
                } else {
                    java.time.Instant
                        .ofEpochMilli(outcome.freshness.verifiedAt.toEpochMilliseconds())
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate()
                }
                try {
                    history?.record(outcome.stations, historyDay)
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

    private suspend fun recordFailure(
        country: Country,
        previous: SourceSnapshot?,
        at: Instant,
        message: String,
    ) {
        val base = previous ?: SourceSnapshot(
            country = country,
            fetchedAt = at,
            officialUpdatedAt = null,
            etag = null,
            lastModified = null,
            stationCount = 0,
        )
        snapshots.save(
            base.copy(
                lastAttemptAt = at,
                lastAttemptResult = SourceAttemptResult.FAILED,
                lastAttemptMessage = message,
            ),
        )
    }
}
