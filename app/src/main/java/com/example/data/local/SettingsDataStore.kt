package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiModelInfo
import com.example.data.model.AiProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "klarkal_settings")

data class AiSettingsState(
    val selectedProvider: AiProvider = AiProvider.GOOGLE,
    val googleSelectedModel: String = AiProvider.GOOGLE.defaultFallbackModel,
    val groqSelectedModel: String = AiProvider.GROQ.defaultFallbackModel,
    val googleModels: List<AiModelInfo> = emptyList(),
    val groqModels: List<AiModelInfo> = emptyList(),
    val googleModelsUpdatedAt: Long = 0L,
    val groqModelsUpdatedAt: Long = 0L
) {
    fun currentModelId(): String = when (selectedProvider) {
        AiProvider.GOOGLE -> googleSelectedModel
        AiProvider.GROQ -> groqSelectedModel
    }

    fun modelsFor(provider: AiProvider): List<AiModelInfo> = when (provider) {
        AiProvider.GOOGLE -> googleModels
        AiProvider.GROQ -> groqModels
    }

    fun updatedAtFor(provider: AiProvider): Long = when (provider) {
        AiProvider.GOOGLE -> googleModelsUpdatedAt
        AiProvider.GROQ -> groqModelsUpdatedAt
    }

    fun needsRefresh(provider: AiProvider, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val list = modelsFor(provider)
        val last = updatedAtFor(provider)
        return list.isEmpty() || (nowMillis - last) >= TWENTY_FOUR_HOURS_MS
    }

    companion object {
        const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
    }
}

class SettingsDataStore(
    private val context: Context,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val modelListAdapter = moshi.adapter<List<AiModelInfo>>(
        Types.newParameterizedType(List::class.java, AiModelInfo::class.java)
    )

    val aiSettings: Flow<AiSettingsState> = context.settingsDataStore.data.map { prefs ->
        val provider = AiProvider.fromKey(prefs[KEY_PROVIDER])
        val gModels = prefs[KEY_GOOGLE_MODELS]?.let { runCatching { modelListAdapter.fromJson(it) }.getOrNull() }.orEmpty()
        val qModels = prefs[KEY_GROQ_MODELS]?.let { runCatching { modelListAdapter.fromJson(it) }.getOrNull() }.orEmpty()
        AiSettingsState(
            selectedProvider = provider,
            googleSelectedModel = prefs[KEY_GOOGLE_MODEL] ?: AiProvider.GOOGLE.defaultFallbackModel,
            groqSelectedModel = prefs[KEY_GROQ_MODEL] ?: AiProvider.GROQ.defaultFallbackModel,
            googleModels = gModels,
            groqModels = qModels,
            googleModelsUpdatedAt = prefs[KEY_GOOGLE_MODELS_TS] ?: 0L,
            groqModelsUpdatedAt = prefs[KEY_GROQ_MODELS_TS] ?: 0L
        )
    }

    suspend fun setProvider(provider: AiProvider) {
        context.settingsDataStore.edit { it[KEY_PROVIDER] = provider.name }
    }

    suspend fun setSelectedModel(provider: AiProvider, modelId: String) {
        context.settingsDataStore.edit {
            when (provider) {
                AiProvider.GOOGLE -> it[KEY_GOOGLE_MODEL] = modelId
                AiProvider.GROQ -> it[KEY_GROQ_MODEL] = modelId
            }
        }
    }

    suspend fun saveFetchedModels(provider: AiProvider, models: List<AiModelInfo>, fetchedAt: Long = System.currentTimeMillis()) {
        val json = modelListAdapter.toJson(models)
        context.settingsDataStore.edit { prefs ->
            when (provider) {
                AiProvider.GOOGLE -> {
                    prefs[KEY_GOOGLE_MODELS] = json
                    prefs[KEY_GOOGLE_MODELS_TS] = fetchedAt
                    val current = prefs[KEY_GOOGLE_MODEL]
                    if (models.isNotEmpty() && models.none { it.id == current }) {
                        prefs[KEY_GOOGLE_MODEL] = models.first().id
                    }
                }
                AiProvider.GROQ -> {
                    prefs[KEY_GROQ_MODELS] = json
                    prefs[KEY_GROQ_MODELS_TS] = fetchedAt
                    val current = prefs[KEY_GROQ_MODEL]
                    if (models.isNotEmpty() && models.none { it.id == current }) {
                        prefs[KEY_GROQ_MODEL] = models.first().id
                    }
                }
            }
        }
    }

    companion object {
        private val KEY_PROVIDER = stringPreferencesKey("ai_provider")
        private val KEY_GOOGLE_MODEL = stringPreferencesKey("google_model")
        private val KEY_GROQ_MODEL = stringPreferencesKey("groq_model")
        private val KEY_GOOGLE_MODELS = stringPreferencesKey("google_models_json")
        private val KEY_GROQ_MODELS = stringPreferencesKey("groq_models_json")
        private val KEY_GOOGLE_MODELS_TS = longPreferencesKey("google_models_ts")
        private val KEY_GROQ_MODELS_TS = longPreferencesKey("groq_models_ts")
    }
}
