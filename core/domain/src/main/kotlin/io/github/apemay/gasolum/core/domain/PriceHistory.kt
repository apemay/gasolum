/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.domain

import java.time.LocalDate

/**
 * Optional daily snapshot store. The refresh use case calls it after a
 * successful download so countries without an official history endpoint can
 * still build a history locally over time.
 */
interface PriceHistoryRecorder {
    suspend fun record(stations: List<Station>, day: LocalDate)
}
