package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.AiProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultKeySummary(
    val maskedKeys: Map<AiProvider, String> = emptyMap()
) {
    val googleMasked: String? get() = maskedKeys[AiProvider.GOOGLE]
    val groqMasked: String? get() = maskedKeys[AiProvider.GROQ]

    fun maskedFor(provider: AiProvider): String? = maskedKeys[provider]

    fun hasKey(provider: AiProvider): Boolean = maskedKeys.containsKey(provider)
}

/**
 * Local-only hardware-backed AES-256-GCM vault using Android Keystore.
 * Raw API keys are never exposed back to the UI; only the last 4 characters are shown.
 */
class SecureApiKeyVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _summary = MutableStateFlow(readSummary())
    val summary: StateFlow<VaultKeySummary> = _summary.asStateFlow()

    fun saveKey(provider: AiProvider, rawKey: String): Boolean {
        val cleaned = rawKey.trim()
        val minLen = if (provider.requiresApiKey) 8 else 4
        if (cleaned.length < minLen) return false

        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(cleaned.toByteArray(Charsets.UTF_8))

        val last4 = cleaned.takeLast(4)
        val prefix = provider.name.lowercase()
        prefs.edit()
            .putString("${prefix}_ct", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putString("${prefix}_iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString("${prefix}_last4", last4)
            .apply()

        _summary.value = readSummary()
        return true
    }

    fun deleteKey(provider: AiProvider) {
        val prefix = provider.name.lowercase()
        prefs.edit()
            .remove("${prefix}_ct")
            .remove("${prefix}_iv")
            .remove("${prefix}_last4")
            .apply()
        _summary.value = readSummary()
    }

    /**
     * Internal decryption exclusively for outbound API calls. Never expose to UI composables.
     */
    internal fun getDecryptedKey(provider: AiProvider): String? {
        val prefix = provider.name.lowercase()
        val ctB64 = prefs.getString("${prefix}_ct", null) ?: return null
        val ivB64 = prefs.getString("${prefix}_iv", null) ?: return null
        return runCatching {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val ct = Base64.decode(ctB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun readSummary(): VaultKeySummary {
        val map = buildMap {
            AiProvider.entries.forEach { provider ->
                val last4 = prefs.getString("${provider.name.lowercase()}_last4", null)
                if (!last4.isNullOrBlank()) {
                    put(provider, "••••••••$last4")
                }
            }
        }
        return VaultKeySummary(maskedKeys = map)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "klarkal_secure_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "klarkal_api_vault_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
