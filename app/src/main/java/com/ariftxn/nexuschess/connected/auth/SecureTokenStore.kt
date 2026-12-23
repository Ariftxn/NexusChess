package com.ariftxn.nexuschess.connected.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Penyimpanan sesi OAuth terenkripsi menggunakan Android Keystore (AES-256-GCM).
 * Tidak membutuhkan dependency pihak ketiga tambahan.
 */
class SecureTokenStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "nexuschess_oauth_aes256_v1"
        private const val PREF_NAME = "nexuschess_secure_session"
        private const val KEY_CIPHERTEXT = "session_ct"
        private const val KEY_IV = "session_iv"
        private const val KEY_PENDING_CT = "pending_ct"
        private const val KEY_PENDING_IV = "pending_iv"
        private const val GCM_TAG_BITS = 128
    }

    @Synchronized
    fun saveSession(session: OAuthSession) {
        val json = JSONObject().apply {
            put("accessToken", session.accessToken)
            put("refreshToken", session.refreshToken ?: "")
            put("expiresAtEpochMs", session.expiresAtEpochMs)
            put("username", session.username)
            put("scope", session.scope)
        }
        writeEncrypted(KEY_CIPHERTEXT, KEY_IV, json.toString())
    }

    @Synchronized
    fun loadSession(): OAuthSession? {
        val raw = readDecrypted(KEY_CIPHERTEXT, KEY_IV) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val access = obj.optString("accessToken", "")
            val user = obj.optString("username", "")
            if (access.isBlank() || user.isBlank()) return@runCatching null
            OAuthSession(
                accessToken = access,
                refreshToken = obj.optString("refreshToken", "").ifBlank { null },
                expiresAtEpochMs = obj.optLong("expiresAtEpochMs", 0L),
                username = user,
                scope = obj.optString("scope", "")
            )
        }.getOrNull()
    }

    @Synchronized
    fun savePendingRequest(request: PendingOAuthRequest) {
        val json = JSONObject().apply {
            put("state", request.state)
            put("codeVerifier", request.codeVerifier)
            put("authorizationUrl", request.authorizationUrl)
            put("createdAtEpochMs", request.createdAtEpochMs)
        }
        writeEncrypted(KEY_PENDING_CT, KEY_PENDING_IV, json.toString())
    }

    @Synchronized
    fun consumePendingRequest(): PendingOAuthRequest? {
        val raw = readDecrypted(KEY_PENDING_CT, KEY_PENDING_IV)
        prefs.edit().remove(KEY_PENDING_CT).remove(KEY_PENDING_IV).apply()
        if (raw == null) return null
        return runCatching {
            val obj = JSONObject(raw)
            PendingOAuthRequest(
                state = obj.getString("state"),
                codeVerifier = obj.getString("codeVerifier"),
                authorizationUrl = obj.getString("authorizationUrl"),
                createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L)
            )
        }.getOrNull()
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun writeEncrypted(ctKey: String, ivKey: String, plaintext: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        prefs.edit()
            .putString(ctKey, Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString(ivKey, Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
    }

    private fun readDecrypted(ctKey: String, ivKey: String): String? {
        val ctB64 = prefs.getString(ctKey, null) ?: return null
        val ivB64 = prefs.getString(ivKey, null) ?: return null
        return runCatching {
            val ct = Base64.decode(ctB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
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
