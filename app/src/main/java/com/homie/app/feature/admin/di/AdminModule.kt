package com.homie.app.feature.admin.di

import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.di.DataSourceMode
import com.homie.app.feature.admin.data.AdminAnalyticsRepository
import com.homie.app.feature.admin.data.AdminManagementRepository
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.fake.FakeAdminAnalyticsRepository
import com.homie.app.feature.admin.data.fake.FakeAdminManagementRepository
import com.homie.app.feature.admin.data.fake.FakeAdminModerationRepository
import com.homie.app.feature.admin.data.firestore.FirestoreAdminAnalyticsRepository
import com.homie.app.feature.admin.data.firestore.FirestoreAdminManagementRepository
import com.homie.app.feature.admin.data.firestore.FirestoreAdminModerationRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Binds Admin repositories once at startup: Firestore implementations when Firebase is configured
 * ([DataSourceMode.FIREBASE]), in-memory fakes otherwise.
 */
@Module
@InstallIn(SingletonComponent::class)
object AdminModule {

    private fun cloud(mode: DataSourceMode, db: FirebaseFirestore?): FirebaseFirestore? =
        if (mode == DataSourceMode.FIREBASE) db else null

    @Provides
    @Singleton
    fun provideAdminAnalyticsRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAdminAnalyticsRepository>
    ): AdminAnalyticsRepository = cloud(mode, db)?.let(::FirestoreAdminAnalyticsRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideAdminModerationRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAdminModerationRepository>
    ): AdminModerationRepository = cloud(mode, db)?.let(::FirestoreAdminModerationRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideAdminManagementRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAdminManagementRepository>
    ): AdminManagementRepository = cloud(mode, db)?.let(::FirestoreAdminManagementRepository) ?: fake.get()
}
