package com.alots.liveops.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Bóveda de la app standalone. Guarda cifrado con AES-256-GCM:
 *   - SUPABASE_URL y SUPABASE_KEY (las mismas del .env del panel)
 *   - el secreto TOTP del 2FA
 * La clave vive en el Android Keystore (TEE/StrongBox), nunca sale del teléfono y solo se puede usar tras una
 * huella válida en cada uso. Si se agrega o borra una huella, la clave se invalida y hay que reconfigurar.
 *
 * Fuera del cifrado solo quedan contadores (intentos fallidos de 2FA, bloqueo, último código usado).
 */
class SessionVault(context: Context) {

    private val prefs = context.getSharedPreferences("liveops_vault_v2", Context.MODE_PRIVATE)

    fun isConfigured(): Boolean = prefs.getString(KEY_CT, null) != null && prefs.getString(KEY_IV, null) != null

    fun newEncryptCipher(): Cipher {
        deleteKey()
        return Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, createKey()) }
    }

    /** null si la clave quedó invalidada (cambió la biometría) o no hay bóveda: en ese caso se borra todo. */
    fun decryptCipherOrNull(): Cipher? {
        val iv = prefs.getString(KEY_IV, null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        val key = loadKey() ?: run { wipe(); return null }
        return try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }
        } catch (e: KeyPermanentlyInvalidatedException) {
            wipe()
            null
        }
    }

    fun store(authorizedCipher: Cipher, secrets: JSONObject) {
        val ct = authorizedCipher.doFinal(secrets.toString().toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString(KEY_CT, Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString(KEY_IV, Base64.encodeToString(authorizedCipher.iv, Base64.NO_WRAP))
            .putInt(KEY_FAILS, 0).putInt(KEY_TOTAL_FAILS, 0).putLong(KEY_LOCK_UNTIL, 0).putLong(KEY_LAST_STEP, -1)
            .apply()
    }

    fun read(authorizedCipher: Cipher): JSONObject {
        val ct = prefs.getString(KEY_CT, null) ?: error("Vault is empty")
        return JSONObject(String(authorizedCipher.doFinal(Base64.decode(ct, Base64.NO_WRAP)), Charsets.UTF_8))
    }

    // ---- Contadores del 2FA ----

    val lastUsedStep get() = prefs.getLong(KEY_LAST_STEP, -1)

    fun lockedForMs(): Long = (prefs.getLong(KEY_LOCK_UNTIL, 0) - System.currentTimeMillis()).coerceAtLeast(0)

    fun recordSuccess(step: Long) {
        prefs.edit().putLong(KEY_LAST_STEP, step).putInt(KEY_FAILS, 0).putInt(KEY_TOTAL_FAILS, 0).putLong(KEY_LOCK_UNTIL, 0).apply()
    }

    /** Devuelve true si se superó el máximo total y la bóveda se borró. */
    fun recordFailure(): Boolean {
        val fails = prefs.getInt(KEY_FAILS, 0) + 1
        val total = prefs.getInt(KEY_TOTAL_FAILS, 0) + 1
        if (total >= MAX_TOTAL_FAILS) {
            wipe()
            return true
        }
        val e = prefs.edit().putInt(KEY_TOTAL_FAILS, total)
        if (fails >= FAILS_PER_LOCK) e.putInt(KEY_FAILS, 0).putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + LOCK_MS)
        else e.putInt(KEY_FAILS, fails)
        e.apply()
        return false
    }

    val totalFailures get() = prefs.getInt(KEY_TOTAL_FAILS, 0)

    fun wipe() {
        prefs.edit().clear().apply()
        deleteKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    private fun loadKey(): SecretKey? = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
    private fun deleteKey() { runCatching { keyStore().deleteEntry(KEY_ALIAS) } }

    private fun createKey(): SecretKey {
        val builder = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(builder.build())
            generateKey()
        }
    }

    companion object {
        const val FAILS_PER_LOCK = 5
        const val MAX_TOTAL_FAILS = 15
        const val LOCK_MS = 15 * 60 * 1000L
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "liveops_vault_key_v2"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_CT = "vault_ct"
        private const val KEY_IV = "vault_iv"
        private const val KEY_FAILS = "totp_fails"
        private const val KEY_TOTAL_FAILS = "totp_total_fails"
        private const val KEY_LOCK_UNTIL = "totp_lock_until"
        private const val KEY_LAST_STEP = "totp_last_step"
    }
}
