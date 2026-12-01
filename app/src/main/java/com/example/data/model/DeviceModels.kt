package com.example.data.model

import android.graphics.drawable.Drawable

enum class AppTab(val title: String) {
    DASHBOARD("Bảng điều khiển"),
    DEVICE("Thiết bị"),
    SYSTEM("Hệ thống"),
    CPU_GPU("CPU & GPU"),
    BATTERY("Pin"),
    NETWORK("Mạng"),
    STORAGE("Bộ nhớ"),
    SENSORS("Cảm biến"),
    APPS("Ứng dụng"),
    BACKGROUND("Chạy ngầm"),
    TESTS("Kiểm tra"),
    LOCATION("Vị trí"),
    CAMERA("Máy ảnh"),
    THERMAL("Nhiệt độ"),
    TOOLS("Công cụ")
}

data class DeviceIdentityInfo(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val product: String,
    val board: String,
    val hardware: String,
    val socManufacturer: String,
    val socModel: String,
    val displayResolution: String,
    val densityDpi: Int,
    val densityBucket: String,
    val refreshRateHz: Float,
    val screenInches: String,
    val hdrSupported: Boolean,
    val wideColorGamut: Boolean
)

data class SystemOsInfo(
    val androidVersion: String,
    val versionName: String,
    val releaseDate: String,
    val apiLevel: Int,
    val sdkInt: Int,
    val buildNumber: String,
    val buildTime: String,
    val buildId: String,
    val securityPatch: String,
    val bootloader: String,
    val baseband: String,
    val language: String,
    val timezone: String,
    val isRooted: Boolean,
    val rootReason: String,
    val kernelVersion: String,
    val javaVm: String,
    val uptimeFormatted: String
)

data class CpuCoreInfo(
    val coreIndex: Int,
    val currentFreqKhz: Long?,
    val minFreqKhz: Long?,
    val maxFreqKhz: Long?,
    val governor: String?
)

data class CpuInfo(
    val processorName: String,
    val architecture: String,
    val supportedAbis: List<String>,
    val is64Bit: Boolean,
    val coreCount: Int,
    val cores: List<CpuCoreInfo>,
    val bogomips: String?,
    val features: String?
)

data class GpuInfo(
    val vendor: String,
    val renderer: String,
    val glVersion: String,
    val extensionsCount: Int,
    val sampleExtensions: List<String>
)

data class RamInfo(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usedPercent: Float,
    val lowMemory: Boolean,
    val thresholdBytes: Long
)

data class StorageVolumeInfo(
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val usedPercent: Float,
    val path: String
)

enum class FileCategory(val label: String) {
    IMAGES("Hình ảnh"),
    VIDEOS("Video"),
    DOCUMENTS("Tài liệu"),
    APK("APK"),
    AUDIO("Âm thanh"),
    OTHERS("Các dữ liệu khác")
}

data class StorageCategorySummary(
    val category: FileCategory,
    val totalBytes: Long,
    val fileCount: Int
)

data class AnalyzedFileItem(
    val uriString: String,
    val name: String,
    val relativePath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val lastModifiedMs: Long,
    val category: FileCategory,
    val isRedundant: Boolean = false,
    val redundantReason: String? = null,
    val canDelete: Boolean = true
)

data class DuplicateFileGroup(
    val hashHex: String,
    val sizeBytes: Long,
    val files: List<AnalyzedFileItem>
)

data class StorageAnalysisResult(
    val internalVolume: StorageVolumeInfo,
    val externalVolume: StorageVolumeInfo?,
    val scannedFolderName: String?,
    val isScanning: Boolean = false,
    val categories: List<StorageCategorySummary> = emptyList(),
    val largeFiles: List<AnalyzedFileItem> = emptyList(),
    val recentFiles: List<AnalyzedFileItem> = emptyList(),
    val redundantFiles: List<AnalyzedFileItem> = emptyList(),
    val duplicateGroups: List<DuplicateFileGroup> = emptyList(),
    val totalScannedBytes: Long = 0L,
    val totalScannedCount: Int = 0
)

data class BatteryInfo(
    val levelPercent: Int,
    val statusText: String,
    val isCharging: Boolean,
    val pluggedSource: String,
    val healthText: String,
    val technology: String,
    val voltageMv: Int,
    val temperatureC: Float,
    val currentNowMa: Int?,
    val chargeCounterUah: Long?,
    val designCapacityMah: Int?
)

data class NetworkInfo(
    val isConnected: Boolean,
    val transportType: String,
    val wifiSsid: String?,
    val wifiBssid: String?,
    val wifiRssiDbm: Int?,
    val wifiLinkSpeedMbps: Int?,
    val wifiFrequencyMhz: Int?,
    val localIpAddresses: List<String>,
    val dnsServers: List<String>,
    val interfaceName: String?,
    val downloadSpeedBps: Long,
    val uploadSpeedBps: Long,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val isMetered: Boolean
)

data class SensorDetail(
    val id: Int,
    val name: String,
    val vendor: String,
    val type: Int,
    val typeName: String,
    val powerMa: Float,
    val isWakeUp: Boolean,
    val resolution: Float,
    val maxRange: Float,
    val minDelayUs: Int,
    val version: Int
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val targetSdk: Int,
    val minSdk: Int,
    val isSystemApp: Boolean,
    val is64Bit: Boolean,
    val apkSizeBytes: Long,
    val firstInstallTimeMs: Long,
    val lastUpdateTimeMs: Long,
    val permissions: List<String>,
    val icon: Drawable?
)

enum class AppFilter {
    ALL,
    USER,
    SYSTEM
}

enum class AppSort {
    NAME_ASC,
    SIZE_DESC,
    TARGET_SDK_DESC,
    UPDATED_DESC
}

data class AppAnalysisSummary(
    val totalCount: Int,
    val userCount: Int,
    val systemCount: Int,
    val sixtyFourBitCount: Int,
    val thirtyTwoBitCount: Int,
    val targetSdkBuckets: List<Pair<String, Int>>,
    val totalApkSizeBytes: Long
)

enum class HardwareTestId(
    val title: String,
    val subtitle: String
) {
    STORAGE("Phân tích bộ nhớ", "Kiểm tra không gian lưu trữ & nhóm tệp"),
    DISPLAY("Màn hình", "Kiểm tra điểm ảnh chết, dải màu & hiển thị"),
    FLASHLIGHT("Đèn pin", "Bật/tắt đèn Flash LED phần cứng"),
    SPEAKER("Loa ngoài", "Phát âm thanh kiểm tra qua loa ngoài"),
    EARPIECE("Loa thoại", "Kiểm tra âm thanh qua loa nghe gọi"),
    MICROPHONE("Micro", "Đo cường độ âm thanh & thu phát thử"),
    PROXIMITY("Tiệm cận", "Kiểm tra phản hồi cảm biến tiệm cận"),
    LIGHT("Cảm biến ánh sáng", "Quan sát cường độ ánh sáng (Lux)"),
    VIBRATION("Bộ rung", "Kiểm tra phản hồi rung xúc giác")
}

enum class HardwareTestStatus(val label: String) {
    UNTESTED("Chưa kiểm tra"),
    PASSED("Đạt"),
    FAILED("Không đạt")
}

data class LocationTelemetry(
    val hasPermission: Boolean,
    val isGpsEnabled: Boolean,
    val isNetworkEnabled: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val altitudeMeters: Double?,
    val accuracyMeters: Float?,
    val speedMps: Float?,
    val providerName: String?,
    val lastUpdatedMs: Long?
)

data class CameraSpecInfo(
    val cameraId: String,
    val facingLabel: String,
    val megapixels: String,
    val maxResolution: String,
    val sensorSizeMm: String,
    val focalLengthsMm: String,
    val apertures: String,
    val hardwareLevel: String,
    val hasFlash: Boolean,
    val hasOis: Boolean
)

data class ThermalZoneInfo(
    val name: String,
    val temperatureC: Float
)

data class ThermalSummary(
    val thermalStatusLabel: String,
    val batteryTempC: Float,
    val zones: List<ThermalZoneInfo>,
    val sysfsRestricted: Boolean
)

enum class FloatingMetric(val label: String) {
    PERFORMANCE("Hiệu năng"),
    RAM("RAM"),
    STORAGE("Bộ nhớ trống"),
    BATTERY_PCT("Pin %"),
    BATTERY_TEMP("Nhiệt độ pin"),
    BATTERY_VOLT("Điện áp"),
    BATTERY_CURRENT("Dòng điện"),
    CPU_FREQ("Xung nhịp CPU"),
    NETWORK("Tốc độ mạng"),
    FPS("FPS")
}

data class FloatingMonitorConfig(
    val enabled: Boolean = false,
    val compactMode: Boolean = false,
    val scaleFactor: Float = 1.0f,
    val enabledMetrics: Set<FloatingMetric> = setOf(
        FloatingMetric.RAM,
        FloatingMetric.CPU_FREQ,
        FloatingMetric.BATTERY_PCT,
        FloatingMetric.BATTERY_TEMP,
        FloatingMetric.NETWORK,
        FloatingMetric.FPS
    )
)

enum class BackgroundProcessState {
    FOREGROUND_SERVICE,
    RUNNING_PROCESS,
    RECENTLY_ACTIVE,
    NOT_STOPPED,
    FORCE_STOPPED;

    val isActiveBackground: Boolean
        get() = this == FOREGROUND_SERVICE || this == RUNNING_PROCESS || this == RECENTLY_ACTIVE
}

enum class BackgroundFilter {
    ACTIVE_USER,
    ACTIVE_ALL,
    STOPPED
}

data class BackgroundProcessInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isSystemApp: Boolean,
    val state: BackgroundProcessState,
    val pid: Int? = null,
    val memoryPssBytes: Long? = null,
    val lastActiveTimeMs: Long? = null,
    val activeServiceCount: Int = 0,
    val isCurrentApp: Boolean = false
)

data class BackgroundScanResult(
    val hasUsageAccess: Boolean,
    val canSeeExternalProcesses: Boolean,
    val processes: List<BackgroundProcessInfo>,
    val activeUserCount: Int,
    val activeSystemCount: Int,
    val forceStoppedCount: Int,
    val scannedAtMs: Long
) {
    val activeAllCount: Int
        get() = activeUserCount + activeSystemCount
}
