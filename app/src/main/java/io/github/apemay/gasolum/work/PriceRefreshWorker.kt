/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.StationRepository
import io.github.apemay.gasolum.data.refresh.PriceRefreshManager
import org.koin.core.component.KoinComponent
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import org.koin.core.component.get

/**
 * Periodic background refresh. It only updates countries that already have
 * downloaded data (it never triggers the first nationwide download on its own).
 * In Spain it refreshes at most [MAX_REGIONS] already stored provinces.
 */
@OptIn(ExperimentalTime::class)
class PriceRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    override suspend fun doWork(): Result {
        val refresher: PriceRefreshManager = get()
        val stations: StationRepository = get()
        val snapshots: SnapshotStore = get()
        val settings: SettingsRepository = get()
        val current = settings.current()
        val now = Clock.System.now()

        val dueCountries = mutableListOf<Country>()
        for (country in current.countries) {
            val snapshot = snapshots.get(country) ?: continue
            // Periodic work can be delayed or run early; do not fetch sooner
            // than the configured interval for this device. An empty snapshot
            // is always retried: it can only come from a bad upstream response.
            val lastAttempt = snapshot.lastAttemptAt
            if (snapshot.stationCount == 0 || lastAttempt == null ||
                (now - lastAttempt).inWholeMinutes >= current.refreshIntervalMinutes
            ) {
                dueCountries += country
            }
        }
        if (dueCountries.isEmpty()) return Result.success()
        val regionsByCountry = dueCountries.associateWith { country ->
            if (country == Country.ES) stations.regionsFor(country).take(MAX_REGIONS) else emptyList()
        }
        refresher.refreshAll(
            countries = dueCountries,
            regions = { country -> regionsByCountry[country].orEmpty() },
            concurrency = 2,
        )
        return Result.success()
    }

    private companion object {
        const val MAX_REGIONS = 4
    }
}
