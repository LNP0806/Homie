package com.homie.app.core.di

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.storage.FirebaseStorage
import com.homie.app.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Where module repositories read data from; decided once at startup by [isFirebaseConfigured]. */
enum class DataSourceMode { FIREBASE, FAKE }

/** True when `google-services.json` is present and FirebaseApp was auto-initialized. */
fun isFirebaseConfigured(context: Context): Boolean =
    FirebaseApp.getApps(context).isNotEmpty()

/** Debug emulator mode makes sure a (demo) FirebaseApp exists before anything asks whether Firebase is configured. */
private fun firebaseReady(context: Context): Boolean {
    if (BuildConfig.USE_FIREBASE_EMULATOR) FirebaseEmulator.ensureApp(context)
    return isFirebaseConfigured(context)
}

/**
 * Shared Hilt dependency module.
 * Firebase providers return null safely when google-services.json has not been configured yet,
 * allowing UI development and local previews/tests before Firebase project setup.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDataSourceMode(@ApplicationContext context: Context): DataSourceMode =
        resolveDataSourceMode(firebaseReady(context), BuildConfig.USE_FIREBASE_EMULATOR)

    @Provides
    @Singleton
    fun provideFirebaseAuth(@ApplicationContext context: Context): FirebaseAuth? =
        if (firebaseReady(context)) {
            FirebaseAuth.getInstance().also {
                if (BuildConfig.USE_FIREBASE_EMULATOR) {
                    it.useEmulator(FirebaseEmulator.HOST, FirebaseEmulator.AUTH_PORT)
                    signInEmulatorUser(it, BuildConfig.EMULATOR_LOGIN)
                }
            }
        } else {
            null
        }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore? =
        if (firebaseReady(context)) {
            FirebaseFirestore.getInstance().also {
                if (BuildConfig.USE_FIREBASE_EMULATOR) {
                    // Singleton: runs once, before the first read or write (useEmulator must precede any use).
                    it.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                        .build()
                    it.useEmulator(FirebaseEmulator.HOST, FirebaseEmulator.FIRESTORE_PORT)
                }
            }
        } else {
            null
        }

    @Provides
    @Singleton
    fun provideFirebaseStorage(@ApplicationContext context: Context): FirebaseStorage? =
        if (firebaseReady(context)) {
            try {
                FirebaseStorage.getInstance().also {
                    if (BuildConfig.USE_FIREBASE_EMULATOR) it.useEmulator(FirebaseEmulator.HOST, FirebaseEmulator.STORAGE_PORT)
                }
            } catch (e: IllegalStateException) {
                null // no Storage bucket configured: image upload reports an error, everything else works
            }
        } else {
            null
        }
}
