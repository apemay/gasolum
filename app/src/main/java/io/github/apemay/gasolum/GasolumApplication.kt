/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import io.github.apemay.gasolum.di.appModule
import io.github.apemay.gasolum.work.PriceRefreshWorker
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import java.util.concurrent.TimeUnit

class GasolumApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@GasolumApplication)
            modules(appModule)
        }
        // MapLibre must be initialised once per process before any MapView is
        // created. OpenFreeMap does not need a vendor API key.
        MapLibre.getInstance(this, "", WellKnownTileServer.MapLibre)
        schedulePriceRefresh()
    }

    /**
     * Minimal periodic refresh (WorkManager does not allow less than 15 minutes).
     * It only acts on countries that already have data.
     */
    private fun schedulePriceRefresh() {
        val request = PeriodicWorkRequestBuilder<PriceRefreshWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private companion object {
        const val WORK_NAME = "price-refresh"
    }
}
