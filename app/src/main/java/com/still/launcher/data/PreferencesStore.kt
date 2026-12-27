package com.still.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.stillDataStore: DataStore<Preferences> by preferencesDataStore(name = "still_prefs")

class PreferencesStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prefsKey = stringPreferencesKey("launcher_preferences_json")

    val preferencesFlow: Flow<LauncherPreferences> = context.stillDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            val raw = prefs[prefsKey] ?: return@map LauncherPreferences()
            runCatching { json.decodeFromString<LauncherPreferences>(raw) }
                .getOrDefault(LauncherPreferences())
        }

    suspend fun update(transform: (LauncherPreferences) -> LauncherPreferences) {
        context.stillDataStore.edit { prefs ->
            val current = prefs[prefsKey]?.let { raw ->
                runCatching { json.decodeFromString<LauncherPreferences>(raw) }
                    .getOrDefault(LauncherPreferences())
            } ?: LauncherPreferences()
            val updated = transform(current)
            prefs[prefsKey] = json.encodeToString(updated)
        }
    }

    suspend fun updateRule(packageName: String, transform: (AppRule) -> AppRule) {
        update { prefs ->
            val existing = prefs.rules[packageName] ?: AppRule(packageName = packageName)
            val updatedRule = transform(existing)
            val nextRules = prefs.rules.toMutableMap()
            nextRules[packageName] = updatedRule
            prefs.copy(rules = nextRules)
        }
    }

    suspend fun grantTemporaryAccess(packageName: String, durationMinutes: Int) {
        val expiresAt = System.currentTimeMillis() + durationMinutes.coerceAtLeast(1) * 60_000L
        update { prefs ->
            val nextGrants = prefs.temporaryGrants.toMutableMap()
            nextGrants[packageName] = expiresAt
            prefs.copy(temporaryGrants = nextGrants)
        }
    }

    suspend fun pruneExpiredGrants(nowMillis: Long = System.currentTimeMillis()) {
        update { prefs ->
            val active = prefs.temporaryGrants.filterValues { it > nowMillis }
            if (active.size == prefs.temporaryGrants.size) prefs else prefs.copy(temporaryGrants = active)
        }
    }
}
