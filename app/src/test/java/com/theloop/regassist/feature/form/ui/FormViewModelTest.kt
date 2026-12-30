package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.core.config.testConfigRepository
import com.theloop.regassist.feature.application.ui.ApplicationRoute
import com.theloop.regassist.feature.extraction.domain.Candidate
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence
import com.theloop.regassist.feature.extraction.domain.MergeResult
import com.theloop.regassist.feature.extraction.domain.withExtracted
import com.theloop.regassist.feature.form.data.CatalogSpecFields
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.FakeApplicationDao
import com.theloop.regassist.feature.form.data.insertApplication
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.withText
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.AddressStep
import com.theloop.regassist.feature.form.domain.FinanceInsuranceStep
import com.theloop.regassist.feature.form.domain.OwnerStep
import com.theloop.regassist.feature.form.domain.VehicleStep
import com.theloop.regassist.feature.form.domain.validAddress
import com.theloop.regassist.feature.form.domain.validForm
import com.theloop.regassist.feature.settings.FakeDealerProfileDao
import com.theloop.regassist.feature.settings.data.DealerProfileEntity
import com.theloop.regassist.feature.settings.data.DealerProfileRepository
import com.theloop.regassist.feature.settings.domain.DealerProfile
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
    private var hasDocuments = false
    private val dao = FakeApplicationDao(hasDocuments = { hasDocuments })
    private val dealerDao = FakeDealerProfileDao()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val catalog = bundledConfig.catalog

    // The view model validates against the real clock, so dates are relative to it.
    private val today = LocalDate.now()

    /** Opens the form with [formId], or a new one; [isNew] when the application was just created for it. */
    private fun TestScope.viewModel(formId: Long? = null, isNew: Boolean = false) =
        FormViewModel(
            SavedStateHandle(
                formId?.let { mapOf(ApplicationRoute.APPLICATION_ID to it, ApplicationRoute.IS_NEW to isNew) } ?: emptyMap(),
            ),
            ApplicationRepository(dao),
            testConfigRepository(),
            DealerProfileRepository(dealerDao),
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
        onTextChange(Form20Field.FullName, "Ravi Kumar")
        onRelationTypeChange(RelationType.SonOf)
        onTextChange(Form20Field.RelationName, "Mohan Kumar")
        onTextChange(Form20Field.Age, "34")
        onTextChange(Form20Field.Mobile, "9876543210")
        onTextChange(Form20Field.PlaceOfBirth, "Pune")
    }

    private fun FormViewModel.fillAddress() {
        onTextChange(Form20Field.PermanentLine1, validAddress.line1)
        onTextChange(Form20Field.PermanentCity, validAddress.city)
        onTextChange(Form20Field.PermanentDistrict, validAddress.district)
        onTextChange(Form20Field.PermanentState, validAddress.state)
        onTextChange(Form20Field.PermanentPinCode, validAddress.pinCode)
        onTextChange(Form20Field.DurationOfStay, "5 years")
    }

    private fun FormViewModel.fillVehicle() {
        pickVehicle("Honda", "Activa 6G", "Standard")
        onTextChange(Form20Field.ChassisNumber, "MA1TA2B3C4D567890")
        onTextChange(Form20Field.EngineOrMotorNumber, "JF50E1234567")
        onTextChange(Form20Field.MonthYearOfManufacture, "01/2026")
        onTextChange(Form20Field.Colour, "Pearl White")
        onTextChange(Form20Field.InvoiceNumber, "INV-1")
        onDateChange(Form20Field.InvoiceDate, today)
    }

    private fun FormViewModel.fillInsurance() {
        onTextChange(Form20Field.InsuranceNumber, "POL1234")
        onDateChange(Form20Field.InsuranceDate, today)
        onTextChange(Form20Field.InsuranceCompany, "New India Assurance")
        onDateChange(Form20Field.InsuranceValidFrom, today)
        onDateChange(Form20Field.InsuranceValidTo, today.plusYears(5))
    }

    private fun FormViewModel.fillAll() {
        fillOwner()
        fillAddress()
        fillVehicle()
        fillInsurance()
    }

    // Loading

    @Test
    fun `a new form starts blank on the first step`() = runTest(dispatcher) {
        dao.insertApplication(Form20(owner = OwnerDetails(fullName = "Someone else")))
        val vm = viewModel()
        assertFalse(vm.state.isLoading)
        assertEquals(Form20(), vm.state.form)
        assertEquals(OwnerStep, vm.state.step)
        assertEquals(ApplicationStatus.DocumentsPending, vm.state.status)
        assertEquals(Form20Field.FullName, vm.state.focusField)
    }

    @Test
    fun `opens the requested application where it was left, with its status`() = runTest(dispatcher) {
        dao.insertApplication(Form20(owner = OwnerDetails(fullName = "Other")))
        val id = dao.insertApplication(
            Form20(owner = OwnerDetails(fullName = "Ravi")),
            step = VehicleStep,
            status = ApplicationStatus.InReview,
        )

        val vm = viewModel(id)

        assertEquals("Ravi", vm.state.form.owner.fullName)
        assertEquals(VehicleStep, vm.state.step)
        assertEquals(ApplicationStatus.InReview, vm.state.status)
        assertNull(vm.state.focusField)
    }

    @Test
    fun `opening a form without editing it does not rewrite it`() = runTest(dispatcher) {
        val id = dao.insertApplication(Form20(owner = OwnerDetails(fullName = "Ravi")), updatedAt = 1)

        viewModel(id).close()
        advanceUntilIdle()

        assertEquals(1, dao.rows.single().updatedAt)
    }

    @Test
    fun `follows the dealer profile from settings`() = runTest(dispatcher) {
        val vm = viewModel()
        assertEquals(DealerProfile(), vm.state.dealer)

        dealerDao.save(DealerProfileEntity(name = "Sai Motors", address = validAddress))
        advanceUntilIdle()

        assertEquals(DealerProfile("Sai Motors", validAddress), vm.state.dealer)
    }

    // Next

    @Test
    fun `next on an invalid step shows its errors, focuses the first and stays`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.FullName, "Ravi Kumar")

        assertFalse(vm.onNext())

        assertEquals(OwnerStep, vm.state.step)
        assertEquals(
            setOf(
                Form20Field.RelationType,
                Form20Field.RelationName,
                Form20Field.Age,
                Form20Field.Mobile,
                Form20Field.PlaceOfBirth,
            ),
            vm.state.errors.keys,
        )
        assertEquals(Form20Field.RelationType, vm.state.focusField)
    }

    @Test
    fun `next on a valid step advances and focuses the next step's first text field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillOwner()

        assertTrue(vm.onNext())

        assertEquals(AddressStep, vm.state.step)
        assertTrue(vm.state.errors.isEmpty())
        assertEquals(Form20Field.PermanentLine1, vm.state.focusField)
    }

    @Test
    fun `the vehicle step opens on the maker`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillOwner()
        vm.fillAddress()
        vm.onEditStep(AddressStep)

        vm.onNext()

        assertEquals(Form20Field.Maker, vm.state.focusField)
    }

    @Test
    fun `finance step focuses the financier only when financed`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onEditStep(VehicleStep)

        vm.onNext()
        assertEquals(Form20Field.InsuranceNumber, vm.state.focusField)

        vm.onFinanceTypeChange(FinanceType.Hypothecation)
        vm.onEditStep(VehicleStep)
        vm.onNext()
        assertEquals(Form20Field.FinancierName, vm.state.focusField)
    }

    @Test
    fun `back returns to the previous step`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillOwner()
        vm.onNext()

        vm.onBack()

        assertEquals(OwnerStep, vm.state.step)
    }

    // Blur and live validation

    @Test
    fun `leaving an empty field shows no error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onFieldBlur(Form20Field.FullName)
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

    // Switches and options that show or hide fields

    @Test
    fun `ending the finance agreement clears the financier errors`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onFinanceTypeChange(FinanceType.HirePurchaseOrLease)
        assertEquals(Form20Field.FinancierName, vm.state.focusField)
        vm.onEditStep(FinanceInsuranceStep)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.FinancierName])
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.FinancierPinCode])

        vm.onFinanceTypeChange(FinanceType.None)

        assertTrue(vm.state.errors.keys.none { it.name.startsWith("Financier") })
    }

    @Test
    fun `a separate temporary address is focused when turned on and its errors go when turned off`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onSameAddressChange(false)
            assertEquals(Form20Field.TemporaryLine1, vm.state.focusField)
            vm.onTextChange(Form20Field.TemporaryPinCode, "12")
            vm.onFieldBlur(Form20Field.TemporaryPinCode)
            assertEquals(FieldError.InvalidFormat, vm.state.errors[Form20Field.TemporaryPinCode])

            vm.onSameAddressChange(true)

            assertTrue(vm.state.errors.isEmpty())
            assertTrue(vm.state.form.owner.temporarySameAsPermanent)
        }

    @Test
    fun `being born outside India asks for the migration date`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onBornOutsideIndiaChange(true)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.MigratedOn])

        vm.onBornOutsideIndiaChange(false)

        assertNull(vm.state.errors[Form20Field.MigratedOn])
    }

    @Test
    fun `an insurance exemption swaps the insurance details for the order`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onEditStep(FinanceInsuranceStep)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.InsuranceNumber])

        vm.onInsuranceExemptedChange(true)

        assertEquals(Form20Field.ExemptionOrderReference, vm.state.focusField)
        assertNull(vm.state.errors[Form20Field.InsuranceNumber])
    }

    @Test
    fun `a used vehicle asks for its previous registration`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onVehicleStatusChange(VehicleStatus.ExArmy)
        assertEquals(Form20Field.PreviousRegistration, vm.state.focusField)
        assertEquals(VehicleStatus.ExArmy, vm.state.form.vehicle.vehicleStatus)
    }

    @Test
    fun `picking a date of birth replaces the age and its error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.Age])

        vm.onDateChange(Form20Field.DateOfBirth, today.minusYears(30))

        assertNull(vm.state.errors[Form20Field.Age])
        assertEquals(today.minusYears(30), vm.state.form.owner.dateOfBirth)
    }

    // Dates

    @Test
    fun `each date lands in its own field`() = runTest(dispatcher) {
        val vm = viewModel()
        val dates = listOf(
            Form20Field.DateOfBirth, Form20Field.MigratedOn, Form20Field.InvoiceDate, Form20Field.InsuranceDate,
            Form20Field.InsuranceValidFrom, Form20Field.InsuranceValidTo, Form20Field.FeeDate,
        ).mapIndexed { index, field -> field to today.minusDays(index.toLong()) }

        dates.forEach { (field, date) -> vm.onDateChange(field, date) }

        val f = vm.state.form
        assertEquals(
            dates.map { it.second },
            listOf(
                f.owner.dateOfBirth, f.owner.migratedOn, f.purchase.invoiceDate, f.insurance.date,
                f.insurance.validFrom, f.insurance.validTo, f.fee.feeDate,
            ),
        )
    }

    @Test
    fun `a later start date shows up on the shown end date error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onDateChange(Form20Field.InsuranceValidFrom, today)
        vm.onDateChange(Form20Field.InsuranceValidTo, today.plusYears(1))
        vm.onDateChange(Form20Field.InsuranceValidFrom, today.plusYears(2))
        vm.onFieldBlur(Form20Field.InsuranceValidTo)
        assertEquals(FieldError.NotAfterStart, vm.state.errors[Form20Field.InsuranceValidTo])

        vm.onDateChange(Form20Field.InsuranceValidFrom, today)

        assertNull(vm.state.errors[Form20Field.InsuranceValidTo])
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
        assertEquals(VehicleClass.MotorcycleWithoutGear, vehicle.vehicleClass)
        assertEquals(FuelType.Petrol, vehicle.fuelType)
        assertEquals(BodyType.Scooter, vehicle.bodyType)
        assertEquals("1", vehicle.cylinders)
        assertEquals("7.79", vehicle.horsepower)
        assertEquals("109.51", vehicle.cubicCapacity)
        assertEquals("1260 mm", vehicle.makersClassificationOrWheelbase)
        assertEquals("2", vehicle.seatingCapacity)
        assertEquals("106", vehicle.unladenWeight)
    }

    @Test
    fun `an electric variant leaves cubic capacity and cylinders empty`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Ather", "450X", "2.9 kWh")
        assertEquals("", vm.state.form.vehicle.cubicCapacity)
        assertEquals("", vm.state.form.vehicle.cylinders)
        assertEquals(FuelType.Electric, vm.state.form.vehicle.fuelType)
    }

    @Test
    fun `changing the maker clears model, variant and specs but keeps what the model doesn't decide`() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.fillVehicle()
            vm.onVehicleStatusChange(VehicleStatus.Imported)

            vm.onMakerSelect("TVS")

            val vehicle = vm.state.form.vehicle
            assertEquals("TVS", vehicle.maker)
            assertEquals("", vehicle.model)
            assertEquals("", vehicle.variant)
            assertNull(vehicle.vehicleClass)
            assertNull(vehicle.fuelType)
            assertEquals("", vehicle.horsepower)
            assertEquals("", vehicle.unladenWeight)
            assertEquals("MA1TA2B3C4D567890", vehicle.chassisNumber)
            assertEquals("JF50E1234567", vehicle.engineOrMotorNumber)
            assertEquals("01/2026", vehicle.monthYearOfManufacture)
            assertEquals("Pearl White", vehicle.colour)
            assertEquals(VehicleStatus.Imported, vehicle.vehicleStatus)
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
        vm.onEditStep(VehicleStep)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.Maker])

        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        val vehicleChoice = setOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant, Form20Field.Horsepower)
        assertTrue(vm.state.errors.keys.none { it in vehicleChoice })
    }

    // Spec override

    @Test
    fun `editing specs focuses cylinders, or horsepower for electric vehicles`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")

        vm.onEditSpecs()
        assertTrue(vm.state.isEditingSpecs)
        assertEquals(Form20Field.Cylinders, vm.state.focusField)

        vm.pickVehicle("Ather", "450X", "2.9 kWh")
        vm.onEditSpecs()
        assertEquals(Form20Field.Horsepower, vm.state.focusField)
    }

    @Test
    fun `edited specs are kept until another variant is picked`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")
        vm.onEditSpecs()
        vm.onTextChange(Form20Field.UnladenWeight, "108")
        vm.onBodyTypeChange(BodyType.Motorcycle)
        vm.onVehicleClassChange(VehicleClass.MotorcycleWithGear)
        assertEquals("108", vm.state.form.vehicle.unladenWeight)
        assertEquals(BodyType.Motorcycle, vm.state.form.vehicle.bodyType)

        vm.onVariantSelect(catalog.variants("Honda", "Activa 6G").first { it.name == "Standard" })

        assertEquals("106", vm.state.form.vehicle.unladenWeight)
        assertEquals(BodyType.Scooter, vm.state.form.vehicle.bodyType)
        assertEquals(VehicleClass.MotorcycleWithoutGear, vm.state.form.vehicle.vehicleClass)
        assertFalse(vm.state.isEditingSpecs)
    }

    @Test
    fun `an invalid spec on next opens the specs for editing`() = runTest(dispatcher) {
        val id = dao.insertApplication(
            validForm.copy(vehicle = validForm.vehicle.copy(seatingCapacity = "0")),
            step = VehicleStep,
        )
        val vm = viewModel(id)
        assertFalse(vm.state.isEditingSpecs)

        vm.onNext()

        assertTrue(vm.state.isEditingSpecs)
        assertEquals(Form20Field.SeatingCapacity, vm.state.focusField)
    }

    @Test
    fun `switching to electric clears the cubic capacity and cylinder errors`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.pickVehicle("Honda", "Activa 6G", "DLX")
        vm.onEditSpecs()
        vm.onTextChange(Form20Field.CubicCapacity, "")
        vm.onTextChange(Form20Field.Cylinders, "")
        vm.onEditStep(VehicleStep)
        vm.onNext()
        assertEquals(FieldError.Required, vm.state.errors[Form20Field.CubicCapacity])

        vm.onFuelTypeChange(FuelType.Electric)

        assertNull(vm.state.errors[Form20Field.CubicCapacity])
        assertNull(vm.state.errors[Form20Field.Cylinders])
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
    fun `decimal fields keep digits and one decimal point`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.CubicCapacity, "1a09.5.1")
        vm.onTextChange(Form20Field.Horsepower, "7.7.9 bhp")
        vm.onTextChange(Form20Field.FeePaid, "1,500.50")
        assertEquals("109.51", vm.state.form.vehicle.cubicCapacity)
        assertEquals("7.79", vm.state.form.vehicle.horsepower)
        assertEquals("1500.50", vm.state.form.fee.feePaid)
    }

    @Test
    fun `counts keep only digits`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.SeatingCapacity, "2 seats")
        vm.onTextChange(Form20Field.UnladenWeight, "106 kg")
        vm.onTextChange(Form20Field.Cylinders, "1 cyl")
        vm.onTextChange(Form20Field.Age, "34 years")
        assertEquals("2", vm.state.form.vehicle.seatingCapacity)
        assertEquals("106", vm.state.form.vehicle.unladenWeight)
        assertEquals("1", vm.state.form.vehicle.cylinders)
        assertEquals("34", vm.state.form.owner.age)
    }

    @Test
    fun `mobile keeps only digits, up to 10`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Mobile, "+91 98765-432109")
        assertEquals("9198765432", vm.state.form.owner.mobile)
    }

    @Test
    fun `every pin code keeps only digits, up to 6`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.PermanentPinCode, "411 0012")
        vm.onTextChange(Form20Field.FinancierPinCode, "PIN 411004")
        assertEquals("411001", vm.state.form.owner.permanentAddress.pinCode)
        assertEquals("411004", vm.state.form.finance.financierAddress.pinCode)
    }

    @Test
    fun `address parts land in their own address`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.PermanentCity, "Pune")
        vm.onTextChange(Form20Field.TemporaryCity, "Mumbai")
        vm.onTextChange(Form20Field.FinancierCity, "Nashik")
        assertEquals("Pune", vm.state.form.owner.permanentAddress.city)
        assertEquals("Mumbai", vm.state.form.owner.temporaryAddress.city)
        assertEquals("Nashik", vm.state.form.finance.financierAddress.city)
    }

    @Test
    fun `pan keeps letters and digits, up to 10`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.Pan, "abcde-1234-fg")
        assertEquals("abcde1234f", vm.state.form.owner.pan)
    }

    @Test
    fun `month and year keep digits and a slash, up to 7`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.MonthYearOfManufacture, "Nov 11/20261")
        assertEquals("11/2026", vm.state.form.vehicle.monthYearOfManufacture)
    }

    @Test
    fun `chassis is capped at 17 and kept as typed`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.ChassisNumber, "ma1ta2b3c4d5678901")
        assertEquals("ma1ta2b3c4d567890", vm.state.form.vehicle.chassisNumber)
    }

    @Test
    fun `lowercase codes are accepted and saved uppercased on submit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.ChassisNumber, "ma1ta2b3c4d567890")
        vm.onTextChange(Form20Field.EngineOrMotorNumber, "jf50e1234567")
        vm.onTextChange(Form20Field.Pan, "abcde1234f")
        vm.onEditStep(FormStep.Review)

        vm.onSubmit()
        advanceUntilIdle()

        assertEquals("MA1TA2B3C4D567890", dao.form.vehicle.chassisNumber)
        assertEquals("JF50E1234567", dao.form.vehicle.engineOrMotorNumber)
        assertEquals("ABCDE1234F", dao.form.owner.pan)
    }

    // Scanning

    @Test
    fun `scanning opens the camera for that field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onScan(Form20Field.EngineOrMotorNumber)
        assertEquals(Form20Field.EngineOrMotorNumber, vm.state.scanField)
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
        vm.onTextChange(Form20Field.ChassisNumber, "MA1")
        vm.onFieldBlur(Form20Field.ChassisNumber)
        vm.onScan(Form20Field.ChassisNumber)

        vm.onScanConfirm("MA1TA2B3C4D567890")

        assertNull(vm.state.errors[Form20Field.ChassisNumber])
    }

    @Test
    fun `dismissing the scanner leaves the field unchanged`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.EngineOrMotorNumber, "JF50E")
        vm.onScan(Form20Field.EngineOrMotorNumber)

        vm.onScanDismiss()

        assertEquals("JF50E", vm.state.form.vehicle.engineOrMotorNumber)
        assertNull(vm.state.scanField)
    }

    // Auto-save

    @Test
    fun `saves the draft only after typing pauses`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.FullName, "Ravi")

        advanceTimeBy(FormViewModel.AUTO_SAVE_DEBOUNCE_MS - 1)
        runCurrent()
        assertTrue(dao.rows.isEmpty())

        advanceTimeBy(2)
        runCurrent()
        assertEquals("Ravi", dao.form.owner.fullName)
        assertEquals(ApplicationStatus.DocumentsPending.name, dao.rows.single().status)
    }

    @Test
    fun `later edits update the same draft`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.FullName, "Ravi")
        advanceUntilIdle()
        vm.fillOwner()
        vm.onNext()
        advanceUntilIdle()

        assertEquals("Ravi Kumar", dao.form.owner.fullName)
        assertEquals(AddressStep.key, dao.rows.single().step)
    }

    @Test
    fun `a blank form is never saved`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onFinanceTypeChange(FinanceType.Hypothecation)
        vm.onFinanceTypeChange(FinanceType.None)
        advanceUntilIdle()
        vm.close()
        advanceUntilIdle()
        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun `a new application left untouched is discarded on close`() = runTest(dispatcher) {
        val vm = viewModel(dao.insertApplication(), isNew = true)

        vm.close()
        advanceUntilIdle()

        assertTrue(dao.rows.isEmpty())
    }

    @Test
    fun `a new application is kept once something is typed, even just before closing`() = runTest(dispatcher) {
        val vm = viewModel(dao.insertApplication(), isNew = true)
        vm.onTextChange(Form20Field.FullName, "Ravi")

        vm.close()
        advanceUntilIdle()

        assertEquals("Ravi", dao.form.owner.fullName)
    }

    @Test
    fun `a new application with documents is kept`() = runTest(dispatcher) {
        val vm = viewModel(dao.insertApplication(), isNew = true)
        hasDocuments = true

        vm.close()
        advanceUntilIdle()

        assertEquals(1, dao.rows.size)
    }

    @Test
    fun `an existing blank application is never discarded`() = runTest(dispatcher) {
        val vm = viewModel(dao.insertApplication())

        vm.close()
        advanceUntilIdle()

        assertEquals(1, dao.rows.size)
    }

    @Test
    fun `a new application focuses the first field, an opened one doesn't`() = runTest(dispatcher) {
        assertEquals(Form20Field.FullName, viewModel(dao.insertApplication(), isNew = true).state.focusField)
        assertNull(viewModel(dao.insertApplication()).state.focusField)
    }

    @Test
    fun `leaving before the debounce still saves the last edit`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onTextChange(Form20Field.FullName, "Ravi")

        vm.close() // The screen closes before the debounced save fires.
        advanceUntilIdle()

        assertEquals("Ravi", dao.form.owner.fullName)
    }

    // Submit and status

    @Test
    fun `submit with an invalid form jumps to the first step with an error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.EngineOrMotorNumber, "")
        vm.onEditStep(FormStep.Review)

        assertFalse(vm.onSubmit())

        assertEquals(VehicleStep, vm.state.step)
        assertEquals(Form20Field.EngineOrMotorNumber, vm.state.focusField)
    }

    @Test
    fun `fix errors on review jumps to the first invalid field`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.PermanentPinCode, "123")
        vm.onEditStep(FormStep.Review)

        vm.onFixErrors()

        assertEquals(AddressStep, vm.state.step)
        assertEquals(Form20Field.PermanentPinCode, vm.state.focusField)
        assertEquals(FieldError.InvalidFormat, vm.state.errors[Form20Field.PermanentPinCode])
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
    fun `a reopened submitted application says so`() = runTest(dispatcher) {
        val id = dao.insertApplication(validForm, step = FormStep.Review, status = ApplicationStatus.Registered)
        assertTrue(viewModel(id).state.isSubmitted)
        assertFalse(viewModel().state.isSubmitted)
    }

    @Test
    fun `submit saves the form normalized and submitted to the RTO, then closes`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        vm.onTextChange(Form20Field.FullName, "  Ravi Kumar ")
        vm.onEditStep(FormStep.Review)

        assertTrue(vm.onSubmit())
        advanceUntilIdle()

        val row = dao.rows.single()
        assertEquals(ApplicationStatus.SubmittedToRto.name, row.status)
        assertEquals("Ravi Kumar", dao.form.owner.fullName)
        assertEquals(FormStep.Review.key, row.step)
        assertEquals(
            listOf(ApplicationStatus.DocumentsPending.name, ApplicationStatus.SubmittedToRto.name),
            dao.history.map { it.status },
        )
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

        assertEquals(ApplicationStatus.SubmittedToRto.name, dao.rows.single().status)
    }

    @Test
    fun `submitting right after typing does not leave a duplicate form`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.fillAll()
        advanceUntilIdle()
        vm.onTextChange(Form20Field.EngineOrMotorNumber, "JF50E7654321")

        vm.onSubmit() // Before the debounced save fires.
        advanceUntilIdle()

        assertEquals(1, dao.rows.size)
        assertEquals("JF50E7654321", dao.form.vehicle.engineOrMotorNumber)
    }

    @Test
    fun `changing the status saves even a blank new form and records the change`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onStatusChange(ApplicationStatus.InReview)
        advanceUntilIdle()

        assertEquals(ApplicationStatus.InReview, vm.state.status)
        assertEquals(ApplicationStatus.InReview.name, dao.rows.single().status)
        assertEquals(2, dao.history.size)
    }

    @Test
    fun `generating the form moves the application on, but never back`() = runTest(dispatcher) {
        val early = viewModel(dao.insertApplication(validForm, status = ApplicationStatus.InReview))
        early.onFormGenerated()
        advanceUntilIdle()
        assertEquals(ApplicationStatus.FormGenerated, early.state.status)

        val submitted = viewModel(dao.insertApplication(validForm, status = ApplicationStatus.SubmittedToRto))
        submitted.onFormGenerated()
        advanceUntilIdle()
        assertEquals(ApplicationStatus.SubmittedToRto, submitted.state.status)
    }

    // Values from documents

    @Test
    fun `the fields the user changes are saved as edited`() = runTest(dispatcher) {
        val id = dao.insertApplication()
        val vm = viewModel(id)

        vm.onTextChange(Form20Field.FullName, "Ravi")
        vm.onFinanceTypeChange(FinanceType.Hypothecation)
        vm.pickVehicle("Honda", "Activa 6G", "DLX")
        advanceUntilIdle()

        val edited = ApplicationRepository(dao).get(id)!!.editedFields
        assertEquals(
            setOf(Form20Field.FullName, Form20Field.FinanceType, Form20Field.Maker, Form20Field.Model, Form20Field.Variant) + CatalogSpecFields,
            edited,
        )
        assertEquals(edited, vm.state.editedFields)
    }

    @Test
    fun `values filled from documents while the form is open show up, leaving what the user typed`() = runTest(dispatcher) {
        val id = dao.insertApplication()
        val vm = viewModel(id)
        vm.onTextChange(Form20Field.FullName, "Ravi K")

        // Read from a document before the name was saved, so the stored form doesn't know it's edited.
        ApplicationRepository(dao).applyExtraction(id) { form, edited ->
            val read = mapOf(
                Form20Field.FullName to Candidate("RAVI KUMAR", ExtractionConfidence.High, listOf(1)),
                Form20Field.ChassisNumber to Candidate("ME4JF50EKPT123456", ExtractionConfidence.High, listOf(1)),
            )
            form.withExtracted(MergeResult(read, emptyList()), edited)
        }
        advanceUntilIdle()

        assertEquals("Ravi K", vm.state.form.owner.fullName)
        assertEquals("ME4JF50EKPT123456", vm.state.form.vehicle.chassisNumber)
        assertEquals("Ravi K", dao.form.owner.fullName)
        assertEquals("ME4JF50EKPT123456", dao.form.vehicle.chassisNumber)
        assertEquals(setOf(Form20Field.FullName), ApplicationRepository(dao).get(id)!!.editedFields)
    }

    @Test
    fun `a shown error goes once a document fills its field`() = runTest(dispatcher) {
        val id = dao.insertApplication()
        val vm = viewModel(id)
        vm.onNext()
        assertTrue(Form20Field.FullName in vm.state.errors)

        ApplicationRepository(dao).applyExtraction(id) { form, _ -> form.withText(Form20Field.FullName, "Ravi Kumar") }
        advanceUntilIdle()

        assertEquals("Ravi Kumar", vm.state.form.owner.fullName)
        assertFalse(Form20Field.FullName in vm.state.errors)
    }
}

