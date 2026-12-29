package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals

class StoredIdsTest {
    @Test
    fun `empty and non negative lists continue after the maximum id`() {
        assertEquals(1L, StoredIds.nextAvailable(emptyList()))
        assertEquals(1L, StoredIds.nextAvailable(listOf(-3L, 0L)))
        assertEquals(6L, StoredIds.nextAvailable(listOf(4L, 1L, 5L, 2L)))
    }

    @Test
    fun `max long id wraps to the smallest unused positive id instead of overflowing`() {
        assertEquals(1L, StoredIds.nextAvailable(listOf(Long.MAX_VALUE)))
        assertEquals(3L, StoredIds.nextAvailable(listOf(1L, 2L, Long.MAX_VALUE)))
        assertEquals(2L, StoredIds.nextAvailable(listOf(1L, Long.MAX_VALUE, -5L)))
    }
}
