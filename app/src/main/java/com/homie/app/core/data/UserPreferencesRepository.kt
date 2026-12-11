package com.homie.app.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
    }

    val isDarkMode: Flow<Boolean> = context.homieDataStore.data.map { prefs ->
        prefs[Keys.DARK_MODE] ?: false
    }

    val isOnboardingCompleted: Flow<Boolean> = context.homieDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.homieDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.homieDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
