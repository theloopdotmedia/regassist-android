package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.FormStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [Form20Dao] that behaves like Room for the queries the app uses. */
internal class FakeForm20Dao : Form20Dao {
    private val table = MutableStateFlow(emptyList<Form20Entity>())
    val rows: List<Form20Entity> get() = table.value

    override suspend fun insert(form: Form20Entity): Long {
        val id = if (form.id != 0L) form.id else (rows.maxOfOrNull { it.id } ?: 0) + 1
        check(rows.none { it.id == id }) { "Duplicate id $id" }
        table.update { it + form.copy(id = id) }
        return id
    }

    override suspend fun update(form: Form20Entity) {
        table.update { rows -> rows.map { if (it.id == form.id) form else it } }
    }

    override suspend fun get(id: Long) = rows.firstOrNull { it.id == id }

    override fun observeAll(): Flow<List<Form20Entity>> =
        table.map { rows -> rows.sortedByDescending { it.updatedAt } }

    override suspend fun delete(id: Long) {
        table.update { rows -> rows.filterNot { it.id == id } }
    }
}

/** A stored form with every field blank unless given. */
internal fun formEntity(
    ownerName: String = "",
    step: String = FormStep.Owner.name,
    submitted: Boolean = false,
    updatedAt: Long = 0,
) = Form20Entity(
    ownerName = ownerName,
    mobile = "",
    pinCode = "",
    maker = "",
    model = "",
    variant = "",
    fuelType = null,
    bodyType = null,
    cubicCapacity = "",
    seatingCapacity = "",
    unladenWeight = "",
    chassisNumber = "",
    engineNumber = "",
    isHypothecated = false,
    financierName = "",
    insurancePolicyNumber = "",
    insuranceValidUntil = null,
    step = step,
    submitted = submitted,
    updatedAt = updatedAt,
)
