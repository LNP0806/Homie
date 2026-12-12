package com.homie.app.core.di

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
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
        if (isFirebaseConfigured(context)) DataSourceMode.FIREBASE else DataSourceMode.FAKE

    @Provides
    @Singleton
    fun provideFirebaseAuth(@ApplicationContext context: Context): FirebaseAuth? =
        if (isFirebaseConfigured(context)) FirebaseAuth.getInstance() else null

    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore? =
        if (isFirebaseConfigured(context)) FirebaseFirestore.getInstance() else null

    @Provides
    @Singleton
    fun provideFirebaseStorage(@ApplicationContext context: Context): FirebaseStorage? =
        if (isFirebaseConfigured(context)) FirebaseStorage.getInstance() else null
}
