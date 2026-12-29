package com.theloop.regassist.feature.form.domain

import java.time.format.DateTimeFormatter

/**
 * The order fields are entered in Vahan 4.0 at the dealer point: chassis and engine numbers first,
 * since they fetch the vehicle's homologation details, then the owner, vehicle, finance and
 * insurance sections. Adjust here if the portal changes.
 */
val VahanEntryOrder: List<Form20Field> = listOf(
    Form20Field.ChassisNumber,
    Form20Field.EngineNumber,
    Form20Field.OwnerName,
    Form20Field.Mobile,
    Form20Field.PinCode,
    Form20Field.Maker,
    Form20Field.Model,
    Form20Field.Variant,
    Form20Field.FuelType,
    Form20Field.BodyType,
    Form20Field.CubicCapacity,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
    Form20Field.FinancierName,
    Form20Field.InsurancePolicyNumber,
    Form20Field.InsuranceValidity,
)

// Day first, as on Indian forms and in Vahan.
private val outputDate = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * [field]'s value as plain text for printing or pasting into Vahan, normalized as it's saved.
 * Null when the field is empty or doesn't apply, such as cubic capacity for an electric vehicle.
 */
fun Form20.outputValue(field: Form20Field): String? {
    val f = normalized()
    val value = when (field) {
        Form20Field.OwnerName -> f.owner.name
        Form20Field.Mobile -> f.owner.mobile
        Form20Field.PinCode -> f.owner.pinCode
        Form20Field.Maker -> f.vehicle.maker
        Form20Field.Model -> f.vehicle.model
        Form20Field.Variant -> f.vehicle.variant
        Form20Field.FuelType -> f.vehicle.fuelType?.name
        Form20Field.BodyType -> f.vehicle.bodyType?.name
        Form20Field.CubicCapacity -> f.vehicle.cubicCapacity.takeIf { f.vehicle.fuelType != FuelType.Electric }
        Form20Field.SeatingCapacity -> f.vehicle.seatingCapacity
        Form20Field.UnladenWeight -> f.vehicle.unladenWeight
        Form20Field.ChassisNumber -> f.vehicle.chassisNumber
        Form20Field.EngineNumber -> f.vehicle.engineNumber
        Form20Field.FinancierName -> f.finance.financierName.takeIf { f.finance.isHypothecated }
        Form20Field.InsurancePolicyNumber -> f.insurance.policyNumber
        Form20Field.InsuranceValidity -> f.insurance.validUntil?.format(outputDate)
    }
    return value?.ifBlank { null }
}
