package com.theloop.regassist.feature.documents.data

import com.theloop.regassist.feature.documents.domain.Classification
import com.theloop.regassist.feature.documents.domain.DetectionConfidence
import com.theloop.regassist.feature.documents.domain.DocumentFiles
import com.theloop.regassist.feature.documents.domain.DocumentImportException
import com.theloop.regassist.feature.documents.domain.ImportFailure
import com.theloop.regassist.feature.form.data.insertApplication
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DocumentRepositoryTest {

    private val daos = linkedDaos()
    private val applications = daos.first
    private val dao = daos.second
    private val filesDir = Files.createTempDirectory("files").toFile()
    private var now = 100L
    private val repository = DocumentRepository(
        dao,
        // PDFs only: images need Android's decoder, covered in DocumentFileStoreTest.
        DocumentFileStore(filesDir, Files.createTempDirectory("cache").toFile(), { error("No picker") }, countPdfPages = { 2 }),
    ) { now }

    private fun pdf(name: String = "scan.pdf") = DocumentSource(name, DocumentFiles.PDF) { "%PDF".byteInputStream() }

    @Test
    fun `an added document is copied and recorded, not yet detected`() = runTest {
        val id = applications.insertApplication()

        val document = repository.add(id, pdf())

        val row = dao.rows.single()
        assertEquals(document.id, row.id)
        assertEquals(id, row.applicationId)
        assertEquals(DocumentFiles.PDF, row.mimeType)
        assertEquals(2, row.pageCount)
        assertEquals(100, row.addedAt)
        assertNull(row.detectedType)
        assertTrue(File(row.filePath).exists())
        assertTrue(document.isPdf)
    }

    @Test
    fun `documents are listed per application, oldest first`() = runTest {
        val first = applications.insertApplication()
        val second = applications.insertApplication()
        now = 300
        val later = repository.add(first, pdf())
        now = 200
        val earlier = repository.add(first, pdf())
        repository.add(second, pdf())

        assertEquals(listOf(earlier, later), repository.observe(first).first())
    }

    @Test
    fun `deleting a document removes its row and its file`() = runTest {
        val id = applications.insertApplication()
        val kept = repository.add(id, pdf())
        val deleted = repository.add(id, pdf())

        repository.delete(deleted)

        assertEquals(listOf(kept), repository.observe(id).first())
        assertFalse(File(deleted.filePath).exists())
        assertTrue(File(kept.filePath).exists())
    }

    @Test
    fun `a type set by hand is marked and can be corrected`() = runTest {
        val id = applications.insertApplication()
        val document = repository.add(id, pdf())

        repository.setTypeManually(document.id, "Invoice")
        repository.setTypeManually(document.id, "Insurance")

        val saved = repository.observe(id).first().single()
        assertEquals("Insurance", saved.detectedType)
        assertTrue(saved.typeSetManually)
        assertNull(saved.detectionConfidence)
    }

    @Test
    fun `saving a recognition marks the document read with its type and confidence`() = runTest {
        val id = applications.insertApplication()
        val document = repository.add(id, pdf())
        assertFalse(document.isRead)
        assertEquals(listOf(document.id), repository.unreadIds())

        repository.saveRecognition(document.id, "TAX INVOICE", Classification("Invoice", DetectionConfidence.High))

        val saved = repository.get(document.id)!!
        assertTrue(saved.isRead)
        assertEquals("Invoice", saved.detectedType)
        assertEquals(DetectionConfidence.High, saved.detectionConfidence)
        assertTrue(repository.unreadIds().isEmpty())
    }

    @Test
    fun `reading again never replaces a type set by hand`() = runTest {
        val id = applications.insertApplication()
        val document = repository.add(id, pdf())
        repository.setTypeManually(document.id, "Insurance")

        repository.markUnread(document.id)
        assertFalse(repository.get(document.id)!!.isRead)
        repository.saveRecognition(document.id, "TAX INVOICE", Classification("Invoice", DetectionConfidence.High))

        val saved = repository.get(document.id)!!
        assertTrue(saved.isRead)
        assertEquals("Insurance", saved.detectedType)
        assertNull(saved.detectionConfidence)
    }

    @Test
    fun `pages past the limit are counted as skipped`() = runTest {
        val id = applications.insertApplication()
        val document = repository.add(id, pdf())

        assertEquals(0, document.pagesSkipped)
        assertEquals(4, document.copy(pageCount = 14).pagesSkipped)
    }

    @Test
    fun `a file that can't be recorded is not kept`() = runTest {
        val id = applications.insertApplication()
        dao.failNextInsert = true

        try {
            repository.add(id, pdf())
            fail("Expected the add to fail")
        } catch (e: DocumentImportException) {
            assertEquals(ImportFailure.StorageFailed, e.reason)
        }
        assertTrue(File(filesDir, "applications/$id/documents").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `a rejected file is not recorded`() = runTest {
        val id = applications.insertApplication()

        try {
            repository.add(id, DocumentSource("notes.txt", "text/plain") { "hi".byteInputStream() })
            fail("Expected the add to fail")
        } catch (e: DocumentImportException) {
            assertEquals(ImportFailure.Unsupported, e.reason)
        }
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun `restoring a snapshot brings back the rows with their ids`() = runTest {
        val id = applications.insertApplication()
        repository.add(id, pdf())
        val snapshot = repository.snapshot(id)
        val saved = applications.get(id)!!

        applications.delete(id)
        applications.restore(saved)
        repository.restore(snapshot)

        assertEquals(snapshot, dao.rows)
    }

    @Test
    fun `folders of applications that are gone are removed, the rest kept`() = runTest {
        val kept = applications.insertApplication()
        val gone = applications.insertApplication()
        val keptFile = File(repository.add(kept, pdf()).filePath)
        repository.add(gone, pdf())
        applications.delete(gone)

        repository.deleteOrphanedFiles()

        assertTrue(keptFile.exists())
        assertFalse(File(filesDir, "applications/$gone").exists())
    }

    @Test
    fun `deleting an application's files removes its folder`() = runTest {
        val id = applications.insertApplication()
        repository.add(id, pdf())

        repository.deleteFiles(id)

        assertFalse(File(filesDir, "applications/$id").exists())
    }
}
