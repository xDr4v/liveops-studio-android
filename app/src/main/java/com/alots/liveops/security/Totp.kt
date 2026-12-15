package com.alots.liveops.security

import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** TOTP RFC 6238 (SHA-1, 6 dígitos, 30 s): compatible con Google Authenticator, Aegis, 1Password y el panel. */
object Totp {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun clean(secret: String) = secret.uppercase().filter { it in ALPHABET }

    fun isValidSecret(secret: String) = clean(secret).length >= 16

    fun newSecret(): String {
        val bytes = ByteArray(20).also { SecureRandom().nextBytes(it) }
        return encode(bytes)
    }

    fun otpauthUri(secret: String): String {
        val label = URLEncoder.encode("A Little Off the Shelf:Live-Ops", "UTF-8").replace("+", "%20")
        val issuer = URLEncoder.encode("A Little Off the Shelf", "UTF-8").replace("+", "%20")
        return "otpauth://totp/$label?secret=${clean(secret)}&issuer=$issuer&algorithm=SHA1&digits=6&period=30"
    }

    fun step(nowMs: Long = System.currentTimeMillis()) = nowMs / 30_000L

    fun codeAt(secret: String, step: Long): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(decode(secret), "HmacSHA1"))
        val h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array())
        val o = h[h.size - 1].toInt() and 0x0f
        val bin = ((h[o].toInt() and 0x7f) shl 24) or ((h[o + 1].toInt() and 0xff) shl 16) or
            ((h[o + 2].toInt() and 0xff) shl 8) or (h[o + 3].toInt() and 0xff)
        return (bin % 1_000_000).toString().padStart(6, '0')
    }

    /**
     * Devuelve el paso aceptado (±1 de desfase de reloj) o null. Rechaza pasos <= [lastUsedStep] para que el
     * mismo código no sirva dos veces.
     */
    fun verify(secret: String, code: String, lastUsedStep: Long, nowMs: Long = System.currentTimeMillis()): Long? {
        val c = code.filter { it.isDigit() }
        if (c.length != 6) return null
        val s = step(nowMs)
        for (candidate in longArrayOf(s - 1, s, s + 1)) {
            if (candidate <= lastUsedStep) continue
            if (MessageDigest.isEqual(codeAt(secret, candidate).toByteArray(), c.toByteArray())) return candidate
        }
        return null
    }

    private fun encode(data: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                sb.append(ALPHABET[(buffer shr (bits - 5)) and 31])
                bits -= 5
            }
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.toString()
    }

    private fun decode(secret: String): ByteArray {
        val s = clean(secret)
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in s) {
            buffer = (buffer shl 5) or ALPHABET.indexOf(ch)
            bits += 5
            if (bits >= 8) {
                out.write((buffer shr (bits - 8)) and 0xff)
                bits -= 8
            }
        }
        return out.toByteArray()
    }
}
