package com.theloop.regassist.feature.home.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.ViewModelStore
import com.theloop.regassist.core.config.testConfigRepository
import com.theloop.regassist.feature.documents.data.DocumentFileStore
import com.theloop.regassist.feature.documents.data.DocumentRepository
import com.theloop.regassist.feature.documents.data.documentRow
import com.theloop.regassist.feature.documents.data.linkedDaos
import com.theloop.regassist.feature.extraction.data.FakeExtractionDao
import com.theloop.regassist.feature.extraction.data.testExtraction
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.OwnerStep
import com.theloop.regassist.feature.form.domain.validForm
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val daos = linkedDaos()
    private val documentDao = daos.second
    private val repository = ApplicationRepository(daos.first)
    private val filesDir = Files.createTempDirectory("files").toFile()
    private val documents = DocumentRepository(
        documentDao,
        DocumentFileStore(filesDir, Files.createTempDirectory("cache").toFile(), { error("No picker in tests") }, dispatcher),
    ) { 0L }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** A view model whose state is collected, as the screen would. */
    private fun TestScope.viewModel() = HomeViewModel(
        repository,
        documents,
        testConfigRepository(),
        testExtraction(daos.first, documentDao, FakeExtractionDao(documentDao), backgroundScope),
        backgroundScope,
    ).also {
        it.uiState.launchIn(backgroundScope)
        advanceUntilIdle()
    }

    private val HomeViewModel.state get() = uiState.value

    private val HomeViewModel.names get() = state.forms.map { it.form.owner.fullName }

    // Compose applies snapshot changes once a frame; there are no frames in a unit test.
    private fun TestScope.search(vm: HomeViewModel, query: String) {
        vm.onQueryChange(query)
        Snapshot.sendApplyNotifications()
        advanceUntilIdle()
    }

    private suspend fun save(
        name: String,
        mobile: String = "",
        chassis: String = "",
        status: ApplicationStatus = ApplicationStatus.DocumentsPending,
    ) {
        val form = Form20(
            owner = OwnerDetails(fullName = name, mobile = mobile),
            vehicle = validForm.vehicle.copy(chassisNumber = chassis),
        )
        val id = repository.save(null, form, OwnerStep)
        repository.setStatus(id, status)
    }

    @Test
    fun `first launch has no forms once loaded`() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(0, vm.state.total)
    }

    @Test
    fun `lists saved forms with their status counts`() = runTest(dispatcher) {
        save("Pending one")
        save("Review one", status = ApplicationStatus.InReview)
        save("Review two", status = ApplicationStatus.InReview)
        save("Rejected one", status = ApplicationStatus.Rejected)

        val vm = viewModel()

        assertEquals(4, vm.state.forms.size)
        assertEquals(
            mapOf(
                ApplicationStatus.DocumentsPending to 1,
                ApplicationStatus.InReview to 2,
                ApplicationStatus.Rejected to 1,
            ),
            vm.state.counts,
        )
    }

    @Test
    fun `searches by name, ignoring case`() = runTest(dispatcher) {
        save("Ravi Kumar")
        save("Priya Sharma")
        val vm = viewModel()

        search(vm, "  ravi ")

        assertEquals(listOf("Ravi Kumar"), vm.names)
    }

    @Test
    fun `searches by chassis number`() = runTest(dispatcher) {
        save("Ravi", chassis = "MA1TA2B3C4D567890")
        save("Priya", chassis = "ME4JF50A1KT123456")
        val vm = viewModel()

        search(vm, "kt123")

        assertEquals(listOf("Priya"), vm.names)
    }

    @Test
    fun `searches by mobile number`() = runTest(dispatcher) {
        save("Ravi", mobile = "9876543210")
        save("Priya", mobile = "9123456780")
        val vm = viewModel()

        search(vm, "98765")

        assertEquals(listOf("Ravi"), vm.names)
    }

    @Test
    fun `filters by status and clears when the same status is chosen again`() = runTest(dispatcher) {
        save("Pending one")
        save("Registered one", status = ApplicationStatus.Registered)
        val vm = viewModel()

        vm.onFilterChange(ApplicationStatus.Registered)
        advanceUntilIdle()
        assertEquals(listOf("Registered one"), vm.names)
        assertEquals(ApplicationStatus.Registered, vm.state.filter)

        vm.onFilterChange(ApplicationStatus.Registered)
        advanceUntilIdle()
        assertNull(vm.state.filter)
        assertEquals(2, vm.state.forms.size)
    }

    @Test
    fun `search and filter combine, while counts cover every form`() = runTest(dispatcher) {
        save("Ravi Pending")
        save("Ravi Review", status = ApplicationStatus.InReview)
        save("Priya Review", status = ApplicationStatus.InReview)
        val vm = viewModel()

        search(vm, "ravi")
        vm.onFilterChange(ApplicationStatus.InReview)
        advanceUntilIdle()

        assertEquals(listOf("Ravi Review"), vm.names)
        assertEquals(3, vm.state.total)
    }

    @Test
    fun `delete removes a form and undo brings it back with its history`() = runTest(dispatcher) {
        save("Ravi", status = ApplicationStatus.SubmittedToRto)
        val vm = viewModel()
        val form = vm.state.forms.single()

        vm.onDelete(form)
        advanceUntilIdle()
        assertTrue(vm.state.forms.isEmpty())

        vm.onUndoDelete(form)
        advanceUntilIdle()
        assertEquals(listOf(form), vm.state.forms)
    }

    /** A document stored for application [id], as a file and a row. */
    private suspend fun addDocument(id: Long): File {
        val file = File(filesDir, "applications/$id/documents/scan.pdf").apply {
            parentFile!!.mkdirs()
            writeText("%PDF")
        }
        documentDao.insert(documentRow(id, file.path))
        return file
    }

    @Test
    fun `a deleted application keeps its files until the undo window closes`() = runTest(dispatcher) {
        save("Ravi")
        val vm = viewModel()
        val form = vm.state.forms.single()
        val file = addDocument(form.id)

        vm.onDelete(form)
        advanceUntilIdle()
        assertTrue(documentDao.rows.isEmpty())
        assertTrue(file.exists())

        vm.onUndoWindowClosed(form)
        advanceUntilIdle()
        assertFalse(File(filesDir, "applications/${form.id}").exists())
    }

    @Test
    fun `undo brings back the documents with their files`() = runTest(dispatcher) {
        save("Ravi")
        val vm = viewModel()
        val form = vm.state.forms.single()
        val file = addDocument(form.id)
        val rows = documentDao.rows

        vm.onDelete(form)
        advanceUntilIdle()
        vm.onUndoDelete(form)
        advanceUntilIdle()
        // The snackbar reports its end after the undo; that must not remove anything.
        vm.onUndoWindowClosed(form)
        advanceUntilIdle()

        assertEquals(rows, documentDao.rows)
        assertTrue(file.exists())
    }

    @Test
    fun `leaving home ends the undo window`() = runTest(dispatcher) {
        save("Ravi")
        val vm = viewModel()
        val form = vm.state.forms.single()
        addDocument(form.id)

        vm.onDelete(form)
        advanceUntilIdle()
        ViewModelStore().apply { put("home", vm) }.clear()
        advanceUntilIdle()

        assertFalse(File(filesDir, "applications/${form.id}").exists())
    }

    @Test
    fun `a new application starts empty, waiting for documents`() = runTest(dispatcher) {
        val vm = viewModel()

        val id = vm.createApplication()!!

        val saved = repository.get(id)!!
        assertEquals(Form20(), saved.form)
        assertEquals(ApplicationStatus.DocumentsPending, saved.status)
    }
}
