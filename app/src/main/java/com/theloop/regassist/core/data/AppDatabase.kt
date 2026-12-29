package com.theloop.regassist.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.theloop.regassist.feature.form.data.Form20DraftDao
import com.theloop.regassist.feature.form.data.Form20DraftEntity

@Database(entities = [Form20DraftEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun form20DraftDao(): Form20DraftDao
}
