package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.collector.FormatUtils
import com.example.data.model.AnalyzedFileItem
import com.example.data.model.FileCategory
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.DonutChart
import com.example.ui.components.DonutSegment
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.TelemetrySectionCard
import com.example.ui.i18n.LanguagePreference
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.tr
import com.example.ui.i18n.trText
import com.example.ui.theme.ChartColors
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.MonoMetricSmall
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusWarn

private enum class StorageSubTab {
    CATEGORIES,
    REDUNDANT,
    LARGE,
    RECENT,
    DUPLICATES;

    fun localizedLabel(lang: LanguagePreference): String = when (this) {
        CATEGORIES -> trText(lang, "Phân loại", "Categories")
        REDUNDANT -> trText(lang, "Dư thừa", "Redundant")
        LARGE -> trText(lang, "Tệp lớn (>10MB)", "Large (>10MB)")
        RECENT -> trText(lang, "Gần đây (7 ngày)", "Recent (7d)")
        DUPLICATES -> trText(lang, "Trùng lặp", "Duplicates")
    }
}

private fun FileCategory.localizedLabel(lang: LanguagePreference): String = when (this) {
    FileCategory.IMAGES -> trText(lang, "Hình ảnh", "Images")
    FileCategory.VIDEOS -> trText(lang, "Video", "Videos")
    FileCategory.DOCUMENTS -> trText(lang, "Tài liệu", "Documents")
    FileCategory.APK -> "APK"
    FileCategory.AUDIO -> trText(lang, "Âm thanh", "Audio")
    FileCategory.OTHERS -> trText(lang, "Các dữ liệu khác", "Others")
}

@Composable
fun StorageAnalysisScreen(
    uiState: DeviceInfoUiState,
    onPickFolderUri: (android.net.Uri?) -> Unit,
    onDeleteFile: (AnalyzedFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val result = uiState.storageResult
    var activeSubTab by remember { mutableStateOf(StorageSubTab.CATEGORIES) }
    var pendingDelete by remember { mutableStateOf<AnalyzedFileItem?>(null) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onPickFolderUri(uri)
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(tr("Xác nhận xóa tệp?", "Confirm File Deletion?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${tr("Tên tệp", "File name")}: ${item.name}", fontWeight = FontWeight.SemiBold)
                    Text("${tr("Đường dẫn", "Path")}: ${item.relativePath}", style = MaterialTheme.typography.bodySmall)
                    Text("${tr("Dung lượng", "Size")}: ${FormatUtils.formatBytes(item.sizeBytes)}", style = MonoMetricSmall)
                    Text(
                        tr(
                            "Thao tác này sẽ xóa vĩnh viễn tệp được chọn và không thể hoàn tác.",
                            "This permanently deletes the selected file and cannot be undone."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusFail
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteFile(item)
                        pendingDelete = null
                    }
                ) {
                    Text(tr("Xóa tệp", "Delete"), color = StatusFail)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(tr("Hủy", "Cancel"))
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (result != null) {
                item {
                    val vol = result.internalVolume
                    TelemetrySectionCard(
                        title = tr("Dung lượng bộ nhớ trong", "Internal Storage"),
                        icon = Icons.Rounded.SdStorage,
                        subtitle = "${tr("Tổng", "Total")} ${FormatUtils.formatBytes(vol.totalBytes)} • ${tr("Trống", "Free")} ${FormatUtils.formatBytes(vol.freeBytes)}"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${tr("Đã sử dụng", "Used")} ${FormatUtils.formatBytes(vol.usedBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${vol.usedPercent.toInt()}%",
                                style = MonoMetricMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MetricProgressBar(
                            progress = vol.usedPercent / 100f,
                            color = if (vol.usedPercent > 88f) StatusWarn else MaterialTheme.colorScheme.primary,
                            height = 10.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_storage_folder_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr("Chọn thư mục để phân tích sâu (SAF)", "Select Folder for Deep Analysis (SAF)"))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${tr("Phạm vi đang quét", "Scanned scope")}: ${result.scannedFolderName ?: tr("Bộ nhớ ứng dụng", "App Storage")} (${result.totalScannedCount} ${tr("tệp", "files")} • ${FormatUtils.formatBytes(result.totalScannedBytes)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (result.isScanning) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(tr("Đang phân tích tệp và kiểm tra bản sao SHA-256...", "Analyzing files & checking SHA-256 duplicates..."))
                        }
                    }
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(StorageSubTab.entries) { subTab ->
                            FilterChip(
                                selected = activeSubTab == subTab,
                                onClick = { activeSubTab = subTab },
                                label = { Text(subTab.localizedLabel(lang)) }
                            )
                        }
                    }
                }

                when (activeSubTab) {
                    StorageSubTab.CATEGORIES -> {
                        item {
                            TelemetrySectionCard(
                                title = tr("Biểu đồ phân loại dữ liệu", "Storage Category Breakdown"),
                                icon = Icons.Rounded.PieChart
                            ) {
                                val segments = result.categories.mapIndexed { idx, cat ->
                                    DonutSegment(
                                        label = cat.category.localizedLabel(lang),
                                        value = cat.totalBytes.toFloat(),
                                        color = ChartColors[idx % ChartColors.size]
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DonutChart(
                                        segments = segments,
                                        centerTitle = "${result.totalScannedCount}",
                                        centerSubtitle = tr("Tệp đã quét", "Files"),
                                        size = 132.dp,
                                        strokeWidth = 16.dp
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        result.categories.forEachIndexed { idx, cat ->
                                            val dotColor = ChartColors[idx % ChartColors.size]
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(dotColor)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "${cat.category.localizedLabel(lang)} (${cat.fileCount})",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Text(
                                                    text = FormatUtils.formatBytes(cat.totalBytes),
                                                    style = MonoMetricSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    StorageSubTab.REDUNDANT -> {
                        item {
                            Text(
                                text = tr(
                                    "Tệp dư thừa / Tệp tạm / Rỗng (${result.redundantFiles.size} mục)",
                                    "Redundant / Temp / Empty Files (${result.redundantFiles.size})"
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (result.redundantFiles.isEmpty()) {
                            item {
                                EmptyStorageTip(tr("Không phát hiện tệp dư thừa trong phạm vi đã quét.", "No redundant files detected in the scanned scope."))
                            }
                        } else {
                            items(result.redundantFiles, key = { it.uriString }) { file ->
                                AnalyzedFileRow(
                                    item = file,
                                    badgeText = file.redundantReason,
                                    onRequestDelete = { pendingDelete = file }
                                )
                            }
                        }
                    }

                    StorageSubTab.LARGE -> {
                        item {
                            Text(
                                text = tr(
                                    "Tệp lớn hơn 10 MB (${result.largeFiles.size} tệp)",
                                    "Files Larger Than 10 MB (${result.largeFiles.size})"
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (result.largeFiles.isEmpty()) {
                            item {
                                EmptyStorageTip(
                                    tr(
                                        "Không có tệp nào lớn hơn 10 MB trong thư mục hiện tại. Hãy chọn thư mục Tải xuống (Downloads) để kiểm tra.",
                                        "No files over 10 MB in the current folder. Pick your Downloads folder to scan larger files."
                                    )
                                )
                            }
                        } else {
                            items(result.largeFiles, key = { it.uriString }) { file ->
                                AnalyzedFileRow(
                                    item = file,
                                    badgeText = file.category.localizedLabel(lang),
                                    onRequestDelete = { pendingDelete = file }
                                )
                            }
                        }
                    }

                    StorageSubTab.RECENT -> {
                        item {
                            Text(
                                text = tr(
                                    "Tệp tạo hoặc sửa trong 7 ngày qua (${result.recentFiles.size} tệp)",
                                    "Files Created or Modified in Last 7 Days (${result.recentFiles.size})"
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (result.recentFiles.isEmpty()) {
                            item {
                                EmptyStorageTip(tr("Không có tệp nào được cập nhật trong 7 ngày qua.", "No files modified in the last 7 days."))
                            }
                        } else {
                            items(result.recentFiles, key = { it.uriString }) { file ->
                                AnalyzedFileRow(
                                    item = file,
                                    badgeText = FormatUtils.formatDateTime(file.lastModifiedMs),
                                    onRequestDelete = { pendingDelete = file }
                                )
                            }
                        }
                    }

                    StorageSubTab.DUPLICATES -> {
                        item {
                            Text(
                                text = tr(
                                    "Nhóm tệp trùng lặp nội dung SHA-256 (${result.duplicateGroups.size} nhóm)",
                                    "SHA-256 Content Duplicate Groups (${result.duplicateGroups.size})"
                                ),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        if (result.duplicateGroups.isEmpty()) {
                            item {
                                EmptyStorageTip(tr("Không phát hiện tệp trùng lặp nội dung trong phạm vi đã quét.", "No content-identical duplicate files found."))
                            }
                        } else {
                            items(result.duplicateGroups, key = { "${it.hashHex}_${it.sizeBytes}" }) { group ->
                                TelemetrySectionCard(
                                    title = "${tr("Nhóm trùng lặp", "Duplicate Group")} • ${FormatUtils.formatBytes(group.sizeBytes)}",
                                    icon = Icons.Rounded.SdStorage,
                                    accentColor = StatusWarn,
                                    subtitle = "SHA-256: ${group.hashHex}… • ${group.files.size} " + tr("bản sao", "copies")
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        group.files.forEach { file ->
                                            AnalyzedFileRow(
                                                item = file,
                                                badgeText = null,
                                                onRequestDelete = { pendingDelete = file }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyzedFileRow(
    item: AnalyzedFileItem,
    badgeText: String?,
    onRequestDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.relativePath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FormatUtils.formatBytes(item.sizeBytes),
                    style = MonoMetricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!badgeText.isNullOrBlank()) {
                    Text(
                        text = "• $badgeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (item.canDelete) {
            IconButton(onClick = onRequestDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = tr("Xóa ${item.name}", "Delete ${item.name}"),
                    tint = StatusFail
                )
            }
        }
    }
}

@Composable
private fun EmptyStorageTip(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
