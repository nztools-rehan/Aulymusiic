package com.auralis.music.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.updaterDataStore: DataStore<Preferences> by preferencesDataStore(name = "auralis_updater")

data class UpdaterSettings(
    val autoCheckUpdates: Boolean = false,
    val enableNotifications: Boolean = false
)

class UpdaterDataStore(private val context: Context) {
    private val dataStore = context.updaterDataStore

    companion object {
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val ENABLE_NOTIFICATIONS = booleanPreferencesKey("enable_notifications")
    }

    val settingsFlow: Flow<UpdaterSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            UpdaterSettings(
                autoCheckUpdates = preferences[AUTO_CHECK_UPDATES] ?: false,
                enableNotifications = preferences[ENABLE_NOTIFICATIONS] ?: false
            )
        }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { it[AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setEnableNotifications(enabled: Boolean) {
        dataStore.edit { it[ENABLE_NOTIFICATIONS] = enabled }
    }
}
