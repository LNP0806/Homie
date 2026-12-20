package com.homie.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.homieDataStore: DataStore<Preferences> by preferencesDataStore(name = "homie_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LANGUAGE = stringPreferencesKey("language")
        val NOTIF_MATCH = booleanPreferencesKey("notif_match")
        val NOTIF_CHAT = booleanPreferencesKey("notif_chat")
        val NOTIF_APPOINTMENT = booleanPreferencesKey("notif_appointment")
        val NOTIF_HOUSEHOLD = booleanPreferencesKey("notif_household")
    }

    private val safeData: Flow<Preferences> = context.homieDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val isDarkMode: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.DARK_MODE] ?: false
    }

    val isOnboardingCompleted: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val language: Flow<String> = safeData.map { prefs ->
        prefs[Keys.LANGUAGE] ?: "vi"
    }

    val notifMatch: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.NOTIF_MATCH] ?: true
    }

    val notifChat: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.NOTIF_CHAT] ?: true
    }

    val notifAppointment: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.NOTIF_APPOINTMENT] ?: true
    }

    val notifHousehold: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.NOTIF_HOUSEHOLD] ?: true
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.homieDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setLanguage(lang: String) {
        context.homieDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setNotifMatch(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.NOTIF_MATCH] = enabled }
    }

    suspend fun setNotifChat(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.NOTIF_CHAT] = enabled }
    }

    suspend fun setNotifAppointment(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.NOTIF_APPOINTMENT] = enabled }
    }

    suspend fun setNotifHousehold(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.NOTIF_HOUSEHOLD] = enabled }
    }
}
