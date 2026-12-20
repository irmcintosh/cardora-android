package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cardoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "cardora_prefs")

data class AppPreferences(
    val primaryProfileId: String? = null,
    val featuredProfileId: String? = null,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val hasCompletedOnboarding: Boolean = false,
    val developerModeEnabled: Boolean = false
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val PRIMARY_PROFILE_ID = stringPreferencesKey("primary_profile_id")
        val FEATURED_PROFILE_ID = stringPreferencesKey("featured_profile_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEVELOPER_MODE_ENABLED = booleanPreferencesKey("developer_mode_enabled")
    }

    val preferencesFlow: Flow<AppPreferences> = context.cardoraDataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let { name ->
            runCatching { AppThemeMode.valueOf(name) }.getOrDefault(AppThemeMode.DARK)
        } ?: AppThemeMode.DARK
        AppPreferences(
            primaryProfileId = prefs[Keys.PRIMARY_PROFILE_ID],
            featuredProfileId = prefs[Keys.FEATURED_PROFILE_ID],
            themeMode = mode,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            developerModeEnabled = prefs[Keys.DEVELOPER_MODE_ENABLED] ?: false
        )
    }

    suspend fun getPreferencesOnce(): AppPreferences = preferencesFlow.first()

    suspend fun setPrimaryProfileId(profileId: String?) {
        context.cardoraDataStore.edit { prefs ->
            if (profileId.isNullOrBlank()) {
                prefs.remove(Keys.PRIMARY_PROFILE_ID)
            } else {
                prefs[Keys.PRIMARY_PROFILE_ID] = profileId
            }
        }
    }

    suspend fun setFeaturedProfileId(profileId: String?) {
        context.cardoraDataStore.edit { prefs ->
            if (profileId.isNullOrBlank()) {
                prefs.remove(Keys.FEATURED_PROFILE_ID)
            } else {
                prefs[Keys.FEATURED_PROFILE_ID] = profileId
            }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.cardoraDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.cardoraDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDeveloperModeEnabled(enabled: Boolean) {
        context.cardoraDataStore.edit { prefs ->
            prefs[Keys.DEVELOPER_MODE_ENABLED] = enabled
        }
    }

    suspend fun clearAll() {
        context.cardoraDataStore.edit { it.clear() }
    }
}
