package com.theloop.regassist.feature.extraction.data

import com.theloop.regassist.feature.documents.data.documentRow
import com.theloop.regassist.feature.documents.data.linkedDaos
import com.theloop.regassist.feature.documents.domain.OcrSamples
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.insertApplication
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.OwnerDetails
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FormExtractionTest {

    private val daos = linkedDaos()
    private val applicationDao = daos.first
    private val documentDao = daos.second
    private val values = FakeExtractionDao(documentDao)
    private val applications = ApplicationRepository(applicationDao) { 0L }

    // On the test scope, not its background one, so advanceUntilIdle runs the delayed merge.
    private fun TestScope.extraction() = testExtraction(applicationDao, documentDao, values, this)

    private suspend fun addDocument(applicationId: Long, type: String?, text: String?): Long =
        documentDao.insert(documentRow(applicationId, "/doc${documentDao.rows.size}.pdf").copy(detectedType = type, ocrText = text))

    private suspend fun form(id: Long): Form20 = applications.get(id)!!.form

    @Test
    fun `a read document fills the form once documents stop changing`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        val invoice = addDocument(id, "Invoice", OcrSamples.INVOICE)

        extraction.extract(invoice)
        advanceTimeBy(FormExtraction.MERGE_DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals("", form(id).vehicle.chassisNumber)

        advanceUntilIdle()
        val form = form(id)
        assertEquals("ME4JF50EKPT123456", form.vehicle.chassisNumber)
        assertEquals("RAVI KUMAR", form.owner.fullName)
        assertEquals("Activa 6G", form.vehicle.model)
        assertTrue(values.rows.all { it.documentId == invoice && it.applicationId == id })
    }

    @Test
    fun `requests in a row merge once, after the last`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        extraction.extract(addDocument(id, "Roadworthiness", OcrSamples.FORM_22))

        advanceTimeBy(FormExtraction.MERGE_DEBOUNCE_MS - 100)
        extraction.requestMerge(id)
        advanceTimeBy(FormExtraction.MERGE_DEBOUNCE_MS - 1)
        runCurrent()
        assertEquals("", form(id).vehicle.chassisNumber)

        advanceUntilIdle()
        assertEquals("ME4JF50EKPT123456", form(id).vehicle.chassisNumber)
    }

    @Test
    fun `a field the person edited is never overwritten`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication(
            form = Form20(owner = OwnerDetails(fullName = "Ravi K. Sharma")),
            editedFields = setOf(Form20Field.FullName),
        )

        extraction.extract(addDocument(id, "Invoice", OcrSamples.INVOICE))
        advanceUntilIdle()

        val form = form(id)
        assertEquals("Ravi K. Sharma", form.owner.fullName)
        assertEquals("ME4JF50EKPT123456", form.vehicle.chassisNumber)
        assertEquals(setOf(Form20Field.FullName), applications.get(id)!!.editedFields)
    }

    @Test
    fun `documents that disagree leave the field blank, and agreeing ones fill theirs`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        extraction.extract(addDocument(id, "Invoice", OcrSamples.INVOICE))
        extraction.extract(addDocument(id, "Roadworthiness", OcrSamples.FORM_22.replace("ME4JF50EKPT123456", "ME4JF50EKPT654321")))
        advanceUntilIdle()

        val form = form(id)
        assertEquals("", form.vehicle.chassisNumber)
        assertEquals("JF50ET1234567", form.vehicle.engineOrMotorNumber)
    }

    @Test
    fun `deleting a document removes its values and the merge is done again without them`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        val invoice = addDocument(id, "Invoice", OcrSamples.INVOICE)
        val form22 = addDocument(id, "Roadworthiness", OcrSamples.FORM_22.replace("ME4JF50EKPT123456", "ME4JF50EKPT654321"))
        extraction.extract(invoice)
        extraction.extract(form22)
        advanceUntilIdle()
        assertEquals("", form(id).vehicle.chassisNumber)

        documentDao.delete(form22)
        extraction.requestMerge(id)
        advanceUntilIdle()
        assertEquals("ME4JF50EKPT123456", form(id).vehicle.chassisNumber)
        assertTrue(values.rows.none { it.documentId == form22 })

        documentDao.delete(invoice)
        extraction.requestMerge(id)
        advanceUntilIdle()
        assertEquals(Form20(), form(id))
        assertTrue(values.rows.isEmpty())
    }

    @Test
    fun `a document re-typed is read again with its new type's rules`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        val document = addDocument(id, "Other", OcrSamples.INVOICE)
        extraction.extract(document)
        advanceUntilIdle()
        assertTrue(values.rows.isEmpty())

        documentDao.setTypeManually(document, "Invoice")
        extraction.extract(document)
        advanceUntilIdle()

        assertEquals("ME4JF50EKPT123456", form(id).vehicle.chassisNumber)
    }

    @Test
    fun `reading a document again replaces its values`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()
        val document = addDocument(id, "Roadworthiness", OcrSamples.FORM_22)
        extraction.extract(document)
        val first = values.rows.size

        extraction.extract(document)
        advanceUntilIdle()

        assertEquals(first, values.rows.size)
    }

    @Test
    fun `a document not read yet has no values`() = runTest {
        val extraction = extraction()
        val id = applicationDao.insertApplication()

        extraction.extract(addDocument(id, null, null))
        extraction.extract(DELETED)
        advanceUntilIdle()

        assertTrue(values.rows.isEmpty())
        assertEquals(Form20(), form(id))
    }

    private companion object {
        const val DELETED = 99L
    }
}
