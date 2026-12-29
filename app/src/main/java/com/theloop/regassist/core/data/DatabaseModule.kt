package com.theloop.regassist.core.data

import android.content.Context
import androidx.room.Room
import com.theloop.regassist.feature.form.data.Form20DraftDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "regisure.db").build()

    @Provides
    fun form20DraftDao(db: AppDatabase): Form20DraftDao = db.form20DraftDao()
}
