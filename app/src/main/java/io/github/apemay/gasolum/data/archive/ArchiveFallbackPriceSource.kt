/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.archive

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOutcome
import io.github.apemay.gasolum.core.domain.PriceRequest
import io.github.apemay.gasolum.core.domain.PriceSource
import kotlinx.coroutines.CancellationException

/**
 * Tries the official source first. Only when it fails or returns an empty
 * dataset does it consult the optional public GitHub archive. A 304 response
 * means the local official data is still valid, so no archive download is made.
 */
class ArchiveFallbackPriceSource(
    private val official: PriceSource,
    private val archive: PriceArchiveClient,
) : PriceSource {
    override val country: Country = official.country

    override suspend fun fetch(request: PriceRequest): FetchOutcome {
        val primary = official.fetch(request)
        if (primary is FetchOutcome.NotModified) return primary
        if (primary is FetchOutcome.Fetched && primary.stations.isNotEmpty()) return primary
        val fallback = try {
            archive.latest(country)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        return fallback ?: primary
    }
}
