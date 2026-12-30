package com.theloop.regassist.feature.extraction.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.theloop.regassist.feature.documents.data.DocumentEntity
import com.theloop.regassist.feature.form.data.ApplicationEntity

/** A Form 20 value read from a document; a document's are replaced each time it's read again. */
@Entity(
    tableName = "extracted_values",
    foreignKeys = [
        ForeignKey(
            entity = ApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("applicationId"), Index("documentId")],
)
data class ExtractedValueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val applicationId: Long,
    /** A [com.theloop.regassist.feature.form.domain.Form20Field] key. */
    val field: String,
    val value: String,
    val documentId: Long,
    /** A [com.theloop.regassist.feature.extraction.domain.ExtractionConfidence] name. */
    val confidence: String,
    val extractedAt: Long,
)
