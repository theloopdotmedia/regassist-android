package com.theloop.regassist.feature.form.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.applies

/** What the vehicle-step pickers send back to the view model. */
internal class VehicleActions(
    val onMakerSelect: (String) -> Unit,
    val onModelSelect: (String) -> Unit,
    val onVariantSelect: (VehicleVariant) -> Unit,
    val onEditSpecs: () -> Unit,
    val onVehicleClassChange: (VehicleClass) -> Unit,
    val onBodyTypeChange: (BodyType) -> Unit,
    val onFuelTypeChange: (FuelType) -> Unit,
    val onVehicleStatusChange: (VehicleStatus) -> Unit,
    val onScan: (Form20Field) -> Unit,
)

/** Items 12 to 28, plus the invoice. */
@Composable
internal fun VehicleStep(
    form: Form20,
    catalog: VehicleCatalog,
    isEditingSpecs: Boolean,
    context: FormFieldContext,
    actions: VehicleActions,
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
            onSelect = { actions.onMakerSelect(it.name) },
            context = context,
        )
        FormSearchableDropdown(
            field = Form20Field.Model,
            options = models,
            selected = models.firstOrNull { it.name == vehicle.model },
            optionLabel = { it.name },
            onSelect = { actions.onModelSelect(it.name) },
            context = context,
            enabled = vehicle.maker.isNotEmpty(),
        )
        FormSearchableDropdown(
            field = Form20Field.Variant,
            options = variants,
            selected = variants.firstOrNull { it.name == vehicle.variant },
            optionLabel = { it.name },
            onSelect = actions.onVariantSelect,
            context = context,
            enabled = vehicle.model.isNotEmpty(),
        )
    }

    // Specs appear once a variant fills them in.
    if (vehicle.variant.isNotEmpty() || isEditingSpecs) {
        SectionCard(
            title = stringResource(R.string.section_specs),
            onEdit = actions.onEditSpecs.takeUnless { isEditingSpecs },
        ) {
            if (isEditingSpecs) EditableSpecs(form, context, actions) else ReadOnlySpecs(form)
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
            onScanClick = { actions.onScan(Form20Field.ChassisNumber) },
        )
        FormTextField(
            field = Form20Field.EngineOrMotorNumber,
            value = vehicle.engineOrMotorNumber,
            context = context,
            keyboardOptions = CodeKeyboard,
            visualTransformation = UppercaseTransformation,
            onScanClick = { actions.onScan(Form20Field.EngineOrMotorNumber) },
        )
        FormTextField(
            field = Form20Field.MonthYearOfManufacture,
            value = vehicle.monthYearOfManufacture,
            context = context,
            keyboardOptions = NumberKeyboard,
            helperText = R.string.helper_month_year,
        )
        FormTextField(Form20Field.Colour, vehicle.colour, context, TextKeyboard)
    }

    SectionCard(title = stringResource(R.string.section_purchase)) {
        FormDropdown(
            field = Form20Field.VehicleStatus,
            options = VehicleStatus.entries,
            selected = vehicle.vehicleStatus,
            optionLabel = { it.label },
            onSelect = actions.onVehicleStatusChange,
            context = context,
        )
        if (form.applies(Form20Field.PreviousRegistration)) {
            FormTextField(
                field = Form20Field.PreviousRegistration,
                value = vehicle.previousRegistration,
                context = context,
                keyboardOptions = CodeKeyboard,
                helperText = R.string.helper_optional,
                visualTransformation = UppercaseTransformation,
            )
        }
        FormTextField(
            field = Form20Field.InvoiceNumber,
            value = form.purchase.invoiceNumber,
            context = context,
            keyboardOptions = CodeKeyboard,
        )
        FormDateField(Form20Field.InvoiceDate, form.purchase.invoiceDate, context)
    }
}

@Composable
private fun ReadOnlySpecs(form: Form20) {
    // Two columns keep the specs compact.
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
private fun EditableSpecs(form: Form20, context: FormFieldContext, actions: VehicleActions) {
    val vehicle = form.vehicle
    FormDropdown(
        field = Form20Field.VehicleClass,
        options = VehicleClass.entries,
        selected = vehicle.vehicleClass,
        optionLabel = { it.label },
        onSelect = actions.onVehicleClassChange,
        context = context,
    )
    FormDropdown(
        field = Form20Field.BodyType,
        options = BodyType.entries,
        selected = vehicle.bodyType,
        optionLabel = { it.label },
        onSelect = actions.onBodyTypeChange,
        context = context,
    )
    FormTextField(Form20Field.VehicleType, vehicle.vehicleType, context, TextKeyboard)
    FormDropdown(
        field = Form20Field.FuelType,
        options = FuelType.entries,
        selected = vehicle.fuelType,
        optionLabel = { it.label },
        onSelect = actions.onFuelTypeChange,
        context = context,
    )
    if (form.applies(Form20Field.Cylinders)) {
        FormTextField(Form20Field.Cylinders, vehicle.cylinders, context, NumberKeyboard)
    }
    FormTextField(Form20Field.Horsepower, vehicle.horsepower, context, DecimalKeyboard)
    if (form.applies(Form20Field.CubicCapacity)) {
        FormTextField(Form20Field.CubicCapacity, vehicle.cubicCapacity, context, DecimalKeyboard)
    }
    FormTextField(
        Form20Field.MakersClassificationOrWheelbase,
        vehicle.makersClassificationOrWheelbase,
        context,
        TextKeyboard,
    )
    FormTextField(Form20Field.SeatingCapacity, vehicle.seatingCapacity, context, NumberKeyboard)
    FormTextField(Form20Field.UnladenWeight, vehicle.unladenWeight, context, NumberKeyboard)
}
