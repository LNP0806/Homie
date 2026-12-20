package com.homie.app.feature.matching.di

import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.BuildConfig
import com.homie.app.core.di.DataSourceMode
import com.homie.app.feature.matching.autopilot.AutopilotPlanner
import com.homie.app.feature.matching.autopilot.FirebaseAutopilotPlanner
import com.homie.app.feature.matching.autopilot.GeminiRestAutopilotPlanner
import com.homie.app.feature.matching.autopilot.UnavailableAutopilotPlanner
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
import com.homie.app.feature.matching.data.firestore.FirebaseAiAssistantRepository
import com.homie.app.feature.matching.data.firestore.FirestoreAppointmentRepository
import com.homie.app.feature.matching.data.firestore.FirestoreChatRepository
import com.homie.app.feature.matching.data.firestore.FirestoreMatchRepository
import com.homie.app.feature.matching.data.firestore.FirestoreReviewRepository
import com.homie.app.feature.matching.data.firestore.FirestoreSquadRepository
import com.homie.app.feature.matching.data.firestore.GeminiRestTextGenerator
import com.homie.app.feature.matching.data.firestore.GeminiTextGenerator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * Binds the Matching repositories once at startup: Firestore implementations when Firebase is configured
 * ([DataSourceMode.FIREBASE]), the in-memory fakes otherwise. The fakes are taken through [Provider] so only
 * the selected implementation is ever constructed.
 */
@Module
@InstallIn(SingletonComponent::class)
object MatchingModule {

    /** The Firestore instance when this build uses cloud data, null when it uses the fakes. */
    private fun cloud(mode: DataSourceMode, db: FirebaseFirestore?): FirebaseFirestore? =
        if (mode == DataSourceMode.FIREBASE) db else null

    @Provides
    @Singleton
    fun provideMatchRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeMatchRepository>
    ): MatchRepository = cloud(mode, db)?.let(::FirestoreMatchRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideChatRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeChatRepository>
    ): ChatRepository = cloud(mode, db)?.let(::FirestoreChatRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideAppointmentRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAppointmentRepository>
    ): AppointmentRepository = cloud(mode, db)?.let(::FirestoreAppointmentRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideSquadRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeSquadRepository>
    ): SquadRepository = cloud(mode, db)?.let(::FirestoreSquadRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideReviewRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeReviewRepository>
    ): ReviewRepository = cloud(mode, db)?.let(::FirestoreReviewRepository) ?: fake.get()

    @Provides
    @Singleton
    fun provideAiAssistantRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeAiAssistantRepository>
    ): AiAssistantRepository =
        cloud(mode, db)?.let { db ->
            // shortcut: a local GEMINI_API_KEY (AI Studio) is embedded in the APK, so it is for debug/demo builds; builds without it use Firebase AI Logic.
            val generator = BuildConfig.GEMINI_API_KEY.takeIf { it.isNotBlank() }?.let(::GeminiRestTextGenerator) ?: GeminiTextGenerator()
            FirebaseAiAssistantRepository(db, generator)
        } ?: fake.get()

    /** Autopilot planner: Gemini REST when a local AI Studio key is set, else Firebase AI Logic in cloud mode, else none. */
    @Provides
    @Singleton
    fun provideAutopilotPlanner(mode: DataSourceMode, db: FirebaseFirestore?): AutopilotPlanner = when {
        BuildConfig.GEMINI_API_KEY.isNotBlank() -> GeminiRestAutopilotPlanner(BuildConfig.GEMINI_API_KEY)
        cloud(mode, db) != null -> FirebaseAutopilotPlanner()
        else -> UnavailableAutopilotPlanner()
    }
}
