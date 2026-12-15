package com.alots.liveops.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.crypto.Cipher
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class BiometricException(val code: Int, message: String) : Exception(message) {
    val userCancelled
        get() = code == BiometricPrompt.ERROR_USER_CANCELED ||
            code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
            code == BiometricPrompt.ERROR_CANCELED
}

object Biometrics {

    /** null si se puede usar huella fuerte; si no, el motivo para mostrar al usuario. */
    fun unavailableReason(context: Context): String? =
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> null
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                "No fingerprint is enrolled on this phone. Add one in Settings › Security, then come back."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                "This phone has no strong biometric sensor, so the studio can't be protected with a fingerprint."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                "The fingerprint sensor is unavailable right now. Try again in a moment."
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
                "A security update is required before biometrics can be used."
            else -> "Strong biometrics are not available on this phone."
        }

    /**
     * Muestra el diálogo de huella ligado al [cipher]. Devuelve el Cipher autorizado por el Keystore:
     * sin una huella válida la clave no se puede usar, ni siquiera con root.
     */
    suspend fun authenticate(activity: FragmentActivity, title: String, subtitle: String, cipher: Cipher): Cipher =
        suspendCancellableCoroutine { cont ->
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        val c = result.cryptoObject?.cipher
                        if (cont.isActive) {
                            if (c != null) cont.resume(c)
                            else cont.resumeWithException(BiometricException(-1, "Biometric result had no cipher."))
                        }
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (cont.isActive) cont.resumeWithException(BiometricException(errorCode, errString.toString()))
                    }
                    // onAuthenticationFailed: huella no reconocida; el diálogo deja reintentar solo.
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build()
            prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            cont.invokeOnCancellation { prompt.cancelAuthentication() }
        }
}
