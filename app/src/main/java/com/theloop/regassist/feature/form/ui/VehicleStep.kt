package com.theloop.regassist.feature.form.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.UppercaseTransformation
import com.theloop.regassist.core.ui.theme.Spacing
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.VehicleDetails

// Codes are typed in caps with no autocorrect. Keyboards may ignore the caps hint, so they are also shown uppercased.
private val CodeKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Characters,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
    imeAction = ImeAction.Next,
)

private val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)

@Composable
internal fun VehicleStep(
    vehicle: VehicleDetails,
    catalog: VehicleCatalog,
    isEditingSpecs: Boolean,
    context: FormFieldContext,
    onMakerSelect: (String) -> Unit,
    onModelSelect: (String) -> Unit,
    onVariantSelect: (VehicleVariant) -> Unit,
    onEditSpecs: () -> Unit,
    onFuelTypeChange: (FuelType) -> Unit,
    onBodyTypeChange: (BodyType) -> Unit,
    onScan: (Form20Field) -> Unit,
    onNext: () -> Unit,
) {
    val models = catalog.models(vehicle.maker)
    val variants = catalog.variants(vehicle.maker, vehicle.model)

    SectionCard(title = stringResource(R.string.section_model)) {
        FormSearchableDropdown(
            field = Form20Field.Maker,
            label = R.string.label_maker,
            options = catalog.makers,
            selected = catalog.makers.firstOrNull { it.name == vehicle.maker },
            optionLabel = { it.name },
            onSelect = { onMakerSelect(it.name) },
            context = context,
        )
        FormSearchableDropdown(
            field = Form20Field.Model,
            label = R.string.label_model,
            options = models,
            selected = models.firstOrNull { it.name == vehicle.model },
            optionLabel = { it.name },
            onSelect = { onModelSelect(it.name) },
            context = context,
            enabled = vehicle.maker.isNotEmpty(),
        )
        FormSearchableDropdown(
            field = Form20Field.Variant,
            label = R.string.label_variant,
            options = variants,
            selected = variants.firstOrNull { it.name == vehicle.variant },
            optionLabel = { it.name },
            onSelect = onVariantSelect,
            context = context,
            enabled = vehicle.model.isNotEmpty(),
        )
    }

    // Specs appear once a variant fills them in.
    if (vehicle.variant.isNotEmpty() || isEditingSpecs) {
        SectionCard(
            title = stringResource(R.string.section_specs),
            action = if (isEditingSpecs) {
                null
            } else {
                { TextButton(onClick = onEditSpecs) { Text(stringResource(R.string.action_edit)) } }
            },
        ) {
            if (isEditingSpecs) {
                EditableSpecs(vehicle, context, onFuelTypeChange, onBodyTypeChange)
            } else {
                ReadOnlySpecs(vehicle)
            }
        }
    }

    SectionCard(title = stringResource(R.string.section_identification)) {
        FormTextField(
            field = Form20Field.ChassisNumber,
            value = vehicle.chassisNumber,
            label = R.string.label_chassis,
            helperText = R.string.helper_chassis,
            context = context,
            keyboardOptions = CodeKeyboard,
            visualTransformation = UppercaseTransformation,
            onScanClick = { onScan(Form20Field.ChassisNumber) },
        )
        FormTextField(
            field = Form20Field.EngineNumber,
            value = vehicle.engineNumber,
            label = R.string.label_engine,
            context = context,
            keyboardOptions = CodeKeyboard,
            visualTransformation = UppercaseTransformation,
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            onScanClick = { onScan(Form20Field.EngineNumber) },
        )
    }
}

@Composable
private fun ReadOnlySpecs(vehicle: VehicleDetails) {
    val notApplicable = stringResource(R.string.not_applicable)
    val specs = listOf(
        R.string.label_fuel_type to vehicle.fuelType?.let { stringResource(it.label) }.orEmpty(),
        R.string.label_body_type to vehicle.bodyType?.let { stringResource(it.label) }.orEmpty(),
        R.string.label_cubic_capacity to vehicle.cubicCapacity.ifEmpty {
            if (vehicle.fuelType == FuelType.Electric) notApplicable else ""
        },
        R.string.label_seating_capacity to vehicle.seatingCapacity,
        R.string.label_unladen_weight to vehicle.unladenWeight,
    )
    // Two columns keep the five specs compact.
    specs.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            row.forEach { (label, value) -> SpecValue(label, value, Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SpecValue(@StringRes label: Int, value: String, modifier: Modifier) {
    LabeledValue(
        label = stringResource(label),
        value = value.ifEmpty { stringResource(R.string.not_entered) },
        modifier = modifier,
    )
}

@Composable
private fun EditableSpecs(
    vehicle: VehicleDetails,
    context: FormFieldContext,
    onFuelTypeChange: (FuelType) -> Unit,
    onBodyTypeChange: (BodyType) -> Unit,
) {
    FormDropdown(
        field = Form20Field.FuelType,
        label = R.string.label_fuel_type,
        options = FuelType.entries,
        selected = vehicle.fuelType,
        optionLabel = { it.label },
        onSelect = onFuelTypeChange,
        context = context,
    )
    FormDropdown(
        field = Form20Field.BodyType,
        label = R.string.label_body_type,
        options = BodyType.entries,
        selected = vehicle.bodyType,
        optionLabel = { it.label },
        onSelect = onBodyTypeChange,
        context = context,
    )
    if (vehicle.fuelType != FuelType.Electric) {
        FormTextField(
            field = Form20Field.CubicCapacity,
            value = vehicle.cubicCapacity,
            label = R.string.label_cubic_capacity,
            context = context,
            keyboardOptions = NumberKeyboard.copy(keyboardType = KeyboardType.Decimal),
        )
    }
    FormTextField(
        field = Form20Field.SeatingCapacity,
        value = vehicle.seatingCapacity,
        label = R.string.label_seating_capacity,
        context = context,
        keyboardOptions = NumberKeyboard,
    )
    FormTextField(
        field = Form20Field.UnladenWeight,
        value = vehicle.unladenWeight,
        label = R.string.label_unladen_weight,
        context = context,
        keyboardOptions = NumberKeyboard,
    )
}
