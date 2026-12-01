package com.example.data.collector

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.data.model.BatteryInfo
import com.example.data.model.CpuInfo
import com.example.data.model.NetworkInfo
import com.example.data.model.RamInfo
import com.example.data.model.ThermalSummary
import com.example.data.model.ThermalZoneInfo
import java.io.File
import kotlin.math.roundToInt

class LiveTelemetryCollector(private val context: Context) {

    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var lastSampleTimeMs: Long = System.currentTimeMillis()
    private var lastCpuTotal: Long = 0L
    private var lastCpuIdle: Long = 0L

    fun collectRamInfo(): RamInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceIn(0L, total)
        val used = (total - avail).coerceAtLeast(0L)
        val percent = (used.toFloat() / total.toFloat()) * 100f

        return RamInfo(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            usedPercent = percent,
            lowMemory = memInfo.lowMemory,
            thresholdBytes = memInfo.threshold
        )
    }

    fun collectBatteryInfo(): BatteryInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        val levelRaw = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scaleRaw = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPercent = if (levelRaw >= 0 && scaleRaw > 0) {
            ((levelRaw * 100f) / scaleRaw).toInt().coerceIn(0, 100)
        } else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 0
        }

        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val statusText = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Đang sạc"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Đang xả"
            BatteryManager.BATTERY_STATUS_FULL -> "Đã sạc đầy"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Không sạc"
            else -> "Không xác định"
        }

        val pluggedInt = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedSource = when (pluggedInt) {
            BatteryManager.BATTERY_PLUGGED_AC -> "Bộ sạc AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "Cổng USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Sạc không dây"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Đế sạc (Dock)"
            else -> "Đang dùng pin"
        }

        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val healthText = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Tốt"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Quá nhiệt"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Pin hỏng"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Quá áp"
            BatteryManager.BATTERY_HEALTH_COLD -> "Quá lạnh"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Lỗi không xác định"
            else -> "Không rõ"
        }

        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() } ?: "Li-ion"
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

        val currentUa = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (currentUa != null && currentUa != Int.MIN_VALUE && currentUa != 0) {
            // Normalize microamperes vs milliamperes heuristic
            if (kotlin.math.abs(currentUa) > 10_000) currentUa / 1000 else currentUa
        } else {
            null
        }

        val chargeCounter = batteryManager?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeIf { it > 0L && it != Long.MIN_VALUE }

        val designCapacity = readBatteryCapacityMah()

        return BatteryInfo(
            levelPercent = levelPercent,
            statusText = statusText,
            isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING || pluggedInt > 0,
            pluggedSource = pluggedSource,
            healthText = healthText,
            technology = tech,
            voltageMv = voltageMv,
            temperatureC = tempC,
            currentNowMa = currentMa,
            chargeCounterUah = chargeCounter,
            designCapacityMah = designCapacity
        )
    }

    @Suppress("PrivateApi")
    private fun readBatteryCapacityMah(): Int? {
        return runCatching {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val powerProfile = powerProfileClass.getConstructor(Context::class.java).newInstance(context)
            val capacity = powerProfileClass.getMethod("getBatteryCapacity").invoke(powerProfile) as Double
            capacity.toInt().takeIf { it > 0 }
        }.getOrNull()
    }

    fun collectNetworkInfo(): NetworkInfo {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }

        val isConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true

        val transportType = when {
            !isConnected -> "Không có kết nối"
            isWifi && isVpn -> "Wi-Fi (qua VPN)"
            isWifi -> "Wi-Fi"
            isCellular && isVpn -> "Di động (qua VPN)"
            isCellular -> "Dữ liệu di động"
            isEthernet -> "Ethernet"
            isVpn -> "VPN"
            else -> "Kết nối khác"
        }

        val isMetered = cm.isActiveNetworkMetered

        var wifiSsid: String? = null
        var wifiBssid: String? = null
        var wifiRssi: Int? = null
        var wifiLinkSpeed: Int? = null
        var wifiFreq: Int? = null

        if (isWifi) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val info = wifiManager?.connectionInfo
            if (info != null) {
                val rawSsid = info.ssid?.removeSurrounding("\"")
                wifiSsid = if (rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>") {
                    "Wi-Fi đang kết nối (cần quyền Vị trí để đọc SSID)"
                } else {
                    rawSsid
                }
                wifiBssid = info.bssid?.takeIf { it != "02:00:00:00:00:00" }
                wifiRssi = info.rssi.takeIf { it > -127 }
                wifiLinkSpeed = info.linkSpeed.takeIf { it > 0 }
                wifiFreq = info.frequency.takeIf { it > 0 }
            }
        }

        val ipList = linkProps?.linkAddresses?.mapNotNull { it.address?.hostAddress } ?: emptyList()
        val dnsList = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()
        val ifaceName = linkProps?.interfaceName

        val nowMs = System.currentTimeMillis()
        val currentRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val currentTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val elapsedMs = (nowMs - lastSampleTimeMs).coerceAtLeast(1L)

        val dlSpeed = if (nowMs > lastSampleTimeMs && currentRx >= lastRxBytes) {
            ((currentRx - lastRxBytes) * 1000L) / elapsedMs
        } else 0L
        val ulSpeed = if (nowMs > lastSampleTimeMs && currentTx >= lastTxBytes) {
            ((currentTx - lastTxBytes) * 1000L) / elapsedMs
        } else 0L

        lastRxBytes = currentRx
        lastTxBytes = currentTx
        lastSampleTimeMs = nowMs

        return NetworkInfo(
            isConnected = isConnected,
            transportType = transportType,
            wifiSsid = wifiSsid,
            wifiBssid = wifiBssid,
            wifiRssiDbm = wifiRssi,
            wifiLinkSpeedMbps = wifiLinkSpeed,
            wifiFrequencyMhz = wifiFreq,
            localIpAddresses = ipList,
            dnsServers = dnsList,
            interfaceName = ifaceName,
            downloadSpeedBps = dlSpeed,
            uploadSpeedBps = ulSpeed,
            totalRxBytes = currentRx,
            totalTxBytes = currentTx,
            isMetered = isMetered
        )
    }

    fun collectThermalSummary(batteryTempC: Float): ThermalSummary {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val statusLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Bình thường"
                PowerManager.THERMAL_STATUS_LIGHT -> "Ấm nhẹ"
                PowerManager.THERMAL_STATUS_MODERATE -> "Trung bình"
                PowerManager.THERMAL_STATUS_SEVERE -> "Nóng (Giảm hiệu năng)"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Quá nhiệt nghiêm trọng"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Khẩn cấp"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Sắp tắt máy bảo vệ"
                else -> "Không xác định"
            }
        } else {
            if (batteryTempC >= 42f) "Ấm / Nóng" else "Bình thường"
        }

        val zones = mutableListOf<ThermalZoneInfo>()
        var restricted = false
        runCatching {
            val thermalDir = File("/sys/class/thermal")
            val zoneDirs = thermalDir.listFiles { file ->
                file.isDirectory && file.name.startsWith("thermal_zone")
            }
            if (zoneDirs == null) {
                restricted = true
            } else {
                zoneDirs.sortedBy { it.name }.forEach { dir ->
                    val typeFile = File(dir, "type")
                    val tempFile = File(dir, "temp")
                    if (tempFile.canRead()) {
                        val rawTemp = tempFile.readText().trim().toFloatOrNull()
                        if (rawTemp != null && rawTemp > -50000f && rawTemp < 200000f) {
                            val celsius = if (rawTemp > 200f) rawTemp / 1000f else rawTemp
                            if (celsius in -10f..130f) {
                                val typeName = if (typeFile.canRead()) {
                                    typeFile.readText().trim().ifBlank { dir.name }
                                } else {
                                    dir.name
                                }
                                zones.add(ThermalZoneInfo(name = typeName, temperatureC = celsius))
                            }
                        }
                    } else {
                        restricted = true
                    }
                }
            }
        }.onFailure {
            restricted = true
        }

        return ThermalSummary(
            thermalStatusLabel = statusLabel,
            batteryTempC = batteryTempC,
            zones = zones.take(24),
            sysfsRestricted = restricted && zones.isEmpty()
        )
    }

    fun collectCpuUsagePercent(cpuInfo: CpuInfo?): Int? {
        // 1. Try /proc/stat delta (most accurate system-wide CPU %)
        val procStatPct = runCatching {
            val file = File("/proc/stat")
            if (!file.exists() || !file.canRead()) return@runCatching null
            val line = file.bufferedReader().use { it.readLine() } ?: return@runCatching null
            if (!line.startsWith("cpu ")) return@runCatching null
            val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (parts.size < 4) return@runCatching null
            val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
            val total = parts.sum()
            val pct = if (lastCpuTotal > 0L && total > lastCpuTotal) {
                val deltaTotal = total - lastCpuTotal
                val deltaIdle = (idle - lastCpuIdle).coerceAtLeast(0L)
                (((deltaTotal - deltaIdle).toDouble() / deltaTotal.toDouble()) * 100.0)
                    .roundToInt().coerceIn(0, 100)
            } else {
                null
            }
            lastCpuTotal = total
            lastCpuIdle = idle
            pct
        }.getOrNull()
        if (procStatPct != null) return procStatPct

        // 2. Fallback: scaling_cur_freq / cpuinfo_max_freq across online cores
        if (cpuInfo != null && cpuInfo.cores.isNotEmpty()) {
            val ratios = cpuInfo.cores.mapNotNull { core ->
                val cur = core.currentFreqKhz
                val max = core.maxFreqKhz
                if (cur != null && max != null && max > 0L) {
                    (cur.toDouble() / max.toDouble()) * 100.0
                } else null
            }
            if (ratios.isNotEmpty()) {
                return ratios.average().roundToInt().coerceIn(0, 100)
            }
        }

        // 3. Fallback: /proc/loadavg normalized by core count
        val loadAvgPct = runCatching {
            val f = File("/proc/loadavg")
            if (!f.exists() || !f.canRead()) return@runCatching null
            val first = f.readText().trim().split(Regex("\\s+")).firstOrNull()?.toDoubleOrNull()
                ?: return@runCatching null
            val cores = (cpuInfo?.coreCount ?: Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
            ((first / cores.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        }.getOrNull()
        return loadAvgPct
    }

    fun collectGpuUsagePercent(): Int? {
        // 1. Qualcomm Adreno gpu_busy_percentage
        runCatching {
            val f = File("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")
            if (f.exists() && f.canRead()) {
                val pct = f.readText().trim().removeSuffix("%").trim().toDoubleOrNull()
                if (pct != null) return pct.roundToInt().coerceIn(0, 100)
            }
        }
        // 2. Qualcomm Adreno gpubusy ("busy total")
        runCatching {
            val f = File("/sys/class/kgsl/kgsl-3d0/gpubusy")
            if (f.exists() && f.canRead()) {
                val nums = f.readText().trim().split(Regex("\\s+")).mapNotNull { it.toLongOrNull() }
                if (nums.size >= 2 && nums[1] > 0L) {
                    return ((nums[0].toDouble() / nums[1].toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                }
            }
        }
        // 3. ARM Mali utilisation
        val maliCandidates = listOf(
            "/sys/class/misc/mali0/device/utilisation",
            "/sys/kernel/gpu/gpu_busy"
        )
        for (path in maliCandidates) {
            runCatching {
                val f = File(path)
                if (f.exists() && f.canRead()) {
                    val v = f.readText().trim().removeSuffix("%").trim().toDoubleOrNull()
                    if (v != null) return v.roundToInt().coerceIn(0, 100)
                }
            }
        }
        // 4. Generic devfreq GPU cur_freq / max_freq
        runCatching {
            val devfreq = File("/sys/class/devfreq")
            if (devfreq.exists() && devfreq.isDirectory) {
                val gpuDir = devfreq.listFiles()?.firstOrNull {
                    it.isDirectory && (it.name.contains("gpu", ignoreCase = true) ||
                        it.name.contains("kgsl", ignoreCase = true) ||
                        it.name.contains("mali", ignoreCase = true))
                }
                if (gpuDir != null) {
                    val cur = File(gpuDir, "cur_freq").takeIf { it.canRead() }?.readText()?.trim()?.toLongOrNull()
                    val max = File(gpuDir, "max_freq").takeIf { it.canRead() }?.readText()?.trim()?.toLongOrNull()
                    if (cur != null && max != null && max > 0L) {
                        return ((cur.toDouble() / max.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                    }
                }
            }
        }
        return null
    }
}
