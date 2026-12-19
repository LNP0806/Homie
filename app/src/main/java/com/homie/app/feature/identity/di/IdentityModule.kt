package com.homie.app.feature.identity.di

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.di.DataSourceMode
import dagger.hilt.android.qualifiers.ApplicationContext
import com.homie.app.feature.identity.data.IdentityAuthRepository
import com.homie.app.feature.identity.data.IdentityProfileRepository
import com.homie.app.feature.identity.data.KycVerificationRepository
import com.homie.app.feature.identity.data.LifestyleProfileRepository
import com.homie.app.feature.identity.data.NotificationRepository
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityAuthRepository
import com.homie.app.feature.identity.data.fake.FakeIdentityProfileRepository
import com.homie.app.feature.identity.data.fake.FakeKycVerificationRepository
import com.homie.app.feature.identity.data.fake.FakeLifestyleProfileRepository
import com.homie.app.feature.identity.data.fake.FakeNotificationRepository
import com.homie.app.feature.identity.data.fake.FakePrivacyRepository
import com.homie.app.feature.identity.data.firestore.FirestoreIdentityAuthRepository
import com.homie.app.feature.identity.data.firestore.FirestoreIdentityProfileRepository
import com.homie.app.feature.identity.data.firestore.FirestoreKycVerificationRepository
import com.homie.app.feature.identity.data.firestore.FirestoreLifestyleProfileRepository
import com.homie.app.feature.identity.data.firestore.FirestoreNotificationRepository
import com.homie.app.feature.identity.data.firestore.FirestorePrivacyRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object IdentityModule {

    private fun cloud(mode: DataSourceMode, db: FirebaseFirestore?): FirebaseFirestore? =
        if (mode == DataSourceMode.FIREBASE) db else null

    @Provides
    @Singleton
    fun provideIdentityProfileRepository(
        @ApplicationContext context: Context,
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeIdentityProfileRepository>
    ): IdentityProfileRepository =
        cloud(mode, db)?.let { FirestoreIdentityProfileRepository(context, it) } ?: fake.get()

    @Provides
    @Singleton
    fun provideLifestyleProfileRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeLifestyleProfileRepository>
    ): LifestyleProfileRepository =
        cloud(mode, db)?.let(::FirestoreLifestyleProfileRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideIdentityAuthRepository(
        mode: DataSourceMode,
        auth: FirebaseAuth?,
        db: FirebaseFirestore?,
        fake: Provider<FakeIdentityAuthRepository>
    ): IdentityAuthRepository =
        if (mode == DataSourceMode.FIREBASE && auth != null && db != null) {
            FirestoreIdentityAuthRepository(auth, db)
        } else {
            fake.get()
        }

    @Provides
    @Singleton
    fun provideKycVerificationRepository(
        @ApplicationContext context: Context,
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeKycVerificationRepository>
    ): KycVerificationRepository =
        cloud(mode, db)?.let { FirestoreKycVerificationRepository(context, it) } ?: fake.get()

    @Provides
    @Singleton
    fun provideNotificationRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeNotificationRepository>
    ): NotificationRepository =
        cloud(mode, db)?.let(::FirestoreNotificationRepository) ?: fake.get()

    @Provides
    @Singleton
    fun providePrivacyRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakePrivacyRepository>
    ): PrivacyRepository =
        cloud(mode, db)?.let(::FirestorePrivacyRepository) ?: fake.get()
}
