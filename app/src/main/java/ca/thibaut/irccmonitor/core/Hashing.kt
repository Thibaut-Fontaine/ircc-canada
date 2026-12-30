package ca.thibaut.irccmonitor.core

import java.security.MessageDigest

/** Deterministic SHA-256 helper used for normalized status change detection. */
object Hashing {

    private const val HEX_DIGITS = "0123456789abcdef"

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        val result = CharArray(digest.size * 2)
        for (index in digest.indices) {
            val byte = digest[index].toInt() and 0xFF
            result[index * 2] = HEX_DIGITS[byte ushr 4]
            result[index * 2 + 1] = HEX_DIGITS[byte and 0x0F]
        }
        return String(result)
    }
}
