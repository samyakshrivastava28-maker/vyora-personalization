package com.prismstudio.personalization.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prismstudio.personalization.core.model.QualityProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "studio_preferences")

data class UserPreferences(
    val qualityProfile: QualityProfile = QualityProfile.BALANCED,
    val amoledMode: Boolean = true,
    val themeModeName: String = "AMOLED",
    val activeThemeId: String = "obsidian-prism",
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val QUALITY_PROFILE = stringPreferencesKey("quality_profile")
        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
    }

    val preferences: Flow<UserPreferences> = context.studioDataStore.data.map { prefs ->
        val profileName = prefs[Keys.QUALITY_PROFILE] ?: QualityProfile.BALANCED.name
        val profile = runCatching { QualityProfile.valueOf(profileName) }
            .getOrDefault(QualityProfile.BALANCED)
        val amoled = prefs[Keys.AMOLED_MODE] ?: true
        val themeMode = prefs[Keys.THEME_MODE] ?: if (amoled) "AMOLED" else "DARK"

        UserPreferences(
            qualityProfile = profile,
            amoledMode = amoled,
            themeModeName = themeMode,
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: "obsidian-prism",
        )
    }

    suspend fun setQualityProfile(profile: QualityProfile) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.QUALITY_PROFILE] = profile.name
        }
    }

    suspend fun setAmoledMode(enabled: Boolean) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.AMOLED_MODE] = enabled
            prefs[Keys.THEME_MODE] = if (enabled) "AMOLED" else "DARK"
        }
    }

    suspend fun setThemeMode(modeName: String) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = modeName
            prefs[Keys.AMOLED_MODE] = (modeName == "AMOLED")
        }
    }

    suspend fun setActiveThemeId(themeId: String) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_THEME_ID] = themeId
        }
    }
}
