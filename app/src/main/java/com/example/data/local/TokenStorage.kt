package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.tokenDataStore by preferencesDataStore(name = "vistax_secure_tokens")

/**
 * Documented secure Android token storage strategy:
 * - Generates/retrieves a non-exportable AES-256-GCM key in AndroidKeyStore.
 * - Encrypts bearer access tokens with a random 12-byte IV before persisting in DataStore.
 * - Falls back to in-memory storage only when AndroidKeyStore is unavailable (e.g. JVM Robolectric tests).
 */
interface SecureTokenStore {
    suspend fun saveToken(token: String)
    suspend fun readToken(): String?
    suspend fun clearToken()
}

class KeystoreTokenStore(private val context: Context) : SecureTokenStore {
    private val keyAlias = "vistax_token_aes_gcm"
    private val tokenKey = stringPreferencesKey("encrypted_bearer_token")
    private var memoryFallback: String? = null

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(keyAlias, null) as? SecretKey) ?: run {
            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            kg.init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            kg.generateKey()
        }
    }.getOrNull()

    override suspend fun saveToken(token: String) {
        val secretKey = getOrCreateKey()
        if (secretKey == null) {
            memoryFallback = token
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val ciphertext = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        context.tokenDataStore.edit { prefs -> prefs[tokenKey] = encoded }
    }

    override suspend fun readToken(): String? {
        val secretKey = getOrCreateKey() ?: return memoryFallback
        val stored = context.tokenDataStore.data.first()[tokenKey] ?: return null
        val parts = stored.split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    override suspend fun clearToken() {
        memoryFallback = null
        runCatching {
            context.tokenDataStore.edit { prefs -> prefs.remove(tokenKey) }
        }
    }
}
