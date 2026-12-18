package com.homie.app.feature.coliving.di

import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.di.DataSourceMode
import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.data.fake.FakeAgreementRepository
import com.homie.app.feature.coliving.data.fake.FakeChoreRepository
import com.homie.app.feature.coliving.data.fake.FakeExpenseRepository
import com.homie.app.feature.coliving.data.fake.FakeHouseholdRepository
import com.homie.app.feature.coliving.data.firestore.FirestoreAgreementRepository
import com.homie.app.feature.coliving.data.firestore.FirestoreChoreRepository
import com.homie.app.feature.coliving.data.firestore.FirestoreExpenseRepository
import com.homie.app.feature.coliving.data.firestore.FirestoreHouseholdRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Binds Co-living repositories once at startup: Firestore implementations when Firebase is configured
 * ([DataSourceMode.FIREBASE]), in-memory fakes otherwise. Fakes are injected via [Provider] so only
 * the selected implementation is constructed.
 */
@Module
@InstallIn(SingletonComponent::class)
object ColivingModule {

    private fun cloud(mode: DataSourceMode, db: FirebaseFirestore?): FirebaseFirestore? =
        if (mode == DataSourceMode.FIREBASE) db else null

    @Provides
    @Singleton
    fun provideHouseholdRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeHouseholdRepository>
    ): HouseholdRepository = cloud(mode, db)?.let(::FirestoreHouseholdRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideAgreementRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAgreementRepository>
    ): AgreementRepository = cloud(mode, db)?.let(::FirestoreAgreementRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideExpenseRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeExpenseRepository>
    ): ExpenseRepository = cloud(mode, db)?.let(::FirestoreExpenseRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideChoreRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeChoreRepository>
    ): ChoreRepository = cloud(mode, db)?.let(::FirestoreChoreRepository) ?: fake.get()
}
