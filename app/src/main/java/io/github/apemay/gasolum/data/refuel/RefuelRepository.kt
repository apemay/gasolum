/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.refuel

import io.github.apemay.gasolum.core.domain.RefuelEntry
import kotlinx.coroutines.flow.Flow

interface RefuelRepository {
    val entries: Flow<List<RefuelEntry>>

    suspend fun all(): List<RefuelEntry>

    suspend fun add(entry: RefuelEntry): Long

    suspend fun update(entry: RefuelEntry)

    suspend fun delete(entry: RefuelEntry)

    suspend fun replaceAll(entries: List<RefuelEntry>)
}
