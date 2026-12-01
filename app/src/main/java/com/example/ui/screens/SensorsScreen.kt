package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SensorDetail
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPillBadge
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import java.util.Locale

@Composable
fun SensorsScreen(
    uiState: DeviceInfoUiState,
    onSearchChange: (String) -> Unit,
    onToggleSensorLive: (SensorDetail) -> Unit,
    modifier: Modifier = Modifier
) {
    val query = uiState.sensorSearchQuery
    val filtered = remember(uiState.sensors, query) {
        if (query.isBlank()) uiState.sensors
        else {
            val q = query.trim().lowercase()
            uiState.sensors.filter {
                it.name.lowercase().contains(q) ||
                    it.typeName.lowercase().contains(q) ||
                    it.vendor.lowercase().contains(q)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = tr("Cảm biến tích hợp", "Built-in Sensors") + " (${uiState.sensors.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tr("Chạm vào cảm biến để xem thông số & dữ liệu trực tiếp", "Tap a sensor to view specs & live readings"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPillBadge(
                            text = "${filtered.size} " + tr("mục", "items"),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sensor_search_input"),
                        placeholder = { Text(tr("Tìm cảm biến (gia tốc, từ trường, ánh sáng...)", "Search sensors (accelerometer, light, gyro...)")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("Xóa tìm kiếm", "Clear search"))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr("Không tìm thấy cảm biến phù hợp.", "No matching sensors found."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { sensor ->
                    val isLive = uiState.activeSensorId == sensor.id
                    SensorCardItem(
                        sensor = sensor,
                        isLive = isLive,
                        liveValues = if (isLive) uiState.activeSensorValues else floatArrayOf(),
                        onClick = { onToggleSensorLive(sensor) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SensorCardItem(
    sensor: SensorDetail,
    isLive: Boolean,
    liveValues: FloatArray,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("sensor_card_${sensor.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isLive) 1.5.dp else 1.dp,
            color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sensors,
                        contentDescription = sensor.typeName,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sensor.typeName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${sensor.name} • ${sensor.vendor}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isLive) {
                    StatusPillBadge(text = tr("Đang đo", "Live"), color = StatusPass)
                } else if (sensor.isWakeUp) {
                    StatusPillBadge(text = "Wake-up", color = StatusInfo)
                }
            }

            AnimatedVisibility(visible = isLive) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .padding(12.dp)
                    ) {
                        if (liveValues.isEmpty()) {
                            Text(
                                text = tr("Đang chờ tín hiệu từ cảm biến...", "Waiting for sensor readings..."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = tr("Giá trị đo thời gian thực:", "Real-time Sensor Readings:"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                val axisLabels = listOf("X", "Y", "Z", "W", "V5", "V6")
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    liveValues.take(3).forEachIndexed { idx, v ->
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (liveValues.size > 1) tr("Trục ${axisLabels[idx]}", "Axis ${axisLabels[idx]}") else tr("Giá trị", "Value"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = String.format(Locale.getDefault(), "%.3f", v),
                                                style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow(tr("Nhà sản xuất", "Vendor"), sensor.vendor)
                    KeyValueRow(tr("Mức tiêu thụ điện", "Power"), "${sensor.powerMa} mA", monospaceValue = true)
                    KeyValueRow("Wake-up", if (sensor.isWakeUp) tr("Có", "Yes") else tr("Không", "No"))
                    KeyValueRow(tr("Phạm vi tối đa", "Max Range"), "${sensor.maxRange}", monospaceValue = true)
                    KeyValueRow(tr("Độ phân giải", "Resolution"), "${sensor.resolution}", monospaceValue = true, showDivider = false)
                }
            }
        }
    }
}
