package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiModelInfo
import com.example.data.model.AiProvider
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "openfuel_settings")

@Immutable
data class AiSettingsState(
    val selectedProvider: AiProvider = AiProvider.GOOGLE,
    val selectedModels: Map<AiProvider, String> = emptyMap(),
    val fetchedModels: Map<AiProvider, List<AiModelInfo>> = emptyMap(),
    val modelsUpdatedAt: Map<AiProvider, Long> = emptyMap(),
    val customBaseUrl: String = DEFAULT_CUSTOM_BASE_URL
) {
    fun modelIdFor(provider: AiProvider): String =
        selectedModels[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultFallbackModel

    fun currentModelId(): String = modelIdFor(selectedProvider)

    fun modelsFor(provider: AiProvider): List<AiModelInfo> = fetchedModels[provider].orEmpty()

    fun updatedAtFor(provider: AiProvider): Long = modelsUpdatedAt[provider] ?: 0L

    fun needsRefresh(provider: AiProvider, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val list = modelsFor(provider)
        val last = updatedAtFor(provider)
        return list.isEmpty() || (nowMillis - last) >= TWENTY_FOUR_HOURS_MS
    }

    fun resolvedBaseUrl(provider: AiProvider): String =
        if (provider == AiProvider.CUSTOM) customBaseUrl.trim().trimEnd('/') else provider.baseUrl

    companion object {
        const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
        const val DEFAULT_CUSTOM_BASE_URL = "http://127.0.0.1:11434/v1"
    }
}

@Immutable
data class AiDraftState(
    val text: String = "",
    val photoUri: String? = null,
    val isLabelScan: Boolean = false,
    val targetDate: String? = null
) {
    val hasContent: Boolean get() = text.isNotBlank() || !photoUri.isNullOrBlank()
}

@Immutable
data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val designStyle: AppDesignStyle = AppDesignStyle.LIQUID_GLASS,
    val accentColor: AppAccentColor = AppAccentColor.SAGE,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val units: UnitSystem = UnitSystem.METRIC,
    val healthConnectEnabled: Boolean = false,
    val lastHealthConnectSyncAt: Long = 0L,
    val remindersEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 30,
    // Homescreen visibility & optional modules (keep "Heute" calm and uncluttered by default)
    val showBreakdownBar: Boolean = true,
    val showStepsStrip: Boolean = false,
    val showQuickActions: Boolean = false,
    val showMacroCoach: Boolean = false,
    val showMicronutrients: Boolean = false,
    val fastingEnabled: Boolean = false,
    val fastingStartMillis: Long? = null,
    val fastingTargetHours: Int = 16,
    val waterEnabled: Boolean = false,
    val waterGoalMl: Int = 2500
)

class SettingsDataStore(
    private val context: Context,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val modelListAdapter = moshi.adapter<List<AiModelInfo>>(
        Types.newParameterizedType(List::class.java, AiModelInfo::class.java)
    )

    val aiSettings: Flow<AiSettingsState> = context.settingsDataStore.data.map { prefs ->
        val provider = AiProvider.fromKey(prefs[KEY_PROVIDER])
        val selectedMap = buildMap {
            AiProvider.entries.forEach { p ->
                val saved = prefs[modelKey(p)]
                put(p, saved?.takeIf { it.isNotBlank() } ?: p.defaultFallbackModel)
            }
        }
        val modelsMap = buildMap {
            AiProvider.entries.forEach { p ->
                val list = prefs[modelsJsonKey(p)]?.let {
                    runCatching { modelListAdapter.fromJson(it) }.getOrNull()
                }.orEmpty()
                if (list.isNotEmpty()) put(p, list)
            }
        }
        val tsMap = buildMap {
            AiProvider.entries.forEach { p ->
                val ts = prefs[modelsTsKey(p)] ?: 0L
                if (ts > 0L) put(p, ts)
            }
        }
        AiSettingsState(
            selectedProvider = provider,
            selectedModels = selectedMap,
            fetchedModels = modelsMap,
            modelsUpdatedAt = tsMap,
            customBaseUrl = prefs[KEY_CUSTOM_BASE_URL]?.takeIf { it.isNotBlank() }
                ?: AiSettingsState.DEFAULT_CUSTOM_BASE_URL
        )
    }

    val aiDraft: Flow<AiDraftState> = context.settingsDataStore.data.map { prefs ->
        AiDraftState(
            text = prefs[KEY_DRAFT_TEXT].orEmpty(),
            photoUri = prefs[KEY_DRAFT_PHOTO_URI]?.takeIf { it.isNotBlank() },
            isLabelScan = prefs[KEY_DRAFT_IS_LABEL] ?: false,
            targetDate = prefs[KEY_DRAFT_TARGET_DATE]?.takeIf { it.isNotBlank() }
        )
    }

    val appPreferences: Flow<AppPreferencesState> = context.settingsDataStore.data.map { prefs ->
        val fastStart = prefs[KEY_FASTING_START]
        AppPreferencesState(
            themeMode = ThemeMode.fromCode(prefs[KEY_THEME_MODE]),
            designStyle = AppDesignStyle.fromCode(prefs[KEY_DESIGN_STYLE]),
            accentColor = AppAccentColor.fromCode(prefs[KEY_ACCENT_COLOR]),
            language = AppLanguage.fromCode(prefs[KEY_LANGUAGE]),
            units = UnitSystem.fromCode(prefs[KEY_UNITS]),
            healthConnectEnabled = prefs[KEY_HEALTH_CONNECT] ?: false,
            lastHealthConnectSyncAt = prefs[KEY_HC_LAST_SYNC] ?: 0L,
            remindersEnabled = prefs[KEY_REMINDERS] ?: false,
            reminderHour = prefs[KEY_REMINDER_HOUR] ?: 19,
            reminderMinute = prefs[KEY_REMINDER_MINUTE] ?: 30,
            showBreakdownBar = prefs[KEY_HOME_BREAKDOWN] ?: true,
            showStepsStrip = prefs[KEY_HOME_STEPS] ?: false,
            showQuickActions = prefs[KEY_HOME_QUICK_ACTIONS] ?: false,
            showMacroCoach = prefs[KEY_HOME_MACRO_COACH] ?: false,
            showMicronutrients = prefs[KEY_HOME_MICROS] ?: false,
            fastingEnabled = prefs[KEY_FASTING_ENABLED] ?: false,
            fastingStartMillis = fastStart?.takeIf { it > 0L },
            fastingTargetHours = prefs[KEY_FASTING_TARGET_HOURS] ?: 16,
            waterEnabled = prefs[KEY_WATER_ENABLED] ?: false,
            waterGoalMl = prefs[KEY_WATER_GOAL_ML] ?: 2500
        )
    }

    suspend fun setProvider(provider: AiProvider) {
        context.settingsDataStore.edit { it[KEY_PROVIDER] = provider.name }
    }

    suspend fun setSelectedModel(provider: AiProvider, modelId: String) {
        val cleaned = modelId.trim()
        if (cleaned.isBlank()) return
        context.settingsDataStore.edit { it[modelKey(provider)] = cleaned }
    }

    suspend fun setCustomBaseUrl(baseUrl: String) {
        context.settingsDataStore.edit {
            it[KEY_CUSTOM_BASE_URL] = baseUrl.trim().trimEnd('/')
        }
    }

    suspend fun saveFetchedModels(provider: AiProvider, models: List<AiModelInfo>, fetchedAt: Long = System.currentTimeMillis()) {
        val json = modelListAdapter.toJson(models)
        context.settingsDataStore.edit { prefs ->
            prefs[modelsJsonKey(provider)] = json
            prefs[modelsTsKey(provider)] = fetchedAt
            val mKey = modelKey(provider)
            val current = prefs[mKey]
            if (models.isNotEmpty() && (current.isNullOrBlank() || models.none { it.id == current })) {
                prefs[mKey] = models.first().id
            }
        }
    }

    suspend fun saveAiDraft(text: String, photoUri: String?, isLabelScan: Boolean, targetDate: String? = null) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DRAFT_TEXT] = text
            prefs[KEY_DRAFT_PHOTO_URI] = photoUri.orEmpty()
            prefs[KEY_DRAFT_IS_LABEL] = isLabelScan
            if (!targetDate.isNullOrBlank()) {
                prefs[KEY_DRAFT_TARGET_DATE] = targetDate
            }
        }
    }

    suspend fun clearAiDraft() {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DRAFT_TEXT] = ""
            prefs[KEY_DRAFT_PHOTO_URI] = ""
            prefs[KEY_DRAFT_IS_LABEL] = false
            prefs[KEY_DRAFT_TARGET_DATE] = ""
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[KEY_THEME_MODE] = mode.code }
    }

    suspend fun setDesignStyle(style: AppDesignStyle) {
        context.settingsDataStore.edit { it[KEY_DESIGN_STYLE] = style.code }
    }

    suspend fun setAccentColor(accent: AppAccentColor) {
        context.settingsDataStore.edit { it[KEY_ACCENT_COLOR] = accent.code }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setUnits(units: UnitSystem) {
        context.settingsDataStore.edit { it[KEY_UNITS] = units.code }
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_HEALTH_CONNECT] = enabled }
    }

    suspend fun setLastHealthConnectSyncAt(epochMillis: Long) {
        context.settingsDataStore.edit { it[KEY_HC_LAST_SYNC] = epochMillis }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_REMINDERS] = enabled }
    }

    suspend fun setShowBreakdownBar(visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_HOME_BREAKDOWN] = visible }
    }

    suspend fun setShowStepsStrip(visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_HOME_STEPS] = visible }
    }

    suspend fun setShowQuickActions(visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_HOME_QUICK_ACTIONS] = visible }
    }

    suspend fun setShowMacroCoach(visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_HOME_MACRO_COACH] = visible }
    }

    suspend fun setShowMicronutrients(visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_HOME_MICROS] = visible }
    }

    suspend fun setFastingEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_FASTING_ENABLED] = enabled }
    }

    suspend fun setFastingStart(startMillis: Long?, targetHours: Int = 16) {
        context.settingsDataStore.edit {
            it[KEY_FASTING_START] = startMillis ?: 0L
            it[KEY_FASTING_TARGET_HOURS] = targetHours.coerceIn(12, 24)
        }
    }

    suspend fun setWaterEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_WATER_ENABLED] = enabled }
    }

    companion object {
        private val KEY_PROVIDER = stringPreferencesKey("ai_provider")
        private val KEY_GOOGLE_MODEL = stringPreferencesKey("google_model")
        private val KEY_GROQ_MODEL = stringPreferencesKey("groq_model")
        private val KEY_GOOGLE_MODELS = stringPreferencesKey("google_models_json")
        private val KEY_GROQ_MODELS = stringPreferencesKey("groq_models_json")
        private val KEY_GOOGLE_MODELS_TS = longPreferencesKey("google_models_ts")
        private val KEY_GROQ_MODELS_TS = longPreferencesKey("groq_models_ts")
        private val KEY_CUSTOM_BASE_URL = stringPreferencesKey("custom_ai_base_url")

        private fun modelKey(provider: AiProvider) = when (provider) {
            AiProvider.GOOGLE -> KEY_GOOGLE_MODEL
            AiProvider.GROQ -> KEY_GROQ_MODEL
            else -> stringPreferencesKey("ai_model_${provider.name.lowercase()}")
        }

        private fun modelsJsonKey(provider: AiProvider) = when (provider) {
            AiProvider.GOOGLE -> KEY_GOOGLE_MODELS
            AiProvider.GROQ -> KEY_GROQ_MODELS
            else -> stringPreferencesKey("ai_models_json_${provider.name.lowercase()}")
        }

        private fun modelsTsKey(provider: AiProvider) = when (provider) {
            AiProvider.GOOGLE -> KEY_GOOGLE_MODELS_TS
            AiProvider.GROQ -> KEY_GROQ_MODELS_TS
            else -> longPreferencesKey("ai_models_ts_${provider.name.lowercase()}")
        }

        private val KEY_DRAFT_TEXT = stringPreferencesKey("ai_draft_text")
        private val KEY_DRAFT_PHOTO_URI = stringPreferencesKey("ai_draft_photo_uri")
        private val KEY_DRAFT_IS_LABEL = booleanPreferencesKey("ai_draft_is_label")
        private val KEY_DRAFT_TARGET_DATE = stringPreferencesKey("ai_draft_target_date")

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DESIGN_STYLE = stringPreferencesKey("design_style")
        private val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color")
        private val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private val KEY_UNITS = stringPreferencesKey("unit_system")
        private val KEY_HEALTH_CONNECT = booleanPreferencesKey("hc_enabled")
        private val KEY_HC_LAST_SYNC = longPreferencesKey("hc_last_sync_ms")
        private val KEY_REMINDERS = booleanPreferencesKey("reminders_enabled")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        private val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        private val KEY_HOME_BREAKDOWN = booleanPreferencesKey("home_show_breakdown")
        private val KEY_HOME_STEPS = booleanPreferencesKey("home_show_steps")
        private val KEY_HOME_QUICK_ACTIONS = booleanPreferencesKey("home_show_quick_actions")
        private val KEY_HOME_MACRO_COACH = booleanPreferencesKey("home_show_macro_coach")
        private val KEY_HOME_MICROS = booleanPreferencesKey("home_show_micros")
        private val KEY_FASTING_ENABLED = booleanPreferencesKey("fasting_enabled")
        private val KEY_FASTING_START = longPreferencesKey("fasting_start_ms")
        private val KEY_FASTING_TARGET_HOURS = intPreferencesKey("fasting_target_hours")
        private val KEY_WATER_ENABLED = booleanPreferencesKey("water_enabled")
        private val KEY_WATER_GOAL_ML = intPreferencesKey("water_goal_ml")
    }
}
