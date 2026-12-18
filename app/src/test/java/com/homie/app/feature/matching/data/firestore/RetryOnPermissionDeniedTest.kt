package com.homie.app.feature.matching.data.firestore

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RetryOnPermissionDeniedTest {

    // FirebaseFirestoreException.Code needs Android classes, so the denied check is injected here.
    private class Denied : Exception()
    private class Other : Exception()
    private val isDenied: (Throwable) -> Boolean = { it is Denied }


    private fun failingThenOk(failures: Int, code: Exception): Pair<Flow<String>, () -> Int> {
        var calls = 0
        val source = flow {
            calls++
            if (calls <= failures) throw code
            emit("votes")
        }
        return source to { calls }
    }

    @Test
    fun permissionDeniedBeforeParentExists_isRetriedUntilItSucceeds() = runTest {
        val (source, calls) = failingThenOk(failures = 2, code = Denied())
        assertEquals(listOf("votes"), source.retryOnPermissionDenied(5, 10, isDenied).toList())
        assertEquals(3, calls())
    }

    @Test
    fun permissionDeniedForever_givesUpAfterMaxRetries() = runTest {
        val (source, calls) = failingThenOk(failures = 100, code = Denied())
        assertThrows(Exception::class.java) {
            kotlinx.coroutines.runBlocking { source.retryOnPermissionDenied(2, 1, isDenied).toList() }
        }
        assertEquals(3, calls())
    }

    @Test
    fun otherErrors_areNotRetried() = runTest {
        val (source, calls) = failingThenOk(failures = 1, code = Other())
        assertThrows(Exception::class.java) {
            kotlinx.coroutines.runBlocking { source.retryOnPermissionDenied(5, 1, isDenied).toList() }
        }
        assertEquals(1, calls())
    }
}
