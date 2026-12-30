package com.theloop.regassist.feature.extraction.data

import com.theloop.regassist.core.config.AppConfig
import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.feature.documents.data.FakeDocumentDao
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.FakeApplicationDao
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope

/** In-memory [ExtractionDao] over [documents], with the foreign key and cascade Room has. */
internal class FakeExtractionDao(private val documents: FakeDocumentDao) : ExtractionDao() {
    private var stored = emptyList<ExtractedValueEntity>()

    // ON DELETE CASCADE: once a document is gone, or its application, so are its values.
    val rows: List<ExtractedValueEntity>
        get() = stored.filter { row -> documents.rows.any { it.id == row.documentId } }.also { stored = it }

    override suspend fun getAll(applicationId: Long) = rows.filter { it.applicationId == applicationId }

    override suspend fun delete(documentId: Long) {
        stored = rows.filterNot { it.documentId == documentId }
    }

    override suspend fun insert(values: List<ExtractedValueEntity>) {
        values.forEach { value ->
            check(documents.rows.any { it.id == value.documentId }) { "FOREIGN KEY constraint failed: no document ${value.documentId}" }
        }
        val next = (stored.maxOfOrNull { it.id } ?: 0) + 1
        stored = stored + values.mapIndexed { i, value -> value.copy(id = next + i) }
    }
}

/** The day tests extract on: after the sample documents' dates. */
internal val ExtractionDay: LocalDate = LocalDate.of(2027, 1, 10)

/** [FormExtraction] over linked fake DAOs, merging on [scope]. */
internal fun testExtraction(
    applications: FakeApplicationDao,
    documents: FakeDocumentDao,
    values: FakeExtractionDao,
    scope: CoroutineScope,
    config: () -> AppConfig = { bundledConfig },
) = FormExtraction(documents, values, ApplicationRepository(applications) { 0L }, config, scope, { 0L }, { ExtractionDay })
