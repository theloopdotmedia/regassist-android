package com.theloop.regassist

import android.app.Application
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.config.ConfigUpdateWorker
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.documents.data.DocumentRepository
import com.theloop.regassist.feature.documents.data.RecognitionQueue
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@HiltAndroidApp
class RegAssistApp : Application() {

    @Inject lateinit var config: Lazy<ConfigRepository>

    @Inject lateinit var documents: Lazy<DocumentRepository>

    @Inject lateinit var recognition: Lazy<RecognitionQueue>

    @Inject @field:ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        // Loading the config reads and parses files, so do it off the main thread before a screen needs it.
        appScope.launch(Dispatchers.IO) { config.get() }
        appScope.launch(Dispatchers.IO) {
            documents.get().deleteOrphanedFiles()
            // Picks up documents whose reading was cut short or ran out of retries.
            documents.get().unreadIds().forEach(recognition.get()::enqueue)
        }
        ConfigUpdateWorker.schedule(this)
    }
}
