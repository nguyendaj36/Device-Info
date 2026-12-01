package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.data.model.FloatingMetric
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.LanguagePreference
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.localizedLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.sqrt

@Composable
fun LocationScreen(
    uiState: DeviceInfoUiState,
    onRefreshLocation: () -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val loc = uiState.locationTelemetry
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            onRefreshLocation()
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                TelemetrySectionCard(
                    title = tr("Dịch vụ Vị trí & GPS", "Location & GPS Services"),
                    icon = Icons.Rounded.LocationOn,
                    accentColor = StatusInfo
                ) {
                    if (loc == null || !loc.hasPermission) {
                        Text(
                            text = tr(
                                "Ứng dụng cần quyền truy cập vị trí (Coarse / Fine Location) để đọc tọa độ GPS/Mạng và độ chính xác theo thời gian thực.",
                                "Location permission (Coarse / Fine) is required to read real-time GPS/Network coordinates and accuracy."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_location_button")
                        ) {
                            Text(tr("Cấp quyền đọc vị trí", "Grant Location Permission"))
                        }
                    } else {
                        KeyValueRow(tr("GPS phần cứng", "Hardware GPS"), if (loc.isGpsEnabled) tr("Đang bật", "Enabled") else tr("Đang tắt", "Disabled"))
                        KeyValueRow(tr("Định vị mạng", "Network Location"), if (loc.isNetworkEnabled) tr("Đang bật", "Enabled") else tr("Đang tắt", "Disabled"))
                        KeyValueRow(tr("Nguồn cung cấp", "Provider"), loc.providerName ?: tr("Đang dò tín hiệu...", "Acquiring signal..."))
                        KeyValueRow(
                            tr("Vĩ độ (Latitude)", "Latitude"),
                            loc.latitude?.let { String.format(Locale.getDefault(), "%.6f°", it) } ?: "--",
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Kinh độ (Longitude)", "Longitude"),
                            loc.longitude?.let { String.format(Locale.getDefault(), "%.6f°", it) } ?: "--",
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Độ cao (Altitude)", "Altitude"),
                            loc.altitudeMeters?.let { String.format(Locale.getDefault(), "%.1f m", it) } ?: "--",
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Độ chính xác", "Accuracy"),
                            loc.accuracyMeters?.let { String.format(Locale.getDefault(), "±%.1f m", it) } ?: "--",
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Cập nhật lúc", "Last Updated"),
                            loc.lastUpdatedMs?.let { FormatUtils.formatDateTime(it) } ?: "--",
                            showDivider = false
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onRefreshLocation,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("Làm mới tọa độ", "Refresh Coordinates"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CameraScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (uiState.cameraSpecs.isEmpty()) {
                item {
                    TelemetrySectionCard(
                        title = tr("Máy ảnh", "Camera"),
                        icon = Icons.Rounded.CameraAlt
                    ) {
                        Text(
                            text = tr(
                                "Không phát hiện thông số Camera2 từ phần cứng thiết bị.",
                                "No Camera2 characteristics detected on this device."
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(uiState.cameraSpecs, key = { it.cameraId }) { cam ->
                    TelemetrySectionCard(
                        title = "${cam.facingLabel} (ID ${cam.cameraId})",
                        icon = Icons.Rounded.CameraAlt,
                        subtitle = "${cam.megapixels} • ${cam.maxResolution}",
                        trailingAction = {
                            StatusPillBadge(text = cam.hardwareLevel, color = StatusPass)
                        }
                    ) {
                        KeyValueRow(tr("Độ phân giải tối đa", "Max Resolution"), "${cam.megapixels} (${cam.maxResolution})", monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Kích thước cảm biến", "Sensor Size"), cam.sensorSizeMm, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Tiêu cự (Focal Length)", "Focal Lengths"), cam.focalLengthsMm, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Khẩu độ (Aperture)", "Apertures"), cam.apertures, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Đèn Flash LED", "LED Flash"), if (cam.hasFlash) tr("Có hỗ trợ", "Supported") else tr("Không", "No"))
                        KeyValueRow(tr("Chống rung quang học (OIS)", "Optical Stabilization (OIS)"), if (cam.hasOis) tr("Có hỗ trợ", "Supported") else tr("Không", "No"), showDivider = false)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    uiState: DeviceInfoUiState,
    onLanguageChange: (LanguagePreference) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onToggleFloating: (Boolean) -> Unit,
    onToggleFloatingCompact: (Boolean) -> Unit,
    onFloatingScaleChange: (Float) -> Unit,
    onToggleFloatingMetric: (FloatingMetric) -> Unit,
    onToggleNotificationMonitor: (Boolean) -> Unit,
    onBuildReport: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = uiState.preferences
    val config = prefs.floatingConfig
    val lang = LocalAppLanguage.current

    var benchmarkRunning by remember { mutableStateOf(false) }
    var benchmarkResult by remember { mutableStateOf<String?>(null) }
    var mbInput by remember { mutableStateOf("1024") }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onToggleNotificationMonitor(true)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language & Theme Quick Controls
            item {
                TelemetrySectionCard(
                    title = tr("Ngôn ngữ & Giao diện", "Language & Appearance"),
                    icon = Icons.Rounded.Translate,
                    subtitle = tr("Tùy chỉnh Anh / Việt và Sáng / Tối / Hệ thống", "Switch English / Vietnamese & Light / Dark / System theme")
                ) {
                    Text(tr("Ngôn ngữ", "Language"), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.languagePreference == LanguagePreference.VI,
                            onClick = { onLanguageChange(LanguagePreference.VI) },
                            label = { Text("Tiếng Việt") }
                        )
                        FilterChip(
                            selected = prefs.languagePreference == LanguagePreference.EN,
                            onClick = { onLanguageChange(LanguagePreference.EN) },
                            label = { Text("English") }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("Giao diện", "Theme"), style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.themePreference == ThemePreference.LIGHT,
                            onClick = { onThemeChange(ThemePreference.LIGHT) },
                            label = { Text(tr("Sáng", "Light")) }
                        )
                        FilterChip(
                            selected = prefs.themePreference == ThemePreference.DARK,
                            onClick = { onThemeChange(ThemePreference.DARK) },
                            label = { Text(tr("Tối", "Dark")) }
                        )
                        FilterChip(
                            selected = prefs.themePreference == ThemePreference.SYSTEM,
                            onClick = { onThemeChange(ThemePreference.SYSTEM) },
                            label = { Text(tr("Hệ thống", "System")) }
                        )
                    }
                }
            }

            // Floating Monitor Configurator
            item {
                TelemetrySectionCard(
                    title = tr("Tiện ích giám sát nổi (Floating HUD)", "Floating Monitor Widget"),
                    icon = Icons.Rounded.PictureInPictureAlt,
                    subtitle = tr("Chạm vào ô nổi để hiện nút X, chạm ra ngoài để ẩn", "Tap floating box to reveal X, tap outside to hide")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Bật bảng giám sát nổi", "Enable Floating Monitor"), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = config.enabled,
                            onCheckedChange = onToggleFloating,
                            modifier = Modifier.testTag("switch_floating_hud")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Chế độ thu gọn (3 chỉ số)", "Compact mode (3 metrics)"), style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = config.compactMode,
                            onCheckedChange = onToggleFloatingCompact
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Kích thước bảng nổi", "Floating Size"), style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = "${(config.scaleFactor * 100).toInt()}%",
                            style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = config.scaleFactor,
                        onValueChange = onFloatingScaleChange,
                        valueRange = 0.75f..1.4f,
                        modifier = Modifier.testTag("floating_scale_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0.8f to tr("Nhỏ", "Small"),
                            1.0f to tr("Vừa", "Medium"),
                            1.25f to tr("Lớn", "Large")
                        ).forEach { (preset, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(config.scaleFactor - preset) < 0.06f,
                                onClick = { onFloatingScaleChange(preset) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.hasOverlayPermission) {
                        StatusPillBadge(
                            text = tr("Đã cấp quyền chạy ngầm trên ứng dụng khác", "Overlay permission granted (runs in background)"),
                            color = StatusPass
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("Cấp quyền hiển thị trên ứng dụng khác (Chạy ngầm)", "Grant Display Over Other Apps Permission"))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(tr("Chọn thông số hiển thị:", "Select displayed metrics:"), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FloatingMetric.entries.forEach { metric ->
                            FilterChip(
                                selected = metric in config.enabledMetrics,
                                onClick = { onToggleFloatingMetric(metric) },
                                label = { Text(metric.localizedLabel(lang)) }
                            )
                        }
                    }
                }
            }

            // Live Notification Monitor
            item {
                TelemetrySectionCard(
                    title = tr("Giám sát trên thanh thông báo", "Notification Shade Monitor"),
                    icon = Icons.Rounded.NotificationsActive,
                    accentColor = StatusInfo,
                    subtitle = tr("Theo dõi RAM, Pin, Nhiệt độ ngay cả khi chuyển ứng dụng", "Track RAM, Battery & Temp in notification panel")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Hiển thị thông báo trực tiếp", "Show Live Notification"), style = MaterialTheme.typography.bodyLarge)
                        Switch(
                            checked = uiState.preferences.notificationMonitorEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleNotificationMonitor(wantEnable)
                                }
                            }
                        )
                    }
                }
            }

            // Export Report
            item {
                TelemetrySectionCard(
                    title = tr("Xuất báo cáo cấu hình thiết bị", "Export Device Report"),
                    icon = Icons.Rounded.Share,
                    subtitle = tr("Chia sẻ nhanh cấu hình phần cứng & hệ điều hành", "Share full hardware & OS summary")
                ) {
                    Button(
                        onClick = {
                            val report = onBuildReport()
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Device Info Report")
                                putExtra(Intent.EXTRA_TEXT, report)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    sendIntent,
                                    com.example.ui.i18n.trText(lang, "Chia sẻ báo cáo thiết bị", "Share Device Report")
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_report_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr("Chia sẻ báo cáo tổng hợp", "Share Full Report"))
                    }
                }
            }

            // Quick CPU Benchmark
            item {
                TelemetrySectionCard(
                    title = tr("Đo nhanh hiệu năng tính toán CPU", "Quick CPU Benchmark"),
                    icon = Icons.Rounded.Speed,
                    accentColor = StatusWarn,
                    subtitle = tr("Phép thử tìm số nguyên tố đơn luồng trên thiết bị", "Single-thread prime calculation probe")
                ) {
                    Button(
                        onClick = {
                            benchmarkRunning = true
                            scope.launch {
                                val elapsedMs = withContext(Dispatchers.Default) {
                                    val start = System.nanoTime()
                                    var primes = 0
                                    for (n in 2..220_000) {
                                        var isPrime = true
                                        val limit = sqrt(n.toDouble()).toInt()
                                        for (d in 2..limit) {
                                            if (n % d == 0) {
                                                isPrime = false
                                                break
                                            }
                                        }
                                        if (isPrime) primes++
                                    }
                                    val dur = (System.nanoTime() - start) / 1_000_000L
                                    primes to dur
                                }
                                benchmarkResult = if (lang == LanguagePreference.EN) {
                                    "Found ${elapsedMs.first} primes in ${elapsedMs.second} ms"
                                } else {
                                    "Tìm thấy ${elapsedMs.first} số nguyên tố trong ${elapsedMs.second} ms"
                                }
                                benchmarkRunning = false
                            }
                        },
                        enabled = !benchmarkRunning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (benchmarkRunning) tr("Đang chạy phép thử...", "Running benchmark...")
                            else tr("Chạy kiểm tra CPU", "Run CPU Benchmark")
                        )
                    }
                    benchmarkResult?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(it, style = MonoMetricMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Storage Unit Converter
            item {
                TelemetrySectionCard(
                    title = tr("Quy đổi đơn vị bộ nhớ", "Storage Unit Converter"),
                    icon = Icons.Rounded.SwapHoriz
                ) {
                    OutlinedTextField(
                        value = mbInput,
                        onValueChange = { if (it.length <= 12) mbInput = it.filter { c -> c.isDigit() } },
                        label = { Text(tr("Nhập giá trị (MB)", "Enter value (MB)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val mbVal = mbInput.toLongOrNull() ?: 0L
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Kilobyte (KB)", "${mbVal * 1024L} KB", monospaceValue = true)
                    KeyValueRow(tr("Gigabyte (hệ 1024)", "Gibibyte (GiB - 1024)"), String.format(Locale.getDefault(), "%.3f GiB", mbVal / 1024.0), monospaceValue = true)
                    KeyValueRow(tr("Gigabyte (hệ 1000)", "Gigabyte (GB - 1000)"), String.format(Locale.getDefault(), "%.3f GB", (mbVal * 1.048576) / 1000.0), monospaceValue = true, showDivider = false)
                }
            }
        }
    }
}
