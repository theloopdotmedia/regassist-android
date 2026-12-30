package com.theloop.regassist.feature.settings.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.theloop.regassist.feature.form.domain.Address

/** The only row of its table: one dealership per installation. */
@Entity(tableName = "dealer_profile")
data class DealerProfileEntity(
    @PrimaryKey val id: Int = ID,
    val name: String,
    @Embedded(prefix = "address_") val address: Address,
) {
    companion object {
        const val ID = 1
    }
}
