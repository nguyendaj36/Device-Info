package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

@Composable
fun DeviceScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dev = uiState.deviceIdentity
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
                    title = tr("Thông tin phần cứng thiết bị", "Device Hardware Info"),
                    icon = Icons.Rounded.PhoneAndroid,
                    subtitle = tr("Nhấn vào từng dòng để sao chép giá trị", "Tap any row to copy value")
                ) {
                    if (dev != null) {
                        KeyValueRow(tr("Nhà sản xuất", "Manufacturer"), dev.manufacturer, onCopied = onCopied)
                        KeyValueRow(tr("Thương hiệu", "Brand"), dev.brand, onCopied = onCopied)
                        KeyValueRow("Model", dev.model, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Tên thiết bị (Device)", "Device"), dev.device, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Mã sản phẩm (Product)", "Product"), dev.product, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Bo mạch (Board)", "Board"), dev.board, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Phần cứng (Hardware)", "Hardware"), dev.hardware, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Hãng SoC", "SoC Manufacturer"), dev.socManufacturer, onCopied = onCopied)
                        KeyValueRow("Model SoC", dev.socModel, monospaceValue = true, showDivider = false, onCopied = onCopied)
                    }
                }
            }
            item {
                TelemetrySectionCard(
                    title = tr("Màn hình & Hiển thị", "Display"),
                    icon = Icons.Rounded.DisplaySettings,
                    accentColor = StatusInfo
                ) {
                    if (dev != null) {
                        KeyValueRow(tr("Độ phân giải thực", "Resolution"), dev.displayResolution, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Kích thước đường chéo", "Screen Size"), dev.screenInches, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Mật độ điểm ảnh", "Density"), dev.densityBucket, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Tần số quét", "Refresh Rate"), "${dev.refreshRateHz.toInt()} Hz", monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Hỗ trợ HDR", "HDR Support"), if (dev.hdrSupported) tr("Có hỗ trợ", "Supported") else tr("Không", "No"), onCopied = onCopied)
                        KeyValueRow(
                            tr("Dải màu rộng (Wide Gamut)", "Wide Color Gamut"),
                            if (dev.wideColorGamut) tr("Có hỗ trợ", "Supported") else tr("Không", "No"),
                            showDivider = false,
                            onCopied = onCopied
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SystemScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val os = uiState.systemOs
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (os != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                )
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Android,
                                contentDescription = "Android",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(end = 14.dp)
                            )
                            Column {
                                Text(
                                    text = os.versionName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = "API Level ${os.apiLevel} • ${os.releaseDate} • " + tr("Hoạt động", "Uptime") + " ${os.uptimeFormatted}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }

                item {
                    TelemetrySectionCard(
                        title = tr("Thông số hệ điều hành & Bản dựng", "OS & Build Information"),
                        icon = Icons.Rounded.Android
                    ) {
                        KeyValueRow(tr("Phiên bản Android", "Android Version"), os.androidVersion, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Tên phiên bản", "Version Name"), os.versionName, onCopied = onCopied)
                        KeyValueRow("API Level / SDK", "${os.apiLevel} (SDK ${os.sdkInt})", monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Số hiệu bản dựng", "Build Number"), os.buildNumber, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow("Build ID", os.buildId, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Thời gian tạo bản dựng", "Build Time"), os.buildTime, onCopied = onCopied)
                        KeyValueRow(tr("Bản vá bảo mật", "Security Patch"), os.securityPatch, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow("Bootloader", os.bootloader, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow("Baseband / Radio", os.baseband, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Ngôn ngữ hệ thống", "System Language"), os.language, onCopied = onCopied)
                        KeyValueRow(tr("Múi giờ", "Time Zone"), os.timezone, onCopied = onCopied)
                        KeyValueRow("Java VM", os.javaVm, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Phiên bản Kernel", "Kernel Version"), os.kernelVersion, monospaceValue = true, showDivider = false, onCopied = onCopied)
                    }
                }

                item {
                    TelemetrySectionCard(
                        title = tr("Trạng thái bảo mật & Quyền Root", "Security & Root Access"),
                        icon = Icons.Rounded.Security,
                        accentColor = if (os.isRooted) StatusWarn else StatusPass
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("Trạng thái Root", "Root Status"), style = MaterialTheme.typography.bodyMedium)
                            StatusPillBadge(
                                text = if (os.isRooted) tr("Đã Root", "Rooted") else tr("Chưa Root", "Not Rooted"),
                                color = if (os.isRooted) StatusWarn else StatusPass
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = os.rootReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CpuGpuScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cpu = uiState.cpuInfo
    val gpu = uiState.gpuInfo
    val ram = uiState.ramInfo

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (cpu != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Bộ vi xử lý (CPU)", "Processor (CPU)"),
                        icon = Icons.Rounded.DeveloperBoard,
                        subtitle = "${cpu.coreCount} " + tr("nhân", "cores") + " • ${if (cpu.is64Bit) "64-bit" else "32-bit"}"
                    ) {
                        KeyValueRow(tr("Tên bộ xử lý", "Processor"), cpu.processorName, onCopied = onCopied)
                        KeyValueRow(tr("Kiến trúc OS", "OS Architecture"), cpu.architecture, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Số lượng lõi", "Core Count"), "${cpu.coreCount}", monospaceValue = true, onCopied = onCopied)
                        cpu.bogomips?.let {
                            KeyValueRow("BogoMIPS", it, monospaceValue = true, onCopied = onCopied)
                        }
                        KeyValueRow(
                            tr("Tập lệnh / ABI hỗ trợ", "Supported ABIs"),
                            cpu.supportedAbis.joinToString(", "),
                            monospaceValue = true,
                            showDivider = cpu.features != null,
                            onCopied = onCopied
                        )
                        cpu.features?.let {
                            KeyValueRow(tr("Tính năng CPU", "CPU Features"), it, monospaceValue = true, showDivider = false, onCopied = onCopied)
                        }
                    }
                }

                item {
                    TelemetrySectionCard(
                        title = tr("Tần số từng lõi CPU (Thời gian thực)", "Per-Core CPU Frequencies (Live)"),
                        icon = Icons.Rounded.Memory,
                        subtitle = tr("Đọc từ sysfs cpufreq nếu thiết bị cho phép", "Read from sysfs cpufreq when exposed by kernel")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cpu.cores.forEach { core ->
                                val ratio = if (core.currentFreqKhz != null && core.maxFreqKhz != null && core.maxFreqKhz > 0) {
                                    (core.currentFreqKhz.toFloat() / core.maxFreqKhz.toFloat()).coerceIn(0.05f, 1f)
                                } else 0.25f

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "CPU Core #${core.coreIndex}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = FormatUtils.formatFreqKhz(core.currentFreqKhz),
                                            style = MonoMetricSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    MetricProgressBar(progress = ratio, height = 6.dp)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Min: ${FormatUtils.formatFreqKhz(core.minFreqKhz)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Gov: ${core.governor ?: "N/A"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Max: ${FormatUtils.formatFreqKhz(core.maxFreqKhz)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (gpu != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Bộ xử lý đồ họa (GPU)", "Graphics (GPU)"),
                        icon = Icons.Rounded.VideogameAsset,
                        accentColor = StatusInfo,
                        subtitle = "${gpu.extensionsCount} " + tr("phần mở rộng OpenGL ES", "OpenGL ES extensions")
                    ) {
                        KeyValueRow(tr("Nhà sản xuất GPU", "GPU Vendor"), gpu.vendor, onCopied = onCopied)
                        KeyValueRow("Model GPU (Renderer)", gpu.renderer, monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(tr("Phiên bản OpenGL ES", "OpenGL ES Version"), gpu.glVersion, monospaceValue = true, showDivider = false, onCopied = onCopied)
                        if (gpu.sampleExtensions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = tr("Một số phần mở rộng đồ họa hỗ trợ:", "Supported GPU extensions sample:"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                gpu.sampleExtensions.take(12).forEach { ext ->
                                    AssistChip(
                                        onClick = { onCopied(ext) },
                                        label = {
                                            Text(ext, style = MaterialTheme.typography.labelSmall)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ram != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Chi tiết bộ nhớ RAM", "RAM Details"),
                        icon = Icons.Rounded.Memory
                    ) {
                        KeyValueRow(tr("Tổng dung lượng", "Total RAM"), FormatUtils.formatBytes(ram.totalBytes), monospaceValue = true)
                        KeyValueRow(tr("Đang sử dụng", "Used RAM"), FormatUtils.formatBytes(ram.usedBytes), monospaceValue = true)
                        KeyValueRow(tr("Còn trống", "Available RAM"), FormatUtils.formatBytes(ram.availableBytes), monospaceValue = true)
                        KeyValueRow(tr("Ngưỡng cảnh báo bộ nhớ thấp", "Low Memory Threshold"), FormatUtils.formatBytes(ram.thresholdBytes), monospaceValue = true, showDivider = false)
                    }
                }
            }
        }
    }
}
