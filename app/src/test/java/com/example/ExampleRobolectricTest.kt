package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.collector.FormatUtils
import com.example.data.collector.LiveTelemetryCollector
import com.example.data.collector.StorageAnalyzer
import com.example.data.collector.SystemHardwareCollector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Device Info", appName)
    }

    @Test
    fun `hardware and live collectors return valid telemetry`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val systemCollector = SystemHardwareCollector(context)
        val liveCollector = LiveTelemetryCollector(context)
        val storageAnalyzer = StorageAnalyzer(context)

        val identity = systemCollector.collectDeviceIdentity()
        assertTrue(identity.displayResolution.contains("×"))

        val os = systemCollector.collectSystemOsInfo()
        assertTrue(os.apiLevel >= 24)

        val cpu = systemCollector.collectCpuInfo()
        assertTrue(cpu.coreCount >= 1)

        val ram = liveCollector.collectRamInfo()
        assertTrue(ram.totalBytes > 0L)

        val (internalVol, _) = storageAnalyzer.collectVolumeStats()
        assertTrue(internalVol.totalBytes > 0L)
    }

    @Test
    fun `format utils formats bytes and frequency cleanly`() {
        assertEquals("0 B", FormatUtils.formatBytes(0L))
        assertTrue(FormatUtils.formatBytes(1024L * 1024L).contains("MB"))
        assertTrue(FormatUtils.formatFreqKhz(2_400_000L).contains("GHz"))
        assertEquals("800 MHz", FormatUtils.formatFreqKhz(800_000L))
    }
}
