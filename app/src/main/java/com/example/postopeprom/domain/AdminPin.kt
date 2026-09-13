package com.example.postopeprom.domain

import java.security.MessageDigest

/** 기기 로컬 관리자 PIN. 평문이 아니라 SHA-256 해시만 저장합니다. */
object AdminPin {
    const val DEFAULT_PIN = "1234"
    private const val SALT = "postopeprom.admin.pin.v1"

    fun hash(pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest((SALT + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { b -> "%02x".format(b) }
    }

    fun matches(pin: String, storedHash: String?): Boolean {
        val expected = storedHash?.takeIf { it.isNotBlank() } ?: hash(DEFAULT_PIN)
        val actual = hash(pin)
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            actual.toByteArray(Charsets.UTF_8)
        )
    }
}
