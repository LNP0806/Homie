package com.homie.app.core.di

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth

/**
 * Debug-only "run against the local Firebase emulators" mode (`USE_FIREBASE_EMULATOR=true` in local.properties).
 * The flag is a BuildConfig constant that is always false in release, so nothing here is reachable there.
 */
internal object FirebaseEmulator {
    /** The development machine as seen from the Android emulator. */
    const val HOST = "10.0.2.2"
    const val AUTH_PORT = 9099
    const val FIRESTORE_PORT = 8080
    const val STORAGE_PORT = 9199
    const val PROJECT_ID = "demo-homie"

    /** Initialises a demo FirebaseApp when the build has no google-services.json; idempotent. */
    @Synchronized
    fun ensureApp(context: Context) {
        if (FirebaseApp.getApps(context).isNotEmpty()) return
        val options = FirebaseOptions.Builder()
            .setProjectId(PROJECT_ID)
            .setApplicationId("1:1:android:demo")
            .setApiKey("demo-api-key")
            .setStorageBucket("$PROJECT_ID.appspot.com")
            .build()
        FirebaseApp.initializeApp(context, options)
    }
}

/** Signs in the seeded emulator user named by `EMULATOR_LOGIN` ("email:password") unless someone is already signed in. */
internal fun signInEmulatorUser(auth: FirebaseAuth, login: String) {
    val (email, password) = login.split(":", limit = 2).takeIf { it.size == 2 } ?: return
    if (auth.currentUser == null) auth.signInWithEmailAndPassword(email, password)
}

/** Cloud data when Firebase is configured or the debug emulator mode is on, in-memory fakes otherwise. */
internal fun resolveDataSourceMode(firebaseConfigured: Boolean, emulatorEnabled: Boolean): DataSourceMode =
    if (firebaseConfigured || emulatorEnabled) DataSourceMode.FIREBASE else DataSourceMode.FAKE
