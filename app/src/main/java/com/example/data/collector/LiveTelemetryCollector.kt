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
import com.example.data.model.NetworkInfo
import com.example.data.model.RamInfo
import com.example.data.model.ThermalSummary
import com.example.data.model.ThermalZoneInfo
import java.io.File

class LiveTelemetryCollector(private val context: Context) {

    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var lastSampleTimeMs: Long = System.currentTimeMillis()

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
}
