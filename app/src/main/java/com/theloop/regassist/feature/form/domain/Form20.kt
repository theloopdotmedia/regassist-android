package com.theloop.regassist.feature.form.domain

import java.time.LocalDate

/** Form 20 (application for registration of a motor vehicle). */
data class Form20(
    val owner: OwnerDetails = OwnerDetails(),
    val vehicle: VehicleDetails = VehicleDetails(),
    val finance: FinanceDetails = FinanceDetails(),
    val insurance: InsuranceDetails = InsuranceDetails(),
)

data class OwnerDetails(
    val name: String = "",
    val mobile: String = "",
    val pinCode: String = "",
)

enum class FuelType { Petrol, Electric }

enum class BodyType { Motorcycle, Scooter, Moped }

/** Maker, model and variant come from the catalog; specs are filled from it but can be edited. */
data class VehicleDetails(
    val maker: String = "",
    val model: String = "",
    val variant: String = "",
    val fuelType: FuelType? = null,
    val bodyType: BodyType? = null,
    /** Text, so a partly typed override survives in a draft. */
    val cubicCapacity: String = "",
    val seatingCapacity: String = "",
    val unladenWeight: String = "",
    val chassisNumber: String = "",
    val engineNumber: String = "",
)

/** A hypothecated vehicle is financed, so the financier must be named. */
data class FinanceDetails(
    val isHypothecated: Boolean = false,
    val financierName: String = "",
)

data class InsuranceDetails(
    val policyNumber: String = "",
    val validUntil: LocalDate? = null,
)

/**
 * Whether Form 20 asks for [field]: electric vehicles have no engine displacement, and only a
 * hypothecated vehicle has a financier.
 */
fun Form20.applies(field: Form20Field): Boolean = when (field) {
    Form20Field.CubicCapacity -> vehicle.fuelType != FuelType.Electric
    Form20Field.FinancierName -> finance.isHypothecated
    else -> true
}

/** Trims every text field and uppercases chassis and engine numbers. */
fun Form20.normalized(): Form20 = copy(
    owner = owner.copy(
        name = owner.name.trim(),
        mobile = owner.mobile.trim(),
        pinCode = owner.pinCode.trim(),
    ),
    vehicle = vehicle.copy(
        maker = vehicle.maker.trim(),
        model = vehicle.model.trim(),
        variant = vehicle.variant.trim(),
        cubicCapacity = vehicle.cubicCapacity.trim(),
        seatingCapacity = vehicle.seatingCapacity.trim(),
        unladenWeight = vehicle.unladenWeight.trim(),
        chassisNumber = vehicle.chassisNumber.trim().uppercase(),
        engineNumber = vehicle.engineNumber.trim().uppercase(),
    ),
    finance = finance.copy(financierName = finance.financierName.trim()),
    insurance = insurance.copy(policyNumber = insurance.policyNumber.trim()),
)
