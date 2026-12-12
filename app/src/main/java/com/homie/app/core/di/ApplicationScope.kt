package com.homie.app.core.di

import javax.inject.Qualifier

/** Qualifier for the app-wide CoroutineScope (lives as long as the process). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
