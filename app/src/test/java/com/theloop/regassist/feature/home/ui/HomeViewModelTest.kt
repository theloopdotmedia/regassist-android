package com.theloop.regassist.feature.home.ui

import androidx.compose.runtime.snapshots.Snapshot
import com.theloop.regassist.feature.form.data.FakeForm20Dao
import com.theloop.regassist.feature.form.data.FormRepository
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.validForm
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
    private val repository = FormRepository(FakeForm20Dao())

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** A view model whose state is collected, as the screen would. */
    private fun TestScope.viewModel() = HomeViewModel(repository).also {
        it.uiState.launchIn(backgroundScope)
        advanceUntilIdle()
    }

    private val HomeViewModel.state get() = uiState.value

    private val HomeViewModel.names get() = state.forms.map { it.form.owner.name }

    // Compose applies snapshot changes once a frame; there are no frames in a unit test.
    private fun TestScope.search(vm: HomeViewModel, query: String) {
        vm.onQueryChange(query)
        Snapshot.sendApplyNotifications()
        advanceUntilIdle()
    }

    private suspend fun save(name: String, mobile: String = "", chassis: String = "", submitted: Boolean = false) {
        val form = Form20(
            owner = OwnerDetails(name = name, mobile = mobile),
            vehicle = validForm.vehicle.copy(chassisNumber = chassis),
        )
        repository.save(null, form, FormStep.Owner, submitted)
    }

    private suspend fun saveReady(name: String) {
        repository.save(null, validForm.copy(owner = validForm.owner.copy(name = name)), FormStep.Review, false)
    }

    @Test
    fun `first launch has no forms once loaded`() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(0, vm.state.total)
    }

    @Test
    fun `lists saved forms with their status counts`() = runTest(dispatcher) {
        save("Draft one")
        saveReady("Ready one")
        save("Submitted one", submitted = true)

        val vm = viewModel()

        assertEquals(3, vm.state.forms.size)
        assertEquals(
            mapOf(FormStatus.Draft to 1, FormStatus.Ready to 1, FormStatus.Submitted to 1),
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
        save("Draft one")
        saveReady("Ready one")
        val vm = viewModel()

        vm.onFilterChange(FormStatus.Ready)
        advanceUntilIdle()
        assertEquals(listOf("Ready one"), vm.names)
        assertEquals(FormStatus.Ready, vm.state.filter)

        vm.onFilterChange(FormStatus.Ready)
        advanceUntilIdle()
        assertNull(vm.state.filter)
        assertEquals(2, vm.state.forms.size)
    }

    @Test
    fun `search and filter combine, while counts cover every form`() = runTest(dispatcher) {
        save("Ravi Draft")
        saveReady("Ravi Ready")
        saveReady("Priya Ready")
        val vm = viewModel()

        search(vm, "ravi")
        vm.onFilterChange(FormStatus.Ready)
        advanceUntilIdle()

        assertEquals(listOf("Ravi Ready"), vm.names)
        assertEquals(3, vm.state.total)
    }

    @Test
    fun `delete removes a form and undo brings it back`() = runTest(dispatcher) {
        save("Ravi")
        val vm = viewModel()
        val form = vm.state.forms.single()

        vm.onDelete(form)
        advanceUntilIdle()
        assertTrue(vm.state.forms.isEmpty())

        vm.onUndoDelete(form)
        advanceUntilIdle()
        assertEquals(listOf(form), vm.state.forms)
    }
}
