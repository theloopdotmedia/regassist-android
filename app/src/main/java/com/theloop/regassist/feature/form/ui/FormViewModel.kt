package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleCatalogRepository
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.data.cubicCapacityText
import com.theloop.regassist.feature.form.data.horsepowerText
import com.theloop.regassist.feature.form.data.wheelbaseText
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.SpecFields
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleDetails
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.address
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.normalized
import com.theloop.regassist.feature.form.domain.outputValue
import com.theloop.regassist.feature.form.domain.withAddress
import com.theloop.regassist.feature.settings.data.DealerProfileRepository
import com.theloop.regassist.feature.settings.domain.DealerProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FormUiState(
    val form: Form20 = Form20(),
    val step: FormStep = FormStep.Owner,
    /** Errors currently shown. Fields only appear here after blur or Next. */
    val errors: Map<Form20Field, FieldError> = emptyMap(),
    /** One-shot request for the UI to scroll to and focus a field. */
    val focusField: Form20Field? = null,
    val catalog: VehicleCatalog = VehicleCatalog(emptyList()),
    /** Whether the vehicle specs are shown as editable fields instead of read-only values. */
    val isEditingSpecs: Boolean = false,
    /** The field being scanned with the camera, if any. */
    val scanField: Form20Field? = null,
    val status: ApplicationStatus = ApplicationStatus.DocumentsPending,
    /** Printed as item 10; set up in Settings. */
    val dealer: DealerProfile = DealerProfile(),
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    /** Set once the form is submitted, so the screen can close. */
    val isClosed: Boolean = false,
) {
    val isSubmitted: Boolean get() = status.isSubmitted
}

/** Opens the application with [FormRoute.formId], or a new one. */
@HiltViewModel
class FormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val applications: ApplicationRepository,
    private val catalogs: VehicleCatalogRepository,
    private val dealers: DealerProfileRepository,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FormUiState())
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    private var formId: Long? = savedStateHandle.get<Long>(FormRoute.FORM_ID)?.takeIf { it != FormRoute.NEW }

    // What's in the database, so unchanged forms aren't rewritten (which would reorder the list).
    private var lastSaved = SaveSnapshot(Form20(), FormStep.Owner)

    // Serializes writes so submitting can't race a pending auto-save.
    private val saveLock = Mutex()

    init {
        viewModelScope.launch {
            dealers.observe().collect { dealer -> _uiState.update { it.copy(dealer = dealer) } }
        }
        viewModelScope.launch {
            val catalog = catalogs.catalog()
            formId?.let { applications.get(it) }?.let { saved ->
                lastSaved = SaveSnapshot(saved.form, saved.step)
                _uiState.update { it.copy(form = saved.form, step = saved.step, status = saved.status) }
            }
            _uiState.update {
                // A new form is ready for typing straight away.
                it.copy(catalog = catalog, isLoading = false, focusField = Form20Field.FullName.takeIf { formId == null })
            }
            autoSave()
        }
    }

    // Leaving within the debounce window would lose the last edits, so save once more on a
    // scope that outlives this screen.
    override fun onCleared() {
        appScope.launch { saveCurrent() }
    }

    fun onTextChange(field: Form20Field, value: String) {
        updateForm(field) { it.withText(field, value.filtered(field)) }
    }

    fun onDateChange(field: Form20Field, date: LocalDate) {
        updateForm(field) { it.withDate(field, date) }
        // A date can settle another field: the age once a birth date gives it, or the end of
        // the insurance period once its start moves.
        when (field) {
            Form20Field.DateOfBirth -> revalidateShown(Form20Field.Age)
            Form20Field.InsuranceValidFrom -> revalidateShown(Form20Field.InsuranceValidTo)
            else -> Unit
        }
    }

    fun onRelationTypeChange(type: RelationType) =
        updateForm(Form20Field.RelationType) { it.copy(owner = it.owner.copy(relationType = type)) }

    fun onOwnershipTypeChange(type: OwnershipType) =
        updateForm(Form20Field.OwnershipType) { it.copy(owner = it.owner.copy(ownershipType = type)) }

    fun onVehicleClassChange(vehicleClass: VehicleClass) =
        updateForm(Form20Field.VehicleClass) { it.copy(vehicle = it.vehicle.copy(vehicleClass = vehicleClass)) }

    fun onBodyTypeChange(bodyType: BodyType) =
        updateForm(Form20Field.BodyType) { it.copy(vehicle = it.vehicle.copy(bodyType = bodyType)) }

    fun onFuelTypeChange(fuelType: FuelType) =
        updateForm(Form20Field.FuelType) { it.copy(vehicle = it.vehicle.copy(fuelType = fuelType)) }

    fun onVehicleStatusChange(status: VehicleStatus) = toggle(Form20Field.PreviousRegistration) {
        it.copy(vehicle = it.vehicle.copy(vehicleStatus = status))
    }

    fun onFinanceTypeChange(type: FinanceType) = toggle(Form20Field.FinancierName) {
        it.copy(finance = it.finance.copy(type = type))
    }

    fun onSameAddressChange(same: Boolean) = toggle(Form20Field.TemporaryLine1) {
        it.copy(owner = it.owner.copy(temporarySameAsPermanent = same))
    }

    fun onBornOutsideIndiaChange(outside: Boolean) = toggle(Form20Field.MigratedOn) {
        it.copy(owner = it.owner.copy(bornOutsideIndia = outside))
    }

    fun onInsuranceExemptedChange(exempted: Boolean) =
        toggle(if (exempted) Form20Field.ExemptionOrderReference else Form20Field.InsuranceNumber) {
            it.copy(insurance = it.insurance.copy(exempted = exempted))
        }

    // Choosing a maker or model clears everything below it, since it no longer applies.
    fun onMakerSelect(maker: String) {
        if (maker == _uiState.value.form.vehicle.maker) return moveFocus(Form20Field.Model)
        selectVehicle(Form20Field.Model) { it.withCatalogEntry(maker) }
    }

    fun onModelSelect(model: String) {
        if (model == _uiState.value.form.vehicle.model) return moveFocus(Form20Field.Variant)
        selectVehicle(Form20Field.Variant) { it.withCatalogEntry(it.maker, model) }
    }

    /** Fills the specs from the catalog, replacing any manual edits. */
    fun onVariantSelect(variant: VehicleVariant) {
        selectVehicle(Form20Field.ChassisNumber) { it.withCatalogEntry(it.maker, it.model, variant) }
    }

    fun onEditSpecs() {
        _uiState.update { state ->
            val first = if (state.form.applies(Form20Field.Cylinders)) Form20Field.Cylinders else Form20Field.Horsepower
            state.copy(isEditingSpecs = true, focusField = first)
        }
    }

    fun onScan(field: Form20Field) {
        _uiState.update { it.copy(scanField = field) }
    }

    /** Fills the scanned field with the value the user confirmed and checks it. */
    fun onScanConfirm(value: String) {
        val field = _uiState.value.scanField ?: return
        onTextChange(field, value.trim())
        _uiState.update {
            it.copy(scanField = null, errors = it.errors.revalidated(field, it.form), focusField = null)
        }
    }

    fun onScanDismiss() {
        _uiState.update { it.copy(scanField = null) }
    }

    /** Shows the field's error once the user leaves it, unless it was left empty. */
    fun onFieldBlur(field: Form20Field) {
        _uiState.update { state ->
            if (state.form.outputValue(field) == null && field !in state.errors) state
            else state.copy(errors = state.errors.revalidated(field, state.form))
        }
    }

    /** Moves to the next step if this one is valid. Returns false when errors kept the user here. */
    fun onNext(): Boolean {
        val state = _uiState.value
        val stepErrors = Form20Validator.validate(state.form).filterKeys { it in state.step.fields }
        if (stepErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    errors = it.errors + stepErrors,
                    focusField = state.step.fields.first { field -> field in stepErrors },
                    isEditingSpecs = it.isEditingSpecs || stepErrors.hasSpecError(),
                )
            }
            return false
        }
        val next = FormStep.entries[state.step.ordinal + 1]
        _uiState.update { it.copy(step = next, focusField = firstEntryField(next, it.form)) }
        return true
    }

    fun onBack() {
        _uiState.update { it.copy(step = FormStep.entries[it.step.ordinal - 1], focusField = null) }
    }

    fun onEditStep(step: FormStep) {
        _uiState.update { it.copy(step = step, focusField = null) }
    }

    fun onFocusHandled() {
        _uiState.update { it.copy(focusField = null) }
    }

    /** Saves the form as submitted to the RTO, then closes it. Returns false when errors stopped it. */
    fun onSubmit(): Boolean {
        if (_uiState.value.isSubmitting) return true
        if (showFirstError()) return false
        _uiState.update { it.copy(isSubmitting = true, form = it.form.normalized(), step = FormStep.Review) }
        viewModelScope.launch {
            changeStatus(ApplicationStatus.SubmittedToRto)
            _uiState.update { it.copy(isSubmitting = false, isClosed = true) }
        }
        return true
    }

    /** Moves the application to [status], saving it first if it's new. */
    fun onStatusChange(status: ApplicationStatus) {
        viewModelScope.launch { changeStatus(status) }
    }

    /** A PDF was made, which moves an application that hadn't got that far to [ApplicationStatus.FormGenerated]. */
    fun onFormGenerated() {
        if (_uiState.value.status < ApplicationStatus.FormGenerated) onStatusChange(ApplicationStatus.FormGenerated)
    }

    /** Takes the user to the first invalid field, from Review. */
    fun onFixErrors() {
        showFirstError()
    }

    /** Shows every error and jumps to the first one's step and field. False if the form is valid. */
    private fun showFirstError(): Boolean {
        val errors = Form20Validator.validate(_uiState.value.form)
        if (errors.isEmpty()) return false
        val step = FormStep.entries.first { step -> step.fields.any { it in errors } }
        _uiState.update {
            it.copy(
                step = step,
                errors = errors,
                focusField = step.fields.first { field -> field in errors },
                isEditingSpecs = it.isEditingSpecs || errors.hasSpecError(),
            )
        }
        return true
    }

    private suspend fun changeStatus(status: ApplicationStatus) {
        saveCurrent(evenIfNew = true)
        applications.setStatus(checkNotNull(formId), status)
        _uiState.update { it.copy(status = status) }
    }

    @OptIn(FlowPreview::class)
    private suspend fun autoSave() {
        _uiState
            .map { it.form to it.step }
            .distinctUntilChanged()
            .debounce(AUTO_SAVE_DEBOUNCE_MS)
            .collect { saveCurrent() }
    }

    // Reads the latest state under the lock, so queued saves never write stale data.
    // A new form isn't stored until something is typed, unless [evenIfNew].
    private suspend fun saveCurrent(evenIfNew: Boolean = false) = saveLock.withLock {
        val state = _uiState.value
        val current = SaveSnapshot(state.form, state.step)
        if (current == lastSaved && !(evenIfNew && formId == null)) return@withLock
        formId = applications.save(formId, state.form, state.step)
        lastSaved = current
    }

    private fun moveFocus(field: Form20Field) {
        _uiState.update { it.copy(focusField = field) }
    }

    private fun selectVehicle(next: Form20Field, change: (VehicleDetails) -> VehicleDetails) {
        _uiState.update { state ->
            state.copy(
                form = state.form.copy(vehicle = change(state.form.vehicle)),
                // The picked field is now valid and the ones below it start fresh.
                errors = state.errors - VehicleSelectionFields,
                focusField = next,
                isEditingSpecs = false,
            )
        }
    }

    /**
     * Applies a switch or option that shows or hides fields: errors for fields that no longer
     * apply go, and [revealed] is focused if it just appeared.
     */
    private fun toggle(revealed: Form20Field, change: (Form20) -> Form20) {
        _uiState.update { state ->
            val form = change(state.form)
            state.copy(
                form = form,
                errors = state.errors.filterKeys { form.applies(it) },
                focusField = revealed.takeIf { form.applies(it) && !state.form.applies(it) && it !in DateFields },
            )
        }
    }

    private fun updateForm(field: Form20Field, change: (Form20) -> Form20) {
        _uiState.update { state ->
            val form = change(state.form)
            val errors = if (field in state.errors) state.errors.revalidated(field, form) else state.errors
            // Fields can stop applying, e.g. cubic capacity once the fuel is electric.
            state.copy(form = form, errors = errors.filterKeys { form.applies(it) })
        }
    }

    private fun revalidateShown(field: Form20Field) {
        _uiState.update { if (field in it.errors) it.copy(errors = it.errors.revalidated(field, it.form)) else it }
    }

    companion object {
        const val AUTO_SAVE_DEBOUNCE_MS = 400L
    }
}

// The maker, model and variant, plus the specs that a variant fills in.
private val VehicleSelectionFields =
    setOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant) + SpecFields

private val DateFields = setOf(
    Form20Field.DateOfBirth,
    Form20Field.MigratedOn,
    Form20Field.InvoiceDate,
    Form20Field.InsuranceDate,
    Form20Field.InsuranceValidFrom,
    Form20Field.InsuranceValidTo,
    Form20Field.FeeDate,
)

// Picked from a fixed list, so there's nothing to type when a step opens.
private val OptionFields = setOf(
    Form20Field.RelationType,
    Form20Field.OwnershipType,
    Form20Field.VehicleClass,
    Form20Field.VehicleStatus,
    Form20Field.BodyType,
    Form20Field.FuelType,
    Form20Field.FinanceType,
)

private fun Map<Form20Field, FieldError>.hasSpecError() = keys.any { it in SpecFields }

/**
 * The catalog entry picked so far: [variant]'s specs, or none while only the maker or model is
 * known. Values that don't depend on the model, such as the chassis number, are kept.
 */
private fun VehicleDetails.withCatalogEntry(maker: String, model: String = "", variant: VehicleVariant? = null) =
    copy(
        maker = maker,
        model = model,
        variant = variant?.name.orEmpty(),
        vehicleClass = variant?.vehicleClass,
        bodyType = variant?.bodyType,
        fuelType = variant?.fuelType,
        cylinders = variant?.cylinders?.toString().orEmpty(),
        horsepower = variant?.horsepowerText().orEmpty(),
        cubicCapacity = variant?.cubicCapacityText().orEmpty(),
        makersClassificationOrWheelbase = variant?.wheelbaseText().orEmpty(),
        seatingCapacity = variant?.seatingCapacity?.toString().orEmpty(),
        unladenWeight = variant?.unladenWeightKg?.toString().orEmpty(),
    )

private data class SaveSnapshot(val form: Form20, val step: FormStep)

private fun Map<Form20Field, FieldError>.revalidated(field: Form20Field, form: Form20) =
    when (val error = Form20Validator.validate(form)[field]) {
        null -> this - field
        else -> this + (field to error)
    }

/** The field to focus when a step opens: its first text field that applies. */
private fun firstEntryField(step: FormStep, form: Form20): Form20Field? =
    step.fields.firstOrNull { form.applies(it) && it !in DateFields && it !in OptionFields }

// Blocks characters a field can never accept, so typos can't happen in the first place.
private fun String.filtered(field: Form20Field): String = when {
    field.addressPart()?.second == AddressPart.PinCode ->
        filter(Char::isDigit).take(Form20Validator.PIN_CODE_LENGTH)
    field == Form20Field.Mobile -> filter(Char::isDigit).take(Form20Validator.MOBILE_LENGTH)
    field == Form20Field.Pan -> filter(Char::isLetterOrDigit).take(Form20Validator.PAN_LENGTH)
    field == Form20Field.ChassisNumber -> take(Form20Validator.CHASSIS_LENGTH)
    field == Form20Field.Age -> filter(Char::isDigit).take(MAX_AGE_DIGITS)
    field == Form20Field.Cylinders -> filter(Char::isDigit).take(MAX_CYLINDER_DIGITS)
    field == Form20Field.SeatingCapacity -> filter(Char::isDigit).take(MAX_SEATING_DIGITS)
    field == Form20Field.UnladenWeight -> filter(Char::isDigit).take(MAX_WEIGHT_DIGITS)
    field == Form20Field.MonthYearOfManufacture -> filter { it.isDigit() || it == '/' }.take(MONTH_YEAR_LENGTH)
    field in DecimalInputFields -> decimalInput()
    else -> this
}

private val DecimalInputFields = setOf(Form20Field.CubicCapacity, Form20Field.Horsepower, Form20Field.FeePaid)

private const val MAX_AGE_DIGITS = 3
private const val MAX_CYLINDER_DIGITS = 2
private const val MAX_SEATING_DIGITS = 2
private const val MAX_WEIGHT_DIGITS = 4
private const val MONTH_YEAR_LENGTH = 7

/** Digits with at most one decimal point. */
private fun String.decimalInput(): String {
    val digitsAndDots = filter { it.isDigit() || it == '.' }
    val dot = digitsAndDots.indexOf('.')
    return if (dot < 0) digitsAndDots
    else digitsAndDots.substring(0, dot + 1) + digitsAndDots.substring(dot + 1).replace(".", "")
}

private fun Form20.withText(field: Form20Field, value: String): Form20 {
    field.addressPart()?.let { (kind, part) -> return withAddress(kind, address(kind).with(part, value)) }
    return when (field) {
        Form20Field.FullName -> copy(owner = owner.copy(fullName = value))
        Form20Field.RelationName -> copy(owner = owner.copy(relationName = value))
        Form20Field.Age -> copy(owner = owner.copy(age = value))
        Form20Field.DurationOfStay -> copy(owner = owner.copy(durationOfStay = value))
        Form20Field.Mobile -> copy(owner = owner.copy(mobile = value))
        Form20Field.Pan -> copy(owner = owner.copy(pan = value))
        Form20Field.PlaceOfBirth -> copy(owner = owner.copy(placeOfBirth = value))
        Form20Field.NomineeName -> copy(owner = owner.copy(nomineeName = value))
        Form20Field.NomineeRelationship -> copy(owner = owner.copy(nomineeRelationship = value))
        Form20Field.InvoiceNumber -> copy(purchase = purchase.copy(invoiceNumber = value))
        Form20Field.VehicleType -> copy(vehicle = vehicle.copy(vehicleType = value))
        Form20Field.MonthYearOfManufacture -> copy(vehicle = vehicle.copy(monthYearOfManufacture = value))
        Form20Field.Cylinders -> copy(vehicle = vehicle.copy(cylinders = value))
        Form20Field.Horsepower -> copy(vehicle = vehicle.copy(horsepower = value))
        Form20Field.CubicCapacity -> copy(vehicle = vehicle.copy(cubicCapacity = value))
        Form20Field.MakersClassificationOrWheelbase -> copy(vehicle = vehicle.copy(makersClassificationOrWheelbase = value))
        Form20Field.ChassisNumber -> copy(vehicle = vehicle.copy(chassisNumber = value))
        Form20Field.EngineOrMotorNumber -> copy(vehicle = vehicle.copy(engineOrMotorNumber = value))
        Form20Field.SeatingCapacity -> copy(vehicle = vehicle.copy(seatingCapacity = value))
        Form20Field.UnladenWeight -> copy(vehicle = vehicle.copy(unladenWeight = value))
        Form20Field.PreviousRegistration -> copy(vehicle = vehicle.copy(previousRegistration = value))
        Form20Field.Colour -> copy(vehicle = vehicle.copy(colour = value))
        Form20Field.InsuranceNumber -> copy(insurance = insurance.copy(certificateOrCoverNoteNumber = value))
        Form20Field.InsuranceCompany -> copy(insurance = insurance.copy(companyName = value))
        Form20Field.ExemptionOrderReference -> copy(insurance = insurance.copy(exemptionOrderReference = value))
        Form20Field.FeePaid -> copy(fee = fee.copy(feePaid = value))
        Form20Field.FinancierName -> copy(finance = finance.copy(financierName = value))
        else -> error("$field is picked, not typed")
    }
}

private fun Form20.withDate(field: Form20Field, date: LocalDate): Form20 = when (field) {
    Form20Field.DateOfBirth -> copy(owner = owner.copy(dateOfBirth = date))
    Form20Field.MigratedOn -> copy(owner = owner.copy(migratedOn = date))
    Form20Field.InvoiceDate -> copy(purchase = purchase.copy(invoiceDate = date))
    Form20Field.InsuranceDate -> copy(insurance = insurance.copy(date = date))
    Form20Field.InsuranceValidFrom -> copy(insurance = insurance.copy(validFrom = date))
    Form20Field.InsuranceValidTo -> copy(insurance = insurance.copy(validTo = date))
    Form20Field.FeeDate -> copy(fee = fee.copy(feeDate = date))
    else -> error("$field is not a date")
}
