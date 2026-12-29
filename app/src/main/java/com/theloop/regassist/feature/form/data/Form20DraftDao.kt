package com.theloop.regassist.feature.form.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface Form20DraftDao {
    @Insert
    suspend fun insert(draft: Form20DraftEntity): Long

    @Update
    suspend fun update(draft: Form20DraftEntity)

    @Query("SELECT * FROM form20_drafts WHERE completed = 0 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun latestInProgress(): Form20DraftEntity?
}
