package com.wardy.knockwise.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {
    @Insert suspend fun insert(entity: RecordingEntity): Long
    @Update suspend fun update(entity: RecordingEntity)
    @Query("SELECT * FROM recordings WHERE id = :id") suspend fun get(id: Long): RecordingEntity?
    @Query("SELECT * FROM recordings WHERE id = :id") fun observe(id: Long): Flow<RecordingEntity?>
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC, id DESC") fun observeAll(): Flow<List<RecordingEntity>>
    @Query("DELETE FROM recordings WHERE id = :id") suspend fun delete(id: Long)
}
