package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FinanceDetails
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.InsuranceDetails
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.VehicleDetails
import java.time.LocalDate
import javax.inject.Inject

data class Form20Draft(val id: Long, val form: Form20, val step: FormStep)

class DraftRepository @Inject constructor(private val dao: Form20DraftDao) {

    suspend fun latestInProgress(): Form20Draft? = dao.latestInProgress()?.toDraft()

    /** Inserts when [id] is null, otherwise updates. Returns the draft's id. */
    suspend fun save(id: Long?, form: Form20, step: FormStep, completed: Boolean = false): Long {
        val entity = form.toEntity(id ?: 0, step, completed, System.currentTimeMillis())
        return if (id == null) dao.insert(entity) else id.also { dao.update(entity) }
    }
}

private fun Form20.toEntity(id: Long, step: FormStep, completed: Boolean, updatedAt: Long) =
    Form20DraftEntity(
        id = id,
        ownerName = owner.name,
        mobile = owner.mobile,
        pinCode = owner.pinCode,
        maker = vehicle.maker,
        model = vehicle.model,
        variant = vehicle.variant,
        fuelType = vehicle.fuelType?.name,
        bodyType = vehicle.bodyType?.name,
        cubicCapacity = vehicle.cubicCapacity,
        seatingCapacity = vehicle.seatingCapacity,
        unladenWeight = vehicle.unladenWeight,
        chassisNumber = vehicle.chassisNumber,
        engineNumber = vehicle.engineNumber,
        isHypothecated = finance.isHypothecated,
        financierName = finance.financierName,
        insurancePolicyNumber = insurance.policyNumber,
        insuranceValidUntil = insurance.validUntil?.toEpochDay(),
        step = step.name,
        completed = completed,
        updatedAt = updatedAt,
    )

private fun Form20DraftEntity.toDraft() = Form20Draft(
    id = id,
    form = Form20(
        owner = OwnerDetails(name = ownerName, mobile = mobile, pinCode = pinCode),
        vehicle = VehicleDetails(
            maker = maker,
            model = model,
            variant = variant,
            fuelType = FuelType.entries.firstOrNull { it.name == fuelType },
            bodyType = BodyType.entries.firstOrNull { it.name == bodyType },
            cubicCapacity = cubicCapacity,
            seatingCapacity = seatingCapacity,
            unladenWeight = unladenWeight,
            chassisNumber = chassisNumber,
            engineNumber = engineNumber,
        ),
        finance = FinanceDetails(isHypothecated = isHypothecated, financierName = financierName),
        insurance = InsuranceDetails(
            policyNumber = insurancePolicyNumber,
            validUntil = insuranceValidUntil?.let(LocalDate::ofEpochDay),
        ),
    ),
    step = FormStep.entries.firstOrNull { it.name == step } ?: FormStep.Owner,
)
