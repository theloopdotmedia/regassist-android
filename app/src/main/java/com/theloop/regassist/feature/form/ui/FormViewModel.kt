package com.theloop.regassist.feature.form.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.theloop.regassist.feature.form.data.DraftRepository
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.Form20Validator
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.normalized
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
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
    val isLoading: Boolean = true,
    val isFinishing: Boolean = false,
    val showCompletedMessage: Boolean = false,
)

@HiltViewModel
class FormViewModel @Inject constructor(
    private val drafts: DraftRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FormUiState())
    val uiState: StateFlow<FormUiState> = _uiState.asStateFlow()

    private var draftId: Long? = null

    // Serializes draft writes so finishing a form can't race a pending auto-save.
    private val saveLock = Mutex()

    init {
        viewModelScope.launch {
            drafts.latestInProgress()?.let { draft ->
                draftId = draft.id
                _uiState.update { it.copy(form = draft.form, step = draft.step) }
            }
            _uiState.update { it.copy(isLoading = false) }
            autoSave()
        }
    }

    fun onTextChange(field: Form20Field, value: String) {
        updateForm(field) { it.withText(field, value.filtered(field)) }
    }

    fun onValidityChange(date: LocalDate) {
        updateForm(Form20Field.InsuranceValidity) {
            it.copy(insurance = it.insurance.copy(validUntil = date))
        }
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

    fun onNext() {
        val state = _uiState.value
        val stepErrors = Form20Validator.validate(state.form).filterKeys { it in state.step.fields }
        if (stepErrors.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    errors = it.errors + stepErrors,
                    focusField = state.step.fields.first { field -> field in stepErrors },
                )
            }
            return
        }
        val next = FormStep.entries[state.step.ordinal + 1]
        _uiState.update { it.copy(step = next, focusField = firstEntryField(next, it.form)) }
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

    fun onCompletedMessageShown() {
        _uiState.update { it.copy(showCompletedMessage = false) }
    }

    /** Marks the draft complete and starts a new, blank form, ready for typing. */
    fun onFinish() {
        val state = _uiState.value
        if (state.isFinishing) return
        val errors = Form20Validator.validate(state.form)
        if (errors.isNotEmpty()) {
            val step = FormStep.entries.first { step -> step.fields.any { it in errors } }
            _uiState.update {
                it.copy(
                    step = step,
                    errors = errors,
                    focusField = step.fields.first { field -> field in errors },
                )
            }
            return
        }
        _uiState.update { it.copy(isFinishing = true) }
        viewModelScope.launch {
            saveLock.withLock {
                drafts.save(draftId, _uiState.value.form.normalized(), FormStep.Review, completed = true)
                draftId = null
                _uiState.value = FormUiState(
                    isLoading = false,
                    showCompletedMessage = true,
                    focusField = Form20Field.OwnerName,
                )
            }
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun autoSave() {
        _uiState
            .map { it.form to it.step }
            .distinctUntilChanged()
            .drop(1) // The loaded state is already saved.
            .debounce(AUTO_SAVE_DEBOUNCE_MS)
            .collect { saveCurrent() }
    }

    // Reads the latest state under the lock, so a save queued behind onFinish sees the reset form.
    private suspend fun saveCurrent() = saveLock.withLock {
        val state = _uiState.value
        if (draftId == null && state.form == Form20()) return@withLock
        draftId = drafts.save(draftId, state.form, state.step)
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
    else -> this
}

private fun Form20.withText(field: Form20Field, value: String): Form20 = when (field) {
    Form20Field.OwnerName -> copy(owner = owner.copy(name = value))
    Form20Field.Mobile -> copy(owner = owner.copy(mobile = value))
    Form20Field.PinCode -> copy(owner = owner.copy(pinCode = value))
    Form20Field.ChassisNumber -> copy(vehicle = vehicle.copy(chassisNumber = value))
    Form20Field.EngineNumber -> copy(vehicle = vehicle.copy(engineNumber = value))
    Form20Field.FinancierName -> copy(finance = finance.copy(financierName = value))
    Form20Field.InsurancePolicyNumber -> copy(insurance = insurance.copy(policyNumber = value))
    Form20Field.InsuranceValidity -> error("Validity is a date, use onValidityChange")
}

private fun Form20.isBlank(field: Form20Field): Boolean = when (field) {
    Form20Field.OwnerName -> owner.name.isBlank()
    Form20Field.Mobile -> owner.mobile.isBlank()
    Form20Field.PinCode -> owner.pinCode.isBlank()
    Form20Field.ChassisNumber -> vehicle.chassisNumber.isBlank()
    Form20Field.EngineNumber -> vehicle.engineNumber.isBlank()
    Form20Field.FinancierName -> finance.financierName.isBlank()
    Form20Field.InsurancePolicyNumber -> insurance.policyNumber.isBlank()
    Form20Field.InsuranceValidity -> insurance.validUntil == null
}
