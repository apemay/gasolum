/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.core.parsers

import io.github.apemay.gasolum.core.domain.DataFreshness
import io.github.apemay.gasolum.core.domain.Station

/** Result of parsing a response from an official source. */
data class ParsedPrices(
    val stations: List<Station>,
    val freshness: DataFreshness,
    /** Rows read from the source (before grouping by station). */
    val rows: Int = stations.size,
)
