package com.example.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "UserApiKeyStore"
private const val PREFS_NAME = "snapledger_ai_prefs"
private const val KEY_CIPHERTEXT = "gemini_api_key_ct"
private const val KEY_IV = "gemini_api_key_iv"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val KEY_ALIAS = "snapledger_user_gemini_key_v1"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_LENGTH_BITS = 128

/**
 * Stores an optional user-supplied Gemini API key encrypted with the Android Keystore.
 * The key stays strictly on-device in private app preferences excluded from cloud backups
 * and is never synced to Firestore or logged.
 */
class UserApiKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedKey: String? = null

    @Volatile
    private var cacheLoaded: Boolean = false

    fun hasApiKey(): Boolean = !getApiKey().isNullOrBlank()

    fun getApiKey(): String? {
        if (cacheLoaded) return cachedKey
        synchronized(this) {
            if (cacheLoaded) return cachedKey
            val decrypted = decryptFromPrefs()
            cachedKey = decrypted
            cacheLoaded = true
            return decrypted
        }
    }

    fun getMaskedPreview(): String? {
        val key = getApiKey() ?: return null
        return if (key.length <= 8) {
            "••••••••"
        } else {
            "${key.take(4)}••••••••${key.takeLast(4)}"
        }
    }

    fun saveApiKey(rawKey: String): Boolean {
        val sanitized = rawKey.trim()
        if (sanitized.isEmpty()) {
            clearApiKey()
            return true
        }
        return synchronized(this) {
            try {
                val secretKey = getOrCreateSecretKey()
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val ciphertext = cipher.doFinal(sanitized.toByteArray(Charsets.UTF_8))
                val iv = cipher.iv
                prefs.edit()
                    .putString(KEY_CIPHERTEXT, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                    .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .commit()
                cachedKey = sanitized
                cacheLoaded = true
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to encrypt and save user API key", e)
                false
            }
        }
    }

    fun clearApiKey() {
        synchronized(this) {
            prefs.edit()
                .remove(KEY_CIPHERTEXT)
                .remove(KEY_IV)
                .commit()
            cachedKey = null
            cacheLoaded = true
        }
    }

    private fun decryptFromPrefs(): String? {
        val ctB64 = prefs.getString(KEY_CIPHERTEXT, null) ?: return null
        val ivB64 = prefs.getString(KEY_IV, null) ?: return null
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val secretKey = keyStore.getKey(KEY_ALIAS, null) as? SecretKey ?: return null
            val ciphertext = Base64.decode(ctB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Log.w(TAG, "Stored user API key could not be decrypted; clearing invalid entry", e)
            prefs.edit().remove(KEY_CIPHERTEXT).remove(KEY_IV).apply()
            null
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
