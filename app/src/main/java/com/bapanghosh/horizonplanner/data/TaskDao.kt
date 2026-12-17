package com.bapanghosh.horizonplanner.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY day, CASE WHEN minute IS NULL THEN 1440 ELSE minute END, id")
    fun observeAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY day, CASE WHEN minute IS NULL THEN 1440 ELSE minute END, id")
    suspend fun all(): List<Task>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): Task?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    @Query("DELETE FROM tasks WHERE doneAt IS NOT NULL")
    suspend fun deleteDone(): Int
}
