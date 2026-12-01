package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.data.model.AppFilter
import com.example.data.model.AppSort
import com.example.data.model.InstalledAppInfo
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.KeyValueRow
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppManagerScreen(
    uiState: DeviceInfoUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (AppFilter) -> Unit,
    onSortChange: (AppSort) -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showAnalysisSheet by remember { mutableStateOf(false) }
    var selectedApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filteredApps = remember(
        uiState.apps,
        uiState.appSearchQuery,
        uiState.appFilter,
        uiState.appSort
    ) {
        val base = uiState.apps.filter { app ->
            val matchesFilter = when (uiState.appFilter) {
                AppFilter.ALL -> true
                AppFilter.USER -> !app.isSystemApp
                AppFilter.SYSTEM -> app.isSystemApp
            }
            val q = uiState.appSearchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
        when (uiState.appSort) {
            AppSort.NAME_ASC -> base.sortedBy { it.appName.lowercase() }
            AppSort.SIZE_DESC -> base.sortedByDescending { it.apkSizeBytes }
            AppSort.TARGET_SDK_DESC -> base.sortedByDescending { it.targetSdk }
            AppSort.UPDATED_DESC -> base.sortedByDescending { it.lastUpdateTimeMs }
        }
    }

    if (showAnalysisSheet && uiState.appAnalysis != null) {
        val summary = uiState.appAnalysis
        ModalBottomSheet(onDismissRequest = { showAnalysisSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("Phân tích danh sách ứng dụng", "Application Analysis"), style = MaterialTheme.typography.titleLarge)
                KeyValueRow(tr("Tổng số ứng dụng hiển thị", "Total Listed Apps"), "${summary.totalCount}", monospaceValue = true)
                KeyValueRow(tr("Ứng dụng người dùng", "User Apps"), "${summary.userCount}", monospaceValue = true)
                KeyValueRow(tr("Ứng dụng hệ thống", "System Apps"), "${summary.systemCount}", monospaceValue = true)
                KeyValueRow(tr("Hỗ trợ 64-bit", "64-bit Capable"), "${summary.sixtyFourBitCount}", monospaceValue = true)
                KeyValueRow(tr("Chỉ 32-bit", "32-bit Only"), "${summary.thirtyTwoBitCount}", monospaceValue = true)
                KeyValueRow(tr("Tổng dung lượng gói APK", "Total APK Size"), FormatUtils.formatBytes(summary.totalApkSizeBytes), monospaceValue = true)

                Text(tr("Phân bổ theo Target API Level:", "Distribution by Target API Level:"), style = MaterialTheme.typography.titleSmall)
                summary.targetSdkBuckets.forEach { (apiLabel, count) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(apiLabel, style = MonoMetricSmall, modifier = Modifier.width(68.dp))
                        MetricProgressBar(
                            progress = count.toFloat() / summary.totalCount.coerceAtLeast(1),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("$count", style = MonoMetricSmall)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    selectedApp?.let { app ->
        ModalBottomSheet(onDismissRequest = { selectedApp = null }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppDrawableIcon(drawable = app.icon, name = app.appName, size = 48)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                app.packageName,
                                style = MonoMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                if (launch != null) {
                                    context.startActivity(launch)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("Mở", "Open"))
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("Cài đặt", "Settings"))
                        }
                        if (!app.isSystemApp && app.packageName != context.packageName) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DELETE).apply {
                                        data = Uri.fromParts("package", app.packageName, null)
                                    }
                                    context.startActivity(intent)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr("Gỡ", "Uninstall"))
                            }
                        }
                    }
                }
                item {
                    KeyValueRow(tr("Phiên bản", "Version"), "${app.versionName} (${app.versionCode})", monospaceValue = true, onCopied = onCopied)
                    KeyValueRow("Target SDK", "API ${app.targetSdk}", monospaceValue = true, onCopied = onCopied)
                    KeyValueRow("Min SDK", if (app.minSdk > 0) "API ${app.minSdk}" else "N/A", monospaceValue = true, onCopied = onCopied)
                    KeyValueRow(tr("Kiến trúc", "Architecture"), if (app.is64Bit) "64-bit" else "32-bit", onCopied = onCopied)
                    KeyValueRow(tr("Dung lượng APK", "APK Size"), FormatUtils.formatBytes(app.apkSizeBytes), monospaceValue = true, onCopied = onCopied)
                    KeyValueRow(tr("Loại ứng dụng", "App Type"), if (app.isSystemApp) tr("Hệ thống", "System") else tr("Người dùng", "User"), onCopied = onCopied)
                    KeyValueRow(tr("Cài đặt lần đầu", "Installed"), FormatUtils.formatDateTime(app.firstInstallTimeMs), onCopied = onCopied)
                    KeyValueRow(tr("Cập nhật gần nhất", "Updated"), FormatUtils.formatDateTime(app.lastUpdateTimeMs), showDivider = false, onCopied = onCopied)
                }
                item {
                    Text(
                        text = tr("Quyền yêu cầu", "Requested Permissions") + " (${app.permissions.size})",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                items(app.permissions.take(25)) { perm ->
                    Text(
                        text = perm.removePrefix("android.permission."),
                        style = MonoMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = tr("Quản lý ứng dụng", "App Manager") + " (${filteredApps.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = tr("Tìm kiếm, lọc hệ thống và xem kiến trúc 64-bit / API", "Search, filter system apps & inspect 64-bit / API"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showAnalysisSheet = true },
                            enabled = uiState.appAnalysis != null,
                            modifier = Modifier.testTag("app_analyze_button")
                        ) {
                            Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Phân tích", "Analyze"))
                        }
                    }

                    OutlinedTextField(
                        value = uiState.appSearchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_search_input"),
                        placeholder = { Text(tr("Tìm theo tên ứng dụng hoặc package...", "Search by app name or package...")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.appSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("Xóa", "Clear"))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = uiState.appFilter == AppFilter.ALL,
                                onClick = { onFilterChange(AppFilter.ALL) },
                                label = { Text(tr("Tất cả", "All")) }
                            )
                            FilterChip(
                                selected = uiState.appFilter == AppFilter.USER,
                                onClick = { onFilterChange(AppFilter.USER) },
                                label = { Text(tr("Người dùng", "User")) }
                            )
                            FilterChip(
                                selected = uiState.appFilter == AppFilter.SYSTEM,
                                onClick = { onFilterChange(AppFilter.SYSTEM) },
                                label = { Text(tr("Hệ thống", "System")) }
                            )
                        }

                        Box {
                            TextButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.Rounded.Sort, contentDescription = tr("Sắp xếp", "Sort"), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr("Sắp xếp", "Sort"))
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(tr("Tên A-Z", "Name A-Z")) },
                                    onClick = { onSortChange(AppSort.NAME_ASC); sortMenuExpanded = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Dung lượng APK", "APK Size")) },
                                    onClick = { onSortChange(AppSort.SIZE_DESC); sortMenuExpanded = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Target API cao nhất", "Highest Target API")) },
                                    onClick = { onSortChange(AppSort.TARGET_SDK_DESC); sortMenuExpanded = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Cập nhật gần nhất", "Recently Updated")) },
                                    onClick = { onSortChange(AppSort.UPDATED_DESC); sortMenuExpanded = false }
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.appsLoading) {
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
                        Text(tr("Đang tải danh sách ứng dụng...", "Loading installed apps..."))
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedApp = app },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppDrawableIcon(drawable = app.icon, name = app.appName, size = 44)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPillBadge(
                                        text = "v${app.versionName} • API ${app.targetSdk}",
                                        color = StatusInfo
                                    )
                                    StatusPillBadge(
                                        text = if (app.is64Bit) "64-bit" else "32-bit",
                                        color = if (app.is64Bit) StatusPass else StatusWarn
                                    )
                                }
                            }
                            if (app.apkSizeBytes > 0L) {
                                Text(
                                    text = FormatUtils.formatBytes(app.apkSizeBytes),
                                    style = MonoMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppDrawableIcon(drawable: Drawable?, name: String, size: Int) {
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
