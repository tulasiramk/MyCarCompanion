package com.carcoststats.app.data.db

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GuardedLoadTest {
    @Test
    fun successReturnsValueAndRecordsNothing() {
        val failed = mutableSetOf<DataSection>()
        val result = guardedLoad(DataSection.TRIPS, failed, emptyList<Int>()) { listOf(1, 2) }
        assertEquals(listOf(1, 2), result)
        assertTrue(failed.isEmpty())
    }

    @Test
    fun failureReturnsDefaultAndRecordsSection() {
        val failed = mutableSetOf<DataSection>()
        val result = guardedLoad(DataSection.DOCUMENTS, failed, emptyList<Int>()) { error("boom") }
        assertTrue(result.isEmpty())
        assertEquals(setOf(DataSection.DOCUMENTS), failed)
    }

    @Test
    fun cancellationIsRethrownNotSwallowed() {
        val failed = mutableSetOf<DataSection>()
        try {
            guardedLoad(DataSection.TRIPS, failed, 0) { throw CancellationException("cancelled") }
            fail("CancellationException must propagate")
        } catch (_: CancellationException) {
            assertTrue(failed.isEmpty())
        }
    }

    @Test
    fun severalFailuresAreAllRecorded() {
        val failed = mutableSetOf<DataSection>()
        guardedLoad(DataSection.TRIPS, failed, 0) { error("a") }
        guardedLoad(DataSection.DEPRECIATION, failed, 0) { error("b") }
        assertEquals(setOf(DataSection.TRIPS, DataSection.DEPRECIATION), failed)
    }
}
