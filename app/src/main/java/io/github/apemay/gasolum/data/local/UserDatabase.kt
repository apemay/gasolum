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
 * User-owned records. Deliberately separate from the downloadable price cache:
 * cache tables may be rebuilt, while refuel history must survive updates.
 */
@Database(
    entities = [RefuelEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun refuelDao(): RefuelDao

    companion object {
        private const val NAME = "user.db"

        fun build(context: Context): UserDatabase = Room.databaseBuilder(
            context.applicationContext,
            UserDatabase::class.java,
            NAME,
        ).build()
    }
}
