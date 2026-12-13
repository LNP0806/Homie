package com.homie.app.feature.coliving.di

import com.homie.app.feature.coliving.data.AgreementRepository
import com.homie.app.feature.coliving.data.ChoreRepository
import com.homie.app.feature.coliving.data.ExpenseRepository
import com.homie.app.feature.coliving.data.HouseholdRepository
import com.homie.app.feature.coliving.data.fake.FakeAgreementRepository
import com.homie.app.feature.coliving.data.fake.FakeChoreRepository
import com.homie.app.feature.coliving.data.fake.FakeExpenseRepository
import com.homie.app.feature.coliving.data.fake.FakeHouseholdRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// shortcut: fake-only binding, switch on DataSourceMode when Firestore repos land (PR 3)
@Module
@InstallIn(SingletonComponent::class)
abstract class ColivingModule {

    @Binds
    abstract fun bindHouseholdRepository(impl: FakeHouseholdRepository): HouseholdRepository

    @Binds
    abstract fun bindAgreementRepository(impl: FakeAgreementRepository): AgreementRepository

    @Binds
    abstract fun bindExpenseRepository(impl: FakeExpenseRepository): ExpenseRepository

    @Binds
    abstract fun bindChoreRepository(impl: FakeChoreRepository): ChoreRepository
}
