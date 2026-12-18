package com.homie.app.feature.matching.di

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.homie.app.core.di.DataSourceMode
import com.homie.app.feature.identity.data.PrivacyRepository
import com.homie.app.feature.matching.call.CallAlerter
import com.homie.app.feature.matching.call.CallForeground
import com.homie.app.feature.matching.call.CallPeerDirectory
import com.homie.app.feature.matching.call.CallRepository
import com.homie.app.feature.matching.call.CallSafetyWatcher
import com.homie.app.feature.matching.call.ChatCallPeerDirectory
import com.homie.app.feature.matching.call.FakeCallRepository
import com.homie.app.feature.matching.call.FirestoreCallRepository
import com.homie.app.feature.matching.call.IncomingCallNotifier
import com.homie.app.feature.matching.call.RepositoryCallSafetyWatcher
import com.homie.app.feature.matching.call.ServiceCallForeground
import com.homie.app.feature.matching.call.StreamWebRtcEngineFactory
import com.homie.app.feature.matching.call.WebRtcEngineFactory
import com.homie.app.feature.matching.data.ChatRepository
import com.homie.app.feature.matching.data.MatchRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/** Bindings of 1-1 calls: Firestore signalling when Firebase is configured, "needs server" fake otherwise. */
@Module
@InstallIn(SingletonComponent::class)
object CallModule {

    @Provides
    @Singleton
    fun provideCallRepository(
        mode: DataSourceMode,
        db: FirebaseFirestore?,
        fake: Provider<FakeCallRepository>
    ): CallRepository =
        if (mode == DataSourceMode.FIREBASE && db != null) FirestoreCallRepository(db) else fake.get()

    @Provides
    @Singleton
    fun provideWebRtcEngineFactory(@ApplicationContext context: Context): WebRtcEngineFactory =
        StreamWebRtcEngineFactory(context)

    @Provides
    @Singleton
    fun provideCallPeerDirectory(chat: ChatRepository): CallPeerDirectory = ChatCallPeerDirectory(chat)

    @Provides
    @Singleton
    fun provideCallSafetyWatcher(privacy: PrivacyRepository, matches: MatchRepository): CallSafetyWatcher =
        RepositoryCallSafetyWatcher(privacy, matches)

    @Provides
    @Singleton
    fun provideCallForeground(@ApplicationContext context: Context): CallForeground = ServiceCallForeground(context)

    @Provides
    @Singleton
    fun provideCallAlerter(@ApplicationContext context: Context): CallAlerter = IncomingCallNotifier(context)
}
