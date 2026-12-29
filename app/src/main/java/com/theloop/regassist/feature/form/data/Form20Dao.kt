package com.theloop.regassist.feature.form.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface Form20Dao {
    /** Inserts with a new id, or with the entity's own id when restoring a deleted form. */
    @Insert
    suspend fun insert(form: Form20Entity): Long

    @Update
    suspend fun update(form: Form20Entity)

    @Query("SELECT * FROM forms WHERE id = :id")
    suspend fun get(id: Long): Form20Entity?

    @Query("SELECT * FROM forms ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Form20Entity>>

    @Query("DELETE FROM forms WHERE id = :id")
    suspend fun delete(id: Long)
}
