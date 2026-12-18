package com.homie.app.core.di

import org.junit.Assert.assertEquals
import org.junit.Test

class DataSourceModeTest {
    @Test
    fun noFirebaseAndNoEmulator_usesFakes() =
        assertEquals(DataSourceMode.FAKE, resolveDataSourceMode(firebaseConfigured = false, emulatorEnabled = false))

    @Test
    fun configuredFirebase_usesFirebase() =
        assertEquals(DataSourceMode.FIREBASE, resolveDataSourceMode(firebaseConfigured = true, emulatorEnabled = false))

    @Test
    fun emulatorMode_usesFirebase() =
        assertEquals(DataSourceMode.FIREBASE, resolveDataSourceMode(firebaseConfigured = false, emulatorEnabled = true))
}
