package com.lpms.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.geminiSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lpms_gemini_settings",
)

enum class AnswerLengthOption(
    val key: String,
    val label: String,
    val maxTokens: Int,
) {
    SHORT("short", "Short (300 tokens)", 300),
    NORMAL("normal", "Normal (500 tokens)", 500),
    LONG("long", "Long (900 tokens)", 900);

    companion object {
        fun fromKey(key: String?): AnswerLengthOption =
            entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

data class GeminiSettings(
    val hasApiKey: Boolean = false,
    val modelName: String = GeminiSettingsRepository.DEFAULT_GEMINI_MODEL,
    val hasExplicitModel: Boolean = false,
    val maxAnswerLength: AnswerLengthOption = AnswerLengthOption.NORMAL,
    val useGeminiForAnswers: Boolean = false,
    val sanitizeQuestions: Boolean = true,
    val privacyConsentGiven: Boolean = false,
) {
    /** True only when user enabled Gemini, accepted privacy consent, and saved an API key. */
    val isGeminiActive: Boolean
        get() = useGeminiForAnswers && privacyConsentGiven && hasApiKey
}

/**
 * Persists Gemini preferences in DataStore and stores the Gemini API key separately
 * using Android Keystore backed AES-256-GCM encryption.
 *
 * The encrypted key SharedPreferences file ("lpms_gemini_secret.xml") is excluded from
 * Android Auto Backup and device transfer rules, and is never included in LPMS JSON exports.
 */
class GeminiSettingsRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.geminiSettingsDataStore
    private val secretStore = KeystoreSecretStore(appContext)
    private val hasApiKeyState = MutableStateFlow(secretStore.hasEncryptedValue())

    private object Keys {
        val MODEL_NAME = stringPreferencesKey("gemini_model_name")
        val MAX_ANSWER_LENGTH = stringPreferencesKey("gemini_max_answer_length")
        val USE_GEMINI = booleanPreferencesKey("gemini_use_for_answers")
        val SANITIZE_QUESTIONS = booleanPreferencesKey("gemini_sanitize_questions")
        val PRIVACY_CONSENT = booleanPreferencesKey("gemini_privacy_consent_given")
    }

    val settingsFlow: Flow<GeminiSettings> = combine(
        dataStore.data,
        hasApiKeyState,
    ) { prefs, hasKey ->
        val rawModel = prefs[Keys.MODEL_NAME]?.trim().orEmpty()
        GeminiSettings(
            hasApiKey = hasKey,
            modelName = rawModel.ifBlank { DEFAULT_GEMINI_MODEL },
            hasExplicitModel = rawModel.isNotBlank(),
            maxAnswerLength = AnswerLengthOption.fromKey(prefs[Keys.MAX_ANSWER_LENGTH]),
            useGeminiForAnswers = prefs[Keys.USE_GEMINI] ?: false,
            sanitizeQuestions = prefs[Keys.SANITIZE_QUESTIONS] ?: true,
            privacyConsentGiven = prefs[Keys.PRIVACY_CONSENT] ?: false,
        )
    }

    suspend fun getSettingsSnapshot(): GeminiSettings = settingsFlow.first()

    suspend fun getApiKey(): String = withContext(Dispatchers.IO) {
        val decrypted = secretStore.getApiKey()
        hasApiKeyState.value = decrypted.isNotBlank()
        decrypted
    }

    suspend fun saveApiKey(rawKey: String): Boolean = withContext(Dispatchers.IO) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            removeApiKey()
            return@withContext false
        }
        val saved = secretStore.saveApiKey(trimmed)
        hasApiKeyState.value = saved
        saved
    }

    suspend fun removeApiKey() = withContext(Dispatchers.IO) {
        secretStore.clearApiKey()
        hasApiKeyState.value = false
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        secretStore.clearApiKey()
        hasApiKeyState.value = false
        dataStore.edit { it.clear() }
    }

    suspend fun setModelName(model: String) {
        val cleaned = model.trim().ifBlank { DEFAULT_GEMINI_MODEL }
        dataStore.edit { it[Keys.MODEL_NAME] = cleaned }
    }

    suspend fun resetModelName() {
        dataStore.edit { it[Keys.MODEL_NAME] = DEFAULT_GEMINI_MODEL }
    }

    suspend fun setMaxAnswerLength(option: AnswerLengthOption) {
        dataStore.edit { it[Keys.MAX_ANSWER_LENGTH] = option.key }
    }

    suspend fun setUseGeminiForAnswers(enabled: Boolean) {
        dataStore.edit { it[Keys.USE_GEMINI] = enabled }
    }

    suspend fun setSanitizeQuestions(enabled: Boolean) {
        dataStore.edit { it[Keys.SANITIZE_QUESTIONS] = enabled }
    }

    suspend fun setPrivacyConsentGiven(given: Boolean) {
        dataStore.edit { it[Keys.PRIVACY_CONSENT] = given }
    }

    companion object {
        val DEFAULT_GEMINI_MODEL: String = GeminiModelCatalog.defaultModelId
        const val SECRET_PREFS_NAME = "lpms_gemini_secret"

        @Volatile
        private var instance: GeminiSettingsRepository? = null

        fun getInstance(context: Context): GeminiSettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: GeminiSettingsRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}

private class KeystoreSecretStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(
        GeminiSettingsRepository.SECRET_PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun hasEncryptedValue(): Boolean {
        return !prefs.getString(PREF_ENCRYPTED_API_KEY, null).isNullOrBlank()
    }

    fun saveApiKey(plainKey: String): Boolean {
        return try {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plainKey.toByteArray(Charsets.UTF_8))

            val payload = ByteArray(1 + iv.size + ciphertext.size)
            payload[0] = iv.size.toByte()
            System.arraycopy(iv, 0, payload, 1, iv.size)
            System.arraycopy(ciphertext, 0, payload, 1 + iv.size, ciphertext.size)

            val encoded = Base64.encodeToString(payload, Base64.NO_WRAP)
            prefs.edit().putString(PREF_ENCRYPTED_API_KEY, encoded).commit()
        } catch (_: GeneralSecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    fun getApiKey(): String {
        val encoded = prefs.getString(PREF_ENCRYPTED_API_KEY, null) ?: return ""
        if (encoded.isBlank()) return ""
        return try {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            if (payload.size < 2) {
                clearApiKey()
                return ""
            }
            val ivLength = payload[0].toInt() and 0xFF
            if (ivLength <= 0 || payload.size <= 1 + ivLength) {
                clearApiKey()
                return ""
            }

            val iv = payload.copyOfRange(1, 1 + ivLength)
            val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)

            val secretKey = getExistingSecretKey() ?: run {
                clearApiKey()
                return ""
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            clearApiKey()
            ""
        } catch (_: IllegalArgumentException) {
            clearApiKey()
            ""
        } catch (_: IllegalStateException) {
            ""
        }
    }

    fun clearApiKey() {
        prefs.edit().remove(PREF_ENCRYPTED_API_KEY).commit()
    }

    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "lpms_gemini_api_key_master_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
        const val PREF_ENCRYPTED_API_KEY = "enc_api_key"
    }
}
