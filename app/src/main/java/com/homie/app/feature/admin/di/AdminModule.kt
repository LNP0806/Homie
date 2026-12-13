package com.homie.app.feature.admin.di

import com.homie.app.feature.admin.data.AdminAnalyticsRepository
import com.homie.app.feature.admin.data.AdminManagementRepository
import com.homie.app.feature.admin.data.AdminModerationRepository
import com.homie.app.feature.admin.data.fake.FakeAdminAnalyticsRepository
import com.homie.app.feature.admin.data.fake.FakeAdminManagementRepository
import com.homie.app.feature.admin.data.fake.FakeAdminModerationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// shortcut: fake-only binding, switch on DataSourceMode when Firestore repos land (PR 3)
@Module
@InstallIn(SingletonComponent::class)
abstract class AdminModule {

    @Binds
    abstract fun bindAdminAnalyticsRepository(impl: FakeAdminAnalyticsRepository): AdminAnalyticsRepository

    @Binds
    abstract fun bindAdminModerationRepository(impl: FakeAdminModerationRepository): AdminModerationRepository

    @Binds
    abstract fun bindAdminManagementRepository(impl: FakeAdminManagementRepository): AdminManagementRepository
}
