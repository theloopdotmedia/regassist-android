package com.theloop.regassist.feature.form.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A registration application: the Form 20 being filled in and where it stands. */
@Entity(tableName = "applications")
data class ApplicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The [com.theloop.regassist.feature.form.domain.Form20] as JSON; see [Form20Json]. */
    val form: String,
    /** [com.theloop.regassist.feature.form.domain.FormStep] key, so reordering steps is safe. */
    val step: String,
    /** [com.theloop.regassist.feature.form.domain.ApplicationStatus] name. */
    val status: String,
    /**
     * Keys of the [com.theloop.regassist.feature.form.domain.Form20Field]s a person changed,
     * comma-separated. Values read from documents never replace them.
     */
    @ColumnInfo(defaultValue = "") val editedFields: String,
    val updatedAt: Long,
)

/** One entry in an application's status history, the first being the status it was created with. */
@Entity(
    tableName = "application_status_history",
    foreignKeys = [
        ForeignKey(
            entity = ApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("applicationId")],
)
data class StatusChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    /** [com.theloop.regassist.feature.form.domain.ApplicationStatus] name. */
    val status: String,
    val changedAt: Long,
)
