/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StationEntity::class,
        PriceEntity::class,
        SourceSnapshotEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class StationsDatabase : RoomDatabase() {

    abstract fun stationDao(): StationDao

    companion object {
        private const val NAME = "gasolum.db"

        fun build(context: Context): StationsDatabase = Room.databaseBuilder(
            context.applicationContext,
            StationsDatabase::class.java,
            NAME,
        ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }
}
