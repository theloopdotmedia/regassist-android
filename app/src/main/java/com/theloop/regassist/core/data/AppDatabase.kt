package com.theloop.regassist.core.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.theloop.regassist.feature.form.data.Form20DraftDao
import com.theloop.regassist.feature.form.data.Form20DraftEntity

@Database(
    entities = [Form20DraftEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun form20DraftDao(): Form20DraftDao
}
