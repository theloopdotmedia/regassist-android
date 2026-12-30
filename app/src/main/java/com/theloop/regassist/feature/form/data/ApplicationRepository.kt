package com.theloop.regassist.feature.form.data

import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import com.theloop.regassist.feature.form.domain.withValuesFrom
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class StatusChange(val status: ApplicationStatus, val changedAt: Long)

/** A stored application: its [Form20], where the user left off, and its status so far. */
data class SavedApplication(
    val id: Long,
    val form: Form20,
    val step: FormStep,
    val status: ApplicationStatus,
    /** Oldest first. */
    val history: List<StatusChange>,
    /** The fields a person changed, which values read from documents never replace. */
    val editedFields: Set<Form20Field>,
    val updatedAt: Long,
)

class ApplicationRepository internal constructor(
    private val dao: ApplicationDao,
    private val clock: () -> Long,
) {

    @Inject
    constructor(dao: ApplicationDao) : this(dao, System::currentTimeMillis)

    /** Every application, most recently changed first. */
    fun observeAll(): Flow<List<SavedApplication>> = dao.observeAll().map { rows -> rows.map { it.toSaved() } }

    /** The application as it's stored, null once deleted. */
    fun observe(id: Long): Flow<SavedApplication?> = dao.observe(id).map { it?.toSaved() }

    suspend fun get(id: Long): SavedApplication? = dao.get(id)?.toSaved()

    /**
     * Inserts when [id] is null, otherwise updates the form. Returns the application's id.
     * A new application waits for its documents.
     *
     * Only the [editedFields] are taken from [form]: the others may have been filled from
     * documents since it was read, so the stored values stay.
     */
    suspend fun save(id: Long?, form: Form20, step: FormStep, editedFields: Set<Form20Field> = emptySet()): Long {
        val now = clock()
        if (id != null) {
            dao.update(id) { row ->
                val edited = editedFields + row.editedFields.toFields()
                val merged = form.withValuesFrom(Form20Json.decode(row.form), Form20Field.entries - edited)
                row.copy(form = Form20Json.encode(merged), step = step.key, editedFields = edited.toKeys(), updatedAt = now)
            }
            return id
        }
        return dao.create(
            ApplicationEntity(
                form = Form20Json.encode(form),
                step = step.key,
                status = ApplicationStatus.DocumentsPending.name,
                editedFields = editedFields.toKeys(),
                updatedAt = now,
            ),
        )
    }

    /** Replaces the form with what [change] makes of it, given the fields a person edited. */
    suspend fun applyExtraction(id: Long, change: (Form20, Set<Form20Field>) -> Form20) {
        dao.update(id) { row ->
            val form = Form20Json.decode(row.form)
            val changed = change(form, row.editedFields.toFields())
            if (changed == form) null else row.copy(form = Form20Json.encode(changed), updatedAt = clock())
        }
    }

    /** Moves the application to [status] and records the change; does nothing if it's already there. */
    suspend fun setStatus(id: Long, status: ApplicationStatus) {
        val current = dao.get(id)?.application ?: return
        if (current.status != status.name) dao.changeStatus(id, status.name, clock())
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Deletes a new application that was left as it was created: nothing typed, no documents. */
    suspend fun discardIfEmpty(id: Long) =
        dao.deleteIfEmpty(id, Form20Json.encode(Form20()), ApplicationStatus.DocumentsPending.name)

    /** Puts a deleted application back exactly as it was, history included, for undo. */
    suspend fun restore(saved: SavedApplication) {
        dao.restore(
            ApplicationWithHistory(
                application = ApplicationEntity(
                    id = saved.id,
                    form = Form20Json.encode(saved.form),
                    step = saved.step.key,
                    status = saved.status.name,
                    editedFields = saved.editedFields.toKeys(),
                    updatedAt = saved.updatedAt,
                ),
                history = saved.history.map {
                    StatusChangeEntity(applicationId = saved.id, status = it.status.name, changedAt = it.changedAt)
                },
            ),
        )
    }
}

private fun ApplicationWithHistory.toSaved() = SavedApplication(
    id = application.id,
    form = Form20Json.decode(application.form),
    // Matched to the config's steps when opened; see Form20Layout.stepFor.
    step = FormStep(application.step),
    status = application.status.toStatus(),
    history = history.sortedBy { it.changedAt }.map { StatusChange(it.status.toStatus(), it.changedAt) },
    editedFields = application.editedFields.toFields(),
    updatedAt = application.updatedAt,
)

// An unknown name can only come from a removed status; review is the safe place to land.
private fun String.toStatus() = ApplicationStatus.entries.firstOrNull { it.name == this } ?: ApplicationStatus.InReview

internal fun Set<Form20Field>.toKeys(): String = Form20Field.entries.filter { it in this }.joinToString(",") { it.key }

// A key no longer known belongs to a removed field.
private fun String.toFields(): Set<Form20Field> =
    split(',').mapNotNullTo(mutableSetOf()) { key -> Form20Field.entries.firstOrNull { it.key == key } }
