package com.theloop.regassist.feature.documents.data

import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.feature.documents.domain.DetectionConfidence
import com.theloop.regassist.feature.documents.domain.DocumentTypes
import com.theloop.regassist.feature.documents.domain.OcrSamples
import com.theloop.regassist.feature.documents.domain.Verhoeff
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.insertApplication
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DocumentRecognizerTest {

    private val daos = linkedDaos()
    private val applicationDao = daos.first
    private val dao = daos.second
    private val documents = DocumentRepository(
        dao,
        DocumentFileStore(Files.createTempDirectory("files").toFile(), Files.createTempDirectory("cache").toFile(), { error("No picker") }),
    ) { 0L }
    private val applications = ApplicationRepository(applicationDao) { 500L }

    // What the "OCR" returns for each document, by file path.
    private val texts = mutableMapOf<String, String?>()
    // The documents whose values were read, in order.
    private val extracted = mutableListOf<Long>()
    private val recognizer = DocumentRecognizer(
        documents,
        applications,
        { bundledConfig },
        readText = { document ->
            if (document.filePath !in texts) throw IOException("Recognition failed")
            texts[document.filePath]
        },
        extract = { extracted += it },
    )

    private suspend fun addDocument(applicationId: Long, text: String?): Long {
        val path = "/doc${dao.rows.size}.pdf"
        texts[path] = text
        return dao.insert(documentRow(applicationId, path))
    }

    @Test
    fun `a document is read and its type saved with its confidence`() = runTest {
        val documentId = addDocument(applicationDao.insertApplication(), OcrSamples.INVOICE)

        recognizer.recognise(documentId)

        val document = documents.get(documentId)!!
        assertTrue(document.isRead)
        assertEquals("Invoice", document.detectedType)
        assertEquals(DetectionConfidence.High, document.detectionConfidence)
        assertFalse(document.typeSetManually)
    }

    @Test
    fun `the stored text never contains an unmasked valid Aadhaar number`() = runTest {
        val text = OcrSamples.AADHAAR + "\nAgain without spaces: 234567890127 and in a VID 9176543210987660"
        val documentId = addDocument(applicationDao.insertApplication(), text)

        recognizer.recognise(documentId)

        val row = dao.get(documentId)!!
        val stored = checkNotNull(row.ocrText)
        assertEquals("AddressProof:Aadhaar", row.detectedType)
        assertEquals("XXXX XXXX 0127", row.maskedIdNumber)
        assertFalse(stored.contains("2345 6789 0127"))
        assertFalse(stored.contains("234567890127"))
        assertFalse(stored.contains("9176543210987660"))
        // Any run of 12 or 16 digits, spaced or not, that passes the checksum would be a leak.
        val numbers = Regex("\\d(?: ?\\d){11,15}").findAll(stored).map { it.value.filter(Char::isDigit) }
        assertTrue(numbers.none { (it.length == 12 || it.length == 16) && Verhoeff.isValid(it) })
        assertTrue(stored.contains("XXXX XXXX 0127"))
        assertTrue(stored.contains("XXXX XXXX XXXX 7660"))
    }

    @Test
    fun `an unrelated document is read but not recognised`() = runTest {
        val documentId = addDocument(applicationDao.insertApplication(), OcrSamples.RESTAURANT_BILL)

        recognizer.recognise(documentId)

        val document = documents.get(documentId)!!
        assertTrue(document.isRead)
        assertEquals(DocumentTypes.OTHER, document.detectedType)
        assertNull(document.detectionConfidence)
    }

    @Test
    fun `a file that can't be opened is saved as unrecognised, not retried`() = runTest {
        val documentId = addDocument(applicationDao.insertApplication(), null)

        recognizer.recognise(documentId)

        assertEquals(DocumentTypes.OTHER, documents.get(documentId)!!.detectedType)
        assertTrue(documents.unreadIds().isEmpty())
    }

    @Test
    fun `a failed reading throws and leaves the document unread`() = runTest {
        val documentId = dao.insert(documentRow(applicationDao.insertApplication(), "/missing.pdf"))

        try {
            recognizer.recognise(documentId)
            fail("Expected the reading to fail")
        } catch (e: IOException) {
            assertEquals(listOf(documentId), documents.unreadIds())
        }
    }

    @Test
    fun `a deleted document is skipped`() = runTest {
        recognizer.recognise(42)

        assertTrue(dao.rows.isEmpty())
        assertTrue(extracted.isEmpty())
    }

    @Test
    fun `values are read once recognition finishes and again when the type changes`() = runTest {
        val documentId = addDocument(applicationDao.insertApplication(), OcrSamples.INVOICE)

        recognizer.recognise(documentId)
        assertEquals(listOf(documentId), extracted)

        recognizer.setType(documents.get(documentId)!!, "SaleCertificate")
        assertEquals(listOf(documentId, documentId), extracted)
    }

    @Test
    fun `reading again keeps a type set by hand`() = runTest {
        val documentId = addDocument(applicationDao.insertApplication(), OcrSamples.INVOICE)
        recognizer.recognise(documentId)
        recognizer.setType(documents.get(documentId)!!, "Insurance")

        documents.markUnread(documentId)
        recognizer.recognise(documentId)

        val document = documents.get(documentId)!!
        assertTrue(document.isRead)
        assertEquals("Insurance", document.detectedType)
        assertTrue(document.typeSetManually)
    }

    @Test
    fun `once every required document is in, the application moves to review`() = runTest {
        val id = applicationDao.insertApplication()
        val samples = listOf(OcrSamples.INVOICE, OcrSamples.FORM_21, OcrSamples.FORM_22, OcrSamples.INSURANCE, OcrSamples.VOTER_ID)
        val documentIds = samples.map { addDocument(id, it) }

        documentIds.dropLast(1).forEach { recognizer.recognise(it) }
        assertEquals(ApplicationStatus.DocumentsPending, applications.get(id)!!.status)

        recognizer.recognise(documentIds.last())
        val application = applications.get(id)!!
        assertEquals(ApplicationStatus.InReview, application.status)
        assertEquals(
            listOf(ApplicationStatus.DocumentsPending, ApplicationStatus.InReview),
            application.history.map { it.status },
        )
        assertEquals(500L, application.history.last().changedAt)
    }

    @Test
    fun `a type set by hand can complete the documents`() = runTest {
        val id = applicationDao.insertApplication()
        listOf(OcrSamples.INVOICE, OcrSamples.FORM_21, OcrSamples.FORM_22, OcrSamples.INSURANCE)
            .forEach { recognizer.recognise(addDocument(id, it)) }
        val unrecognised = addDocument(id, OcrSamples.RESTAURANT_BILL)
        recognizer.recognise(unrecognised)
        assertEquals(ApplicationStatus.DocumentsPending, applications.get(id)!!.status)

        recognizer.setType(documents.get(unrecognised)!!, "AddressProof:UtilityBill")

        assertEquals(ApplicationStatus.InReview, applications.get(id)!!.status)
    }

    @Test
    fun `an application past documents pending is never moved`() = runTest {
        val id = applicationDao.insertApplication(status = ApplicationStatus.FormGenerated)
        val samples = listOf(OcrSamples.INVOICE, OcrSamples.FORM_21, OcrSamples.FORM_22, OcrSamples.INSURANCE, OcrSamples.PASSPORT)

        samples.forEach { recognizer.recognise(addDocument(id, it)) }

        val application = applications.get(id)!!
        assertEquals(ApplicationStatus.FormGenerated, application.status)
        assertEquals(listOf(ApplicationStatus.FormGenerated), application.history.map { it.status })
    }
}
