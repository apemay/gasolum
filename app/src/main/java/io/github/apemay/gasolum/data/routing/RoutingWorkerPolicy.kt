/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.routing

import android.app.ActivityManager
import android.content.Context

/**
 * Chooses how many independent BRouter searches the device can run in
 * parallel. This only helps detours: a single base route still uses one
 * BRouter search, which is single-threaded.
 *
 * The RAM thresholds account for the fact that phones sold as 8 GB or 6 GB
 * report slightly less usable RAM.
 */
internal object RoutingWorkerPolicy {
    const val MAX_WORKERS = 4

    private const val HIGH_RAM_BYTES = 7_500_000_000L
    private const val MEDIUM_RAM_BYTES = 5_500_000_000L

    fun workerCountForDevice(context: Context): Int {
        val activityManager = runCatching {
            context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull() ?: return 2
        if (activityManager.isLowRamDevice) return 2
        val memoryInfo = ActivityManager.MemoryInfo()
        val ramBytes = runCatching {
            activityManager.getMemoryInfo(memoryInfo)
            memoryInfo.totalMem.takeIf { it > 0L }
        }.getOrNull()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        return workerCountForHardware(cores, ramBytes)
    }

    /** Pure policy helper so the thresholds can be unit-tested. */
    fun workerCountForHardware(cores: Int, totalRamBytes: Long?): Int {
        val safeCores = cores.coerceAtLeast(1)
        val requested = when {
            totalRamBytes != null &&
                totalRamBytes >= HIGH_RAM_BYTES &&
                safeCores >= 8 -> MAX_WORKERS
            totalRamBytes != null &&
                totalRamBytes >= MEDIUM_RAM_BYTES &&
                safeCores >= 6 -> 3
            else -> 2
        }
        return minOf(requested, safeCores)
    }
}
