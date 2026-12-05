package com.arise.app.domain.blocker

import com.arise.app.domain.blocker.AppUsageEvent.EventType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageStatsEventProcessorTest {

    @Test
    fun `first normal poll queries bounded window and updates foreground`() {
        val processor = UsageStatsEventProcessor(reconcileLookbackMs = 120_000L)
        val (begin, end) = processor.computeQueryWindow(
            nowWallMs = 100_000L,
            isReconcile = false,
            pollIntervalMs = 3_000L
        )
        assertEquals(92_000L, begin)
        assertEquals(100_000L, end)

        val outcome = processor.processEvents(
            listOf(
                AppUsageEvent("com.instagram.android", EventType.FOREGROUND, 95_000L)
            )
        )
        assertEquals("com.instagram.android", outcome.foregroundPackage)
        assertTrue(outcome.didChange)
    }

    @Test
    fun `subsequent polls query only from last handled event and skip duplicates`() {
        val processor = UsageStatsEventProcessor()
        processor.processEvents(
            listOf(
                AppUsageEvent("com.google.android.youtube", EventType.FOREGROUND, 50_000L, "Main")
            )
        )

        val (begin, end) = processor.computeQueryWindow(
            nowWallMs = 53_000L,
            isReconcile = false,
            pollIntervalMs = 3_000L
        )
        assertEquals(50_000L, begin)
        assertEquals(53_000L, end)

        // Same timestamp + same key should be skipped; no change reported.
        val duplicateOutcome = processor.processEvents(
            listOf(
                AppUsageEvent("com.google.android.youtube", EventType.FOREGROUND, 50_000L, "Main")
            )
        )
        assertEquals("com.google.android.youtube", duplicateOutcome.foregroundPackage)
        assertFalse(duplicateOutcome.didChange)
    }

    @Test
    fun `background event clears matching foreground app`() {
        val processor = UsageStatsEventProcessor()
        processor.processEvents(
            listOf(
                AppUsageEvent("com.instagram.android", EventType.FOREGROUND, 10_000L),
                AppUsageEvent("com.instagram.android", EventType.BACKGROUND, 12_000L)
            )
        )
        assertNull(processor.currentForeground())
    }

    @Test
    fun `reconcile uses lookback window when stale and accepts fallback if unknown`() {
        val processor = UsageStatsEventProcessor(reconcileLookbackMs = 60_000L)
        processor.processEvents(
            listOf(AppUsageEvent("com.instagram.android", EventType.FOREGROUND, 10_000L))
        )
        processor.processEvents(
            listOf(AppUsageEvent("com.instagram.android", EventType.BACKGROUND, 15_000L))
        )

        val (begin, end) = processor.computeQueryWindow(
            nowWallMs = 200_000L,
            isReconcile = true,
            pollIntervalMs = 3_000L
        )
        assertEquals(140_000L, begin)
        assertEquals(200_000L, end)

        assertTrue(processor.applyReconcileFallbackIfUnknown("com.google.android.youtube"))
        assertEquals("com.google.android.youtube", processor.currentForeground())
        assertFalse(processor.applyReconcileFallbackIfUnknown("com.other.app"))
    }
}
