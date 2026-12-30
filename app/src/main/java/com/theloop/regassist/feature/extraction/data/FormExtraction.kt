package com.theloop.regassist.feature.extraction.data

import com.theloop.regassist.core.config.AppConfig
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.documents.data.DocumentDao
import com.theloop.regassist.feature.extraction.domain.DocumentExtractor
import com.theloop.regassist.feature.extraction.domain.ExtractedValue
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence
import com.theloop.regassist.feature.extraction.domain.ExtractionMerge
import com.theloop.regassist.feature.extraction.domain.withExtracted
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.domain.Form20Field
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Turns documents into Form 20 data. A document's values are read again whenever its text or type
 * changes; then every document's values are merged into its application's form, once documents
 * stop changing for a moment. Fields the person edited are never touched, and fields documents
 * disagree on are left blank for the person to choose.
 */
@Singleton
class FormExtraction internal constructor(
    private val documents: DocumentDao,
    private val values: ExtractionDao,
    private val applications: ApplicationRepository,
    private val config: () -> AppConfig,
    private val scope: CoroutineScope,
    private val clock: () -> Long,
    private val today: () -> LocalDate,
) {

    @Inject
    constructor(
        documents: DocumentDao,
        values: ExtractionDao,
        applications: ApplicationRepository,
        configs: ConfigRepository,
        @ApplicationScope scope: CoroutineScope,
    ) : this(documents, values, applications, { configs.config.value }, scope, System::currentTimeMillis, LocalDate::now)

    // The merge waiting to run for each application.
    private val pending = mutableMapOf<Long, Job>()
    private val mergeLock = Mutex()

    /** Reads [documentId]'s values again, replacing those read before, then merges its application. */
    suspend fun extract(documentId: Long) {
        val document = documents.get(documentId) ?: return
        val text = document.ocrText
        val type = document.detectedType
        val found = if (text == null || type == null) {
            emptyList()
        } else {
            val config = config()
            DocumentExtractor(config.extraction, config.catalog, today()).extract(documentId, type, text)
        }
        val now = clock()
        values.replace(documentId, found.map { it.toEntity(document.applicationId, now) })
        requestMerge(document.applicationId)
    }

    /**
     * Merges [applicationId]'s values into its form after [MERGE_DEBOUNCE_MS], or after the last of
     * several requests: adding, re-typing or deleting a batch of documents merges once. A
     * document's values go with it when it's deleted, so a merge after that drops them.
     */
    fun requestMerge(applicationId: Long) {
        synchronized(pending) {
            pending.remove(applicationId)?.cancel()
            lateinit var job: Job
            job = scope.launch {
                delay(MERGE_DEBOUNCE_MS)
                // From here a newer request waits for this merge rather than cancelling it.
                synchronized(pending) { if (pending[applicationId] === job) pending.remove(applicationId) }
                merge(applicationId)
            }
            pending[applicationId] = job
        }
    }

    private suspend fun merge(applicationId: Long) = mergeLock.withLock {
        val types = documents.getAll(applicationId).mapNotNull { doc -> doc.detectedType?.let { doc.id to it } }.toMap()
        val extracted = values.getAll(applicationId).mapNotNull { it.toValue() }
        val result = ExtractionMerge.merge(extracted, types, config().extraction.priority)
        applications.applyExtraction(applicationId) { form, edited -> form.withExtracted(result, edited) }
    }

    internal companion object {
        const val MERGE_DEBOUNCE_MS = 500L
    }
}

private fun ExtractedValue.toEntity(applicationId: Long, at: Long) = ExtractedValueEntity(
    applicationId = applicationId,
    field = field.key,
    value = value,
    documentId = documentId,
    confidence = confidence.name,
    extractedAt = at,
)

// A field or confidence renamed since the value was stored is skipped.
private fun ExtractedValueEntity.toValue(): ExtractedValue? {
    val field = Form20Field.entries.firstOrNull { it.key == field } ?: return null
    val confidence = ExtractionConfidence.entries.firstOrNull { it.name == confidence } ?: return null
    return ExtractedValue(field, value, documentId, confidence)
}
