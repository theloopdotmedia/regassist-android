package com.theloop.regassist.feature.documents.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.feature.application.ui.ApplicationRoute
import com.theloop.regassist.feature.documents.data.Document
import com.theloop.regassist.feature.documents.data.DocumentRecognizer
import com.theloop.regassist.feature.documents.data.DocumentRenderer
import com.theloop.regassist.feature.documents.data.DocumentRepository
import com.theloop.regassist.feature.documents.data.DocumentSource
import com.theloop.regassist.feature.documents.data.RecognitionQueue
import com.theloop.regassist.feature.documents.domain.ChecklistItem
import com.theloop.regassist.feature.documents.domain.DocumentImportException
import com.theloop.regassist.feature.documents.domain.ImportFailure
import com.theloop.regassist.feature.documents.domain.TypeOption
import com.theloop.regassist.feature.documents.domain.documentChecklist
import com.theloop.regassist.feature.documents.domain.typeLabel
import com.theloop.regassist.feature.documents.domain.typeOptions
import com.theloop.regassist.feature.extraction.data.FormExtraction
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A document with what it was detected as, labelled from the config; null until detected, or when
 * it's none of the config's types.
 */
data class DocumentItem(val document: Document, val typeLabel: String?)

/** How far a batch of files has got. */
data class ImportProgress(val done: Int, val total: Int)

/** A file that couldn't be added, and why. */
data class FailedFile(val name: String, val reason: ImportFailure)

data class DocumentsUiState(
    val isLoading: Boolean = true,
    /** The required documents, from the config. */
    val checklist: List<ChecklistItem> = emptyList(),
    val documents: List<DocumentItem> = emptyList(),
    /** Whether any document is still being read, so the checklist may not be final. */
    val isReading: Boolean = false,
    /** The types a document can be set to by hand. */
    val typeOptions: List<TypeOption> = emptyList(),
    /** Set while files are being copied in. */
    val progress: ImportProgress? = null,
    /** Shown until dismissed. */
    val failures: List<FailedFile> = emptyList(),
)

/** The documents of the application with [ApplicationRoute.applicationId]. */
@HiltViewModel
class DocumentsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documents: DocumentRepository,
    configs: ConfigRepository,
    private val renderer: DocumentRenderer,
    private val recognizer: DocumentRecognizer,
    private val recognition: RecognitionQueue,
    private val extraction: FormExtraction,
) : ViewModel() {

    private val applicationId: Long = checkNotNull(savedStateHandle[ApplicationRoute.APPLICATION_ID])

    private val imports = MutableStateFlow(Imports())

    // One batch at a time, so files picked while others copy queue behind them.
    private val importLock = Mutex()

    val uiState: StateFlow<DocumentsUiState> =
        combine(documents.observe(applicationId), configs.config, imports) { documents, config, imports ->
            DocumentsUiState(
                isLoading = false,
                checklist = documentChecklist(config.documents, documents.map { it.detectedType }),
                documents = documents.map { DocumentItem(it, typeLabel(config.documents, it.detectedType)) },
                isReading = documents.any { !it.isRead },
                typeOptions = typeOptions(config.documents),
                progress = imports.progress,
                failures = imports.failures,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DocumentsUiState())

    /** Copies in files picked with the system file picker. */
    fun onFilesPicked(uris: List<Uri>) = import(uris)

    /** Copies in a scan, then removes the scanner's own copy. */
    fun onScanned(pdf: Uri) = import(listOf(pdf), afterEach = documents::discardScan)

    /** Its values go with it, so the form is filled again from the others. */
    fun onDelete(document: Document) {
        viewModelScope.launch {
            documents.delete(document)
            extraction.requestMerge(applicationId)
        }
    }

    /** Sets the type by hand, from [DocumentsUiState.typeOptions] or Other. */
    fun onChangeType(document: Document, type: String) {
        viewModelScope.launch { recognizer.setType(document, type) }
    }

    /** Reads the document again; a type set by hand stays. */
    fun onReread(document: Document) {
        viewModelScope.launch {
            documents.markUnread(document.id)
            recognition.enqueue(document.id)
        }
    }

    fun onDismissFailures() {
        imports.update { it.copy(failures = emptyList()) }
    }

    suspend fun thumbnail(document: Document): Bitmap? = renderer.thumbnail(document)

    suspend fun page(document: Document, index: Int, width: Int): Bitmap? = renderer.page(document, index, width)

    private fun import(uris: List<Uri>, afterEach: suspend (Uri) -> Unit = {}) {
        if (uris.isEmpty()) return
        // A new batch replaces the last one's failures.
        imports.update { Imports(progress = it.progress.plus(uris.size)) }
        viewModelScope.launch {
            importLock.withLock {
                uris.forEach { uri ->
                    importOne(uri)
                    afterEach(uri)
                    imports.update { it.copy(progress = it.progress?.next()) }
                }
            }
        }
    }

    private suspend fun importOne(uri: Uri) {
        var source: DocumentSource? = null
        try {
            source = documents.source(uri)
            recognition.enqueue(documents.add(applicationId, source).id)
            extraction.requestMerge(applicationId)
        } catch (e: DocumentImportException) {
            val name = source?.name ?: uri.lastPathSegment ?: uri.toString()
            imports.update { it.copy(failures = it.failures + FailedFile(name, e.reason)) }
        }
    }

    private data class Imports(val progress: ImportProgress? = null, val failures: List<FailedFile> = emptyList())

    private fun ImportProgress?.plus(files: Int) = ImportProgress(this?.done ?: 0, (this?.total ?: 0) + files)

    // Cleared once the last file is done.
    private fun ImportProgress.next() = copy(done = done + 1).takeIf { it.done < it.total }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
