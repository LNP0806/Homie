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

/**
 * Shared Hilt dependency module.
 * Firebase providers return null safely when google-services.json has not been configured yet,
 * allowing UI development and local previews/tests before Firebase project setup.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private fun isFirebaseInitialized(context: Context): Boolean =
        FirebaseApp.getApps(context).isNotEmpty()

    @Provides
    @Singleton
    fun provideFirebaseAuth(@ApplicationContext context: Context): FirebaseAuth? =
        if (isFirebaseInitialized(context)) FirebaseAuth.getInstance() else null

    @Provides
    @Singleton
    fun provideFirebaseFirestore(@ApplicationContext context: Context): FirebaseFirestore? =
        if (isFirebaseInitialized(context)) FirebaseFirestore.getInstance() else null

    @Provides
    @Singleton
    fun provideFirebaseStorage(@ApplicationContext context: Context): FirebaseStorage? =
        if (isFirebaseInitialized(context)) FirebaseStorage.getInstance() else null
}
