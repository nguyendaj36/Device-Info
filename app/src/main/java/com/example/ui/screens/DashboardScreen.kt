package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.data.model.AppTab
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.DonutChart
import com.example.ui.components.DonutSegment
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: DeviceInfoUiState,
    onNavigateTab: (AppTab) -> Unit,
    onShowFloatingMonitor: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dev = uiState.deviceIdentity
    val os = uiState.systemOs
    val ram = uiState.ramInfo
    val cpu = uiState.cpuInfo
    val storage = uiState.storageResult?.internalVolume
    val battery = uiState.batteryInfo
    val net = uiState.networkInfo

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PhoneAndroid,
                                            contentDescription = tr("Thiết bị", "Device"),
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = if (dev != null) "${dev.manufacturer} ${dev.model}" else tr("Đang đọc thiết bị...", "Reading device..."),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = if (os != null) "${os.versionName} • API ${os.apiLevel}" else "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroStatChip(
                                    label = tr("Bộ xử lý", "Processor"),
                                    value = cpu?.processorName?.take(22) ?: "--",
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatChip(
                                    label = tr("Màn hình", "Display"),
                                    value = dev?.let { "${it.refreshRateHz.toInt()} Hz • ${it.screenInches}" } ?: "--",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                TelemetrySectionCard(
                    title = tr("RAM (Bộ nhớ truy cập ngẫu nhiên)", "RAM (System Memory)"),
                    icon = Icons.Rounded.Memory,
                    subtitle = if (ram?.lowMemory == true) tr("Cảnh báo: Bộ nhớ thấp", "Warning: Low memory") else tr("Cập nhật theo thời gian thực", "Live real-time telemetry"),
                    trailingAction = {
                        TextButton(onClick = onShowFloatingMonitor) {
                            Text(tr("Giám sát nổi", "Floating HUD"))
                        }
                    }
                ) {
                    if (ram != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DonutChart(
                                segments = listOf(
                                    DonutSegment(tr("Đã dùng", "Used"), ram.usedBytes.toFloat(), MaterialTheme.colorScheme.primary),
                                    DonutSegment(tr("Còn trống", "Free"), ram.availableBytes.toFloat(), MaterialTheme.colorScheme.surfaceVariant)
                                ),
                                centerTitle = "${ram.usedPercent.toInt()}%",
                                centerSubtitle = tr("Đang dùng", "In Use"),
                                size = 112.dp,
                                strokeWidth = 13.dp
                            )
                            Spacer(modifier = Modifier.width(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                KeyValueRow(tr("Tổng RAM", "Total RAM"), FormatUtils.formatBytes(ram.totalBytes), monospaceValue = true)
                                KeyValueRow(tr("Đã sử dụng", "Used"), FormatUtils.formatBytes(ram.usedBytes), monospaceValue = true)
                                KeyValueRow(
                                    tr("Còn trống", "Available"),
                                    FormatUtils.formatBytes(ram.availableBytes),
                                    monospaceValue = true,
                                    showDivider = false
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        androidx.compose.material3.OutlinedButton(
                            onClick = { onNavigateTab(AppTab.BACKGROUND) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.backgroundScan?.let {
                                    tr(
                                        "Xem & dừng tiến trình nền (${it.activeUserCount} ứng dụng)",
                                        "Inspect & Stop Background Tasks (${it.activeUserCount} apps)"
                                    )
                                } ?: tr("Xem & dừng tiến trình nền", "Inspect & Stop Background Tasks")
                            )
                        }
                    } else {
                        Text(tr("Đang đo bộ nhớ RAM...", "Measuring RAM..."), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item {
                TelemetrySectionCard(
                    title = tr("CPU & Xung nhịp các nhân", "CPU & Core Frequencies"),
                    icon = Icons.Rounded.Speed,
                    subtitle = cpu?.let {
                        "${it.processorName} • ${it.coreCount} " + tr("nhân", "cores") + " (${if (it.is64Bit) "64-bit" else "32-bit"})"
                    },
                    trailingAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.CPU_GPU) }) {
                            Text(tr("Chi tiết", "Details"))
                        }
                    }
                ) {
                    if (cpu != null) {
                        val cols = cpu.cores.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            cols.forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { core ->
                                        val ratio = if (core.currentFreqKhz != null && core.maxFreqKhz != null && core.maxFreqKhz > 0) {
                                            (core.currentFreqKhz.toFloat() / core.maxFreqKhz.toFloat()).coerceIn(0.08f, 1f)
                                        } else 0.3f
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                                .padding(10.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = tr("Nhân ${core.coreIndex}", "Core ${core.coreIndex}"),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = FormatUtils.formatFreqKhz(core.currentFreqKhz),
                                                    style = MonoMetricSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            MetricProgressBar(
                                                progress = ratio,
                                                height = 5.dp
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                TelemetrySectionCard(
                    title = tr("Bộ nhớ trong", "Internal Storage"),
                    icon = Icons.Rounded.SdStorage,
                    subtitle = storage?.let {
                        tr("Đã dùng", "Used") + " ${FormatUtils.formatBytes(it.usedBytes)} / ${FormatUtils.formatBytes(it.totalBytes)}"
                    },
                    trailingAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.STORAGE) }) {
                            Text(tr("Phân tích", "Analyze"))
                        }
                    },
                    modifier = Modifier.clickable { onNavigateTab(AppTab.STORAGE) }
                ) {
                    if (storage != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = String.format(Locale.getDefault(), "%.1f%%", storage.usedPercent),
                                style = MonoMetricLarge,
                                color = if (storage.usedPercent > 88f) StatusWarn else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = tr("Còn trống", "Free") + " ${FormatUtils.formatBytes(storage.freeBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MetricProgressBar(
                            progress = storage.usedPercent / 100f,
                            color = if (storage.usedPercent > 88f) StatusWarn else MaterialTheme.colorScheme.primary,
                            height = 10.dp
                        )
                    }
                }
            }

            item {
                TelemetrySectionCard(
                    title = tr("Pin & Nhiệt độ", "Battery & Temperature"),
                    icon = if (battery?.isCharging == true) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    accentColor = if ((battery?.temperatureC ?: 0f) > 42f) StatusFail else StatusPass,
                    trailingAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.BATTERY) }) {
                            Text(tr("Chi tiết", "Details"))
                        }
                    }
                ) {
                    if (battery != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${battery.levelPercent}%",
                                style = MonoMetricLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPillBadge(
                                text = "${battery.statusText} • ${battery.pluggedSource}",
                                color = if (battery.isCharging) StatusPass else StatusInfo
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MetricProgressBar(
                            progress = battery.levelPercent / 100f,
                            color = when {
                                battery.levelPercent <= 15 -> StatusFail
                                battery.levelPercent <= 30 -> StatusWarn
                                else -> StatusPass
                            },
                            height = 8.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniTelemetryBox(
                                label = tr("Điện áp", "Voltage"),
                                value = "${battery.voltageMv} mV",
                                modifier = Modifier.weight(1f)
                            )
                            MiniTelemetryBox(
                                label = tr("Nhiệt độ", "Temperature"),
                                value = String.format(Locale.getDefault(), "%.1f °C", battery.temperatureC),
                                modifier = Modifier.weight(1f)
                            )
                            MiniTelemetryBox(
                                label = tr("Dòng điện", "Current"),
                                value = battery.currentNowMa?.let { "$it mA" } ?: "N/A",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                TelemetrySectionCard(
                    title = tr("Kết nối mạng", "Network"),
                    icon = Icons.Rounded.Wifi,
                    accentColor = StatusInfo,
                    subtitle = net?.transportType ?: tr("Đang kiểm tra...", "Checking..."),
                    trailingAction = {
                        TextButton(onClick = { onNavigateTab(AppTab.NETWORK) }) {
                            Text(tr("Chi tiết", "Details"))
                        }
                    }
                ) {
                    if (net != null) {
                        if (!net.wifiSsid.isNullOrBlank()) {
                            KeyValueRow("Wi-Fi", net.wifiSsid)
                        }
                        if (net.wifiLinkSpeedMbps != null) {
                            KeyValueRow(tr("Tốc độ liên kết", "Link Speed"), "${net.wifiLinkSpeedMbps} Mbps", monospaceValue = true)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniTelemetryBox(
                                label = tr("Tải xuống ↓", "Download ↓"),
                                value = FormatUtils.formatSpeedBps(net.downloadSpeedBps),
                                modifier = Modifier.weight(1f)
                            )
                            MiniTelemetryBox(
                                label = tr("Tải lên ↑", "Upload ↑"),
                                value = FormatUtils.formatSpeedBps(net.uploadSpeedBps),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
        )
        Text(
            text = value,
            style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniTelemetryBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
