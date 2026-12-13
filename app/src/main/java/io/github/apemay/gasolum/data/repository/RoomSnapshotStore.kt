/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.data.repository

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.SourceSnapshot
import io.github.apemay.gasolum.data.local.SourceSnapshotEntity
import io.github.apemay.gasolum.data.local.StationDao
import kotlin.time.Instant

class RoomSnapshotStore(private val dao: StationDao) : SnapshotStore {

    override suspend fun get(country: Country): SourceSnapshot? {
        val entity = dao.snapshot(country.isoCode) ?: return null
        return SourceSnapshot(
            country = country,
            fetchedAt = Instant.fromEpochMilliseconds(entity.fetchedAt),
            officialUpdatedAt = entity.officialUpdatedAt?.let { Instant.fromEpochMilliseconds(it) },
            etag = entity.etag,
            lastModified = entity.lastModified,
            stationCount = entity.stationCount,
        )
    }

    override suspend fun clear() = dao.deleteAllSnapshots()

    override suspend fun save(snapshot: SourceSnapshot) {
        dao.saveSnapshot(
            SourceSnapshotEntity(
                country = snapshot.country.isoCode,
                fetchedAt = snapshot.fetchedAt.toEpochMilliseconds(),
                officialUpdatedAt = snapshot.officialUpdatedAt?.toEpochMilliseconds(),
                etag = snapshot.etag,
                lastModified = snapshot.lastModified,
                stationCount = snapshot.stationCount,
            ),
        )
    }
}
