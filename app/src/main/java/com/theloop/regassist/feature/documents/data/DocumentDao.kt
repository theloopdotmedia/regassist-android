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

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: Long): DocumentEntity?

    /** Documents not read yet, or whose reading never finished. */
    @Query("SELECT id FROM documents WHERE ocrText IS NULL")
    suspend fun unreadIds(): List<Long>

    /** Saves what was read and recognised, keeping a type the user chose. */
    @Query(
        "UPDATE documents SET ocrText = :ocrText, maskedIdNumber = :maskedIdNumber, " +
            "detectedType = CASE WHEN typeSetManually THEN detectedType ELSE :type END, " +
            "detectionConfidence = CASE WHEN typeSetManually THEN detectionConfidence ELSE :confidence END " +
            "WHERE id = :id",
    )
    suspend fun saveRecognition(id: Long, ocrText: String, maskedIdNumber: String?, type: String, confidence: String?)

    @Query("UPDATE documents SET detectedType = :type, detectionConfidence = NULL, typeSetManually = 1 WHERE id = :id")
    suspend fun setTypeManually(id: Long, type: String)

    /** Marks the document to be read again. */
    @Query("UPDATE documents SET ocrText = NULL WHERE id = :id")
    suspend fun markUnread(id: Long)

    /** Every stored application, to tell which document folders still belong to one. */
    @Query("SELECT id FROM applications")
    suspend fun applicationIds(): List<Long>
}
