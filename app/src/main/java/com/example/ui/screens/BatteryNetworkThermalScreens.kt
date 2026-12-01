package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn
import java.util.Locale

@Composable
fun BatteryScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bat = uiState.batteryInfo
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (bat != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Trạng thái & Thông số Pin", "Battery Status & Telemetry"),
                        icon = Icons.Rounded.BatteryChargingFull,
                        accentColor = if (bat.levelPercent <= 20) StatusWarn else StatusPass
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${bat.levelPercent}%", style = MonoMetricLarge)
                            StatusPillBadge(
                                text = "${bat.statusText} • ${bat.healthText}",
                                color = if (bat.isCharging) StatusPass else StatusInfo
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        MetricProgressBar(
                            progress = bat.levelPercent / 100f,
                            color = if (bat.levelPercent <= 20) StatusWarn else StatusPass,
                            height = 10.dp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        KeyValueRow(tr("Nguồn cấp", "Power Source"), bat.pluggedSource, onCopied = onCopied)
                        KeyValueRow(tr("Tình trạng sức khỏe", "Health"), bat.healthText, onCopied = onCopied)
                        KeyValueRow(tr("Công nghệ pin", "Technology"), bat.technology, onCopied = onCopied)
                        KeyValueRow(tr("Điện áp", "Voltage"), "${bat.voltageMv} mV", monospaceValue = true, onCopied = onCopied)
                        KeyValueRow(
                            tr("Nhiệt độ pin", "Temperature"),
                            String.format(Locale.getDefault(), "%.1f °C", bat.temperatureC),
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Dòng điện tức thời", "Instant Current"),
                            bat.currentNowMa?.let { "$it mA" } ?: tr("Thiết bị không báo cáo", "Not reported"),
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Bộ đếm điện tích", "Charge Counter"),
                            bat.chargeCounterUah?.let { "${it / 1000} mAh" } ?: tr("Không khả dụng", "Unavailable"),
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Dung lượng thiết kế", "Design Capacity"),
                            bat.designCapacityMah?.let { "$it mAh" } ?: tr("Không khả dụng", "Unavailable"),
                            monospaceValue = true,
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
fun NetworkScreen(
    uiState: DeviceInfoUiState,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val net = uiState.networkInfo
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (net != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Trạng thái kết nối", "Connection Status"),
                        icon = Icons.Rounded.Wifi,
                        accentColor = if (net.isConnected) StatusPass else StatusFail,
                        trailingAction = {
                            StatusPillBadge(
                                text = if (net.isConnected) tr("Trực tuyến", "Online") else tr("Ngoại tuyến", "Offline"),
                                color = if (net.isConnected) StatusPass else StatusFail
                            )
                        }
                    ) {
                        KeyValueRow(tr("Loại kết nối", "Transport"), net.transportType, onCopied = onCopied)
                        KeyValueRow(tr("Mạng tính phí (Metered)", "Metered Network"), if (net.isMetered) tr("Có", "Yes") else tr("Không", "No"), onCopied = onCopied)
                        net.interfaceName?.let {
                            KeyValueRow(tr("Giao diện mạng", "Interface"), it, monospaceValue = true, onCopied = onCopied)
                        }
                        KeyValueRow(
                            tr("Địa chỉ IP cục bộ", "Local IP Addresses"),
                            net.localIpAddresses.ifEmpty { listOf(tr("Không có", "None")) }.joinToString(", "),
                            monospaceValue = true,
                            onCopied = onCopied
                        )
                        KeyValueRow(
                            tr("Máy chủ DNS", "DNS Servers"),
                            net.dnsServers.ifEmpty { listOf(tr("Không có", "None")) }.joinToString(", "),
                            monospaceValue = true,
                            showDivider = false,
                            onCopied = onCopied
                        )
                    }
                }

                if (net.wifiSsid != null || net.wifiLinkSpeedMbps != null) {
                    item {
                        TelemetrySectionCard(
                            title = tr("Thông tin Wi-Fi", "Wi-Fi Details"),
                            icon = Icons.Rounded.Router,
                            accentColor = StatusInfo
                        ) {
                            net.wifiSsid?.let { KeyValueRow("SSID", it, onCopied = onCopied) }
                            net.wifiBssid?.let { KeyValueRow("BSSID", it, monospaceValue = true, onCopied = onCopied) }
                            net.wifiRssiDbm?.let {
                                KeyValueRow(tr("Cường độ tín hiệu (RSSI)", "Signal Strength (RSSI)"), "$it dBm", monospaceValue = true, onCopied = onCopied)
                            }
                            net.wifiLinkSpeedMbps?.let {
                                KeyValueRow(tr("Tốc độ liên kết", "Link Speed"), "$it Mbps", monospaceValue = true, onCopied = onCopied)
                            }
                            net.wifiFrequencyMhz?.let {
                                val band = if (it >= 4900) "5 GHz" else "2.4 GHz"
                                KeyValueRow(tr("Tần số", "Frequency"), "$it MHz ($band)", monospaceValue = true, showDivider = false, onCopied = onCopied)
                            }
                        }
                    }
                }

                item {
                    TelemetrySectionCard(
                        title = tr("Lưu lượng & Tốc độ truyền dữ liệu", "Live Speed & Traffic"),
                        icon = Icons.Rounded.NetworkCheck,
                        subtitle = tr("Đo từ TrafficStats hệ thống", "Measured via system TrafficStats")
                    ) {
                        KeyValueRow(
                            tr("Tốc độ tải xuống (Rx)", "Download Speed (Rx)"),
                            FormatUtils.formatSpeedBps(net.downloadSpeedBps),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Tốc độ tải lên (Tx)", "Upload Speed (Tx)"),
                            FormatUtils.formatSpeedBps(net.uploadSpeedBps),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Tổng dữ liệu nhận từ lúc khởi động", "Total Received Since Boot"),
                            FormatUtils.formatBytes(net.totalRxBytes),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Tổng dữ liệu gửi từ lúc khởi động", "Total Transmitted Since Boot"),
                            FormatUtils.formatBytes(net.totalTxBytes),
                            monospaceValue = true,
                            showDivider = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThermalScreen(
    uiState: DeviceInfoUiState,
    modifier: Modifier = Modifier
) {
    val thermal = uiState.thermalSummary
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (thermal != null) {
                item {
                    TelemetrySectionCard(
                        title = tr("Tổng quan nhiệt độ hệ thống", "Thermal Overview"),
                        icon = Icons.Rounded.DeviceThermostat,
                        accentColor = if (thermal.batteryTempC >= 42f) StatusFail else StatusPass,
                        trailingAction = {
                            StatusPillBadge(
                                text = thermal.thermalStatusLabel,
                                color = if (thermal.batteryTempC >= 42f) StatusWarn else StatusPass
                            )
                        }
                    ) {
                        KeyValueRow(
                            tr("Nhiệt độ Pin", "Battery Temperature"),
                            String.format(Locale.getDefault(), "%.1f °C", thermal.batteryTempC),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            tr("Trạng thái điều tiết nhiệt (PowerManager)", "Thermal Status (PowerManager)"),
                            thermal.thermalStatusLabel,
                            showDivider = false
                        )
                    }
                }

                item {
                    TelemetrySectionCard(
                        title = tr("Cảm biến vùng nhiệt (/sys/class/thermal)", "Thermal Zones (/sys/class/thermal)"),
                        icon = Icons.Rounded.Thermostat,
                        accentColor = StatusWarn
                    ) {
                        if (thermal.zones.isNotEmpty()) {
                            Column {
                                thermal.zones.forEachIndexed { idx, zone ->
                                    KeyValueRow(
                                        label = zone.name,
                                        value = String.format(Locale.getDefault(), "%.1f °C", zone.temperatureC),
                                        monospaceValue = true,
                                        showDivider = idx < thermal.zones.lastIndex
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = tr(
                                    "Android giới hạn quyền truy cập trực tiếp tệp cảm biến nhiệt phần cứng (/sys/class/thermal) trên thiết bị này. Nhiệt độ pin và trạng thái điều tiết nhiệt hệ thống vẫn được theo dõi bình thường.",
                                    "Android restricts direct read access to /sys/class/thermal on this device. Battery temperature and PowerManager thermal status are still actively monitored."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
