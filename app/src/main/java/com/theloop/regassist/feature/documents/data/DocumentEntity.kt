package com.theloop.regassist.feature.documents.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.theloop.regassist.feature.form.data.ApplicationEntity

/** A scanned or imported document (invoice, ID, insurance…) attached to an application. */
@Entity(
    tableName = "documents",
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
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    /** In the app's private storage. */
    val filePath: String,
    val mimeType: String,
    val pageCount: Int,
    /** What the document was recognised as, such as an invoice; null until detected. */
    val detectedType: String?,
    val ocrText: String?,
    /** Only ever the masked form, e.g. "XXXX XXXX 1234"; the full ID number is never stored. */
    val maskedIdNumber: String?,
    val addedAt: Long,
)
