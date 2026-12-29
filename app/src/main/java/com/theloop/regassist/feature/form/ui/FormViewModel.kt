package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.core.data.ApplicationScope
import com.theloop.regassist.feature.form.data.FormRepository
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleCatalogRepository
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.data.cubicCapacityText
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.VehicleDetails
import com.theloop.regassist.feature.form.domain.normalized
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
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    /** Whether the form was marked as submitted, now or in an earlier session. */
    val isSubmitted: Boolean = false,
    /** Set once the form is submitted, so the screen can close. */
    val isClosed: Boolean = false,
)

/** Opens the form with [FormRoute.formId], or a new one. */
@HiltViewModel
class FormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val forms: FormRepository,
    private val catalogs: VehicleCatalogRepository,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FormUiState())
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    private var formId: Long? = savedStateHandle.get<Long>(FormRoute.FORM_ID)?.takeIf { it != FormRoute.NEW }
    private var submitted = false

    // What's in the database, so unchanged forms aren't rewritten (which would reorder the list).
    private var lastSaved = SaveSnapshot(Form20(), FormStep.Owner, submitted = false)

    // Serializes writes so submitting can't race a pending auto-save.
    private val saveLock = Mutex()

    init {
        viewModelScope.launch {
            val catalog = catalogs.catalog()
            formId?.let { forms.get(it) }?.let { saved ->
                submitted = saved.status == FormStatus.Submitted
                lastSaved = SaveSnapshot(saved.form, saved.step, submitted)
                _uiState.update { it.copy(form = saved.form, step = saved.step, isSubmitted = submitted) }
            }
            _uiState.update {
                // A new form is ready for typing straight away.
                it.copy(catalog = catalog, isLoading = false, focusField = Form20Field.OwnerName.takeIf { formId == null })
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

    fun onValidityChange(date: LocalDate) {
        updateForm(Form20Field.InsuranceValidity) {
            it.copy(insurance = it.insurance.copy(validUntil = date))
        }
    }

    // Choosing a maker or model clears everything below it, since it no longer applies.
    fun onMakerSelect(maker: String) {
        if (maker == _uiState.value.form.vehicle.maker) return moveFocus(Form20Field.Model)
        selectVehicle(Form20Field.Model) { VehicleDetails(maker = maker) }
    }

    fun onModelSelect(model: String) {
        if (model == _uiState.value.form.vehicle.model) return moveFocus(Form20Field.Variant)
        selectVehicle(Form20Field.Variant) { VehicleDetails(maker = it.maker, model = model) }
    }

    /** Fills the specs from the catalog, replacing any manual edits. */
    fun onVariantSelect(variant: VehicleVariant) {
        selectVehicle(Form20Field.ChassisNumber) {
            VehicleDetails(
                maker = it.maker,
                model = it.model,
                variant = variant.name,
                fuelType = variant.fuelType,
                bodyType = variant.bodyType,
                cubicCapacity = variant.cubicCapacityText(),
                seatingCapacity = variant.seatingCapacity.toString(),
                unladenWeight = variant.unladenWeightKg.toString(),
            )
        }
    }

    fun onEditSpecs() {
        _uiState.update { state ->
            val electric = state.form.vehicle.fuelType == FuelType.Electric
            state.copy(
                isEditingSpecs = true,
                focusField = if (electric) Form20Field.SeatingCapacity else Form20Field.CubicCapacity,
            )
        }
    }

    fun onFuelTypeChange(fuelType: FuelType) {
        updateForm(Form20Field.FuelType) { it.copy(vehicle = it.vehicle.copy(fuelType = fuelType)) }
        // Cubic capacity's rule depends on the fuel type.
        _uiState.update {
            if (Form20Field.CubicCapacity in it.errors) {
                it.copy(errors = it.errors.revalidated(Form20Field.CubicCapacity, it.form))
            } else it
        }
    }

    fun onBodyTypeChange(bodyType: BodyType) {
        updateForm(Form20Field.BodyType) { it.copy(vehicle = it.vehicle.copy(bodyType = bodyType)) }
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

    fun onHypothecatedChange(isHypothecated: Boolean) {
        _uiState.update { state ->
            state.copy(
                form = state.form.copy(finance = state.form.finance.copy(isHypothecated = isHypothecated)),
                errors = state.errors - Form20Field.FinancierName,
                focusField = Form20Field.FinancierName.takeIf { isHypothecated },
            )
        }
    }

    /** Shows the field's error once the user leaves it, unless it was left empty. */
    fun onFieldBlur(field: Form20Field) {
        _uiState.update { state ->
            if (state.form.isBlank(field) && field !in state.errors) state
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

    /** Marks the form submitted, after checking every step, then closes it. */
    /** Saves the form as submitted, then closes it. Returns false when errors stopped it. */
    fun onSubmit(): Boolean {
        if (_uiState.value.isSubmitting) return true
        if (showFirstError()) return false
        _uiState.update { it.copy(isSubmitting = true, form = it.form.normalized(), step = FormStep.Review) }
        viewModelScope.launch {
            submitted = true
            saveCurrent()
            _uiState.update { it.copy(isSubmitting = false, isSubmitted = true, isClosed = true) }
        }
        return true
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

    @OptIn(FlowPreview::class)
    private suspend fun autoSave() {
        _uiState
            .map { it.form to it.step }
            .distinctUntilChanged()
            .debounce(AUTO_SAVE_DEBOUNCE_MS)
            .collect { saveCurrent() }
    }

    // Reads the latest state under the lock, so queued saves never write stale data.
    // A new form isn't stored until something is typed.
    private suspend fun saveCurrent() = saveLock.withLock {
        val state = _uiState.value
        val current = SaveSnapshot(state.form, state.step, submitted)
        if (current == lastSaved) return@withLock
        formId = forms.save(formId, state.form, state.step, submitted)
        lastSaved = current
    }

    private fun moveFocus(field: Form20Field) {
        _uiState.update { it.copy(focusField = field) }
    }

    private fun selectVehicle(
        next: Form20Field,
        change: (VehicleDetails) -> VehicleDetails,
    ) {
        _uiState.update { state ->
            val form = state.form.copy(vehicle = change(state.form.vehicle).withIdentityOf(state.form.vehicle))
            state.copy(
                form = form,
                // The picked field is now valid and the ones below it start fresh.
                errors = state.errors - VehicleSelectionFields,
                focusField = next,
                isEditingSpecs = false,
            )
        }
    }

    private fun updateForm(field: Form20Field, change: (Form20) -> Form20) {
        _uiState.update { state ->
            val form = change(state.form)
            val errors = if (field in state.errors) state.errors.revalidated(field, form) else state.errors
            state.copy(form = form, errors = errors)
        }
    }

    companion object {
        const val AUTO_SAVE_DEBOUNCE_MS = 400L
    }
}

private val SpecFields = setOf(
    Form20Field.FuelType,
    Form20Field.BodyType,
    Form20Field.CubicCapacity,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
)

// The maker, model and variant, plus the specs that a variant fills in.
private val VehicleSelectionFields =
    setOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant) + SpecFields

private fun Map<Form20Field, FieldError>.hasSpecError() = keys.any { it in SpecFields }

/** Keeps chassis and engine numbers, which don't depend on the chosen model. */
private fun VehicleDetails.withIdentityOf(previous: VehicleDetails) =
    copy(chassisNumber = previous.chassisNumber, engineNumber = previous.engineNumber)

private data class SaveSnapshot(val form: Form20, val step: FormStep, val submitted: Boolean)

private fun Map<Form20Field, FieldError>.revalidated(field: Form20Field, form: Form20) =
    when (val error = Form20Validator.validate(form)[field]) {
        null -> this - field
        else -> this + (field to error)
    }

/** The field to focus when a step opens, or null if it starts with no text field. */
private fun firstEntryField(step: FormStep, form: Form20): Form20Field? =
    step.fields.firstOrNull { it != Form20Field.FinancierName || form.finance.isHypothecated }
        ?.takeUnless { it == Form20Field.InsuranceValidity }

// Blocks characters a field can never accept, so typos can't happen in the first place.
private fun String.filtered(field: Form20Field): String = when (field) {
    Form20Field.Mobile -> filter(Char::isDigit).take(Form20Validator.MOBILE_LENGTH)
    Form20Field.PinCode -> filter(Char::isDigit).take(Form20Validator.PIN_CODE_LENGTH)
    Form20Field.ChassisNumber -> take(Form20Validator.CHASSIS_LENGTH)
    Form20Field.CubicCapacity -> decimalInput()
    Form20Field.SeatingCapacity -> filter(Char::isDigit).take(MAX_SEATING_DIGITS)
    Form20Field.UnladenWeight -> filter(Char::isDigit).take(MAX_WEIGHT_DIGITS)
    else -> this
}

private const val MAX_SEATING_DIGITS = 2
private const val MAX_WEIGHT_DIGITS = 4

/** Digits with at most one decimal point. */
private fun String.decimalInput(): String {
    val digitsAndDots = filter { it.isDigit() || it == '.' }
    val dot = digitsAndDots.indexOf('.')
    return if (dot < 0) digitsAndDots
    else digitsAndDots.substring(0, dot + 1) + digitsAndDots.substring(dot + 1).replace(".", "")
}

private fun Form20.withText(field: Form20Field, value: String): Form20 = when (field) {
    Form20Field.OwnerName -> copy(owner = owner.copy(name = value))
    Form20Field.Mobile -> copy(owner = owner.copy(mobile = value))
    Form20Field.PinCode -> copy(owner = owner.copy(pinCode = value))
    Form20Field.CubicCapacity -> copy(vehicle = vehicle.copy(cubicCapacity = value))
    Form20Field.SeatingCapacity -> copy(vehicle = vehicle.copy(seatingCapacity = value))
    Form20Field.UnladenWeight -> copy(vehicle = vehicle.copy(unladenWeight = value))
    Form20Field.ChassisNumber -> copy(vehicle = vehicle.copy(chassisNumber = value))
    Form20Field.EngineNumber -> copy(vehicle = vehicle.copy(engineNumber = value))
    Form20Field.FinancierName -> copy(finance = finance.copy(financierName = value))
    Form20Field.InsurancePolicyNumber -> copy(insurance = insurance.copy(policyNumber = value))
    Form20Field.Maker, Form20Field.Model, Form20Field.Variant, Form20Field.FuelType,
    Form20Field.BodyType, Form20Field.InsuranceValidity -> error("$field is picked, not typed")
}

private fun Form20.isBlank(field: Form20Field): Boolean = when (field) {
    Form20Field.OwnerName -> owner.name.isBlank()
    Form20Field.Mobile -> owner.mobile.isBlank()
    Form20Field.PinCode -> owner.pinCode.isBlank()
    Form20Field.Maker -> vehicle.maker.isBlank()
    Form20Field.Model -> vehicle.model.isBlank()
    Form20Field.Variant -> vehicle.variant.isBlank()
    Form20Field.FuelType -> vehicle.fuelType == null
    Form20Field.BodyType -> vehicle.bodyType == null
    Form20Field.CubicCapacity -> vehicle.cubicCapacity.isBlank()
    Form20Field.SeatingCapacity -> vehicle.seatingCapacity.isBlank()
    Form20Field.UnladenWeight -> vehicle.unladenWeight.isBlank()
    Form20Field.ChassisNumber -> vehicle.chassisNumber.isBlank()
    Form20Field.EngineNumber -> vehicle.engineNumber.isBlank()
    Form20Field.FinancierName -> finance.financierName.isBlank()
    Form20Field.InsurancePolicyNumber -> insurance.policyNumber.isBlank()
    Form20Field.InsuranceValidity -> insurance.validUntil == null
}
