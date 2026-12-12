package com.homie.app.feature.matching.di

import com.homie.app.feature.matching.data.AiAssistantRepository
import com.homie.app.feature.matching.data.AppointmentRepository
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchRepository
import com.homie.app.feature.matching.data.ReviewRepository
import com.homie.app.feature.matching.data.SquadRepository
import com.homie.app.feature.matching.data.fake.FakeAiAssistantRepository
import com.homie.app.feature.matching.data.fake.FakeAppointmentRepository
import com.homie.app.feature.matching.data.fake.FakeChatRepository
import com.homie.app.feature.matching.data.fake.FakeMatchRepository
import com.homie.app.feature.matching.data.fake.FakeReviewRepository
import com.homie.app.feature.matching.data.fake.FakeSquadRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// shortcut: fake-only binding, switch on DataSourceMode when Firestore repos land (weeks 9–11)
@Module
@InstallIn(SingletonComponent::class)
abstract class MatchingModule {

    @Binds
    abstract fun bindMatchRepository(impl: FakeMatchRepository): MatchRepository

    @Binds
    abstract fun bindChatRepository(impl: FakeChatRepository): ChatRepository

    @Binds
    abstract fun bindAppointmentRepository(impl: FakeAppointmentRepository): AppointmentRepository

    @Binds
    abstract fun bindSquadRepository(impl: FakeSquadRepository): SquadRepository

    @Binds
    abstract fun bindReviewRepository(impl: FakeReviewRepository): ReviewRepository

    @Binds
    abstract fun bindAiAssistantRepository(impl: FakeAiAssistantRepository): AiAssistantRepository
}
