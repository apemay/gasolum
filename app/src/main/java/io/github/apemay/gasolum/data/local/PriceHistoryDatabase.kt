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
 * Cached historical prices, kept apart from the current price cache so a
 * schema change or a price-cache reset does not silently erase the chart data.
 */
@Database(
    entities = [PriceHistoryEntity::class, HistoryFetchEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class PriceHistoryDatabase : RoomDatabase() {
    abstract fun priceHistoryDao(): PriceHistoryDao

    companion object {
        private const val NAME = "price_history.db"

        fun build(context: Context): PriceHistoryDatabase = Room.databaseBuilder(
            context.applicationContext,
            PriceHistoryDatabase::class.java,
            NAME,
        ).build()
    }
}
