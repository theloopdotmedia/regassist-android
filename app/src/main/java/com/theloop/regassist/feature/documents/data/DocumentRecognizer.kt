package com.theloop.regassist.feature.documents.data

import com.theloop.regassist.core.config.AppConfig
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.feature.documents.domain.DocumentClassifier
import com.theloop.regassist.feature.documents.domain.documentChecklist
import com.theloop.regassist.feature.extraction.data.FormExtraction
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import javax.inject.Inject

/**
 * Works out what each document is, reads its Form 20 values with [extract], and moves its
 * application on to review once every required document is there.
 */
class DocumentRecognizer internal constructor(
    private val documents: DocumentRepository,
    private val applications: ApplicationRepository,
    private val config: () -> AppConfig,
    private val readText: suspend (Document) -> String?,
    private val extract: suspend (documentId: Long) -> Unit,
) {

    @Inject
    constructor(
        documents: DocumentRepository,
        applications: ApplicationRepository,
        configs: ConfigRepository,
        processor: DocumentProcessor,
        extraction: FormExtraction,
    ) : this(documents, applications, { configs.config.value }, processor::read, extraction::extract)

    /**
     * Reads the document with [documentId] and saves its text and type; one that's been deleted is
     * skipped. Throws if the text couldn't be read, to try again later.
     */
    suspend fun recognise(documentId: Long) {
        val document = documents.get(documentId) ?: return
        // A file that can't be opened won't open next time either: it's saved as unrecognised.
        val text = readText(document).orEmpty()
        val config = config()
        documents.saveRecognition(documentId, text, DocumentClassifier(config.detection, config.documents).classify(text))
        extract(documentId)
        advanceIfComplete(document.applicationId)
    }

    /** Sets [document]'s type by hand. */
    suspend fun setType(document: Document, type: String) {
        documents.setTypeManually(document.id, type)
        // Another type has other rules, so its values are read again.
        extract(document.id)
        advanceIfComplete(document.applicationId)
    }

    private suspend fun advanceIfComplete(applicationId: Long) {
        val application = applications.get(applicationId) ?: return
        if (application.status != ApplicationStatus.DocumentsPending) return
        val checklist = documentChecklist(config().documents, documents.detectedTypes(applicationId))
        if (checklist.all { it.isPresent }) applications.setStatus(applicationId, ApplicationStatus.InReview)
    }
}
