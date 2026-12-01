package com.example

import com.example.data.collector.FormatUtils
import org.junit.Assert.assertEquals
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
}
