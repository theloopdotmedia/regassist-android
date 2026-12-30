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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import com.theloop.regassist.R
import com.theloop.regassist.core.ui.AppDateField
import com.theloop.regassist.core.ui.AppDropdown
import com.theloop.regassist.core.ui.AppSearchableDropdown
import com.theloop.regassist.core.ui.AppTextField
import com.theloop.regassist.core.ui.toDisplayString
import com.theloop.regassist.feature.form.domain.AddressKind
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.VehicleClass
import com.theloop.regassist.feature.form.domain.VehicleStatus
import com.theloop.regassist.feature.form.domain.addressPart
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
    val onDateChange: (Form20Field, LocalDate) -> Unit,
    val onBlur: (Form20Field) -> Unit,
)

// Codes are typed in caps with no autocorrect. Keyboards may ignore the caps hint, so they are also shown uppercased.
internal val CodeKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Characters,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii,
    imeAction = ImeAction.Next,
)

internal val NumberKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)

internal val DecimalKeyboard = NumberKeyboard.copy(keyboardType = KeyboardType.Decimal)

internal val NameKeyboard = KeyboardOptions(
    capitalization = KeyboardCapitalization.Words,
    autoCorrectEnabled = false,
    imeAction = ImeAction.Next,
)

internal val TextKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)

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
) {
    AppDateField(
        value = value,
        onValueChange = { context.onDateChange(field, it) },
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
        Form20Field.RelationType -> owner.relationType?.let { stringResource(it.label) }
        Form20Field.OwnershipType -> stringResource(owner.ownershipType.label)
        Form20Field.VehicleClass -> vehicle.vehicleClass?.let { stringResource(it.label) }
        Form20Field.VehicleStatus -> stringResource(vehicle.vehicleStatus.label)
        Form20Field.FuelType -> vehicle.fuelType?.let { stringResource(it.label) }
        Form20Field.BodyType -> vehicle.bodyType?.let { stringResource(it.label) }
        Form20Field.FinanceType -> stringResource(finance.type.label)
        Form20Field.DateOfBirth -> owner.dateOfBirth?.toDisplayString()
        Form20Field.MigratedOn -> owner.migratedOn?.toDisplayString()
        Form20Field.InvoiceDate -> purchase.invoiceDate?.toDisplayString()
        Form20Field.InsuranceDate -> insurance.date?.toDisplayString()
        Form20Field.InsuranceValidFrom -> insurance.validFrom?.toDisplayString()
        Form20Field.InsuranceValidTo -> insurance.validTo?.toDisplayString()
        Form20Field.FeeDate -> fee.feeDate?.toDisplayString()
        else -> outputValue(field)
    } ?: stringResource(R.string.not_entered)
}

private val NameFields = setOf(
    Form20Field.FullName,
    Form20Field.RelationName,
    Form20Field.NomineeName,
    Form20Field.NomineeRelationship,
)

private val DecimalFields = setOf(Form20Field.CubicCapacity, Form20Field.Horsepower, Form20Field.FeePaid)

@StringRes
internal fun errorMessage(field: Form20Field, error: FieldError): Int = when (error) {
    FieldError.Required -> R.string.error_required
    FieldError.WrongLength -> if (field == Form20Field.Pan) R.string.error_pan_length else R.string.error_chassis_length
    FieldError.InvalidCharacters -> when (field) {
        in NameFields -> R.string.error_name
        Form20Field.ChassisNumber -> R.string.error_chassis_characters
        Form20Field.PreviousRegistration -> R.string.error_registration
        else -> R.string.error_alphanumeric
    }
    FieldError.InvalidFormat -> when {
        field == Form20Field.Mobile -> R.string.error_mobile
        field.addressPart()?.second == AddressPart.PinCode -> R.string.error_pin_code
        field == Form20Field.Pan -> R.string.error_pan
        field == Form20Field.Age -> R.string.error_age
        field == Form20Field.MonthYearOfManufacture -> R.string.error_month_year
        field in DecimalFields -> R.string.error_decimal
        else -> R.string.error_positive_number
    }
    FieldError.InFuture -> R.string.error_in_future
    FieldError.NotAfterStart -> R.string.error_not_after_start
}

/** [label], also naming the address for address parts, for lists that mix several addresses. */
internal fun Form20Field.fullLabel(getString: (Int) -> String): String =
    addressPart()?.let { (kind, part) -> getString(R.string.address_part_label).format(getString(kind.label), getString(part.label)) }
        ?: getString(label)

@Composable
internal fun Form20Field.fullLabel(): String = fullLabel(LocalResources.current::getString)

@get:StringRes
internal val AddressKind.label: Int
    get() = when (this) {
        AddressKind.Permanent -> R.string.section_permanent_address
        AddressKind.Temporary -> R.string.section_temporary_address
        AddressKind.Financier -> R.string.label_financier_address
    }

@get:StringRes
internal val AddressPart.label: Int
    get() = when (this) {
        AddressPart.Line1 -> R.string.label_address_line1
        AddressPart.Line2 -> R.string.label_address_line2
        AddressPart.City -> R.string.label_city
        AddressPart.District -> R.string.label_district
        AddressPart.State -> R.string.label_state
        AddressPart.PinCode -> R.string.label_pin_code
    }

@get:StringRes
internal val RelationType.label: Int
    get() = when (this) {
        RelationType.SonOf -> R.string.relation_son_of
        RelationType.WifeOf -> R.string.relation_wife_of
        RelationType.DaughterOf -> R.string.relation_daughter_of
    }

@get:StringRes
internal val OwnershipType.label: Int
    get() = when (this) {
        OwnershipType.AutonomousBody -> R.string.ownership_autonomous_body
        OwnershipType.CentralGovernment -> R.string.ownership_central_government
        OwnershipType.CharitableTrust -> R.string.ownership_charitable_trust
        OwnershipType.DrivingTrainingSchool -> R.string.ownership_driving_school
        OwnershipType.DivyangjanWithGstConcession -> R.string.ownership_divyangjan_gst
        OwnershipType.DivyangjanWithoutGstConcession -> R.string.ownership_divyangjan_no_gst
        OwnershipType.EducationalInstitute -> R.string.ownership_educational_institute
        OwnershipType.Firm -> R.string.ownership_firm
        OwnershipType.GovernmentUndertaking -> R.string.ownership_government_undertaking
        OwnershipType.Individual -> R.string.ownership_individual
        OwnershipType.LocalAuthority -> R.string.ownership_local_authority
        OwnershipType.MultipleOwner -> R.string.ownership_multiple_owner
        OwnershipType.Others -> R.string.ownership_others
        OwnershipType.PoliceDepartment -> R.string.ownership_police
        OwnershipType.StateGovernment -> R.string.ownership_state_government
        OwnershipType.StateTransportCorporation -> R.string.ownership_state_transport
    }

@get:StringRes
internal val VehicleClass.label: Int
    get() = when (this) {
        VehicleClass.MotorcycleWithGear -> R.string.class_with_gear
        VehicleClass.MotorcycleWithoutGear -> R.string.class_without_gear
        VehicleClass.Moped -> R.string.class_moped
    }

@get:StringRes
internal val VehicleStatus.label: Int
    get() = when (this) {
        VehicleStatus.New -> R.string.vehicle_status_new
        VehicleStatus.ExArmy -> R.string.vehicle_status_ex_army
        VehicleStatus.Imported -> R.string.vehicle_status_imported
        VehicleStatus.InUseERickshaw -> R.string.vehicle_status_e_rickshaw
    }

@get:StringRes
internal val FinanceType.label: Int
    get() = when (this) {
        FinanceType.None -> R.string.finance_none
        FinanceType.HirePurchaseOrLease -> R.string.finance_hire_purchase
        FinanceType.Hypothecation -> R.string.finance_hypothecation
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
    get() {
        addressPart()?.let { (_, part) -> return part.label }
        return when (this) {
            Form20Field.FullName -> R.string.label_full_name
            Form20Field.RelationType -> R.string.label_relation_type
            Form20Field.RelationName -> R.string.label_relation_name
            Form20Field.DateOfBirth -> R.string.label_date_of_birth
            Form20Field.Age -> R.string.label_age
            Form20Field.OwnershipType -> R.string.label_ownership_type
            Form20Field.DurationOfStay -> R.string.label_duration_of_stay
            Form20Field.Mobile -> R.string.label_mobile
            Form20Field.Pan -> R.string.label_pan
            Form20Field.PlaceOfBirth -> R.string.label_place_of_birth
            Form20Field.MigratedOn -> R.string.label_migrated_on
            Form20Field.NomineeName -> R.string.label_nominee_name
            Form20Field.NomineeRelationship -> R.string.label_nominee_relationship
            Form20Field.InvoiceNumber -> R.string.label_invoice_number
            Form20Field.InvoiceDate -> R.string.label_invoice_date
            Form20Field.VehicleClass -> R.string.label_vehicle_class
            Form20Field.VehicleStatus -> R.string.label_vehicle_status
            Form20Field.BodyType -> R.string.label_body_type
            Form20Field.VehicleType -> R.string.label_vehicle_type
            Form20Field.Maker -> R.string.label_maker
            Form20Field.Model -> R.string.label_model
            Form20Field.Variant -> R.string.label_variant
            Form20Field.MonthYearOfManufacture -> R.string.label_month_year
            Form20Field.Cylinders -> R.string.label_cylinders
            Form20Field.Horsepower -> R.string.label_horsepower
            Form20Field.CubicCapacity -> R.string.label_cubic_capacity
            Form20Field.MakersClassificationOrWheelbase -> R.string.label_wheelbase
            Form20Field.ChassisNumber -> R.string.label_chassis
            Form20Field.EngineOrMotorNumber -> R.string.label_engine
            Form20Field.SeatingCapacity -> R.string.label_seating_capacity
            Form20Field.FuelType -> R.string.label_fuel_type
            Form20Field.UnladenWeight -> R.string.label_unladen_weight
            Form20Field.PreviousRegistration -> R.string.label_previous_registration
            Form20Field.Colour -> R.string.label_colour
            Form20Field.InsuranceNumber -> R.string.label_insurance_number
            Form20Field.InsuranceDate -> R.string.label_insurance_date
            Form20Field.InsuranceCompany -> R.string.label_insurance_company
            Form20Field.InsuranceValidFrom -> R.string.label_valid_from
            Form20Field.InsuranceValidTo -> R.string.label_valid_to
            Form20Field.ExemptionOrderReference -> R.string.label_exemption_order
            Form20Field.FeePaid -> R.string.label_fee_paid
            Form20Field.FeeDate -> R.string.label_fee_date
            Form20Field.FinanceType -> R.string.label_finance_type
            Form20Field.FinancierName -> R.string.label_financier
            else -> error("$this is an address part")
        }
    }

@get:StringRes
internal val FormStep.label: Int
    get() = when (this) {
        FormStep.Owner -> R.string.step_owner
        FormStep.Address -> R.string.step_address
        FormStep.Vehicle -> R.string.step_vehicle
        FormStep.FinanceInsurance -> R.string.step_finance_insurance
        FormStep.Review -> R.string.step_review
    }
