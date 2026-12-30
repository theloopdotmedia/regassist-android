package com.theloop.regassist.feature.documents.data

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Reads and recognises one document in the background, even after the app is closed; see [RecognitionQueue]. */
class DocumentRecognitionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1)
        val recognizer = EntryPointAccessors.fromApplication<RecognitionEntryPoint>(applicationContext).recognizer()
        return try {
            recognizer.recognise(documentId)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Only that it failed: the document's text is never logged.
            Log.w(TAG, "Couldn't read document $documentId", e)
            // Left unread when retries run out, so it's tried again when the app next starts.
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    // WorkManager creates workers itself, so the recognizer comes from Hilt this way.
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface RecognitionEntryPoint {
        fun recognizer(): DocumentRecognizer
    }

    internal companion object {
        const val KEY_DOCUMENT_ID = "documentId"
        private const val TAG = "DocumentRecognition"
        private const val MAX_RETRIES = 5
    }
}

/** Queues documents for [DocumentRecognitionWorker], one job per document. */
@Singleton
class RecognitionQueue @Inject constructor(@ApplicationContext private val context: Context) {

    /** Does nothing if the document is already queued or being read. */
    fun enqueue(documentId: Long) {
        val request = OneTimeWorkRequestBuilder<DocumentRecognitionWorker>()
            .setInputData(workDataOf(DocumentRecognitionWorker.KEY_DOCUMENT_ID to documentId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("recognise-document-$documentId", ExistingWorkPolicy.KEEP, request)
    }

    private companion object {
        const val BACKOFF_SECONDS = 30L
    }
}
