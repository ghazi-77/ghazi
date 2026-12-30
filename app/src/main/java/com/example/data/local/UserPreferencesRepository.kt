package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.ProviderType
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lecturemind_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PROVIDER_TYPE = stringPreferencesKey("provider_type")
        val CHUNK_MAX_MB = intPreferencesKey("chunk_max_mb")
        val CUSTOM_ENDPOINT_URL = stringPreferencesKey("custom_endpoint_url")
        val DIALECT_HINT = stringPreferencesKey("dialect_hint")
    }

    val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            providerType = ProviderType.fromId(prefs[Keys.PROVIDER_TYPE]),
            chunkMaxMb = (prefs[Keys.CHUNK_MAX_MB] ?: 12).coerceIn(4, 16),
            customEndpointUrl = prefs[Keys.CUSTOM_ENDPOINT_URL] ?: "",
            dialectHint = prefs[Keys.DIALECT_HINT]
                ?: "العربية الفصحى واللهجة اليمنية والمصطلحات الإنجليزية العلمية"
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.userPreferencesDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.userPreferencesDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setProviderType(type: ProviderType) {
        context.userPreferencesDataStore.edit { it[Keys.PROVIDER_TYPE] = type.id }
    }

    suspend fun setChunkMaxMb(mb: Int) {
        context.userPreferencesDataStore.edit { it[Keys.CHUNK_MAX_MB] = mb.coerceIn(4, 16) }
    }

    suspend fun setCustomEndpointUrl(url: String) {
        context.userPreferencesDataStore.edit { it[Keys.CUSTOM_ENDPOINT_URL] = url.trim() }
    }

    suspend fun setDialectHint(hint: String) {
        context.userPreferencesDataStore.edit { it[Keys.DIALECT_HINT] = hint.trim() }
    }
}
