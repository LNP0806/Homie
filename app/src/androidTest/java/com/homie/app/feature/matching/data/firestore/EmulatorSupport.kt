package com.homie.app.feature.matching.data.firestore

import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.util.UUID

/** Host of the development machine as seen from the Android emulator. */
private const val EMULATOR_HOST = "10.0.2.2"
private const val FIRESTORE_PORT = 8080
private const val AUTH_PORT = 9099

/**
 * A signed-in user with their own FirebaseApp, so two users can act against the same emulator at once.
 * Only the Auth and Firestore emulators of project `demo-homie` are ever used.
 */
class TestUser(val uid: String, val db: FirebaseFirestore)

object Emulator {

    /** Creates a user on the Auth emulator, signs in, and writes their `users` and `lifestyle_profiles` documents. */
    suspend fun signUp(name: String, gender: String = "female", visible: Boolean = true): TestUser {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val options = FirebaseOptions.Builder()
            .setProjectId("demo-homie")
            .setApplicationId("1:1:android:demo")
            .setApiKey("demo-api-key")
            .build()
        val app = FirebaseApp.initializeApp(context, options, "t-${UUID.randomUUID()}")
        val auth = FirebaseAuth.getInstance(app).apply { useEmulator(EMULATOR_HOST, AUTH_PORT) }
        val db = FirebaseFirestore.getInstance(app).apply {
            firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
            useEmulator(EMULATOR_HOST, FIRESTORE_PORT)
        }
        val uid = auth.createUserWithEmailAndPassword("$name-${UUID.randomUUID()}@test.dev", "secret123")
            .await().user!!.uid
        db.collection("users").document(uid).set(
            mapOf("uid" to uid, "displayName" to name, "gender" to gender, "birthYear" to 2003, "isProfileVisible" to visible)
        ).await()
        db.collection("lifestyle_profiles").document(uid).set(mapOf("uid" to uid)).await()
        return TestUser(uid, db)
    }
}

fun <T> AppResult<T>.data(): T = when (this) {
    is AppResult.Success -> data
    is AppResult.Error -> error("Expected success but got error: $message ($cause)")
    AppResult.Loading -> error("Unexpected loading")
}

fun AppResult<*>.errorMessage(): String = (this as? AppResult.Error)?.message ?: error("Expected an error but got $this")

/** Waits for the realtime flow to emit a value that satisfies [predicate]. */
suspend fun <T> Flow<T>.await(timeoutMs: Long = 15_000, predicate: (T) -> Boolean): T =
    withTimeout(timeoutMs) { first(predicate) }

suspend fun until(timeoutMs: Long = 15_000, check: suspend () -> Boolean) {
    withTimeout(timeoutMs) { while (!check()) delay(100) }
}
