/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.refresh

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.PriceProgress
import io.github.apemay.gasolum.core.domain.RefreshPricesUseCase
import io.github.apemay.gasolum.core.domain.RefreshReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Aggregated progress of a price refresh, for the bar shown below the map. */
data class PriceRefreshUiState(
    val running: Boolean = false,
    val bytesRead: Long = 0,
    val totalBytes: Long? = null,
    val processing: Boolean = false,
    val processedItems: Int? = null,
    val totalItems: Int? = null,
)

/**
 * Serialises price refreshes and exposes one progress state to every screen.
 * This makes a refresh started from Settings visible on the map as well, and
 * avoids two simultaneous downloads when the user presses "Update now" twice
 * or opens the app while the periodic worker is already running.
 */
class PriceRefreshManager(private val refreshPrices: RefreshPricesUseCase) {

    private val _state = MutableStateFlow(PriceRefreshUiState())
    val state: StateFlow<PriceRefreshUiState> = _state.asStateFlow()

    private val mutex = Mutex()

    suspend fun refreshAll(
        countries: Collection<Country>,
        regions: suspend (Country) -> List<String> = { emptyList() },
        concurrency: Int = 2,
    ): Map<Country, RefreshReport> = mutex.withLock {
        val progressByCountry = mutableMapOf<Country, PriceProgress>()
        _state.value = PriceRefreshUiState(running = true)
        try {
            refreshPrices.refreshAll(
                countries = countries,
                regions = regions,
                concurrency = concurrency,
                onProgress = { country, progress ->
                    val snapshot = synchronized(progressByCountry) {
                        progressByCountry[country] = progress
                        progressByCountry.values.toList()
                    }
                    _state.value = aggregate(snapshot)
                },
            )
        } finally {
            _state.value = PriceRefreshUiState()
        }
    }

    private fun aggregate(progress: List<PriceProgress>): PriceRefreshUiState {
        if (progress.isEmpty()) return PriceRefreshUiState(running = true)
        val bytes = progress.sumOf { it.bytesRead }
        val totalBytes = progress
            .takeIf { list -> list.all { it.totalBytes != null } }
            ?.sumOf { it.totalBytes ?: 0L }
        val processed = progress.sumOf { it.processedItems ?: 0 }
        val totalItems = progress
            .takeIf { list -> list.all { it.totalItems != null } }
            ?.sumOf { it.totalItems ?: 0 }
        return PriceRefreshUiState(
            running = true,
            bytesRead = bytes,
            totalBytes = totalBytes,
            processing = progress.any { it.processing },
            processedItems = processed.takeIf { totalItems != null && totalItems > 0 },
            totalItems = totalItems?.takeIf { it > 0 },
        )
    }
}
