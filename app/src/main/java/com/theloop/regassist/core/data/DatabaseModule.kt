package com.theloop.regassist.core.data

import android.content.Context
import androidx.room.Room
import com.theloop.regassist.feature.documents.data.DocumentDao
import com.theloop.regassist.feature.extraction.data.ExtractionDao
import com.theloop.regassist.feature.form.data.ApplicationDao
import com.theloop.regassist.feature.settings.data.DealerProfileDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** A scope that outlives screens, for writes that must finish after the user leaves. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        // The file keeps the app's earlier name, so existing installs keep their data.
        Room.databaseBuilder(context, AppDatabase::class.java, "regisure.db")
            .addMigrations(*ManualMigrations)
            .build()

    @Provides
    fun applicationDao(db: AppDatabase): ApplicationDao = db.applicationDao()

    @Provides
    fun documentDao(db: AppDatabase): DocumentDao = db.documentDao()

    @Provides
    fun dealerProfileDao(db: AppDatabase): DealerProfileDao = db.dealerProfileDao()

    @Provides
    fun extractionDao(db: AppDatabase): ExtractionDao = db.extractionDao()

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob())
}
