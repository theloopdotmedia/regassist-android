package com.theloop.regassist.feature.settings.data

import com.theloop.regassist.feature.settings.domain.DealerProfile
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DealerProfileRepository @Inject constructor(private val dao: DealerProfileDao) {

    /** The saved profile, or a blank one before it's set up. */
    fun observe(): Flow<DealerProfile> =
        dao.observe().map { it?.let { row -> DealerProfile(row.name, row.address) } ?: DealerProfile() }

    suspend fun save(profile: DealerProfile) {
        dao.save(DealerProfileEntity(name = profile.name, address = profile.address))
    }
}
