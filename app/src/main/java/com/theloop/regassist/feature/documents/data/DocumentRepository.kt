package com.theloop.regassist.feature.documents.data

import android.net.Uri
import com.theloop.regassist.feature.documents.domain.AadhaarMasking
import com.theloop.regassist.feature.documents.domain.Classification
import com.theloop.regassist.feature.documents.domain.DetectionConfidence
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.DocumentImportException
import com.theloop.regassist.feature.documents.domain.ImportFailure
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** A document attached to an application. */
data class Document(
    val id: Long,
    val applicationId: Long,
    val filePath: String,
    val mimeType: String,
    val pageCount: Int,
    /** See [com.theloop.regassist.feature.documents.domain.DocumentTypes]; null until detected. */
    val detectedType: String?,
    val detectionConfidence: DetectionConfidence?,
    val typeSetManually: Boolean,
    /** Whether its text has been read; until then it's being read. */
    val isRead: Boolean,
    val addedAt: Long,
) {
    val isPdf: Boolean get() = mimeType == DocumentFiles.PDF

    /** Pages past [MAX_READ_PAGES], which aren't read. */
    val pagesSkipped: Int get() = (pageCount - MAX_READ_PAGES).coerceAtLeast(0)

    companion object {
        const val MAX_READ_PAGES = 10
    }
}

class DocumentRepository internal constructor(
    private val dao: DocumentDao,
    private val files: DocumentFileStore,
    private val clock: () -> Long,
) {

    @Inject
    constructor(dao: DocumentDao, files: DocumentFileStore) : this(dao, files, System::currentTimeMillis)

    /** [applicationId]'s documents, oldest first. */
    fun observe(applicationId: Long): Flow<List<Document>> =
        dao.observe(applicationId).map { rows -> rows.map { it.toDocument() } }

    /** The picked or scanned file at [uri], to [add]. Throws [DocumentImportException] if it can't be read. */
    fun source(uri: Uri): DocumentSource = try {
        files.source(uri)
    } catch (e: SecurityException) {
        throw DocumentImportException(ImportFailure.Unreadable, e)
    }

    /** Copies [source] in and records it. Throws [DocumentImportException] if it can't be added. */
    suspend fun add(applicationId: Long, source: DocumentSource): Document {
        val stored = files.import(applicationId, source)
        // Once the file is copied, finish recording it even if the screen closes, or it would be orphaned.
        return withContext(NonCancellable) {
            val entity = DocumentEntity(
                applicationId = applicationId,
                filePath = stored.path,
                mimeType = stored.mimeType,
                pageCount = stored.pageCount,
                detectedType = null,
                detectionConfidence = null,
                typeSetManually = false,
                ocrText = null,
                maskedIdNumber = null,
                addedAt = clock(),
            )
            val id = try {
                dao.insert(entity)
            } catch (e: Exception) {
                // Most likely the application was deleted meanwhile.
                files.delete(stored.path)
                throw DocumentImportException(ImportFailure.StorageFailed, e)
            }
            entity.copy(id = id).toDocument()
        }
    }

    /** Removes the scanner's own copy of a scan once it's been added, so it doesn't linger in the cache. */
    suspend fun discardScan(uri: Uri) = files.discardCached(uri)

    /** Removes the document and its file. */
    suspend fun delete(document: Document) {
        dao.delete(document.id)
        files.delete(document.filePath)
    }

    suspend fun get(id: Long): Document? = dao.get(id)?.toDocument()

    /** Documents still to be read, including any whose reading never finished. */
    suspend fun unreadIds(): List<Long> = dao.unreadIds()

    /** The detected types of [applicationId]'s documents, null for any not detected yet. */
    suspend fun detectedTypes(applicationId: Long): List<String?> = dao.getAll(applicationId).map { it.detectedType }

    /**
     * Saves the document's [text] and what it was recognised as, keeping a type the user chose.
     * Aadhaar numbers are masked here, so the full number never reaches the database.
     */
    suspend fun saveRecognition(id: Long, text: String, classification: Classification) {
        val masked = AadhaarMasking.mask(text)
        dao.saveRecognition(id, masked.text, masked.maskedIdNumber, classification.type, classification.confidence?.name)
    }

    /** Sets the type by hand; reading the document again won't change it. */
    suspend fun setTypeManually(id: Long, type: String) = dao.setTypeManually(id, type)

    /** Marks the document to be read again. */
    suspend fun markUnread(id: Long) = dao.markUnread(id)

    /** The rows of [applicationId]'s documents, kept while its deletion can still be undone. */
    suspend fun snapshot(applicationId: Long): List<DocumentEntity> = dao.getAll(applicationId)

    /** Puts back rows from [snapshot] once their application is restored. Their files were never removed. */
    suspend fun restore(rows: List<DocumentEntity>) {
        if (rows.isNotEmpty()) dao.insertAll(rows)
    }

    /** Removes the files of a deleted application, once its deletion can no longer be undone. */
    suspend fun deleteFiles(applicationId: Long) = files.deleteApplication(applicationId)

    /**
     * Removes folders of applications that no longer exist, left when the app closed while a
     * deletion could still be undone. Run at start-up, when no undo is pending.
     */
    suspend fun deleteOrphanedFiles() {
        // Folders first: one created after this list was taken belongs to an application that exists.
        val stored = files.storedApplicationIds()
        if (stored.isEmpty()) return
        val existing = dao.applicationIds().toSet()
        stored.filterNot { it in existing }.forEach { files.deleteApplication(it) }
    }
}

private fun DocumentEntity.toDocument() = Document(
    id = id,
    applicationId = applicationId,
    filePath = filePath,
    mimeType = mimeType,
    pageCount = pageCount,
    detectedType = detectedType,
    detectionConfidence = DetectionConfidence.entries.firstOrNull { it.name == detectionConfidence },
    typeSetManually = typeSetManually,
    isRead = ocrText != null,
    addedAt = addedAt,
)
