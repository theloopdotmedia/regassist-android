package com.theloop.regassist.core.config

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/** Checks for a new config in the background; see [schedule]. */
class ConfigUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors.fromApplication<ConfigEntryPoint>(applicationContext).configRepository()
        val failed = repository.refresh() == RefreshResult.Failed
        return if (failed && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    // WorkManager creates workers itself, so the repository comes from Hilt this way.
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ConfigEntryPoint {
        fun configRepository(): ConfigRepository
    }

    companion object {
        private const val ON_START_WORK = "config-on-start"
        private const val DAILY_WORK = "config-daily"
        private const val MAX_RETRIES = 3

        /** Checks once now and then once a day, each time only when there's a network. */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            val workManager = WorkManager.getInstance(context)
            workManager.enqueueUniqueWork(
                ON_START_WORK,
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<ConfigUpdateWorker>().setConstraints(constraints).build(),
            )
            workManager.enqueueUniquePeriodicWork(
                DAILY_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ConfigUpdateWorker>(1, TimeUnit.DAYS).setConstraints(constraints).build(),
            )
        }
    }
}
