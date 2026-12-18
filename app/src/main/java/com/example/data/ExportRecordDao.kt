package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExportRecordDao {
    @Query("SELECT * FROM export_records ORDER BY exportedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ExportRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ExportRecord): Long

    @Query("DELETE FROM export_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
