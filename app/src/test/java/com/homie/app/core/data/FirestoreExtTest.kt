package com.homie.app.core.data

import com.homie.app.core.domain.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FirestoreExtTest {

    @Test
    fun firestoreCall_returnsSuccessWithValue() = runBlocking {
        val result = firestoreCall { 42 }

        assertEquals(AppResult.Success(42), result)
    }

    @Test
    fun firestoreCall_mapsExceptionToErrorWithMessage() = runBlocking {
        val boom = IllegalStateException("write failed")

        val result = firestoreCall<Unit> { throw boom }

        assertTrue(result is AppResult.Error)
        result as AppResult.Error
        assertEquals("write failed", result.message)
        assertEquals(boom, result.cause)
    }

    @Test
    fun firestoreCall_rethrowsCancellation() = runBlocking {
        try {
            firestoreCall<Unit> { throw CancellationException("cancelled") }
            fail("CancellationException should propagate")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }
}
