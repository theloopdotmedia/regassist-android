package com.theloop.regassist.feature.extraction.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class ExtractionDao {

    @Query("SELECT * FROM extracted_values WHERE applicationId = :applicationId ORDER BY documentId, id")
    abstract suspend fun getAll(applicationId: Long): List<ExtractedValueEntity>

    /** Replaces everything read from [documentId] with [values]. */
    @Transaction
    open suspend fun replace(documentId: Long, values: List<ExtractedValueEntity>) {
        delete(documentId)
        insert(values)
    }

    @Query("DELETE FROM extracted_values WHERE documentId = :documentId")
    protected abstract suspend fun delete(documentId: Long)

    @Insert
    protected abstract suspend fun insert(values: List<ExtractedValueEntity>)
}
