package com.theloop.regassist.feature.settings

import com.theloop.regassist.feature.settings.data.DealerProfileDao
import com.theloop.regassist.feature.settings.data.DealerProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeDealerProfileDao : DealerProfileDao {
    val row = MutableStateFlow<DealerProfileEntity?>(null)

    override fun observe(): Flow<DealerProfileEntity?> = row

    override suspend fun save(profile: DealerProfileEntity) {
        row.value = profile
    }
}
