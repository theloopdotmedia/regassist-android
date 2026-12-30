package com.theloop.regassist.feature.documents.data

import com.theloop.regassist.feature.form.data.FakeApplicationDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [DocumentDao] that behaves like Room for the queries the app uses. Given [applications],
 * it checks the foreign key like Room does; see [linkedDaos] for the cascade.
 */
internal class FakeDocumentDao(private val applications: () -> FakeApplicationDao? = { null }) : DocumentDao {
    private val documents = MutableStateFlow(emptyList<DocumentEntity>())
    val rows: List<DocumentEntity> get() = documents.value

    /** Fails the next insert, as a database error would. */
    var failNextInsert = false

    override fun observe(applicationId: Long): Flow<List<DocumentEntity>> =
        documents.map { rows -> rows.filter { it.applicationId == applicationId }.sortedWith(compareBy({ it.addedAt }, { it.id })) }

    override suspend fun getAll(applicationId: Long) = rows.filter { it.applicationId == applicationId }

    override suspend fun insert(document: DocumentEntity): Long {
        if (failNextInsert) {
            failNextInsert = false
            error("Insert failed")
        }
        checkApplication(document.applicationId)
        val id = (rows.maxOfOrNull { it.id } ?: 0) + 1
        documents.update { it + document.copy(id = id) }
        return id
    }

    override suspend fun insertAll(documents: List<DocumentEntity>) {
        documents.forEach { doc ->
            checkApplication(doc.applicationId)
            check(rows.none { it.id == doc.id }) { "Duplicate id ${doc.id}" }
        }
        this.documents.update { it + documents }
    }

    override suspend fun delete(id: Long) = documents.update { rows -> rows.filterNot { it.id == id } }

    override suspend fun get(id: Long) = rows.firstOrNull { it.id == id }

    override suspend fun unreadIds() = rows.filter { it.ocrText == null }.map { it.id }

    override suspend fun saveRecognition(id: Long, ocrText: String, maskedIdNumber: String?, type: String, confidence: String?) =
        update(id) {
            val read = it.copy(ocrText = ocrText, maskedIdNumber = maskedIdNumber)
            if (it.typeSetManually) read else read.copy(detectedType = type, detectionConfidence = confidence)
        }

    override suspend fun setTypeManually(id: Long, type: String) =
        update(id) { it.copy(detectedType = type, detectionConfidence = null, typeSetManually = true) }

    override suspend fun markUnread(id: Long) = update(id) { it.copy(ocrText = null) }

    override suspend fun applicationIds(): List<Long> = applications()?.rows?.map { it.id }.orEmpty()

    /** What ON DELETE CASCADE does when [applicationId] is deleted. */
    fun cascade(applicationId: Long) = documents.update { rows -> rows.filterNot { it.applicationId == applicationId } }

    private fun update(id: Long, change: (DocumentEntity) -> DocumentEntity) =
        documents.update { rows -> rows.map { if (it.id == id) change(it) else it } }

    private fun checkApplication(applicationId: Long) {
        val apps = applications() ?: return
        check(apps.rows.any { it.id == applicationId }) { "FOREIGN KEY constraint failed: no application $applicationId" }
    }
}

/** An application and document DAO wired together like the real tables: foreign key and cascade. */
internal fun linkedDaos(): Pair<FakeApplicationDao, FakeDocumentDao> {
    lateinit var applications: FakeApplicationDao
    val documents = FakeDocumentDao { applications }
    applications = FakeApplicationDao(
        hasDocuments = { id -> documents.rows.any { it.applicationId == id } },
        onDelete = documents::cascade,
    )
    return applications to documents
}

/** A document row as [DocumentRepository.add] stores it. */
internal fun documentRow(applicationId: Long, filePath: String, addedAt: Long = 0, id: Long = 0) = DocumentEntity(
    id = id,
    applicationId = applicationId,
    filePath = filePath,
    mimeType = "application/pdf",
    pageCount = 1,
    detectedType = null,
    detectionConfidence = null,
    typeSetManually = false,
    ocrText = null,
    maskedIdNumber = null,
    addedAt = addedAt,
)
