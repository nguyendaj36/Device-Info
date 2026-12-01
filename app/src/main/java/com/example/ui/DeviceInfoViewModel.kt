package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.collector.AppManagerCollector
import com.example.data.collector.CameraAndLocationCollector
import com.example.data.collector.FormatUtils
import com.example.data.collector.LiveNotificationMonitor
import com.example.data.collector.LiveTelemetryCollector
import com.example.data.collector.PreferencesRepository
import com.example.data.collector.SensorHardwareCollector
import com.example.data.collector.StorageAnalyzer
import com.example.data.collector.SystemHardwareCollector
import com.example.data.collector.UserAppPreferences
import com.example.data.model.AnalyzedFileItem
import com.example.data.model.AppAnalysisSummary
import com.example.data.model.AppFilter
import com.example.data.model.AppSort
import com.example.data.model.AppTab
import com.example.data.model.BatteryInfo
import com.example.data.model.CameraSpecInfo
import com.example.data.model.CpuInfo
import com.example.data.model.DeviceIdentityInfo
import com.example.data.model.FloatingMetric
import com.example.data.model.GpuInfo
import com.example.data.model.HardwareTestId
import com.example.data.model.HardwareTestStatus
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LocationTelemetry
import com.example.data.model.NetworkInfo
import com.example.data.model.RamInfo
import com.example.data.model.SensorDetail
import com.example.data.model.StorageAnalysisResult
import com.example.data.model.SystemOsInfo
import com.example.data.model.ThermalSummary
import com.example.service.FloatingMonitorService
import com.example.ui.i18n.LanguagePreference
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DeviceInfoUiState(
    val selectedTab: AppTab = AppTab.DASHBOARD,
    val preferences: UserAppPreferences = UserAppPreferences(),
    val deviceIdentity: DeviceIdentityInfo? = null,
    val systemOs: SystemOsInfo? = null,
    val cpuInfo: CpuInfo? = null,
    val gpuInfo: GpuInfo? = null,
    val ramInfo: RamInfo? = null,
    val batteryInfo: BatteryInfo? = null,
    val networkInfo: NetworkInfo? = null,
    val thermalSummary: ThermalSummary? = null,
    val storageResult: StorageAnalysisResult? = null,
    val selectedTreeUri: Uri? = null,
    val sensors: List<SensorDetail> = emptyList(),
    val sensorSearchQuery: String = "",
    val activeSensorId: Int? = null,
    val activeSensorValues: FloatArray = floatArrayOf(),
    val apps: List<InstalledAppInfo> = emptyList(),
    val appsLoading: Boolean = true,
    val appAnalysis: AppAnalysisSummary? = null,
    val appSearchQuery: String = "",
    val appFilter: AppFilter = AppFilter.ALL,
    val appSort: AppSort = AppSort.NAME_ASC,
    val cameraSpecs: List<CameraSpecInfo> = emptyList(),
    val locationTelemetry: LocationTelemetry? = null,
    val fpsValue: Int = 60,
    val hasOverlayPermission: Boolean = false,
    val showOverlayPermissionDialog: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val snackbarMessage: String? = null
)

class DeviceInfoViewModel(application: Application) : AndroidViewModel(application) {

    private val systemCollector = SystemHardwareCollector(application)
    private val liveCollector = LiveTelemetryCollector(application)
    private val storageAnalyzer = StorageAnalyzer(application)
    private val sensorCollector = SensorHardwareCollector(application)
    private val appCollector = AppManagerCollector(application)
    private val cameraAndLocationCollector = CameraAndLocationCollector(application)
    private val prefsRepo = PreferencesRepository(application)
    private val notificationMonitor = LiveNotificationMonitor(application)

    private val _uiState = MutableStateFlow(DeviceInfoUiState())
    val uiState: StateFlow<DeviceInfoUiState> = _uiState.asStateFlow()

    private var sensorJob: Job? = null
    private var locationJob: Job? = null

    init {
        observePreferences()
        loadInitialHardwareData()
        startLiveTelemetryLoop()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                val canOverlay = Settings.canDrawOverlays(getApplication())
                _uiState.update {
                    it.copy(
                        preferences = prefs,
                        hasOverlayPermission = canOverlay
                    )
                }
                if (prefs.floatingConfig.enabled && canOverlay) {
                    startFloatingService()
                }
                if (!prefs.notificationMonitorEnabled) {
                    notificationMonitor.cancelNotification()
                }
            }
        }
    }

    private fun loadInitialHardwareData() {
        viewModelScope.launch(Dispatchers.IO) {
            val identity = systemCollector.collectDeviceIdentity()
            val sysOs = systemCollector.collectSystemOsInfo()
            val cpu = systemCollector.collectCpuInfo()
            val gpu = systemCollector.collectGpuInfo()
            val sensors = sensorCollector.getAllSensors()
            val cameras = cameraAndLocationCollector.collectCameraSpecs()
            val locationSnap = cameraAndLocationCollector.collectSnapshotLocation()

            _uiState.update {
                it.copy(
                    deviceIdentity = identity,
                    systemOs = sysOs,
                    cpuInfo = cpu,
                    gpuInfo = gpu,
                    sensors = sensors,
                    cameraSpecs = cameras,
                    locationTelemetry = locationSnap
                )
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            val storage = storageAnalyzer.analyzeStorage(null)
            _uiState.update { it.copy(storageResult = storage) }
        }

        loadInstalledApps()
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(appsLoading = true) }
            val (apps, summary) = appCollector.loadInstalledApps()
            _uiState.update {
                it.copy(
                    apps = apps,
                    appAnalysis = summary,
                    appsLoading = false
                )
            }
        }
    }

    private fun startLiveTelemetryLoop() {
        viewModelScope.launch {
            while (isActive) {
                val interval = _uiState.value.preferences.refreshIntervalMs.coerceIn(500L, 10_000L)
                val (ram, battery, net, cpu, thermal, sysOs) = withContext(Dispatchers.IO) {
                    val r = liveCollector.collectRamInfo()
                    val b = liveCollector.collectBatteryInfo()
                    val n = liveCollector.collectNetworkInfo()
                    val c = systemCollector.collectCpuInfo()
                    val t = liveCollector.collectThermalSummary(b.temperatureC)
                    val s = systemCollector.collectSystemOsInfo()
                    TelemetrySnapshot(r, b, n, c, t, s)
                }

                _uiState.update {
                    it.copy(
                        ramInfo = ram,
                        batteryInfo = battery,
                        networkInfo = net,
                        cpuInfo = cpu,
                        thermalSummary = thermal,
                        systemOs = sysOs
                    )
                }

                if (_uiState.value.preferences.notificationMonitorEnabled) {
                    notificationMonitor.updateTelemetryNotification(ram, battery, cpu)
                }

                delay(interval)
            }
        }
    }

    private data class TelemetrySnapshot(
        val ram: RamInfo,
        val battery: BatteryInfo,
        val net: NetworkInfo,
        val cpu: CpuInfo,
        val thermal: ThermalSummary,
        val sysOs: SystemOsInfo
    )

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == AppTab.LOCATION) {
            refreshLocationUpdates()
        }
    }

    fun updateFps(fps: Int) {
        if (_uiState.value.fpsValue != fps) {
            _uiState.update { it.copy(fpsValue = fps) }
        }
    }

    fun analyzeStorageTree(uri: Uri?) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = _uiState.value.storageResult
            if (current != null) {
                _uiState.update { it.copy(storageResult = current.copy(isScanning = true), selectedTreeUri = uri) }
            }
            val result = storageAnalyzer.analyzeStorage(uri)
            _uiState.update { it.copy(storageResult = result, selectedTreeUri = uri) }
        }
    }

    fun deleteAnalyzedFile(item: AnalyzedFileItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val deleted = storageAnalyzer.deleteFileItem(item)
            if (deleted) {
                val result = storageAnalyzer.analyzeStorage(_uiState.value.selectedTreeUri)
                _uiState.update {
                    it.copy(
                        storageResult = result,
                        snackbarMessage = "Đã xóa ${item.name} (${FormatUtils.formatBytes(item.sizeBytes)})"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = "Không thể xóa ${item.name} do giới hạn quyền hệ thống.")
                }
            }
        }
    }

    fun updateSensorSearch(query: String) {
        _uiState.update { it.copy(sensorSearchQuery = query) }
    }

    fun toggleSensorLive(sensor: SensorDetail) {
        val currentlyActive = _uiState.value.activeSensorId == sensor.id
        sensorJob?.cancel()
        if (currentlyActive) {
            _uiState.update { it.copy(activeSensorId = null, activeSensorValues = floatArrayOf()) }
            return
        }
        _uiState.update { it.copy(activeSensorId = sensor.id, activeSensorValues = floatArrayOf()) }
        sensorJob = viewModelScope.launch {
            sensorCollector.observeSensor(sensor.type, sensor.name).collect { values ->
                _uiState.update { it.copy(activeSensorValues = values) }
            }
        }
    }

    fun observeSensorFlow(sensorType: Int) = sensorCollector.observeSensor(sensorType)

    fun hasSensor(sensorType: Int) = sensorCollector.hasSensor(sensorType)

    fun updateAppSearch(query: String) {
        _uiState.update { it.copy(appSearchQuery = query) }
    }

    fun updateAppFilter(filter: AppFilter) {
        _uiState.update { it.copy(appFilter = filter) }
    }

    fun updateAppSort(sort: AppSort) {
        _uiState.update { it.copy(appSort = sort) }
    }

    fun refreshLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            cameraAndLocationCollector.observeLocationUpdates().collect { telemetry ->
                _uiState.update { it.copy(locationTelemetry = telemetry) }
            }
        }
    }

    fun setHardwareTestStatus(id: HardwareTestId, status: HardwareTestStatus) {
        viewModelScope.launch {
            prefsRepo.setHardwareTestResult(id, status)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { prefsRepo.setThemePreference(theme) }
    }

    fun setLanguagePreference(language: LanguagePreference) {
        viewModelScope.launch { prefsRepo.setLanguagePreference(language) }
    }

    fun setRefreshIntervalMs(intervalMs: Long) {
        viewModelScope.launch { prefsRepo.setRefreshIntervalMs(intervalMs) }
    }

    fun setFloatingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setFloatingEnabled(enabled)
            val canOverlay = Settings.canDrawOverlays(getApplication())
            _uiState.update { it.copy(hasOverlayPermission = canOverlay) }
            if (enabled) {
                if (canOverlay) {
                    startFloatingService()
                } else {
                    _uiState.update { it.copy(showOverlayPermissionDialog = true) }
                }
            } else {
                stopFloatingService()
            }
        }
    }

    fun setFloatingCompact(compact: Boolean) {
        viewModelScope.launch { prefsRepo.setFloatingCompact(compact) }
    }

    fun setFloatingScale(scale: Float) {
        viewModelScope.launch { prefsRepo.setFloatingScale(scale) }
    }

    fun toggleFloatingMetric(metric: FloatingMetric) {
        viewModelScope.launch { prefsRepo.toggleFloatingMetric(metric) }
    }

    fun dismissOverlayPermissionDialog() {
        _uiState.update { it.copy(showOverlayPermissionDialog = false) }
    }

    fun requestOverlayPermissionPrompt() {
        _uiState.update { it.copy(showOverlayPermissionDialog = true) }
    }

    fun refreshOverlayPermissionAndSyncService() {
        val canOverlay = Settings.canDrawOverlays(getApplication())
        _uiState.update { it.copy(hasOverlayPermission = canOverlay) }
        if (canOverlay && _uiState.value.preferences.floatingConfig.enabled) {
            startFloatingService()
        }
    }

    private fun startFloatingService() {
        val app = getApplication<Application>()
        runCatching {
            ContextCompat.startForegroundService(app, Intent(app, FloatingMonitorService::class.java))
        }
    }

    private fun stopFloatingService() {
        val app = getApplication<Application>()
        runCatching {
            app.stopService(Intent(app, FloatingMonitorService::class.java))
        }
    }

    fun setNotificationMonitorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationMonitorEnabled(enabled)
            if (enabled) {
                val state = _uiState.value
                notificationMonitor.updateTelemetryNotification(
                    state.ramInfo,
                    state.batteryInfo,
                    state.cpuInfo
                )
            } else {
                notificationMonitor.cancelNotification()
            }
        }
    }

    fun toggleSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun buildDeviceReportText(): String {
        val s = _uiState.value
        val dev = s.deviceIdentity
        val os = s.systemOs
        val cpu = s.cpuInfo
        val gpu = s.gpuInfo
        val ram = s.ramInfo
        val bat = s.batteryInfo
        val sto = s.storageResult?.internalVolume

        return buildString {
            appendLine("=== BÁO CÁO THÔNG TIN THIẾT BỊ (DEVICE INFO) ===")
            if (dev != null) {
                appendLine("Hãng / Model: ${dev.manufacturer} ${dev.model} (${dev.device})")
                appendLine("Màn hình: ${dev.displayResolution} • ${dev.screenInches} • ${dev.refreshRateHz.toInt()} Hz • ${dev.densityBucket}")
            }
            if (os != null) {
                appendLine("Hệ điều hành: ${os.versionName} (API ${os.apiLevel})")
                appendLine("Bản dựng: ${os.buildNumber} • Bảo mật: ${os.securityPatch}")
                appendLine("Kernel: ${os.kernelVersion}")
                appendLine("Root: ${if (os.isRooted) "Có" else "Không"} (${os.rootReason})")
            }
            if (cpu != null) {
                appendLine("CPU: ${cpu.processorName} (${cpu.coreCount} nhân, ${if (cpu.is64Bit) "64-bit" else "32-bit"})")
                appendLine("ABI: ${cpu.supportedAbis.joinToString()}")
            }
            if (gpu != null) {
                appendLine("GPU: ${gpu.vendor} — ${gpu.renderer} (${gpu.glVersion})")
            }
            if (ram != null) {
                appendLine("RAM: ${FormatUtils.formatBytes(ram.usedBytes)} / ${FormatUtils.formatBytes(ram.totalBytes)} (${ram.usedPercent.toInt()}%)")
            }
            if (sto != null) {
                appendLine("Bộ nhớ trong: ${FormatUtils.formatBytes(sto.usedBytes)} / ${FormatUtils.formatBytes(sto.totalBytes)} (${sto.usedPercent.toInt()}%)")
            }
            if (bat != null) {
                appendLine("Pin: ${bat.levelPercent}% • ${bat.statusText} • ${bat.voltageMv} mV • ${bat.temperatureC}°C")
            }
            appendLine("Cảm biến phát hiện: ${s.sensors.size} • Camera: ${s.cameraSpecs.size}")
        }
    }
}
