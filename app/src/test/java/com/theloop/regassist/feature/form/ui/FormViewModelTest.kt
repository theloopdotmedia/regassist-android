package com.theloop.regassist.feature.form.ui

import com.theloop.regassist.feature.form.data.DraftRepository
import com.theloop.regassist.feature.form.data.Form20DraftDao
import com.theloop.regassist.feature.form.data.Form20DraftEntity
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.OwnerDetails
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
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
class FormViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val dao = FakeDraftDao()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() = FormViewModel(DraftRepository(dao)).also { advanceUntilIdle() }

    private val FormViewModel.state get() = uiState.value

    private fun FormViewModel.fillOwner() {
        onTextChange(Form20Field.OwnerName, "Ravi Kumar")
        onTextChange(Form20Field.Mobile, "9876543210")
        onTextChange(Form20Field.PinCode, "411001")
    }

    private fun FormViewModel.fillAll() {
        fillOwner()
        onTextChange(Form20Field.ChassisNumber, "MA1TA2B3C4D567890")
        onTextChange(Form20Field.EngineNumber, "JF50E1234567")
        onTextChange(Form20Field.InsurancePolicyNumber, "POL1234")
        onValidityChange(LocalDate.of(2027, 12, 31))
    }

    // Loading

    @Test
    fun `starts with a blank form on the first step when there is no draft`() = runTest(dispatcher) {
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(Form20(), vm.state.form)
        assertEquals(FormStep.Owner, vm.state.step)
    }

    @Test
    fun `resumes the latest in-progress draft`() = runTest(dispatcher) {
        dao.insert(entity(ownerName = "Old", updatedAt = 1))
        dao.insert(entity(ownerName = "Latest", step = FormStep.Vehicle.name, updatedAt = 2))
        dao.insert(entity(ownerName = "Done", completed = true, updatedAt = 3))

        val vm = viewModel()

        assertEquals("Latest", vm.state.form.owner.name)
        assertEquals(FormStep.Vehicle, vm.state.step)
    }

    // Next

    @Test
    fun `next on an invalid step shows its errors, focuses the first and stays`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.OwnerName, "Ravi Kumar")

        vm.onNext()

        assertEquals(FormStep.Owner, vm.state.step)
        assertEquals(
            mapOf(Form20Field.Mobile to FieldError.Required, Form20Field.PinCode to FieldError.Required),
            vm.state.errors,
        )
        assertEquals(Form20Field.Mobile, vm.state.focusField)
    }

    @Test
    fun `next on a valid step advances and focuses the next step's first field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillOwner()

        vm.onNext()

        assertEquals(FormStep.Vehicle, vm.state.step)
        assertTrue(vm.state.errors.isEmpty())
        assertEquals(Form20Field.ChassisNumber, vm.state.focusField)
    }

    @Test
    fun `finance step focuses the financier only when hypothecated`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onEditStep(FormStep.Vehicle)

        vm.onNext()
        assertEquals(Form20Field.InsurancePolicyNumber, vm.state.focusField)

        vm.onHypothecatedChange(true)
        vm.onEditStep(FormStep.Vehicle)
        vm.onNext()
        assertEquals(Form20Field.FinancierName, vm.state.focusField)
    }

    @Test
    fun `back returns to the previous step`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillOwner()
        vm.onNext()

        vm.onBack()

        assertEquals(FormStep.Owner, vm.state.step)
    }

    // Blur and live validation

    @Test
    fun `leaving an empty field shows no error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onFieldBlur(Form20Field.OwnerName)
        assertTrue(vm.state.errors.isEmpty())
    }

    @Test
    fun `leaving an invalid field shows its error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Mobile, "12345")

        vm.onFieldBlur(Form20Field.Mobile)

        assertEquals(mapOf(Form20Field.Mobile to FieldError.InvalidFormat), vm.state.errors)
    }

    @Test
    fun `an error clears as soon as the value is fixed`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Mobile, "12345")
        vm.onFieldBlur(Form20Field.Mobile)

        vm.onTextChange(Form20Field.Mobile, "9876543210")

        assertNull(vm.state.errors[Form20Field.Mobile])
    }

    @Test
    fun `typing does not show an error before the field is left`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Mobile, "123")
        assertTrue(vm.state.errors.isEmpty())
    }

    @Test
    fun `turning hypothecation off clears the financier error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onHypothecatedChange(true)
        vm.onEditStep(FormStep.FinanceInsurance)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.FinancierName])

        vm.onHypothecatedChange(false)

        assertNull(vm.state.errors[Form20Field.FinancierName])
    }

    // Input filtering

    @Test
    fun `mobile keeps only digits, up to 10`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Mobile, "+91 98765-432109")
        assertEquals("9198765432", vm.state.form.owner.mobile)
    }

    @Test
    fun `pin code keeps only digits, up to 6`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.PinCode, "411 0012")
        assertEquals("411001", vm.state.form.owner.pinCode)
    }

    @Test
    fun `chassis is capped at 17 and kept as typed`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.ChassisNumber, "ma1ta2b3c4d5678901")
        assertEquals("ma1ta2b3c4d567890", vm.state.form.vehicle.chassisNumber)
    }

    @Test
    fun `lowercase chassis and engine are accepted and saved uppercased on finish`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.ChassisNumber, "ma1ta2b3c4d567890")
        vm.onTextChange(Form20Field.EngineNumber, "jf50e1234567")
        vm.onEditStep(FormStep.Review)

        vm.onFinish()
        advanceUntilIdle()

        val row = dao.rows.single()
        assertEquals("MA1TA2B3C4D567890", row.chassisNumber)
        assertEquals("JF50E1234567", row.engineNumber)
    }

    // Auto-save

    @Test
    fun `saves the draft only after typing pauses`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.OwnerName, "Ravi")

        advanceTimeBy(FormViewModel.AUTO_SAVE_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue(dao.rows.isEmpty())

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Ravi", dao.rows.single().ownerName)
    }

    @Test
    fun `later edits update the same draft`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.OwnerName, "Ravi")
        advanceUntilIdle()
        vm.fillOwner()
        vm.onNext()
        advanceUntilIdle()

        val row = dao.rows.single()
        assertEquals("Ravi Kumar", row.ownerName)
        assertEquals(FormStep.Vehicle.name, row.step)
    }

    @Test
    fun `a blank form is never saved`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onHypothecatedChange(true)
        vm.onHypothecatedChange(false)
        advanceUntilIdle()
        assertTrue(dao.rows.isEmpty())
    }

    // Finish

    @Test
    fun `finish with an invalid form jumps to the first step with an error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.EngineNumber, "")
        vm.onEditStep(FormStep.Review)

        vm.onFinish()

        assertEquals(FormStep.Vehicle, vm.state.step)
        assertEquals(Form20Field.EngineNumber, vm.state.focusField)
    }

    @Test
    fun `finish completes the draft, normalized, and starts a new form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.OwnerName, "  Ravi Kumar ")
        vm.onEditStep(FormStep.Review)

        vm.onFinish()
        advanceUntilIdle()

        val row = dao.rows.single()
        assertTrue(row.completed)
        assertEquals("Ravi Kumar", row.ownerName)
        assertEquals(Form20(), vm.state.form)
        assertEquals(FormStep.Owner, vm.state.step)
        assertTrue(vm.state.showCompletedMessage)
        assertEquals(Form20Field.OwnerName, vm.state.focusField)
    }

    @Test
    fun `finishing right after typing does not leave a duplicate draft`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        advanceUntilIdle()
        vm.onTextChange(Form20Field.EngineNumber, "JF50E7654321")

        vm.onFinish() // Before the debounced save fires.
        advanceUntilIdle()

        assertEquals(1, dao.rows.size)
        assertTrue(dao.rows.single().completed)
    }

    private fun entity(
        ownerName: String,
        step: String = FormStep.Owner.name,
        completed: Boolean = false,
        updatedAt: Long,
    ) = Form20DraftEntity(
        ownerName = ownerName,
        mobile = "",
        pinCode = "",
        chassisNumber = "",
        engineNumber = "",
        isHypothecated = false,
        financierName = "",
        insurancePolicyNumber = "",
        insuranceValidUntil = null,
        step = step,
        completed = completed,
        updatedAt = updatedAt,
    )
}

private class FakeDraftDao : Form20DraftDao {
    val rows = mutableListOf<Form20DraftEntity>()

    override suspend fun insert(draft: Form20DraftEntity): Long {
        val id = (rows.maxOfOrNull { it.id } ?: 0) + 1
        rows += draft.copy(id = id)
        return id
    }

    override suspend fun update(draft: Form20DraftEntity) {
        rows[rows.indexOfFirst { it.id == draft.id }] = draft
    }

    override suspend fun latestInProgress() =
        rows.filter { !it.completed }.maxByOrNull { it.updatedAt }
}
