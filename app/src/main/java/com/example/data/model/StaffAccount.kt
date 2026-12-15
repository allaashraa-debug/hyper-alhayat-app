package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties
import java.security.MessageDigest
import java.security.SecureRandom

// Owner role verification is enforced server-side via Firebase Security Rules.

enum class AdminRole {
    NONE,
    OWNER_ADMIN,
    STAFF_CATALOG
}

@Keep
@IgnoreExtraProperties
data class StaffAccount(
    val email: String = "",
    val name: String = "",
    val role: String = "catalog_editor",
    val isActive: Boolean = true,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val staffUid: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

object StaffPasswordHasher {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(salt: String, password: String): String {
        val input = "$salt:$password".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(password: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPassword(salt, password)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.lowercase().toByteArray(Charsets.UTF_8)
        )
    }
}
