package com.theloop.regassist.feature.form.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.SpecFields
import com.theloop.regassist.feature.form.domain.applies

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
    form: Form20,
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
    val vehicle = form.vehicle
    val models = catalog.models(vehicle.maker)
    val variants = catalog.variants(vehicle.maker, vehicle.model)

    SectionCard(title = stringResource(R.string.section_model)) {
        FormSearchableDropdown(
            field = Form20Field.Maker,
            options = catalog.makers,
            selected = catalog.makers.firstOrNull { it.name == vehicle.maker },
            optionLabel = { it.name },
            onSelect = { onMakerSelect(it.name) },
            context = context,
        )
        FormSearchableDropdown(
            field = Form20Field.Model,
            options = models,
            selected = models.firstOrNull { it.name == vehicle.model },
            optionLabel = { it.name },
            onSelect = { onModelSelect(it.name) },
            context = context,
            enabled = vehicle.maker.isNotEmpty(),
        )
        FormSearchableDropdown(
            field = Form20Field.Variant,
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
            onEdit = onEditSpecs.takeUnless { isEditingSpecs },
        ) {
            if (isEditingSpecs) {
                EditableSpecs(form, context, onFuelTypeChange, onBodyTypeChange)
            } else {
                ReadOnlySpecs(form)
            }
        }
    }

    SectionCard(title = stringResource(R.string.section_identification)) {
        FormTextField(
            field = Form20Field.ChassisNumber,
            value = vehicle.chassisNumber,
            helperText = R.string.helper_chassis,
            context = context,
            keyboardOptions = CodeKeyboard,
            visualTransformation = UppercaseTransformation,
            onScanClick = { onScan(Form20Field.ChassisNumber) },
        )
        FormTextField(
            field = Form20Field.EngineNumber,
            value = vehicle.engineNumber,
            context = context,
            keyboardOptions = CodeKeyboard,
            visualTransformation = UppercaseTransformation,
            keyboardActions = KeyboardActions(onNext = { onNext() }),
            onScanClick = { onScan(Form20Field.EngineNumber) },
        )
    }
}

@Composable
private fun ReadOnlySpecs(form: Form20) {
    // Two columns keep the five specs compact.
    SpecFields.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            row.forEach { field ->
                LabeledValue(
                    label = stringResource(field.label),
                    value = form.displayValue(field),
                    modifier = Modifier.weight(1f),
                )
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun EditableSpecs(
    form: Form20,
    context: FormFieldContext,
    onFuelTypeChange: (FuelType) -> Unit,
    onBodyTypeChange: (BodyType) -> Unit,
) {
    val vehicle = form.vehicle
    FormDropdown(
        field = Form20Field.FuelType,
        options = FuelType.entries,
        selected = vehicle.fuelType,
        optionLabel = { it.label },
        onSelect = onFuelTypeChange,
        context = context,
    )
    FormDropdown(
        field = Form20Field.BodyType,
        options = BodyType.entries,
        selected = vehicle.bodyType,
        optionLabel = { it.label },
        onSelect = onBodyTypeChange,
        context = context,
    )
    if (form.applies(Form20Field.CubicCapacity)) {
        FormTextField(
            field = Form20Field.CubicCapacity,
            value = vehicle.cubicCapacity,
            context = context,
            keyboardOptions = NumberKeyboard.copy(keyboardType = KeyboardType.Decimal),
        )
    }
    FormTextField(
        field = Form20Field.SeatingCapacity,
        value = vehicle.seatingCapacity,
        context = context,
        keyboardOptions = NumberKeyboard,
    )
    FormTextField(
        field = Form20Field.UnladenWeight,
        value = vehicle.unladenWeight,
        context = context,
        keyboardOptions = NumberKeyboard,
    )
}
