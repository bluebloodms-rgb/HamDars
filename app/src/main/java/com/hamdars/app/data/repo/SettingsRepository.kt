package com.hamdars.app.data.repo

import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.SettingsDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Single access point for the (single-row) app settings. */
@Singleton
class SettingsRepository @Inject constructor(
    private val dao: SettingsDao,
) {
    fun observe(): Flow<Settings> = dao.observe().map { it ?: Settings() }

    suspend fun get(): Settings = dao.getOrCreate()

    suspend fun save(settings: Settings) {
        if (dao.get() == null) dao.insert(settings) else dao.update(settings)
    }
}
