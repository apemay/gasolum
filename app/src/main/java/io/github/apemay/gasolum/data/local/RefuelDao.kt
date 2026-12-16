/*
 * Gasolum — Copyright (C) 2026 apemay
 * SPDX-License-Identifier: GPL-3.0-only
 */
package io.github.apemay.gasolum.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RefuelDao {
    @Query("SELECT * FROM refuels ORDER BY filled_at DESC")
    fun entries(): Flow<List<RefuelEntity>>

    @Query("SELECT * FROM refuels ORDER BY filled_at DESC")
    suspend fun all(): List<RefuelEntity>

    @Insert
    suspend fun insert(entry: RefuelEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<RefuelEntity>)

    @Update
    suspend fun update(entry: RefuelEntity)

    @Delete
    suspend fun delete(entry: RefuelEntity)

    @Query("DELETE FROM refuels")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(entries: List<RefuelEntity>) {
        deleteAll()
        insertAll(entries)
    }
}
