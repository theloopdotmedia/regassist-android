package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.config.AppConfig
import com.theloop.regassist.core.config.ConfigRepository
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.application.ui.ApplicationRoute
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.CatalogSpecFields
import com.theloop.regassist.feature.form.data.SavedApplication
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.data.specValues
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.DateFields
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Layout
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.OptionFields
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.SpecFields
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.changedFields
import com.theloop.regassist.feature.form.domain.normalized
import com.theloop.regassist.feature.form.domain.outputValue
import com.theloop.regassist.feature.form.domain.withDate
import com.theloop.regassist.feature.form.domain.withText
import com.theloop.regassist.feature.form.domain.withValue
import com.theloop.regassist.feature.form.domain.withValuesFrom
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
    /** Sections, labels and required fields, from the config. */
    val layout: Form20Layout,
    val catalog: VehicleCatalog,
    val form: Form20 = Form20(),
    /** The fields the user changed; values read from documents never replace them. */
    val editedFields: Set<Form20Field> = emptySet(),
    val step: FormStep = layout.steps.first(),
    /** Errors currently shown. Fields only appear here after blur or Next. */
    val errors: Map<Form20Field, FieldError> = emptyMap(),
    /** One-shot request for the UI to scroll to and focus a field. */
    val focusField: Form20Field? = null,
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

    val stepIndex: Int get() = layout.steps.indexOf(step)

    /** Every error the form has now, shown or not. */
    fun validate(): Map<Form20Field, FieldError> = Form20Validator.validate(form, layout.requiredFields)
}

/** Opens the application with [ApplicationRoute.applicationId], or, without one, a form not yet stored. */
@HiltViewModel
class FormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val applications: ApplicationRepository,
    private val configs: ConfigRepository,
    private val dealers: DealerProfileRepository,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(configs.config.value.let { FormUiState(it.form20, it.catalog) })
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    private var formId: Long? = savedStateHandle.get<Long>(ApplicationRoute.APPLICATION_ID)

    private val isNew: Boolean = savedStateHandle.get<Boolean>(ApplicationRoute.IS_NEW) ?: (formId == null)

    // What's in the database, so unchanged forms aren't rewritten (which would reorder the list).
    private var lastSaved = SaveSnapshot(Form20(), _uiState.value.step, emptySet())

    // Serializes writes so submitting can't race a pending auto-save.
    private val saveLock = Mutex()

    init {
        viewModelScope.launch {
            dealers.observe().collect { dealer -> _uiState.update { it.copy(dealer = dealer) } }
        }
        viewModelScope.launch {
            configs.config.collect(::onConfigChange)
        }
        viewModelScope.launch {
            formId?.let { applications.get(it) }?.let { saved ->
                val step = _uiState.value.layout.stepFor(saved.step.key)
                lastSaved = SaveSnapshot(saved.form, step, saved.editedFields)
                _uiState.update {
                    it.copy(form = saved.form, editedFields = saved.editedFields, step = step, status = saved.status)
                }
            }
            _uiState.update { state ->
                // A new form is ready for typing straight away.
                val first = firstEntryField(state.layout.steps.first(), state.form, state.layout).takeIf { isNew }
                state.copy(isLoading = false, focusField = first)
            }
            formId?.let { id -> launch { applications.observe(id).collect { saved -> saved?.let { onStoredChange(it) } } } }
            autoSave()
        }
    }

    /**
     * Takes in values filled from documents while the form is open, in the fields the user hasn't
     * edited. A change this screen saved itself leaves the form as it is.
     */
    private suspend fun onStoredChange(saved: SavedApplication) = saveLock.withLock {
        if (saved.form == lastSaved.form) return@withLock
        lastSaved = lastSaved.copy(form = saved.form)
        _uiState.update { state ->
            val form = state.form.withValuesFrom(saved.form, Form20Field.entries - state.editedFields)
            val changed = state.copy(form = form)
            val errors = state.form.changedFields(form).fold(state.errors) { errors, field ->
                if (field in errors) changed.copy(errors = errors).revalidated(field) else errors
            }
            changed.copy(errors = errors.filterKeys { form.applies(it) })
        }
    }

    // Leaving within the debounce window would lose the last edits, so save once more on a
    // scope that outlives this screen. Only then can a new application be told to be empty.
    override fun onCleared() {
        appScope.launch {
            saveCurrent()
            if (isNew) formId?.let { applications.discardIfEmpty(it) }
        }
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

    /** A new config can move fields, rename steps or change what's required, so shown errors are checked again. */
    private fun onConfigChange(config: AppConfig) {
        _uiState.update { state ->
            val changed = state.copy(layout = config.form20, catalog = config.catalog, step = config.form20.stepFor(state.step.key))
            val errors = changed.validate()
            changed.copy(errors = errors.filterKeys { it in state.errors })
        }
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
        selectVehicle(Form20Field.Variant) { it.withCatalogEntry(it.vehicle.maker, model) }
    }

    /** Fills the specs from the catalog, replacing any manual edits. */
    fun onVariantSelect(variant: VehicleVariant) {
        selectVehicle(Form20Field.ChassisNumber) { it.withCatalogEntry(it.vehicle.maker, it.vehicle.model, variant) }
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
            it.copy(scanField = null, errors = it.revalidated(field), focusField = null)
        }
    }

    fun onScanDismiss() {
        _uiState.update { it.copy(scanField = null) }
    }

    /** Shows the field's error once the user leaves it, unless it was left empty. */
    fun onFieldBlur(field: Form20Field) {
        _uiState.update { state ->
            if (state.form.outputValue(field) == null && field !in state.errors) state
            else state.copy(errors = state.revalidated(field))
        }
    }

    /** Moves to the next step if this one is valid. Returns false when errors kept the user here. */
    fun onNext(): Boolean {
        val state = _uiState.value
        val stepFields = state.layout.fields(state.step)
        val stepErrors = state.validate().filterKeys { it in stepFields }
        if (stepErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    errors = it.errors + stepErrors,
                    focusField = stepFields.first { field -> field in stepErrors },
                    isEditingSpecs = it.isEditingSpecs || stepErrors.hasSpecError(),
                )
            }
            return false
        }
        val next = state.layout.steps[state.stepIndex + 1]
        _uiState.update { it.copy(step = next, focusField = firstEntryField(next, it.form, it.layout)) }
        return true
    }

    fun onBack() {
        _uiState.update { it.copy(step = it.layout.steps[it.stepIndex - 1], focusField = null) }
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
        val state = _uiState.value
        val errors = state.validate()
        if (errors.isEmpty()) return false
        // The first error in the order the form asks for things.
        val first = state.layout.fields.first { it.field in errors }.field
        _uiState.update {
            it.copy(
                step = state.layout.stepOf(first),
                errors = errors,
                focusField = first,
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
        val current = SaveSnapshot(state.form, state.step, state.editedFields)
        if (current == lastSaved && !(evenIfNew && formId == null)) return@withLock
        formId = applications.save(formId, state.form, state.step, state.editedFields)
        lastSaved = current
    }

    private fun moveFocus(field: Form20Field) {
        _uiState.update { it.copy(focusField = field) }
    }

    private fun selectVehicle(next: Form20Field, change: (Form20) -> Form20) {
        _uiState.update { state ->
            state.edited(change(state.form)).copy(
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
            state.edited(form).copy(
                errors = state.errors.filterKeys { form.applies(it) },
                focusField = revealed.takeIf { form.applies(it) && !state.form.applies(it) && it !in DateFields },
            )
        }
    }

    private fun updateForm(field: Form20Field, change: (Form20) -> Form20) {
        _uiState.update { state ->
            val form = change(state.form)
            val changed = state.edited(form)
            val errors = if (field in state.errors) changed.revalidated(field) else state.errors
            // Fields can stop applying, e.g. cubic capacity once the fuel is electric.
            changed.copy(errors = errors.filterKeys { form.applies(it) })
        }
    }

    private fun revalidateShown(field: Form20Field) {
        _uiState.update { if (field in it.errors) it.copy(errors = it.revalidated(field)) else it }
    }

    companion object {
        const val AUTO_SAVE_DEBOUNCE_MS = 400L
    }
}

// The maker, model and variant, plus the specs that a variant fills in.
private val VehicleSelectionFields =
    setOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant) + SpecFields

private fun Map<Form20Field, FieldError>.hasSpecError() = keys.any { it in SpecFields }

/**
 * The catalog entry picked so far: [variant]'s specs, or none while only the maker or model is
 * known. Values that don't depend on the model, such as the chassis number, are kept.
 */
private fun Form20.withCatalogEntry(maker: String, model: String = "", variant: VehicleVariant? = null): Form20 {
    val specs = variant?.specValues().orEmpty()
    val picked = copy(vehicle = vehicle.copy(maker = maker, model = model, variant = variant?.name.orEmpty()))
    return CatalogSpecFields.fold(picked) { form, field -> checkNotNull(form.withValue(field, specs[field])) }
}

/** [form], the user's change, with every field it changed counted as edited. */
private fun FormUiState.edited(form: Form20) =
    copy(form = form, editedFields = editedFields + this.form.changedFields(form))

private data class SaveSnapshot(val form: Form20, val step: FormStep, val editedFields: Set<Form20Field>)

/** The shown errors with [field]'s checked again against the current form. */
private fun FormUiState.revalidated(field: Form20Field) =
    when (val error = validate()[field]) {
        null -> errors - field
        else -> errors + (field to error)
    }

/**
 * The field to focus when a step opens: its first typed field that applies. Picked values and
 * specs, which are read-only until edited, have nothing to type.
 */
private fun firstEntryField(step: FormStep, form: Form20, layout: Form20Layout): Form20Field? =
    layout.fields(step).firstOrNull {
        form.applies(it) && it !in DateFields && it !in OptionFields && it !in SpecFields
    }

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
