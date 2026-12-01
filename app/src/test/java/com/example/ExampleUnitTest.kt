package com.example

import com.example.data.collector.FormatUtils
import com.example.data.model.BackgroundProcessState
import com.example.data.model.BackgroundScanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun formatUtils_formatsBytesAndFrequencyCorrectly() {
        assertEquals("0 B", FormatUtils.formatBytes(0L))
        assertTrue(FormatUtils.formatBytes(1024L * 1024L).contains("MB"))
        assertTrue(FormatUtils.formatFreqKhz(2_400_000L).contains("GHz"))
        assertEquals("800 MHz", FormatUtils.formatFreqKhz(800_000L))
    }

    @Test
    fun backgroundState_andScanResultCounts_areAccurate() {
        assertTrue(BackgroundProcessState.FOREGROUND_SERVICE.isActiveBackground)
        assertTrue(BackgroundProcessState.RUNNING_PROCESS.isActiveBackground)
        assertTrue(BackgroundProcessState.RECENTLY_ACTIVE.isActiveBackground)
        assertFalse(BackgroundProcessState.NOT_STOPPED.isActiveBackground)
        assertFalse(BackgroundProcessState.FORCE_STOPPED.isActiveBackground)

        val scan = BackgroundScanResult(
            hasUsageAccess = true,
            canSeeExternalProcesses = false,
            processes = emptyList(),
            activeUserCount = 3,
            activeSystemCount = 4,
            forceStoppedCount = 9,
            scannedAtMs = 1L
        )
        assertEquals(7, scan.activeAllCount)
    }
}
