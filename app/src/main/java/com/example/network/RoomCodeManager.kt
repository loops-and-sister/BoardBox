package com.example.network

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

sealed class RoomCodeValidation {
    data class Valid(val normalized: String) : RoomCodeValidation()
    data class Invalid(val reasonFa: String) : RoomCodeValidation()
}

object RoomCodeManager {
    private const val RANDOM_PREFIX = "BBX-"
    private const val DIGITS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private val secureRandom = SecureRandom()

    fun generateRandomCode(): String {
        val sb = StringBuilder(RANDOM_PREFIX)
        repeat(6) {
            sb.append(DIGITS[secureRandom.nextInt(DIGITS.length)])
        }
        return sb.toString()
    }

    fun normalize(raw: String): String =
        raw.trim().replace(" ", "").uppercase()

    fun validateCustomCode(raw: String, activeLanCodes: Set<String> = emptySet()): RoomCodeValidation {
        val cleaned = normalize(raw)
        if (cleaned.length < 4 || cleaned.length > 14) {
            return RoomCodeValidation.Invalid("کد دلخواه باید بین ۴ تا ۱۴ کاراکتر انگلیسی یا عدد باشد.")
        }
        if (!cleaned.matches(Regex("^[A-Z0-9-]+$"))) {
            return RoomCodeValidation.Invalid("فقط حروف انگلیسی (A-Z)، اعداد (0-9) و خط تیره (-) مجاز هستند.")
        }
        if (cleaned.startsWith("-") || cleaned.endsWith("-")) {
            return RoomCodeValidation.Invalid("کد نباید با خط تیره شروع یا تمام شود.")
        }
        if (activeLanCodes.any { normalize(it) == cleaned }) {
            return RoomCodeValidation.Invalid("این کد هم‌اکنون در شبکه محلی توسط اتاق دیگری استفاده می‌شود.")
        }
        return RoomCodeValidation.Valid(cleaned)
    }
}

/**
 * Independent security layer using Android Keystore (with JVM-safe fallback for unit tests).
 * Room Code is purely for discovery; Room PIN + HMAC-signed Session Token protect room access.
 */
object RoomSecurityManager {
    private const val KEY_ALIAS = "boardbox_local_lan_hmac_key"

    private val fallbackKey: SecretKey by lazy {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        SecretKeySpec(bytes, "HmacSHA256")
    }

    private fun getOrCreateKey(): SecretKey {
        return runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            ).build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrElse { fallbackKey }
    }

    fun generateId(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun signPayload(roomId: String, sessionId: String, turnId: Long, stateVersion: Long): String {
        return runCatching {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(getOrCreateKey())
            val raw = "$roomId|$sessionId|$turnId|$stateVersion".toByteArray(Charsets.UTF_8)
            mac.doFinal(raw).joinToString("") { "%02x".format(it) }
        }.getOrElse { "" }
    }
}
