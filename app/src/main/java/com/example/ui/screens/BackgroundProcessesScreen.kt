package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.data.model.BackgroundFilter
import com.example.data.model.BackgroundProcessInfo
import com.example.data.model.BackgroundProcessState
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackgroundProcessesScreen(
    uiState: DeviceInfoUiState,
    onRefresh: () -> Unit,
    onFilterChange: (BackgroundFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onStopSingle: (packageName: String, appName: String) -> Unit,
    onStopAllBackground: () -> Unit,
    onDismissActionMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scan = uiState.backgroundScan
    val ram = uiState.ramInfo

    val filteredProcesses = remember(
        scan,
        uiState.backgroundFilter,
        uiState.backgroundSearchQuery
    ) {
        val list = scan?.processes.orEmpty()
        val q = uiState.backgroundSearchQuery.trim().lowercase()
        list.filter { proc ->
            val matchesFilter = when (uiState.backgroundFilter) {
                BackgroundFilter.ACTIVE_USER -> !proc.isSystemApp && proc.state.isActiveBackground
                BackgroundFilter.ACTIVE_ALL -> proc.state.isActiveBackground
                BackgroundFilter.STOPPED -> proc.state == BackgroundProcessState.FORCE_STOPPED
            }
            val matchesQuery = q.isEmpty() ||
                proc.appName.lowercase().contains(q) ||
                proc.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val openAppForceStopSettings: (String) -> Unit = { pkg ->
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", pkg, null)
        }
        runCatching { context.startActivity(intent) }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .testTag("background_processes_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. RAM Overview & Quick Stop All Action
            item {
                TelemetrySectionCard(
                    title = tr("Tiến trình & Tác vụ chạy ngầm", "Background Tasks & Processes"),
                    icon = Icons.Rounded.Memory,
                    subtitle = ram?.let {
                        tr("RAM đang dùng:", "RAM In Use:") +
                            " ${FormatUtils.formatBytes(it.usedBytes)} / ${FormatUtils.formatBytes(it.totalBytes)} (${it.usedPercent.toInt()}%)"
                    },
                    trailingAction = {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("refresh_background_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = tr("Làm mới", "Refresh")
                            )
                        }
                    }
                ) {
                    if (ram != null) {
                        MetricProgressBar(
                            progress = ram.usedPercent / 100f,
                            color = if (ram.usedPercent > 85f) StatusWarn else MaterialTheme.colorScheme.primary,
                            height = 9.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (scan != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryCountPill(
                                label = tr("Người dùng (Mở)", "User Active"),
                                count = scan.activeUserCount,
                                color = StatusInfo,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryCountPill(
                                label = tr("Hệ thống", "System Active"),
                                count = scan.activeSystemCount,
                                color = StatusWarn,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryCountPill(
                                label = tr("Đã buộc dừng", "Force Stopped"),
                                count = scan.forceStoppedCount,
                                color = StatusPass,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = onStopAllBackground,
                        enabled = !uiState.backgroundLoading && (scan?.activeUserCount ?: 0) > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stop_all_background_button")
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr("Dừng các tiến trình nền người dùng", "Stop User Background Processes"))
                    }

                    if (uiState.backgroundLoading && scan != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // 2. Immediate Inline Feedback Banner after Stop action
            item {
                AnimatedVisibility(visible = !uiState.backgroundActionMessage.isNullOrBlank()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("background_action_feedback_card"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = uiState.backgroundActionMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissActionMessage,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = tr("Đóng", "Dismiss"),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            uiState.backgroundActionPackage?.let { pkg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { openAppForceStopSettings(pkg) }) {
                                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("Mở Buộc dừng hệ thống", "Open Force Stop"))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Usage Access Prompt (if not yet granted)
            if (scan != null && !scan.hasUsageAccess) {
                item {
                    TelemetrySectionCard(
                        title = tr("Cấp quyền Dữ liệu sử dụng để quét chuẩn xác", "Grant Usage Access for Accurate Scan"),
                        icon = Icons.Rounded.Security,
                        accentColor = StatusWarn
                    ) {
                        Text(
                            text = tr(
                                "Android ẩn danh sách tiến trình chi tiết của các ứng dụng khác. Cấp quyền \"Truy cập dữ liệu sử dụng\" để chỉ quét đúng những app thực sự đang chạy hoặc hoạt động nền trong 60 phút qua.",
                                "Android hides other apps' detailed processes by default. Grant \"Usage Access\" so Device Info accurately detects active foreground services and apps used in the last 60 minutes."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("grant_usage_access_button")
                        ) {
                            Text(tr("Mở cài đặt Truy cập dữ liệu sử dụng", "Open Usage Access Settings"))
                        }
                    }
                }
            }

            // 4. Android Limitation Note
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = tr(
                                "Chỉ hiển thị các ứng dụng thực sự đang chạy dịch vụ nền hoặc vừa hoạt động trong 60 phút qua (loại bỏ các app không dùng đến). Với dịch vụ bền bỉ hoặc Android 14+, bấm \"Buộc dừng\" để dừng triệt để trong Cài đặt hệ thống.",
                                "Only shows apps with active services, live processes, or activity in the last 60 minutes (unused apps excluded). For persistent services or Android 14+, tap \"Force Stop\" in System App Info."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 5. Search & Filter Chips WITH App Counts
            item {
                val userCount = scan?.activeUserCount ?: 0
                val allCount = scan?.activeAllCount ?: 0
                val stoppedCount = scan?.forceStoppedCount ?: 0

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uiState.backgroundSearchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("background_search_input"),
                        placeholder = { Text(tr("Tìm ứng dụng đang chạy ngầm...", "Search background apps...")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.backgroundSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("Xóa", "Clear"))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = uiState.backgroundFilter == BackgroundFilter.ACTIVE_USER,
                            onClick = { onFilterChange(BackgroundFilter.ACTIVE_USER) },
                            modifier = Modifier.testTag("filter_bg_active_user"),
                            label = {
                                Text(tr("Người dùng đang mở ($userCount)", "User Active ($userCount)"))
                            }
                        )
                        FilterChip(
                            selected = uiState.backgroundFilter == BackgroundFilter.ACTIVE_ALL,
                            onClick = { onFilterChange(BackgroundFilter.ACTIVE_ALL) },
                            modifier = Modifier.testTag("filter_bg_active_all"),
                            label = {
                                Text(tr("Tất cả (gồm hệ thống) ($allCount)", "All Active ($allCount)"))
                            }
                        )
                        FilterChip(
                            selected = uiState.backgroundFilter == BackgroundFilter.STOPPED,
                            onClick = { onFilterChange(BackgroundFilter.STOPPED) },
                            modifier = Modifier.testTag("filter_bg_stopped"),
                            label = {
                                Text(tr("Đã buộc dừng ($stoppedCount)", "Force Stopped ($stoppedCount)"))
                            }
                        )
                    }
                }
            }

            if (uiState.backgroundLoading && scan == null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(tr("Đang quét tiến trình chạy ngầm...", "Scanning background tasks..."))
                    }
                }
            } else if (filteredProcesses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = if (scan != null && !scan.hasUsageAccess && uiState.backgroundFilter != BackgroundFilter.STOPPED) {
                                tr(
                                    "Chưa phát hiện thêm app ngoài vì chưa cấp quyền Truy cập dữ liệu sử dụng (hoặc hiện không có app nào chạy nền).",
                                    "No external background apps detected yet. Grant Usage Access above or check again after opening other apps."
                                )
                            } else {
                                tr(
                                    "Không có ứng dụng nào phù hợp với bộ lọc hiện tại.",
                                    "No applications match the current filter."
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(filteredProcesses, key = { it.packageName }) { proc ->
                    BackgroundProcessCard(
                        proc = proc,
                        onStopSingle = { onStopSingle(proc.packageName, proc.appName) },
                        onOpenForceStopSettings = { openAppForceStopSettings(proc.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCountPill(
    label: String,
    count: Int,
    color: Color,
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$count",
            style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundProcessCard(
    proc: BackgroundProcessInfo,
    onStopSingle: () -> Unit,
    onOpenForceStopSettings: () -> Unit
) {
    val (statusLabel, statusColor) = when (proc.state) {
        BackgroundProcessState.FOREGROUND_SERVICE -> tr("Dịch vụ nền đang chạy", "Foreground Service") to StatusWarn
        BackgroundProcessState.RUNNING_PROCESS -> tr("Tiến trình đang chạy", "Running Process") to StatusInfo
        BackgroundProcessState.RECENTLY_ACTIVE -> tr("Hoạt động gần đây", "Recently Active") to StatusInfo
        BackgroundProcessState.NOT_STOPPED -> tr("Không hoạt động", "Idle") to MaterialTheme.colorScheme.secondary
        BackgroundProcessState.FORCE_STOPPED -> tr("Đã buộc dừng", "Force Stopped") to StatusPass
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackgroundAppIcon(drawable = proc.icon, name = proc.appName, size = 42)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = proc.appName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = proc.packageName,
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (proc.memoryPssBytes != null) {
                    Text(
                        text = FormatUtils.formatBytes(proc.memoryPssBytes),
                        style = MonoMetricSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPillBadge(text = statusLabel, color = statusColor)
                if (proc.isSystemApp) {
                    StatusPillBadge(text = tr("Hệ thống", "System"), color = StatusWarn)
                }
                if (proc.pid != null) {
                    StatusPillBadge(text = "PID ${proc.pid}", color = StatusInfo)
                }
                if (proc.lastActiveTimeMs != null) {
                    StatusPillBadge(
                        text = FormatUtils.formatDateTime(proc.lastActiveTimeMs),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (proc.state != BackgroundProcessState.FORCE_STOPPED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onStopSingle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stop_bg_${proc.packageName}")
                    ) {
                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (proc.isCurrentApp) tr("Tắt dịch vụ", "Stop Services")
                            else tr("Dừng nền", "Stop Bg")
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenForceStopSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("force_stop_${proc.packageName}")
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(tr("Buộc dừng", "Force Stop"))
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundAppIcon(drawable: Drawable?, name: String, size: Int) {
    val bitmap = remember(drawable) {
        drawable?.let {
            runCatching {
                if (it is BitmapDrawable && it.bitmap != null) {
                    it.bitmap
                } else {
                    val w = it.intrinsicWidth.coerceIn(48, 128)
                    val h = it.intrinsicHeight.coerceIn(48, 128)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    it.setBounds(0, 0, canvas.width, canvas.height)
                    it.draw(canvas)
                    bmp
                }
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = name,
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = name)
        }
    }
}
