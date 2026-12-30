package com.theloop.regassist.feature.form.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ApplicationWithHistory(
    @Embedded val application: ApplicationEntity,
    @Relation(parentColumn = "id", entityColumn = "applicationId")
    val history: List<StatusChangeEntity>,
)

@Dao
abstract class ApplicationDao {

    /** Inserts with a new id, or with the entity's own id when restoring, recording its first status. */
    @Transaction
    open suspend fun create(application: ApplicationEntity): Long {
        val id = insert(application)
        insert(StatusChangeEntity(applicationId = id, status = application.status, changedAt = application.updatedAt))
        return id
    }

    /** Puts a deleted application back with its whole history. */
    @Transaction
    open suspend fun restore(saved: ApplicationWithHistory) {
        insert(saved.application)
        saved.history.forEach { insert(it) }
    }

    @Transaction
    open suspend fun changeStatus(id: Long, status: String, at: Long) {
        updateStatus(id, status, at)
        insert(StatusChangeEntity(applicationId = id, status = status, changedAt = at))
    }

    /**
     * Reads the application and writes back what [change] makes of it, in one transaction, so
     * the form typed into and values from documents can't overwrite each other. Null leaves it.
     */
    @Transaction
    open suspend fun update(id: Long, change: (ApplicationEntity) -> ApplicationEntity?) {
        val current = getRow(id) ?: return
        change(current)?.let { updateRow(it) }
    }

    @Transaction
    @Query("SELECT * FROM applications WHERE id = :id")
    abstract suspend fun get(id: Long): ApplicationWithHistory?

    @Transaction
    @Query("SELECT * FROM applications WHERE id = :id")
    abstract fun observe(id: Long): Flow<ApplicationWithHistory?>

    @Transaction
    @Query("SELECT * FROM applications ORDER BY updatedAt DESC")
    abstract fun observeAll(): Flow<List<ApplicationWithHistory>>

    /** Also deletes its history and documents. */
    @Query("DELETE FROM applications WHERE id = :id")
    abstract suspend fun delete(id: Long)

    /** Deletes the application if it still has [blankForm] and [status], and no documents. */
    @Query(
        "DELETE FROM applications WHERE id = :id AND form = :blankForm AND status = :status " +
            "AND NOT EXISTS (SELECT 1 FROM documents WHERE applicationId = :id)",
    )
    abstract suspend fun deleteIfEmpty(id: Long, blankForm: String, status: String)

    @Insert
    protected abstract suspend fun insert(application: ApplicationEntity): Long

    @Insert
    protected abstract suspend fun insert(change: StatusChangeEntity)

    @Query("UPDATE applications SET status = :status, updatedAt = :at WHERE id = :id")
    protected abstract suspend fun updateStatus(id: Long, status: String, at: Long)

    @Query("SELECT * FROM applications WHERE id = :id")
    protected abstract suspend fun getRow(id: Long): ApplicationEntity?

    @Update
    protected abstract suspend fun updateRow(application: ApplicationEntity)
}
