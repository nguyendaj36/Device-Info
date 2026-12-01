package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.collector.FormatUtils
import com.example.data.model.FloatingMetric
import com.example.ui.DeviceInfoUiState
import com.example.ui.i18n.LanguagePreference
import com.example.ui.i18n.localizedShortChipLabel
import com.example.ui.theme.MonoMetricSmall
import java.util.Locale
import kotlin.math.roundToInt

private sealed class FloatingChipItem {
    data class Single(val label: String, val value: String) : FloatingChipItem()
    data class ThreeRows(val label: String, val rows: List<Pair<String, String>>) : FloatingChipItem()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingMonitorOverlay(
    uiState: DeviceInfoUiState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = uiState.preferences.floatingConfig
    val lang = uiState.preferences.languagePreference
    val scale = config.scaleFactor.coerceIn(0.75f, 1.4f)
    var offsetX by remember { mutableFloatStateOf(24f) }
    var offsetY by remember { mutableFloatStateOf(260f) }
    var isControlsVisible by remember { mutableStateOf(false) }

    // Only render in-app Compose HUD if system-wide overlay permission is NOT active
    val showInAppFallback = config.enabled && !uiState.hasOverlayPermission

    Box(modifier = modifier.fillMaxSize()) {
        // Transparent scrim ONLY while controls are active so tapping outside hides 'X' and dims border
        if (showInAppFallback && isControlsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        isControlsVisible = false
                    }
            )
        }

        AnimatedVisibility(
            visible = showInAppFallback,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f)
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            ) {
                Surface(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 6.dp)
                        .widthIn(min = (150 * scale).dp, max = (320 * scale).dp)
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                offsetX = (offsetX + dragAmount.x).coerceIn(0f, 700f)
                                offsetY = (offsetY + dragAmount.y).coerceIn(40f, 1600f)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            isControlsVisible = !isControlsVisible
                        }
                        .testTag("floating_monitor_hud"),
                    shape = RoundedCornerShape((14 * scale).dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = if (isControlsVisible) 10.dp else 4.dp,
                    shadowElevation = if (isControlsVisible) 12.dp else 4.dp,
                    border = BorderStroke(
                        width = if (isControlsVisible) 2.2.dp else 1.dp,
                        color = if (isControlsVisible) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    val metricChips = buildFloatingChips(uiState, config.enabledMetrics, lang)
                    val shown = if (config.compactMode) metricChips.take(3) else metricChips

                    FlowRow(
                        modifier = Modifier.padding((8 * scale).dp),
                        horizontalArrangement = Arrangement.spacedBy((5 * scale).dp),
                        verticalArrangement = Arrangement.spacedBy((5 * scale).dp)
                    ) {
                        shown.forEach { item ->
                            when (item) {
                                is FloatingChipItem.Single -> {
                                    Column(
                                        modifier = Modifier
                                            .background(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape((8 * scale).dp)
                                            )
                                            .padding(horizontal = (7 * scale).dp, vertical = (4 * scale).dp)
                                    ) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = (9.5f * scale).sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = item.value,
                                            style = MonoMetricSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (11f * scale).sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                is FloatingChipItem.ThreeRows -> {
                                    Column(
                                        modifier = Modifier
                                            .background(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape((8 * scale).dp)
                                            )
                                            .padding(horizontal = (8 * scale).dp, vertical = (5 * scale).dp)
                                    ) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = (9.5f * scale).sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        item.rows.forEach { (rowName, rowVal) ->
                                            Row(
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = rowName,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = (10f * scale).sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.width((10 * scale).dp))
                                                Text(
                                                    text = rowVal,
                                                    style = MonoMetricSmall.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = (10.5f * scale).sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isControlsVisible) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size((22 * scale).dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                isControlsVisible = false
                                onClose()
                            }
                            .testTag("floating_monitor_close"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size((13 * scale).dp)
                        )
                    }
                }
            }
        }
    }
}

private fun buildFloatingChips(
    state: DeviceInfoUiState,
    enabled: Set<FloatingMetric>,
    lang: LanguagePreference
): List<FloatingChipItem> {
    val list = mutableListOf<FloatingChipItem>()
    if (FloatingMetric.PERFORMANCE in enabled) {
        val ramPct = state.ramInfo?.let { "${it.usedPercent.toInt()}%" } ?: "--%"
        val gpuPct = state.gpuUsagePercent?.let { "$it%" } ?: "N/A"
        val cpuPct = state.cpuUsagePercent?.let { "$it%" } ?: "N/A"
        list.add(
            FloatingChipItem.ThreeRows(
                label = FloatingMetric.PERFORMANCE.localizedShortChipLabel(lang),
                rows = listOf(
                    "RAM" to ramPct,
                    "GPU" to gpuPct,
                    "CPU" to cpuPct
                )
            )
        )
    }
    if (FloatingMetric.RAM in enabled) {
        val ram = state.ramInfo
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.RAM.localizedShortChipLabel(lang),
                if (ram != null) "${ram.usedPercent.toInt()}% (${FormatUtils.formatBytes(ram.usedBytes)})" else "--"
            )
        )
    }
    if (FloatingMetric.STORAGE in enabled) {
        val free = state.storageResult?.internalVolume?.freeBytes
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.STORAGE.localizedShortChipLabel(lang),
                if (free != null) FormatUtils.formatBytes(free) else "--"
            )
        )
    }
    if (FloatingMetric.BATTERY_PCT in enabled) {
        val pct = state.batteryInfo?.levelPercent
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.BATTERY_PCT.localizedShortChipLabel(lang),
                if (pct != null) "$pct%" else "--"
            )
        )
    }
    if (FloatingMetric.BATTERY_TEMP in enabled) {
        val temp = state.batteryInfo?.temperatureC
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.BATTERY_TEMP.localizedShortChipLabel(lang),
                if (temp != null) String.format(Locale.getDefault(), "%.1f°C", temp) else "--"
            )
        )
    }
    if (FloatingMetric.BATTERY_VOLT in enabled) {
        val volt = state.batteryInfo?.voltageMv
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.BATTERY_VOLT.localizedShortChipLabel(lang),
                if (volt != null) "$volt mV" else "--"
            )
        )
    }
    if (FloatingMetric.BATTERY_CURRENT in enabled) {
        val cur = state.batteryInfo?.currentNowMa
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.BATTERY_CURRENT.localizedShortChipLabel(lang),
                if (cur != null) "$cur mA" else "N/A"
            )
        )
    }
    if (FloatingMetric.CPU_FREQ in enabled) {
        val maxKhz = state.cpuInfo?.cores?.mapNotNull { it.currentFreqKhz }?.maxOrNull()
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.CPU_FREQ.localizedShortChipLabel(lang),
                FormatUtils.formatFreqKhz(maxKhz)
            )
        )
    }
    if (FloatingMetric.NETWORK in enabled) {
        val net = state.networkInfo
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.NETWORK.localizedShortChipLabel(lang),
                if (net != null) {
                    "↓${FormatUtils.formatSpeedBps(net.downloadSpeedBps)}  ↑${FormatUtils.formatSpeedBps(net.uploadSpeedBps)}"
                } else "--"
            )
        )
    }
    if (FloatingMetric.FPS in enabled) {
        list.add(
            FloatingChipItem.Single(
                FloatingMetric.FPS.localizedShortChipLabel(lang),
                "${state.fpsValue} fps"
            )
        )
    }
    return list
}
