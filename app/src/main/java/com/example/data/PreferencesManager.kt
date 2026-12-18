package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "amhomecare_prefs")

class PreferencesManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language")
    private val keyDarkMode = booleanPreferencesKey("dark_mode")
    private val keyActiveRole = stringPreferencesKey("active_role")

    val languageFlow: Flow<String> = context.dataStore.data.map { it[keyLanguage] ?: "en" }
    val darkModeFlow: Flow<Boolean> = context.dataStore.data.map { it[keyDarkMode] ?: false }
    val activeRoleFlow: Flow<String> = context.dataStore.data.map { it[keyActiveRole] ?: "CUSTOMER" }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[keyLanguage] = lang }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[keyDarkMode] = enabled }
    }

    suspend fun setActiveRole(role: String) {
        context.dataStore.edit { it[keyActiveRole] = role }
    }
}
