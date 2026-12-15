package com.alots.liveops.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda el token de sesión del panel cifrado con AES-256-GCM. La clave vive en el Android Keystore
 * (hardware/TEE), nunca sale del teléfono y SOLO se puede usar tras una autenticación biométrica fuerte
 * en cada uso. Si se agrega o borra una huella en el teléfono, la clave se invalida y hay que volver a
 * entrar con clave + 2FA.
 */
class SessionVault(context: Context) {

    private val prefs = context.getSharedPreferences("liveops_vault", Context.MODE_PRIVATE)

    var serverUrl: String?
        get() = prefs.getString(KEY_SERVER, null)
        set(value) = prefs.edit().putString(KEY_SERVER, value).apply()

    /** Hay una sesión cifrada guardada y no ha expirado (el token del servidor dura 7 días). */
    fun hasStoredSession(): Boolean {
        val exp = prefs.getLong(KEY_EXP, 0L)
        if (prefs.getString(KEY_CIPHERTEXT, null) == null || prefs.getString(KEY_IV, null) == null) return false
        if (exp in 1 until System.currentTimeMillis()) {
            clearSession()
            return false
        }
        return true
    }

    /** Cipher listo para cifrar con una clave nueva. Se pasa a BiometricPrompt como CryptoObject. */
    fun newEncryptCipher(): Cipher {
        deleteKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, createKey())
        return cipher
    }

    /**
     * Cipher para descifrar la sesión guardada, o null si la clave quedó invalidada (cambió la
     * biometría del teléfono) o no hay sesión: en ese caso se borra todo y se pide login completo.
     */
    fun decryptCipherOrNull(): Cipher? {
        val iv = prefs.getString(KEY_IV, null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        val key = loadKey() ?: run { clearSession(); return null }
        return try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            clearSession()
            null
        }
    }

    /** Llamar con el Cipher ya autorizado por BiometricPrompt. */
    fun storeToken(authorizedCipher: Cipher, token: String) {
        val ct = authorizedCipher.doFinal(token.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_CIPHERTEXT, Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(authorizedCipher.iv, Base64.NO_WRAP))
            .putLong(KEY_EXP, tokenExpiry(token))
            .apply()
    }

    fun readToken(authorizedCipher: Cipher): String {
        val ct = prefs.getString(KEY_CIPHERTEXT, null) ?: error("No stored session")
        return String(authorizedCipher.doFinal(Base64.decode(ct, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    fun clearSession() {
        prefs.edit().remove(KEY_CIPHERTEXT).remove(KEY_IV).remove(KEY_EXP).apply()
        deleteKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun loadKey(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey

    private fun deleteKey() {
        runCatching { keyStore().deleteEntry(KEY_ALIAS) }
    }

    private fun createKey(): SecretKey {
        val builder = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // 0 = autenticación en cada uso; solo biometría fuerte (no PIN/patrón).
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(builder.build())
        return gen.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "liveops_session_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SERVER = "server_url"
        private const val KEY_CIPHERTEXT = "session_ct"
        private const val KEY_IV = "session_iv"
        private const val KEY_EXP = "session_exp"

        /** El token del servidor es "<expMillis>.<hmac>". */
        fun tokenExpiry(token: String): Long = token.substringBefore('.').toLongOrNull() ?: 0L
    }
}
