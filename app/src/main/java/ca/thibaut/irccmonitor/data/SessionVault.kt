package ca.thibaut.irccmonitor.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * App-private encrypted storage for the IRCC session cookie snapshot.
 * The `Cookie` header is encrypted with an AES-256-GCM key held in the
 * Android Keystore; the WebView User-Agent string is stored separately as it
 * is not a secret. There is no plaintext fallback, and failures are silent
 * (never logged).
 */
class SessionVault(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val userAgent: String?
        get() {
            val value = prefs.getString(KEY_USER_AGENT, null)?.trim()
            return if (value.isNullOrEmpty() || hasControlCharacter(value)) null else value
        }

    fun saveUserAgent(userAgent: String): Boolean {
        val trimmed = userAgent.trim()
        if (trimmed.isEmpty() || hasControlCharacter(trimmed)) return false
        return prefs.edit().putString(KEY_USER_AGENT, trimmed).commit()
    }

    fun saveCookieHeader(header: String): Boolean {
        if (hasControlCharacter(header)) return false
        val trimmed = header.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(KEY_COOKIE_BLOB).commit()
            return false
        }
        val encrypted = encrypt(trimmed) ?: return false
        return prefs.edit().putString(KEY_COOKIE_BLOB, encrypted).commit()
    }

    fun loadCookieHeader(): String? {
        val blob = prefs.getString(KEY_COOKIE_BLOB, null) ?: return null
        val decrypted = decrypt(blob)
        if (decrypted.isNullOrEmpty() || hasControlCharacter(decrypted)) {
            prefs.edit().remove(KEY_COOKIE_BLOB).commit()
            return null
        }
        val trimmed = decrypted.trim()
        if (trimmed.isEmpty()) {
            prefs.edit().remove(KEY_COOKIE_BLOB).commit()
            return null
        }
        return trimmed
    }

    fun clear() {
        prefs.edit().remove(KEY_COOKIE_BLOB).remove(KEY_USER_AGENT).commit()
    }

    private fun encrypt(plaintext: String): String? = try {
        synchronized(KEY_LOCK) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            if (iv.size != IV_LENGTH_BYTES) {
                null
            } else {
                val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
                val payload = ByteArray(iv.size + ciphertext.size)
                System.arraycopy(iv, 0, payload, 0, iv.size)
                System.arraycopy(ciphertext, 0, payload, iv.size, ciphertext.size)
                Base64.encodeToString(payload, Base64.NO_WRAP)
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun decrypt(encoded: String): String? = try {
        synchronized(KEY_LOCK) {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            if (payload.size <= IV_LENGTH_BYTES) {
                null
            } else {
                val iv = payload.copyOfRange(0, IV_LENGTH_BYTES)
                val ciphertext = payload.copyOfRange(IV_LENGTH_BYTES, payload.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun hasControlCharacter(value: String): Boolean =
        value.any { it == '\r' || it == '\n' || it == '\u0000' }

    companion object {
        const val PREFS_NAME = "ircc_session"
        const val KEY_COOKIE_BLOB = "cookie_blob"
        const val KEY_USER_AGENT = "user_agent"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ircc_session_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val KEY_SIZE_BITS = 256

        private val KEY_LOCK = Any()
    }
}
