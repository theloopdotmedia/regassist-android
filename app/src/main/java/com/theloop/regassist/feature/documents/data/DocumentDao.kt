package com.theloop.regassist.feature.documents.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    /** Oldest first, the order they were added. */
    @Query("SELECT * FROM documents WHERE applicationId = :applicationId ORDER BY addedAt, id")
    fun observe(applicationId: Long): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE applicationId = :applicationId")
    suspend fun getAll(applicationId: Long): List<DocumentEntity>

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    /** Puts documents back with their own ids, for undo. */
    @Insert
    suspend fun insertAll(documents: List<DocumentEntity>)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE documents SET detectedType = :type WHERE id = :id")
    suspend fun updateDetectedType(id: Long, type: String?)

    /** Every stored application, to tell which document folders still belong to one. */
    @Query("SELECT id FROM applications")
    suspend fun applicationIds(): List<Long>
}
