package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.theloop.regassist.feature.form.data.FakeForm20Dao
import com.theloop.regassist.feature.form.data.FormRepository
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleCatalogRepository
import com.theloop.regassist.feature.form.data.bundledCatalogJson
import com.theloop.regassist.feature.form.data.formEntity
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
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
    private val dao = FakeForm20Dao()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val catalog = VehicleCatalog.parse(bundledCatalogJson())

    /** Opens the form with [formId], or a new one. */
    private fun TestScope.viewModel(formId: Long? = null) =
        FormViewModel(
            SavedStateHandle(formId?.let { mapOf(FormRoute.FORM_ID to it) } ?: emptyMap()),
            FormRepository(dao),
            VehicleCatalogRepository(dispatcher) { bundledCatalogJson() },
            appScope = this,
        ).also { advanceUntilIdle() }

    private fun FormViewModel.pickVehicle(maker: String, model: String, variant: String) {
        onMakerSelect(maker)
        onModelSelect(model)
        onVariantSelect(catalog.variants(maker, model).first { it.name == variant })
    }

    private val FormViewModel.state get() = uiState.value

    /** Clears the ViewModel the way the framework does when its screen closes. */
    private fun FormViewModel.close() = ViewModelStore().apply { put("form", this@close) }.clear()

    private fun FormViewModel.fillOwner() {
        onTextChange(Form20Field.OwnerName, "Ravi Kumar")
        onTextChange(Form20Field.Mobile, "9876543210")
        onTextChange(Form20Field.PinCode, "411001")
    }

    private fun FormViewModel.fillAll() {
        fillOwner()
        pickVehicle("Honda", "Activa 6G", "Standard")
        onTextChange(Form20Field.ChassisNumber, "MA1TA2B3C4D567890")
        onTextChange(Form20Field.EngineNumber, "JF50E1234567")
        onTextChange(Form20Field.InsurancePolicyNumber, "POL1234")
        onValidityChange(LocalDate.of(2027, 12, 31))
    }

    // Loading

    @Test
    fun `a new form starts blank on the first step`() = runTest(dispatcher) {
        dao.insert(formEntity(ownerName = "Someone else"))
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(Form20(), vm.state.form)
        assertEquals(FormStep.Owner, vm.state.step)
        assertEquals(Form20Field.OwnerName, vm.state.focusField)
    }

    @Test
    fun `opens the requested form where it was left`() = runTest(dispatcher) {
        dao.insert(formEntity(ownerName = "Other"))
        val id = dao.insert(formEntity(ownerName = "Ravi", step = FormStep.Vehicle.name))

        val vm = viewModel(id)

        assertEquals("Ravi", vm.state.form.owner.name)
        assertEquals(FormStep.Vehicle, vm.state.step)
        assertNull(vm.state.focusField)
    }

    @Test
    fun `opening a form without editing it does not rewrite it`() = runTest(dispatcher) {
        val id = dao.insert(formEntity(ownerName = "Ravi", updatedAt = 1))

        viewModel(id).close()
        advanceUntilIdle()

        assertEquals(1, dao.rows.single().updatedAt)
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
        assertEquals(Form20Field.Maker, vm.state.focusField)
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

    // Vehicle model selection

    @Test
    fun `loads the vehicle catalog`() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(catalog, vm.state.catalog)
    }

    @Test
    fun `picking each level moves focus to the next`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onMakerSelect("Honda")
        assertEquals(Form20Field.Model, vm.state.focusField)

        vm.onModelSelect("Activa 6G")
        assertEquals(Form20Field.Variant, vm.state.focusField)

        vm.onVariantSelect(catalog.variants("Honda", "Activa 6G").first())
        assertEquals(Form20Field.ChassisNumber, vm.state.focusField)
    }

    @Test
    fun `picking a variant fills in its specs`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        val vehicle = vm.state.form.vehicle
        assertEquals("DLX", vehicle.variant)
        assertEquals(FuelType.Petrol, vehicle.fuelType)
        assertEquals(BodyType.Scooter, vehicle.bodyType)
        assertEquals("109.51", vehicle.cubicCapacity)
        assertEquals("2", vehicle.seatingCapacity)
        assertEquals("106", vehicle.unladenWeight)
    }

    @Test
    fun `an electric variant leaves cubic capacity empty`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Ather", "450X", "2.9 kWh")
        assertEquals("", vm.state.form.vehicle.cubicCapacity)
        assertEquals(FuelType.Electric, vm.state.form.vehicle.fuelType)
    }

    @Test
    fun `changing the maker clears model, variant and specs but keeps chassis and engine`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.pickVehicle("Honda", "Activa 6G", "DLX")
            vm.onTextChange(Form20Field.ChassisNumber, "MA1TA2B3C4D567890")
            vm.onTextChange(Form20Field.EngineNumber, "JF50E1234567")

            vm.onMakerSelect("TVS")

            val vehicle = vm.state.form.vehicle
            assertEquals("TVS", vehicle.maker)
            assertEquals("", vehicle.model)
            assertEquals("", vehicle.variant)
            assertNull(vehicle.fuelType)
            assertEquals("", vehicle.unladenWeight)
            assertEquals("MA1TA2B3C4D567890", vehicle.chassisNumber)
            assertEquals("JF50E1234567", vehicle.engineNumber)
        }

    @Test
    fun `re-picking the same maker keeps the model and variant`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        vm.onMakerSelect("Honda")

        assertEquals("DLX", vm.state.form.vehicle.variant)
        assertEquals(Form20Field.Model, vm.state.focusField)
    }

    @Test
    fun `picking a vehicle clears its shown errors`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onEditStep(FormStep.Vehicle)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.Maker])

        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        assertTrue(vm.state.errors.keys.none { it != Form20Field.ChassisNumber && it != Form20Field.EngineNumber })
    }

    // Spec override

    @Test
    fun `editing specs focuses cubic capacity, or seating for electric vehicles`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        vm.onEditSpecs()
        assertTrue(vm.state.isEditingSpecs)
        assertEquals(Form20Field.CubicCapacity, vm.state.focusField)

        vm.pickVehicle("Ather", "450X", "2.9 kWh")
        vm.onEditSpecs()
        assertEquals(Form20Field.SeatingCapacity, vm.state.focusField)
    }

    @Test
    fun `edited specs are kept until another variant is picked`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")
        vm.onEditSpecs()
        vm.onTextChange(Form20Field.UnladenWeight, "108")
        vm.onBodyTypeChange(BodyType.Motorcycle)
        assertEquals("108", vm.state.form.vehicle.unladenWeight)
        assertEquals(BodyType.Motorcycle, vm.state.form.vehicle.bodyType)

        vm.onVariantSelect(catalog.variants("Honda", "Activa 6G").first { it.name == "Standard" })

        assertEquals("106", vm.state.form.vehicle.unladenWeight)
        assertEquals(BodyType.Scooter, vm.state.form.vehicle.bodyType)
        assertFalse(vm.state.isEditingSpecs)
    }

    @Test
    fun `an invalid spec on next opens the specs for editing`() = runTest(dispatcher) {
        val id = dao.insert(
            formEntity(ownerName = "Ravi", step = FormStep.Vehicle.name).copy(
                maker = "Honda",
                model = "Activa 6G",
                variant = "DLX",
                fuelType = FuelType.Petrol.name,
                bodyType = BodyType.Scooter.name,
                cubicCapacity = "109.51",
                seatingCapacity = "0",
                unladenWeight = "106",
            ),
        )
        val vm = viewModel(id)
        assertFalse(vm.state.isEditingSpecs)

        vm.onNext()

        assertTrue(vm.state.isEditingSpecs)
        assertEquals(Form20Field.SeatingCapacity, vm.state.focusField)
    }

    @Test
    fun `switching to electric clears the cubic capacity error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")
        vm.onEditSpecs()
        vm.onTextChange(Form20Field.CubicCapacity, "")
        vm.onEditStep(FormStep.Vehicle)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.CubicCapacity])

        vm.onFuelTypeChange(FuelType.Electric)

        assertNull(vm.state.errors[Form20Field.CubicCapacity])
    }

    @Test
    fun `cubic capacity keeps digits and one decimal point`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.CubicCapacity, "1a09.5.1")
        assertEquals("109.51", vm.state.form.vehicle.cubicCapacity)
    }

    @Test
    fun `seating capacity and weight keep only digits`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.SeatingCapacity, "2 seats")
        vm.onTextChange(Form20Field.UnladenWeight, "106 kg")
        assertEquals("2", vm.state.form.vehicle.seatingCapacity)
        assertEquals("106", vm.state.form.vehicle.unladenWeight)
    }

    @Test
    fun `vehicle selection survives in the saved form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("TVS", "iQube", "2.2 kWh")
        advanceUntilIdle()

        val resumed = viewModel(dao.rows.single().id)

        assertEquals(vm.state.form.vehicle, resumed.state.form.vehicle)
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
    fun `lowercase chassis and engine are accepted and saved uppercased on submit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.ChassisNumber, "ma1ta2b3c4d567890")
        vm.onTextChange(Form20Field.EngineNumber, "jf50e1234567")
        vm.onEditStep(FormStep.Review)

        vm.onSubmit()
        advanceUntilIdle()

        val row = dao.rows.single()
        assertEquals("MA1TA2B3C4D567890", row.chassisNumber)
        assertEquals("JF50E1234567", row.engineNumber)
    }

    // Scanning

    @Test
    fun `scanning opens the camera for that field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onScan(Form20Field.EngineNumber)
        assertEquals(Form20Field.EngineNumber, vm.state.scanField)
    }

    @Test
    fun `a confirmed scan fills the field, checks it and closes the camera`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onScan(Form20Field.ChassisNumber)

        vm.onScanConfirm(" MA1TA2B3C4D56789 ") // One character short, after the user's edit.

        assertEquals("MA1TA2B3C4D56789", vm.state.form.vehicle.chassisNumber)
        assertEquals(FieldError.WrongLength, vm.state.errors[Form20Field.ChassisNumber])
        assertNull(vm.state.scanField)
    }

    @Test
    fun `a valid scan clears the field's earlier error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onFieldBlur(Form20Field.ChassisNumber)
        vm.onTextChange(Form20Field.ChassisNumber, "MA1")
        vm.onFieldBlur(Form20Field.ChassisNumber)
        vm.onScan(Form20Field.ChassisNumber)

        vm.onScanConfirm("MA1TA2B3C4D567890")

        assertNull(vm.state.errors[Form20Field.ChassisNumber])
    }

    @Test
    fun `dismissing the scanner leaves the field unchanged`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.EngineNumber, "JF50E")
        vm.onScan(Form20Field.EngineNumber)

        vm.onScanDismiss()

        assertEquals("JF50E", vm.state.form.vehicle.engineNumber)
        assertNull(vm.state.scanField)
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
        vm.close()
        advanceUntilIdle()
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun `leaving before the debounce still saves the last edit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.OwnerName, "Ravi")

        vm.close() // The screen closes before the debounced save fires.
        advanceUntilIdle()

        assertEquals("Ravi", dao.rows.single().ownerName)
    }

    // Submit

    @Test
    fun `submit with an invalid form jumps to the first step with an error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.EngineNumber, "")
        vm.onEditStep(FormStep.Review)

        vm.onSubmit()

        assertEquals(FormStep.Vehicle, vm.state.step)
        assertEquals(Form20Field.EngineNumber, vm.state.focusField)
    }

    @Test
    fun `fix errors on review jumps to the first invalid field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.Mobile, "123")
        vm.onEditStep(FormStep.Review)

        vm.onFixErrors()

        assertEquals(FormStep.Owner, vm.state.step)
        assertEquals(Form20Field.Mobile, vm.state.focusField)
        assertEquals(FieldError.InvalidFormat, vm.state.errors[Form20Field.Mobile])
    }

    @Test
    fun `fix errors does nothing on a valid form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onEditStep(FormStep.Review)

        vm.onFixErrors()

        assertEquals(FormStep.Review, vm.state.step)
        assertTrue(vm.state.errors.isEmpty())
    }

    @Test
    fun `a reopened submitted form says so`() = runTest(dispatcher) {
        val id = dao.insert(formEntity(ownerName = "Ravi", step = FormStep.Review.name, submitted = true))
        assertTrue(viewModel(id).state.isSubmitted)
        assertFalse(viewModel().state.isSubmitted)
    }

    @Test
    fun `submit saves the form normalized and submitted, then closes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.OwnerName, "  Ravi Kumar ")
        vm.onEditStep(FormStep.Review)

        vm.onSubmit()
        advanceUntilIdle()

        val row = dao.rows.single()
        assertTrue(row.submitted)
        assertEquals("Ravi Kumar", row.ownerName)
        assertEquals(FormStep.Review.name, row.step)
        assertTrue(vm.state.isSubmitted)
        assertTrue(vm.state.isClosed)
    }

    @Test
    fun `submitting a saved, unchanged form marks it submitted`() = runTest(dispatcher) {
        val first = viewModel()
        first.fillAll()
        first.onEditStep(FormStep.Review)
        advanceUntilIdle()
        val id = dao.rows.single().id

        viewModel(id).onSubmit()
        advanceUntilIdle()

        assertTrue(dao.rows.single().submitted)
    }

    @Test
    fun `submitting right after typing does not leave a duplicate form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        advanceUntilIdle()
        vm.onTextChange(Form20Field.EngineNumber, "JF50E7654321")

        vm.onSubmit() // Before the debounced save fires.
        advanceUntilIdle()

        assertEquals(1, dao.rows.size)
        assertTrue(dao.rows.single().submitted)
    }
}
