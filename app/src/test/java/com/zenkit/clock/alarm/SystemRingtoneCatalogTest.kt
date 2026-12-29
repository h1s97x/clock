package com.zenkit.clock.alarm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SystemRingtoneCatalogTest {
    @Test
    fun `merge trims entries and drops blank uris or titles`() {
        val merged = SystemRingtoneCatalog.merge(
            listOf(
                SystemRingtone("  content://media/internal/audio/media/1  ", "  晨光  "),
                SystemRingtone("   ", "空白地址"),
                SystemRingtone("content://media/internal/audio/media/2", "   "),
            ),
        )

        assertEquals(listOf(SystemRingtone("content://media/internal/audio/media/1", "晨光")), merged)
    }

    @Test
    fun `merge de-duplicates by uri keeping the first title`() {
        val merged = SystemRingtoneCatalog.merge(
            listOf(
                SystemRingtone("content://media/internal/audio/media/1", "闹钟"),
                SystemRingtone("content://media/internal/audio/media/1", "闹钟二"),
                SystemRingtone("content://media/internal/audio/media/2", "来电"),
            ),
        )

        assertEquals(2, merged.size)
        assertEquals("闹钟", merged.first { it.uri.endsWith("/1") }.title)
    }

    @Test
    fun `merge sorts titles for Chinese collation with uri tie break`() {
        val merged = SystemRingtoneCatalog.merge(
            listOf(
                SystemRingtone("content://a/2", "Zeta"),
                SystemRingtone("content://a/1", "Zeta"),
                SystemRingtone("content://a/3", "Alpha"),
            ),
        )

        assertEquals(
            listOf(
                SystemRingtone("content://a/3", "Alpha"),
                SystemRingtone("content://a/1", "Zeta"),
                SystemRingtone("content://a/2", "Zeta"),
            ),
            merged,
        )
        assertTrue(SystemRingtoneCatalog.TYPES.isNotEmpty())
    }
}
