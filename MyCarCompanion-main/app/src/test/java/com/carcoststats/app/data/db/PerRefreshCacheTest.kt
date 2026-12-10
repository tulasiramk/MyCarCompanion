package com.carcoststats.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Test

class PerRefreshCacheTest {
    @Test
    fun repeatedReadsOfOneVehicleLoadOnce() {
        val cache = PerRefreshCache { id: Long -> listOf(id) }
        repeat(3) { assertEquals(listOf(2L), cache(2L)) }
        assertEquals(1, cache.loads)
    }

    @Test
    fun seededVehicleIsNeverLoaded() {
        val cache = PerRefreshCache { id: Long -> listOf(id) }.seed(1L, listOf(99L))
        assertEquals(listOf(99L), cache(1L))
        assertEquals(0, cache.loads)
    }

    @Test
    fun eachVehicleLoadsOnceIndependently() {
        val cache = PerRefreshCache { id: Long -> "v$id" }.seed(1L, "active")
        listOf(1L, 2L, 3L, 2L, 3L, 1L).forEach { cache(it) }
        assertEquals(2, cache.loads)
        assertEquals("v3", cache(3L))
    }

    @Test
    fun valuesDoNotLeakBetweenInstances() {
        val a = PerRefreshCache { id: Long -> "a$id" }
        val b = PerRefreshCache { id: Long -> "b$id" }
        assertEquals("a1", a(1L))
        assertEquals("b1", b(1L))
    }
}
