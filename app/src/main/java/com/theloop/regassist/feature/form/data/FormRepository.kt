package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FinanceDetails
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FormStatus
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.InsuranceDetails
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.VehicleDetails
import com.theloop.regassist.feature.form.domain.status
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A stored [Form20] with where the user left off. */
data class SavedForm(
    val id: Long,
    val form: Form20,
    val step: FormStep,
    val status: FormStatus,
    val updatedAt: Long,
)

class FormRepository @Inject constructor(private val dao: Form20Dao) {

    /** Every form, most recently edited first. */
    fun observeAll(): Flow<List<SavedForm>> = dao.observeAll().map { rows -> rows.map { it.toSavedForm() } }

    suspend fun get(id: Long): SavedForm? = dao.get(id)?.toSavedForm()

    /** Inserts when [id] is null, otherwise updates. Returns the form's id. */
    suspend fun save(id: Long?, form: Form20, step: FormStep, submitted: Boolean): Long {
        val entity = form.toEntity(id ?: 0, step, submitted, System.currentTimeMillis())
        return if (id == null) dao.insert(entity) else id.also { dao.update(entity) }
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Puts a deleted form back exactly as it was, for undo. */
    suspend fun restore(saved: SavedForm) {
        dao.insert(
            saved.form.toEntity(saved.id, saved.step, saved.status == FormStatus.Submitted, saved.updatedAt),
        )
    }
}

private fun Form20.toEntity(id: Long, step: FormStep, submitted: Boolean, updatedAt: Long) =
    Form20Entity(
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
        submitted = submitted,
        updatedAt = updatedAt,
    )

private fun Form20Entity.toSavedForm(): SavedForm {
    val form = Form20(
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
    )
    return SavedForm(
        id = id,
        form = form,
        step = FormStep.entries.firstOrNull { it.name == step } ?: FormStep.Owner,
        status = form.status(submitted),
        updatedAt = updatedAt,
    )
}
