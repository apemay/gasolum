/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
@file:OptIn(kotlin.time.ExperimentalTime::class)

package io.github.apemay.gasolum.data.repository

import io.github.apemay.gasolum.core.domain.Country
import io.github.apemay.gasolum.core.domain.FetchOrigin
import io.github.apemay.gasolum.core.domain.SnapshotStore
import io.github.apemay.gasolum.core.domain.SourceAttemptResult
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
            verifiedAt = entity.verifiedAt?.let { Instant.fromEpochMilliseconds(it) },
            lastAttemptAt = entity.lastAttemptAt?.let { Instant.fromEpochMilliseconds(it) },
            lastAttemptResult = entity.lastAttemptResult?.let {
                runCatching { SourceAttemptResult.valueOf(it) }.getOrNull()
            },
            lastAttemptMessage = entity.lastAttemptMessage,
            origin = entity.origin?.let { runCatching { FetchOrigin.valueOf(it) }.getOrNull() },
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
                verifiedAt = snapshot.verifiedAt?.toEpochMilliseconds(),
                lastAttemptAt = snapshot.lastAttemptAt?.toEpochMilliseconds(),
                lastAttemptResult = snapshot.lastAttemptResult?.name,
                lastAttemptMessage = snapshot.lastAttemptMessage,
                origin = snapshot.origin?.name,
            ),
        )
    }
}
