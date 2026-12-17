package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.matrixDataStore: DataStore<Preferences> by preferencesDataStore(name = "ai_matrix_prefs")

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.BANGLA,
    val onboardingCompleted: Boolean = false,
    val defaultModelId: String = "gemini-4-hydrogen",
    val highThinkingDefault: Boolean = false,
    val systemPrompt: String = "তুমি AI MATRIX-এর একজন সহায়ক, নির্ভুল ও বন্ধুত্বপূর্ণ AI সহকারী। ব্যবহারকারীর ভাষায় (প্রধানত বাংলা বা ইংরেজি) স্পষ্ট ও সুসংগঠিত উত্তর দাও।",
    val favoriteModelIds: Set<String> = setOf("gemini-4-hydrogen", "gemini-4-carbon", "gemini-nano-banana-2.1")
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEFAULT_MODEL_ID = stringPreferencesKey("default_model_id")
        val HIGH_THINKING_DEFAULT = booleanPreferencesKey("high_thinking_default")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val FAVORITE_MODEL_IDS = stringSetPreferencesKey("favorite_model_ids")
    }

    val preferencesFlow: Flow<AppPreferences> = context.matrixDataStore.data.map { prefs ->
        val theme = ThemeMode.entries.firstOrNull {
            it.name == prefs[Keys.THEME_MODE]
        } ?: ThemeMode.DARK
        val lang = AppLanguage.entries.firstOrNull {
            it.name == prefs[Keys.LANGUAGE]
        } ?: AppLanguage.BANGLA

        AppPreferences(
            themeMode = theme,
            language = lang,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            defaultModelId = prefs[Keys.DEFAULT_MODEL_ID] ?: "gemini-4-hydrogen",
            highThinkingDefault = prefs[Keys.HIGH_THINKING_DEFAULT] ?: false,
            systemPrompt = prefs[Keys.SYSTEM_PROMPT]
                ?: "তুমি AI MATRIX-এর একজন সহায়ক, নির্ভুল ও বন্ধুত্বপূর্ণ AI সহকারী। ব্যবহারকারীর ভাষায় স্পষ্ট ও সুসংগঠিত উত্তর দাও।",
            favoriteModelIds = prefs[Keys.FAVORITE_MODEL_IDS]
                ?: setOf("gemini-4-hydrogen", "gemini-4-carbon", "gemini-nano-banana-2.1")
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.matrixDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.matrixDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.matrixDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setDefaultModelId(modelId: String) {
        context.matrixDataStore.edit { it[Keys.DEFAULT_MODEL_ID] = modelId }
    }

    suspend fun setHighThinkingDefault(enabled: Boolean) {
        context.matrixDataStore.edit { it[Keys.HIGH_THINKING_DEFAULT] = enabled }
    }

    suspend fun setSystemPrompt(prompt: String) {
        context.matrixDataStore.edit { it[Keys.SYSTEM_PROMPT] = prompt }
    }

    suspend fun toggleFavoriteModel(modelId: String) {
        context.matrixDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_MODEL_IDS]
                ?: setOf("gemini-4-hydrogen", "gemini-4-carbon", "gemini-nano-banana-2.1")
            prefs[Keys.FAVORITE_MODEL_IDS] = if (modelId in current) current - modelId else current + modelId
        }
    }

    suspend fun resetAll() {
        context.matrixDataStore.edit { it.clear() }
    }
}
