package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.OwnerStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update

/** In-memory [ApplicationDao] that behaves like Room for the queries the app uses, cascade included. */
internal class FakeApplicationDao(
    /** Whether an application has documents, which live in another table. */
    private val hasDocuments: (Long) -> Boolean = { false },
    /** Called after an application is deleted, to cascade to documents. */
    private val onDelete: (Long) -> Unit = {},
) : ApplicationDao() {
    private val applications = MutableStateFlow(emptyList<ApplicationEntity>())
    private val changes = MutableStateFlow(emptyList<StatusChangeEntity>())
    val rows: List<ApplicationEntity> get() = applications.value
    val history: List<StatusChangeEntity> get() = changes.value

    /** The stored form of the only application. */
    val form: Form20 get() = Form20Json.decode(rows.single().form)

    override suspend fun insert(application: ApplicationEntity): Long {
        val id = if (application.id != 0L) application.id else (rows.maxOfOrNull { it.id } ?: 0) + 1
        check(rows.none { it.id == id }) { "Duplicate id $id" }
        applications.update { it + application.copy(id = id) }
        return id
    }

    override suspend fun insert(change: StatusChangeEntity) {
        check(rows.any { it.id == change.applicationId }) { "No application ${change.applicationId}" }
        changes.update { it + change.copy(id = (history.maxOfOrNull { c -> c.id } ?: 0) + 1) }
    }

    override suspend fun updateStatus(id: Long, status: String, at: Long) =
        change(id) { it.copy(status = status, updatedAt = at) }

    override suspend fun getRow(id: Long): ApplicationEntity? = rows.firstOrNull { it.id == id }

    override suspend fun updateRow(application: ApplicationEntity) = change(application.id) { application }

    override suspend fun get(id: Long): ApplicationWithHistory? =
        rows.firstOrNull { it.id == id }?.withHistory(history)

    override fun observe(id: Long): Flow<ApplicationWithHistory?> =
        combine(applications, changes) { apps, changes -> apps.firstOrNull { it.id == id }?.withHistory(changes) }
            .distinctUntilChanged()

    override fun observeAll(): Flow<List<ApplicationWithHistory>> =
        combine(applications, changes) { apps, changes ->
            apps.sortedByDescending { it.updatedAt }.map { it.withHistory(changes) }
        }

    override suspend fun delete(id: Long) {
        applications.update { rows -> rows.filterNot { it.id == id } }
        changes.update { rows -> rows.filterNot { it.applicationId == id } }
        onDelete(id)
    }

    override suspend fun deleteIfEmpty(id: Long, blankForm: String, status: String) {
        if (rows.any { it.id == id && it.form == blankForm && it.status == status } && !hasDocuments(id)) delete(id)
    }

    private fun change(id: Long, change: (ApplicationEntity) -> ApplicationEntity) {
        applications.update { rows -> rows.map { if (it.id == id) change(it) else it } }
    }

    private fun ApplicationEntity.withHistory(changes: List<StatusChangeEntity>) =
        ApplicationWithHistory(this, changes.filter { it.applicationId == id })
}

/** A stored application with a blank form unless given, as it was created. */
internal suspend fun FakeApplicationDao.insertApplication(
    form: Form20 = Form20(),
    step: FormStep = OwnerStep,
    status: ApplicationStatus = ApplicationStatus.DocumentsPending,
    updatedAt: Long = 0,
    editedFields: Set<Form20Field> = emptySet(),
): Long = create(
    ApplicationEntity(
        form = Form20Json.encode(form),
        step = step.key,
        status = status.name,
        editedFields = editedFields.toKeys(),
        updatedAt = updatedAt,
    ),
)
