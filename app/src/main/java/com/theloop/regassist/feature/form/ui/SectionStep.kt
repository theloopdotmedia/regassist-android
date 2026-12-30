package com.theloop.regassist.feature.form.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppSwitch
import com.theloop.regassist.core.ui.LabeledValue
import com.theloop.regassist.core.ui.SectionCard
import com.theloop.regassist.core.ui.UppercaseTransformation
import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.data.VehicleVariant
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.DateFields
import com.theloop.regassist.feature.form.domain.FieldSpec
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormSection
import com.theloop.regassist.feature.form.domain.FormSwitch
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.OptionFields
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.SpecFields
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.applies
import com.theloop.regassist.feature.form.domain.date
import com.theloop.regassist.feature.form.domain.isOn
import com.theloop.regassist.feature.form.domain.text

/** What the step's pickers and switches send back to the view model. */
internal class FormActions(
    val onRelationTypeChange: (RelationType) -> Unit,
    val onOwnershipTypeChange: (OwnershipType) -> Unit,
    val onVehicleClassChange: (VehicleClass) -> Unit,
    val onBodyTypeChange: (BodyType) -> Unit,
    val onFuelTypeChange: (FuelType) -> Unit,
    val onVehicleStatusChange: (VehicleStatus) -> Unit,
    val onFinanceTypeChange: (FinanceType) -> Unit,
    val onMakerSelect: (String) -> Unit,
    val onModelSelect: (String) -> Unit,
    val onVariantSelect: (VehicleVariant) -> Unit,
    val onEditSpecs: () -> Unit,
    val onScan: (Form20Field) -> Unit,
    val onSwitchChange: (FormSwitch, Boolean) -> Unit,
)

/**
 * One config section as a wizard step: its fields in the config's order, each with the input it
 * needs, and each yes/no question just before the first field it shows or hides.
 */
@Composable
internal fun SectionStep(
    section: FormSection,
    form: Form20,
    catalog: VehicleCatalog,
    isEditingSpecs: Boolean,
    context: FormFieldContext,
    actions: FormActions,
) {
    val fields = section.fields.map { it.field }
    // Specs appear once a variant fills them in, read-only until the user chooses to edit them.
    val showSpecs = form.vehicle.variant.isNotEmpty() || isEditingSpecs
    val firstSpec = fields.firstOrNull { it in SpecFields }
    // The step's heading already shows the section's label.
    SectionCard(title = null) {
        section.fields.forEach { spec ->
            val field = spec.field
            FormSwitch.before(field, fields)?.let { switch ->
                AppSwitch(
                    checked = form.isOn(switch),
                    onCheckedChange = { actions.onSwitchChange(switch, it) },
                    label = stringResource(switch.label),
                    description = stringResource(switch.description),
                )
            }
            if (field == firstSpec && showSpecs && !isEditingSpecs) SpecsHeading(actions.onEditSpecs)
            AnimatedVisibility(visible = form.applies(field) && (field !in SpecFields || showSpecs)) {
                FieldInput(spec, form, catalog, isEditingSpecs, context, actions)
            }
        }
    }
}

@Composable
private fun SpecsHeading(onEdit: () -> Unit) {
    val title = stringResource(R.string.section_specs)
    val description = stringResource(R.string.cd_edit_section, title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        TextButton(onClick = onEdit, modifier = Modifier.semantics { contentDescription = description }) {
            Text(stringResource(R.string.action_edit))
        }
    }
}

@Composable
private fun FieldInput(
    spec: FieldSpec,
    form: Form20,
    catalog: VehicleCatalog,
    isEditingSpecs: Boolean,
    context: FormFieldContext,
    actions: FormActions,
) {
    val field = spec.field
    val vehicle = form.vehicle
    when {
        field in SpecFields && !isEditingSpecs -> LabeledValue(label = spec.caption(), value = form.displayValue(field))
        // With a date of birth the age is worked out, so it's shown rather than typed.
        field == Form20Field.Age && form.owner.dateOfBirth != null ->
            LabeledValue(label = spec.caption(), value = form.displayValue(field))
        field in DateFields -> FormDateField(spec, form.date(field), context)
        field in OptionFields -> OptionInput(spec, form, context, actions)
        field == Form20Field.Maker -> FormSearchableDropdown(
            spec = spec,
            options = catalog.makers,
            selected = catalog.makers.firstOrNull { it.name == vehicle.maker },
            optionLabel = { it.name },
            onSelect = { actions.onMakerSelect(it.name) },
            context = context,
        )
        field == Form20Field.Model -> {
            val models = catalog.models(vehicle.maker)
            FormSearchableDropdown(
                spec = spec,
                options = models,
                selected = models.firstOrNull { it.name == vehicle.model },
                optionLabel = { it.name },
                onSelect = { actions.onModelSelect(it.name) },
                context = context,
                enabled = vehicle.maker.isNotEmpty(),
            )
        }
        field == Form20Field.Variant -> {
            val variants = catalog.variants(vehicle.maker, vehicle.model)
            FormSearchableDropdown(
                spec = spec,
                options = variants,
                selected = variants.firstOrNull { it.name == vehicle.variant },
                optionLabel = { it.name },
                onSelect = actions.onVariantSelect,
                context = context,
                enabled = vehicle.model.isNotEmpty(),
            )
        }
        else -> FormTextField(
            spec = spec,
            value = form.text(field),
            context = context,
            keyboardOptions = field.keyboard,
            helperText = field.helper,
            visualTransformation = if (field in UppercaseFields) UppercaseTransformation else VisualTransformation.None,
            onScanClick = if (field in ScanFields) ({ actions.onScan(field) }) else null,
        )
    }
}

@Composable
private fun OptionInput(spec: FieldSpec, form: Form20, context: FormFieldContext, actions: FormActions) {
    when (spec.field) {
        Form20Field.RelationType ->
            FormDropdown(spec, RelationType.entries, form.owner.relationType, { it.label }, actions.onRelationTypeChange, context)
        Form20Field.OwnershipType ->
            FormDropdown(spec, OwnershipType.entries, form.owner.ownershipType, { it.label }, actions.onOwnershipTypeChange, context)
        Form20Field.VehicleClass ->
            FormDropdown(spec, VehicleClass.entries, form.vehicle.vehicleClass, { it.label }, actions.onVehicleClassChange, context)
        Form20Field.BodyType ->
            FormDropdown(spec, BodyType.entries, form.vehicle.bodyType, { it.label }, actions.onBodyTypeChange, context)
        Form20Field.FuelType ->
            FormDropdown(spec, FuelType.entries, form.vehicle.fuelType, { it.label }, actions.onFuelTypeChange, context)
        Form20Field.VehicleStatus ->
            FormDropdown(spec, VehicleStatus.entries, form.vehicle.vehicleStatus, { it.label }, actions.onVehicleStatusChange, context)
        Form20Field.FinanceType ->
            FormDropdown(spec, FinanceType.entries, form.finance.type, { it.label }, actions.onFinanceTypeChange, context)
        else -> error("${spec.field} has no options")
    }
}

// Codes are typed in caps with no autocorrect; these are also shown uppercased.
private val UppercaseFields = setOf(
    Form20Field.Pan,
    Form20Field.ChassisNumber,
    Form20Field.EngineOrMotorNumber,
    Form20Field.PreviousRegistration,
)

private val CodeFields = UppercaseFields + setOf(
    Form20Field.InvoiceNumber,
    Form20Field.InsuranceNumber,
    Form20Field.ExemptionOrderReference,
)

private val NumberFields = setOf(
    Form20Field.Age,
    Form20Field.Mobile,
    Form20Field.Cylinders,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
    Form20Field.MonthYearOfManufacture,
)

private val ScanFields = setOf(Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber)

private val Form20Field.keyboard: KeyboardOptions
    get() = when {
        this in NameFields -> NameKeyboard
        this in CodeFields -> CodeKeyboard
        this in DecimalFields -> DecimalKeyboard
        this in NumberFields || addressPart()?.second == AddressPart.PinCode -> NumberKeyboard
        else -> TextKeyboard
    }

private val Form20Field.helper: Int?
    get() = when (this) {
        Form20Field.Age -> R.string.helper_age
        Form20Field.Pan -> R.string.helper_pan
        Form20Field.ChassisNumber -> R.string.helper_chassis
        Form20Field.MonthYearOfManufacture -> R.string.helper_month_year
        Form20Field.FeePaid -> R.string.helper_fee
        else -> null
    }
