package com.theloop.regassist.feature.form.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppDateField
import com.theloop.regassist.core.ui.AppDropdown
import com.theloop.regassist.core.ui.AppSearchableDropdown
import com.theloop.regassist.core.ui.AppTextField
import com.theloop.regassist.core.ui.toDisplayString
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.outputValue
import java.time.LocalDate

/** Lets the screen scroll to and focus any field by its [Form20Field]. */
@Stable
internal class FormFocus {
    private val focusRequesters = Form20Field.entries.associateWith { FocusRequester() }
    private val viewRequesters = Form20Field.entries.associateWith { BringIntoViewRequester() }

    fun modifier(field: Form20Field): Modifier = Modifier
        .bringIntoViewRequester(viewRequesters.getValue(field))
        .focusRequester(focusRequesters.getValue(field))

    suspend fun focus(field: Form20Field) {
        viewRequesters.getValue(field).bringIntoView()
        focusRequesters.getValue(field).requestFocus()
    }
}

/** What every field needs from the screen. */
internal class FormFieldContext(
    val errors: Map<Form20Field, FieldError>,
    val focus: FormFocus,
    val onTextChange: (Form20Field, String) -> Unit,
    val onBlur: (Form20Field) -> Unit,
)

@Composable
internal fun FormTextField(
    field: Form20Field,
    value: String,
    context: FormFieldContext,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    @StringRes helperText: Int? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onScanClick: (() -> Unit)? = null,
) {
    AppTextField(
        value = value,
        onValueChange = { context.onTextChange(field, it) },
        label = stringResource(field.label),
        modifier = context.fieldModifier(field),
        helperText = helperText?.let { stringResource(it) },
        error = context.errorText(field),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        onScanClick = onScanClick,
    )
}

@Composable
internal fun FormDateField(
    field: Form20Field,
    value: LocalDate?,
    context: FormFieldContext,
    onValueChange: (LocalDate) -> Unit,
) {
    AppDateField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(field.label),
        modifier = context.fieldModifier(field),
        error = context.errorText(field),
    )
}

@Composable
internal fun <T> FormSearchableDropdown(
    field: Form20Field,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    context: FormFieldContext,
    enabled: Boolean = true,
) {
    AppSearchableDropdown(
        label = stringResource(field.label),
        options = options,
        selected = selected,
        onSelect = onSelect,
        optionLabel = optionLabel,
        modifier = context.fieldModifier(field),
        enabled = enabled,
        error = context.errorText(field),
    )
}

@Composable
internal fun <T> FormDropdown(
    field: Form20Field,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> Int,
    onSelect: (T) -> Unit,
    context: FormFieldContext,
) {
    // Resolved here because AppDropdown's optionLabel isn't composable.
    val labels = options.associateWith { stringResource(optionLabel(it)) }
    AppDropdown(
        label = stringResource(field.label),
        options = options,
        selected = selected,
        onSelect = onSelect,
        optionLabel = { labels.getValue(it) },
        modifier = context.fieldModifier(field),
        error = context.errorText(field),
    )
}

// Calls onBlur only when focus actually leaves the field, not on first composition.
@Composable
private fun FormFieldContext.fieldModifier(field: Form20Field): Modifier {
    val wasFocused = remember { booleanArrayOf(false) }
    return focus.modifier(field).onFocusChanged {
        if (wasFocused[0] && !it.isFocused) onBlur(field)
        wasFocused[0] = it.isFocused
    }
}

@Composable
private fun FormFieldContext.errorText(field: Form20Field): String? =
    errors[field]?.let { stringResource(errorMessage(field, it)) }

/** [field]'s value as shown on screen: what will be saved, with option labels and dates localized. */
@Composable
internal fun Form20.displayValue(field: Form20Field): String {
    if (!applies(field)) return stringResource(R.string.not_applicable)
    return when (field) {
        Form20Field.FuelType -> vehicle.fuelType?.let { stringResource(it.label) }
        Form20Field.BodyType -> vehicle.bodyType?.let { stringResource(it.label) }
        Form20Field.InsuranceValidity -> insurance.validUntil?.toDisplayString()
        else -> outputValue(field)
    } ?: stringResource(R.string.not_entered)
}

@StringRes
internal fun errorMessage(field: Form20Field, error: FieldError): Int = when (error) {
    FieldError.Required -> R.string.error_required
    FieldError.WrongLength -> R.string.error_chassis_length
    FieldError.InvalidCharacters -> when (field) {
        Form20Field.OwnerName -> R.string.error_name
        Form20Field.ChassisNumber -> R.string.error_chassis_characters
        else -> R.string.error_alphanumeric
    }
    FieldError.InvalidFormat -> when (field) {
        Form20Field.Mobile -> R.string.error_mobile
        Form20Field.PinCode -> R.string.error_pin_code
        Form20Field.CubicCapacity -> R.string.error_cubic_capacity
        else -> R.string.error_positive_number
    }
}

@get:StringRes
internal val FuelType.label: Int
    get() = when (this) {
        FuelType.Petrol -> R.string.fuel_petrol
        FuelType.Electric -> R.string.fuel_electric
    }

@get:StringRes
internal val BodyType.label: Int
    get() = when (this) {
        BodyType.Motorcycle -> R.string.body_motorcycle
        BodyType.Scooter -> R.string.body_scooter
        BodyType.Moped -> R.string.body_moped
    }

@get:StringRes
internal val Form20Field.label: Int
    get() = when (this) {
        Form20Field.OwnerName -> R.string.label_owner_name
        Form20Field.Mobile -> R.string.label_mobile
        Form20Field.PinCode -> R.string.label_pin_code
        Form20Field.Maker -> R.string.label_maker
        Form20Field.Model -> R.string.label_model
        Form20Field.Variant -> R.string.label_variant
        Form20Field.FuelType -> R.string.label_fuel_type
        Form20Field.BodyType -> R.string.label_body_type
        Form20Field.CubicCapacity -> R.string.label_cubic_capacity
        Form20Field.SeatingCapacity -> R.string.label_seating_capacity
        Form20Field.UnladenWeight -> R.string.label_unladen_weight
        Form20Field.ChassisNumber -> R.string.label_chassis
        Form20Field.EngineNumber -> R.string.label_engine
        Form20Field.FinancierName -> R.string.label_financier
        Form20Field.InsurancePolicyNumber -> R.string.label_policy_number
        Form20Field.InsuranceValidity -> R.string.label_valid_until
    }

@get:StringRes
internal val FormStep.label: Int
    get() = when (this) {
        FormStep.Owner -> R.string.step_owner
        FormStep.Vehicle -> R.string.step_vehicle
        FormStep.FinanceInsurance -> R.string.step_finance_insurance
        FormStep.Review -> R.string.step_review
    }
