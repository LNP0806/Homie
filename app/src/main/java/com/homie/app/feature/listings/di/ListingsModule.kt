package com.homie.app.feature.listings.di

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.homie.app.core.di.DataSourceMode
import dagger.hilt.android.qualifiers.ApplicationContext
import com.homie.app.feature.listings.data.ListingRepository
import com.homie.app.feature.listings.data.ListingUserDirectoryRepository
import com.homie.app.feature.listings.data.ReportHistoryRepository
import com.homie.app.feature.listings.data.SavedListingRepository
import com.homie.app.feature.listings.data.SearchFilterRepository
import com.homie.app.feature.listings.data.fake.FakeListingRepository
import com.homie.app.feature.listings.data.fake.FakeListingUserDirectoryRepository
import com.homie.app.feature.listings.data.fake.FakeReportHistoryRepository
import com.homie.app.feature.listings.data.fake.FakeSavedListingRepository
import com.homie.app.feature.listings.data.fake.FakeSearchFilterRepository
import com.homie.app.feature.listings.data.firestore.FirestoreListingRepository
import com.homie.app.feature.listings.data.firestore.FirestoreListingUserDirectoryRepository
import com.homie.app.feature.listings.data.firestore.FirestoreReportHistoryRepository
import com.homie.app.feature.listings.data.firestore.FirestoreSavedListingRepository
import com.homie.app.feature.listings.data.firestore.FirestoreSearchFilterRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ListingsModule {

    @Provides
    @Singleton
    fun provideListingRepository(
        @ApplicationContext context: Context,
        mode: DataSourceMode,
        firestore: FirebaseFirestore?,
        storage: FirebaseStorage?,
        fake: FakeListingRepository
    ): ListingRepository =
        if (mode == DataSourceMode.FIREBASE && firestore != null) {
            FirestoreListingRepository(firestore, storage, context)
        } else {
            fake
        }

    @Provides
    @Singleton
    fun provideSavedListingRepository(
        mode: DataSourceMode,
        firestore: FirebaseFirestore?,
        fake: FakeSavedListingRepository
    ): SavedListingRepository =
        if (mode == DataSourceMode.FIREBASE && firestore != null) {
            FirestoreSavedListingRepository(firestore)
        } else {
            fake
        }

    @Provides
    @Singleton
    fun provideSearchFilterRepository(
        mode: DataSourceMode,
        firestore: FirebaseFirestore?,
        fake: FakeSearchFilterRepository
    ): SearchFilterRepository =
        if (mode == DataSourceMode.FIREBASE && firestore != null) {
            FirestoreSearchFilterRepository(firestore)
        } else {
            fake
        }

    @Provides
    @Singleton
    fun provideReportHistoryRepository(
        @ApplicationContext context: Context,
        mode: DataSourceMode,
        firestore: FirebaseFirestore?,
        storage: FirebaseStorage?,
        fake: FakeReportHistoryRepository
    ): ReportHistoryRepository =
        if (mode == DataSourceMode.FIREBASE && firestore != null) {
            FirestoreReportHistoryRepository(firestore, storage, context)
        } else {
            fake
        }

    @Provides
    @Singleton
    fun provideListingUserDirectoryRepository(
        mode: DataSourceMode,
        firestore: FirebaseFirestore?,
        fake: FakeListingUserDirectoryRepository
    ): ListingUserDirectoryRepository =
        if (mode == DataSourceMode.FIREBASE && firestore != null) {
            FirestoreListingUserDirectoryRepository(firestore)
        } else {
            fake
        }
}
