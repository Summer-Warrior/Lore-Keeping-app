package io.summerwarrior.loreweaver.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android implementation of [SecureAiKeyVault] backed by `AndroidKeyStore` (`AES/GCM/NoPadding`,
 * 256-bit key) and `MODE_PRIVATE` `SharedPreferences`.
 *
 * Plaintext API keys are NEVER written to disk, NEVER logged, and NEVER stored in Firestore.
 */
class AndroidSecureAiKeyVault(
    context: Context
) : SecureAiKeyVault {

    companion object {
        private const val TAG = "AndroidSecureAiKeyVault"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "loreweaver_omni_ai_vault_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128

        private const val PREFS_NAME = "loreweaver_omni_ai_secure_vault"
        private const val PREF_KEY_PREFIX = "enc_api_key_"
        private const val PREF_ACTIVE_PROVIDER = "cfg_active_provider"
        private const val PREF_LOCAL_BASE_URL = "cfg_local_base_url"
        private const val PREF_LOW_TOKEN_MODE = "cfg_low_token_micro_prompt"
        private const val PREF_ALLOW_OFFLINE_FALLBACK = "cfg_allow_offline_fallback"
        private const val PREF_MODEL_PREFIX = "cfg_model_"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    override fun saveApiKey(provider: OmniAiProvider, apiKey: String) {
        val trimmed = apiKey.trim()
        synchronized(lock) {
            if (trimmed.isEmpty()) {
                prefs.edit().remove(prefKeyFor(provider)).apply()
                return
            }
            val encryptedPayload = encryptToBase64(trimmed)
            if (encryptedPayload == null) {
                Log.e(TAG, "Refusing to store unencrypted key for ${provider.name}: KeyStore encryption failed.")
                return
            }
            prefs.edit().putString(prefKeyFor(provider), encryptedPayload).apply()
        }
    }

    override fun getApiKey(provider: OmniAiProvider): String? = synchronized(lock) {
        val encoded = prefs.getString(prefKeyFor(provider), null)?.trim()
        if (encoded.isNullOrEmpty()) return null
        decryptFromBase64(encoded)
    }

    override fun clearApiKey(provider: OmniAiProvider) {
        synchronized(lock) {
            prefs.edit().remove(prefKeyFor(provider)).apply()
        }
    }

    override fun hasApiKey(provider: OmniAiProvider): Boolean = synchronized(lock) {
        !prefs.getString(prefKeyFor(provider), null).isNullOrBlank()
    }

    override fun saveConfig(config: OmniAiConfig) {
        synchronized(lock) {
            val editor = prefs.edit()
                .putString(PREF_ACTIVE_PROVIDER, config.activeProvider.name)
                .putString(PREF_LOCAL_BASE_URL, config.localBaseUrl.trim())
                .putBoolean(PREF_LOW_TOKEN_MODE, config.lowTokenMicroPromptMode)
                .putBoolean(PREF_ALLOW_OFFLINE_FALLBACK, config.allowOfflineFallbackOnError)
            OmniAiProvider.entries.forEach { provider ->
                val model = config.selectedModelByProvider[provider]?.trim()
                if (model != null) {
                    editor.putString(PREF_MODEL_PREFIX + provider.name, model)
                }
            }
            editor.apply()
        }
    }

    override fun loadConfig(): OmniAiConfig = synchronized(lock) {
        val providerName = prefs.getString(PREF_ACTIVE_PROVIDER, null)
        val activeProvider = OmniAiProvider.entries.firstOrNull { it.name == providerName }
            ?: OmniAiProvider.FIREBASE_STUDIO

        val localBaseUrl = prefs.getString(PREF_LOCAL_BASE_URL, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: LocalEndpointPreset.LLAMA_CPP_LOCAL.defaultBaseUrl

        val lowToken = prefs.getBoolean(PREF_LOW_TOKEN_MODE, false)
        val allowOfflineFallback = prefs.getBoolean(PREF_ALLOW_OFFLINE_FALLBACK, true)

        val modelMap = LinkedHashMap(OmniAiConfig.DEFAULT_MODELS_BY_PROVIDER)
        OmniAiProvider.entries.forEach { provider ->
            val savedModel = prefs.getString(PREF_MODEL_PREFIX + provider.name, null)?.trim()
            if (savedModel != null) {
                modelMap[provider] = savedModel
            }
        }

        OmniAiConfig(
            activeProvider = activeProvider,
            selectedModelByProvider = modelMap,
            localBaseUrl = localBaseUrl,
            lowTokenMicroPromptMode = lowToken,
            allowOfflineFallbackOnError = allowOfflineFallback
        )
    }

    override fun clearAll() {
        synchronized(lock) {
            prefs.edit().clear().apply()
        }
    }

    private fun prefKeyFor(provider: OmniAiProvider): String = PREF_KEY_PREFIX + provider.name

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptToBase64(plaintext: String): String? {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            OmniBase64Codec.encodeStandard(combined)
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "AES-GCM encryption failed", e)
            null
        } catch (e: RuntimeException) {
            Log.e(TAG, "KeyStore unavailable during encryption", e)
            null
        }
    }

    private fun decryptFromBase64(encoded: String): String? {
        return try {
            val combined = OmniBase64Codec.decodeOrNull(encoded) ?: return null
            if (combined.size <= GCM_IV_LENGTH_BYTES) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            )
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            Log.e(TAG, "AES-GCM decryption failed; key entry may need re-entry", e)
            null
        } catch (e: RuntimeException) {
            Log.e(TAG, "KeyStore unavailable during decryption", e)
            null
        }
    }
}
