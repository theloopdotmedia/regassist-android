package com.theloop.regassist.feature.form.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "form20_drafts")
data class Form20DraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerName: String,
    val mobile: String,
    val pinCode: String,
    // Added in version 2; defaults let the auto-migration fill existing rows.
    @ColumnInfo(defaultValue = "") val maker: String,
    @ColumnInfo(defaultValue = "") val model: String,
    @ColumnInfo(defaultValue = "") val variant: String,
    /** [com.theloop.regassist.feature.form.domain.FuelType] name. */
    val fuelType: String?,
    /** [com.theloop.regassist.feature.form.domain.BodyType] name. */
    val bodyType: String?,
    @ColumnInfo(defaultValue = "") val cubicCapacity: String,
    @ColumnInfo(defaultValue = "") val seatingCapacity: String,
    @ColumnInfo(defaultValue = "") val unladenWeight: String,
    val chassisNumber: String,
    val engineNumber: String,
    val isHypothecated: Boolean,
    val financierName: String,
    val insurancePolicyNumber: String,
    /** Days since epoch, or null when not entered. */
    val insuranceValidUntil: Long?,
    /** [com.theloop.regassist.feature.form.domain.FormStep] name, so reordering steps is safe. */
    val step: String,
    val completed: Boolean,
    val updatedAt: Long,
)
