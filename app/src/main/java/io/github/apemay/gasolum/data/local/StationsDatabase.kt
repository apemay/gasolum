/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StationEntity::class,
        PriceEntity::class,
        SourceSnapshotEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class StationsDatabase : RoomDatabase() {

    abstract fun stationDao(): StationDao

    companion object {
        private const val NAME = "gasolum.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE source_snapshots ADD COLUMN verified_at INTEGER")
                db.execSQL("ALTER TABLE source_snapshots ADD COLUMN last_attempt_at INTEGER")
                db.execSQL("ALTER TABLE source_snapshots ADD COLUMN last_attempt_result TEXT")
                db.execSQL("ALTER TABLE source_snapshots ADD COLUMN last_attempt_message TEXT")
                db.execSQL("ALTER TABLE source_snapshots ADD COLUMN origin TEXT")
            }
        }

        fun build(context: Context): StationsDatabase = Room.databaseBuilder(
            context.applicationContext,
            StationsDatabase::class.java,
            NAME,
        ).addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}
