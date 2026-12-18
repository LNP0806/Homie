package com.homie.app.core.di

import com.google.firebase.auth.FirebaseAuth
import com.homie.app.BuildConfig
import com.homie.app.core.data.session.DemoSessionRepository
import com.homie.app.core.data.session.FirebaseSessionRepository
import com.homie.app.core.data.session.SessionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SessionModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideSessionRepository(
        auth: FirebaseAuth?,
        @ApplicationScope scope: CoroutineScope
    ): SessionRepository =
        if (auth != null) {
            FirebaseSessionRepository(auth, scope)
        } else {
            // shortcut: debug-only mock login; remove when Identity sign-in lands
            DemoSessionRepository(mockLogin = BuildConfig.DEBUG)
        }
}
