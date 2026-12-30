package com.boxring.timer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.boxring.timer.domain.model.PersistedAppState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.boxRingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "box_ring_config"
)

class LocalConfigRepository(context: Context) {

    private val dataStore = context.applicationContext.boxRingDataStore

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    val stateFlow: Flow<PersistedAppState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val raw = prefs[KEY_APP_STATE]
            if (raw.isNullOrBlank()) {
                PersistedAppState()
            } else {
                runCatching { json.decodeFromString<PersistedAppState>(raw) }
                    .getOrElse { PersistedAppState() }
            }
        }

    suspend fun loadInitial(): PersistedAppState = stateFlow.first()

    suspend fun save(state: PersistedAppState) {
        val serialized = json.encodeToString(state)
        dataStore.edit { prefs ->
            prefs[KEY_APP_STATE] = serialized
        }
    }

    companion object {
        private val KEY_APP_STATE = stringPreferencesKey("persisted_app_state_v1")
    }
}
