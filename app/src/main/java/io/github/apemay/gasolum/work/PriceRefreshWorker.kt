/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.RefreshPricesUseCase
import io.github.apemay.gasolum.core.domain.SettingsRepository
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.StationRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * Periodic background refresh. It only updates countries that already have
 * downloaded data (it never triggers the first nationwide download on its own).
 * In Spain it refreshes at most [MAX_REGIONS] already stored provinces.
 */
class PriceRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params), KoinComponent {

    override suspend fun doWork(): Result {
        val refresher: RefreshPricesUseCase = get()
        val stations: StationRepository = get()
        val snapshots: SnapshotStore = get()
        val settings: SettingsRepository = get()

        for (country in settings.current().countries) {
            if (snapshots.get(country) == null) continue
            val regions = if (country == Country.ES) {
                stations.regionsFor(country).take(MAX_REGIONS)
            } else {
                emptyList()
            }
            runCatching { refresher.refresh(country, regions) }
        }
        return Result.success()
    }

    private companion object {
        const val MAX_REGIONS = 4
    }
}
