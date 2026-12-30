package com.theloop.regassist.feature.settings.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DealerProfileDao {
    @Query("SELECT * FROM dealer_profile WHERE id = ${DealerProfileEntity.ID}")
    fun observe(): Flow<DealerProfileEntity?>

    @Upsert
    suspend fun save(profile: DealerProfileEntity)
}
