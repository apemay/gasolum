/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Downloaded map data: the offline address index and installed region metadata.
 * Kept apart from the price cache because the two are downloaded and rebuilt on
 * different schedules.
 */
@Database(
    entities = [
        OsmPlaceEntity::class,
        OsmPlaceFts::class,
        OfflineRegionEntity::class,
        OsmStationFacilitiesEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MapsDatabase : RoomDatabase() {
    abstract fun osmPlaceDao(): OsmPlaceDao

    abstract fun osmFacilitiesDao(): OsmFacilitiesDao

    companion object {
        private const val NAME = "maps.db"

        fun build(context: Context): MapsDatabase = Room.databaseBuilder(
            context.applicationContext,
            MapsDatabase::class.java,
            NAME,
        ).build()
    }
}
