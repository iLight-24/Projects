package com.hifzpath.core.data.repository.impl

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hifzpath.core.model.HiddenDifficulty
import com.hifzpath.core.model.RecitationMode
import com.hifzpath.core.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hifzpath_preferences")

@Singleton
class PreferencesDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SELECTED_SURAH = intPreferencesKey("selected_surah")
        val START_AYAH = intPreferencesKey("start_ayah")
        val END_AYAH = intPreferencesKey("end_ayah")
        val RECITATION_MODE = stringPreferencesKey("recitation_mode")
        val HIDDEN_DIFFICULTY = stringPreferencesKey("hidden_difficulty")
        val SHOW_TRANSLATION = booleanPreferencesKey("show_translation")
        val SHOW_TRANSLITERATION = booleanPreferencesKey("show_transliteration")
        val TRANSLATION_LANGUAGE = stringPreferencesKey("translation_language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val FONT_SIZE_MULTIPLIER = floatPreferencesKey("font_size_multiplier")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MUSHAF_PAGE = intPreferencesKey("mushaf_page")
        val AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        val RECOGNITION_LANGUAGE = stringPreferencesKey("recognition_language")
        val AUTO_TRANSITION = booleanPreferencesKey("auto_transition")
        val ALWAYS_ON_MIC = booleanPreferencesKey("always_on_mic")
        val REVEAL_ON_INTERIM = booleanPreferencesKey("reveal_on_interim")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            language = prefs[Keys.LANGUAGE] ?: "en",
            selectedSurah = prefs[Keys.SELECTED_SURAH] ?: 1,
            startAyah = prefs[Keys.START_AYAH] ?: 1,
            endAyah = prefs[Keys.END_AYAH] ?: 7,
            recitationMode = prefs[Keys.RECITATION_MODE]?.let {
                try { RecitationMode.valueOf(it) } catch (_: Exception) { RecitationMode.FOLLOW }
            } ?: RecitationMode.FOLLOW,
            hiddenDifficulty = prefs[Keys.HIDDEN_DIFFICULTY]?.let {
                try { HiddenDifficulty.valueOf(it) } catch (_: Exception) { HiddenDifficulty.MEDIUM }
            } ?: HiddenDifficulty.MEDIUM,
            showTranslation = prefs[Keys.SHOW_TRANSLATION] ?: false,
            showTransliteration = prefs[Keys.SHOW_TRANSLITERATION] ?: false,
            translationLanguage = prefs[Keys.TRANSLATION_LANGUAGE] ?: "en",
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            fontSizeMultiplier = prefs[Keys.FONT_SIZE_MULTIPLIER] ?: 1.0f,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            soundEffects = prefs[Keys.SOUND_EFFECTS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            mushafPage = prefs[Keys.MUSHAF_PAGE] ?: 1,
            autoScroll = prefs[Keys.AUTO_SCROLL] ?: true,
            recognitionLanguage = prefs[Keys.RECOGNITION_LANGUAGE] ?: "ar-SA",
            autoTransition = prefs[Keys.AUTO_TRANSITION] ?: true,
            alwaysOnMic = prefs[Keys.ALWAYS_ON_MIC] ?: true,
            revealOnInterim = prefs[Keys.REVEAL_ON_INTERIM] ?: true
        )
    }

    suspend fun getPreferences(): UserPreferences {
        return preferences.first()
    }

    suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        val current = getPreferences()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = updated.language
            prefs[Keys.SELECTED_SURAH] = updated.selectedSurah
            prefs[Keys.START_AYAH] = updated.startAyah
            prefs[Keys.END_AYAH] = updated.endAyah
            prefs[Keys.RECITATION_MODE] = updated.recitationMode.name
            prefs[Keys.HIDDEN_DIFFICULTY] = updated.hiddenDifficulty.name
            prefs[Keys.SHOW_TRANSLATION] = updated.showTranslation
            prefs[Keys.SHOW_TRANSLITERATION] = updated.showTransliteration
            prefs[Keys.TRANSLATION_LANGUAGE] = updated.translationLanguage
            prefs[Keys.DARK_MODE] = updated.darkMode
            prefs[Keys.FONT_SIZE_MULTIPLIER] = updated.fontSizeMultiplier
            prefs[Keys.HAPTIC_FEEDBACK] = updated.hapticFeedback
            prefs[Keys.SOUND_EFFECTS] = updated.soundEffects
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.MUSHAF_PAGE] = updated.mushafPage
            prefs[Keys.AUTO_SCROLL] = updated.autoScroll
            prefs[Keys.RECOGNITION_LANGUAGE] = updated.recognitionLanguage
            prefs[Keys.AUTO_TRANSITION] = updated.autoTransition
            prefs[Keys.ALWAYS_ON_MIC] = updated.alwaysOnMic
            prefs[Keys.REVEAL_ON_INTERIM] = updated.revealOnInterim
        }
    }

    /**
     * Reset user-specific preferences (position, progress) while keeping
     * app-level settings like language, dark mode, and audio preferences.
     */
    suspend fun clearUserSpecificPreferences() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_SURAH] = 1
            prefs[Keys.START_AYAH] = 1
            prefs[Keys.END_AYAH] = 7
            prefs[Keys.MUSHAF_PAGE] = 1
        }
    }
}
