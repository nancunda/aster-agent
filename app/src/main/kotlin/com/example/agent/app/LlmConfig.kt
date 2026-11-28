package com.example.agent.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * A user-supplied OpenAI-compatible endpoint configuration.
 *
 * Instances are always normalized by [LlmConfigValidator] before they reach a gateway, so the
 * stored base URL has no trailing slash and every field is trimmed.
 */
data class LlmConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
)

/**
 * Persistence boundary for the user's bring-your-own-model configuration.
 *
 * [load] returns `null` when nothing has been saved or when the stored value cannot be decrypted;
 * callers must treat that as "not configured" instead of crashing.
 */
interface LlmConfigStore {
    fun load(): LlmConfig?

    fun save(config: LlmConfig)

    fun clear()
}

/**
 * Stores the whole [LlmConfig] as one AES/GCM blob protected by an AndroidKeyStore key.
 *
 * SharedPreferences only ever contains Base64(IV + ciphertext). The key alias is private to this
 * app, and the raw API key never touches disk in plaintext.
 */
class EncryptedLlmConfigStore(
    context: Context,
) : LlmConfigStore {
    private val preferences =
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): LlmConfig? =
        runCatching {
            val encoded = preferences.getString(ENTRY_KEY, null) ?: return null
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            if (payload.size <= GCM_IV_BYTES) return null

            val iv = payload.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_BYTES, payload.size)
            val cipher =
                Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                }
            val json = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
            LlmConfig(
                baseUrl = json.getString(JSON_BASE_URL),
                model = json.getString(JSON_MODEL),
                apiKey = json.getString(JSON_API_KEY),
            )
        }.getOrNull()

    override fun save(config: LlmConfig) {
        val cipher =
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            }
        val ciphertext =
            cipher.doFinal(
                JSONObject()
                    .put(JSON_BASE_URL, config.baseUrl)
                    .put(JSON_MODEL, config.model)
                    .put(JSON_API_KEY, config.apiKey)
                    .toString()
                    .toByteArray(Charsets.UTF_8),
            )
        val encoded = Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP)
        check(preferences.edit().putString(ENTRY_KEY, encoded).commit()) {
            "Could not persist the model configuration"
        }
    }

    override fun clear() {
        check(preferences.edit().remove(ENTRY_KEY).commit()) {
            "Could not clear the model configuration"
        }
    }

    private fun getOrCreateKey(): SecretKey =
        synchronized(keyLock) {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            existing?.secretKey ?: generateKey()
        }

    private fun generateKey(): SecretKey {
        val specBuilder =
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
        specBuilder.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        specBuilder.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        specBuilder.setKeySize(AES_KEY_BITS)
        val generator =
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(specBuilder.build())
        return generator.generateKey()
    }

    companion object {
        const val PREFERENCES_NAME: String = "agent_model_config"

        const val ENTRY_KEY: String = "llm_config_v1"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "agent_model_config_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_BITS = 256
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val JSON_BASE_URL = "baseUrl"
        private const val JSON_MODEL = "model"
        private const val JSON_API_KEY = "apiKey"

        private val keyLock = Any()
    }
}

/**
 * Normalizes and validates user input before it is persisted or handed to a gateway.
 *
 * The public APK must never send a key over cleartext, so only `https://` endpoints are accepted
 * and loopback hosts are rejected. Returns `null` for any invalid input.
 */
object LlmConfigValidator {
    fun normalize(
        baseUrl: String,
        model: String,
        apiKey: String,
    ): LlmConfig? {
        val normalizedBaseUrl = baseUrl.trim().trimEnd('/')
        val normalizedModel = model.trim()
        val normalizedApiKey = apiKey.trim()

        if (!normalizedBaseUrl.startsWith("https://", ignoreCase = true)) return null
        val host =
            runCatching { URI(normalizedBaseUrl).host }
                .getOrNull()
                ?.lowercase()
                ?: return null
        if (!isRemoteHost(host)) return null
        if (normalizedModel.isEmpty() || normalizedApiKey.isEmpty()) return null

        return LlmConfig(
            baseUrl = normalizedBaseUrl,
            model = normalizedModel,
            apiKey = normalizedApiKey,
        )
    }

    private fun isRemoteHost(host: String): Boolean {
        val bareHost = host.removePrefix("[").removeSuffix("]")
        return bareHost.isNotBlank() &&
            bareHost != "localhost" &&
            !bareHost.endsWith(".localhost") &&
            bareHost != "127.0.0.1" &&
            bareHost != "0.0.0.0" &&
            bareHost != "::1"
    }
}
