package com.homie.app.core.model

/**
 * Firestore document: users/{uid}
 */
data class User(
    val uid: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val displayName: String = "",
    val gender: String = "", // "male" | "female" | "other"
    val birthYear: Int = 2003,
    val avatarUrl: String = "",
    val photoUrls: List<String> = emptyList(),
    val bio: String = "",
    val schoolOrCompany: String = "",
    val hobbies: List<String> = emptyList(),
    val role: String = UserRole.USER,
    val verificationStatus: String = VerificationStatus.UNVERIFIED,
    val badges: List<String> = emptyList(),
    val trustScore: Double = 5.0,
    val isProfileVisible: Boolean = true,
    val fcmToken: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object UserRole {
    const val USER = "user"
    const val ADMIN = "admin"
}

object VerificationStatus {
    const val UNVERIFIED = "unverified"
    const val PENDING = "pending"
    const val VERIFIED = "verified"
    const val REJECTED = "rejected"
}
