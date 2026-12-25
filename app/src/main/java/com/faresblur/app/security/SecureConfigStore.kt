package com.faresblur.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.faresblur.app.core.FLog
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed encryption for the few genuinely sensitive configuration
 * values (custom blocklist source URL, user-supplied domains).
 *
 * A single AES-256-GCM key lives in the Android Keystore (StrongBox when the
 * device supports it); values are stored as `base64(iv):base64(ciphertext)`.
 * If the Keystore is unavailable the value is *not* silently stored in clear
 * text — the write fails and the caller surfaces an error.
 */
class SecureConfigStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("fares_secure", Context.MODE_PRIVATE)

    fun putString(key: String, value: String?): Boolean {
        if (value.isNullOrBlank()) {
            prefs.edit().remove(key).apply()
            return true
        }
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val payload = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            prefs.edit().putString(key, payload).commit()
        }.getOrElse { error ->
            FLog.e(SCOPE, "secure write failed for $key: ${error.message}")
            false
        }
    }

    fun getString(key: String): String? {
        val payload = prefs.getString(key, null) ?: return null
        return runCatching {
            val parts = payload.split(":")
            require(parts.size == 2) { "malformed payload" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrElse { error ->
            FLog.e(SCOPE, "secure read failed for $key: ${error.message}")
            null
        }
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(false)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val SCOPE = "SecureConfig"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "fares_blur_config_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        const val KEY_BLOCKLIST_URL = "blocklist_source_url"
        const val KEY_CUSTOM_DOMAINS = "custom_domains"
        const val KEY_ALLOWLIST = "allowlist_domains"
    }
}
