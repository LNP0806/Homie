package com.homie.app.core.model

/**
 * Firestore document: lifestyle_profiles/{uid}
 * Each lifestyle criterion is normalized to [0.0, 1.0] with a user-defined weight [0.0, 1.0].
 */
data class LifestyleProfile(
    val uid: String = "",
    // Normalized lifestyle traits [0.0 .. 1.0]
    val sleepSchedule: Double = 0.5,      // 0 = early bird, 1 = night owl
    val cleanliness: Double = 0.5,        // 0 = relaxed, 1 = very tidy
    val smokingTolerance: Double = 0.0,   // 0 = no smoking, 1 = smoker / ok
    val petTolerance: Double = 0.5,       // 0 = no pets, 1 = loves pets
    val cookingFrequency: Double = 0.5,   // 0 = rarely cooks, 1 = cooks daily
    val guestFrequency: Double = 0.3,     // 0 = rarely has guests, 1 = frequent guests
    val noiseTolerance: Double = 0.3,     // 0 = quiet, 1 = lively

    // User-defined importance weights [0.0 .. 1.0]
    val weightSleep: Double = 0.5,
    val weightCleanliness: Double = 0.8,
    val weightSmoking: Double = 0.8,
    val weightPets: Double = 0.5,
    val weightCooking: Double = 0.4,
    val weightGuests: Double = 0.6,
    val weightNoise: Double = 0.6,

    // Hard constraints
    val preferredGender: String = "any",  // "any" | "male" | "female"
    val minBudgetVnd: Long = 1_500_000L,
    val maxBudgetVnd: Long = 4_000_000L,
    val preferredDistricts: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)
