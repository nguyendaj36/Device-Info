package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppTab
import com.example.ui.DeviceInfoUiState
import com.example.ui.DeviceInfoViewModel
import com.example.ui.components.FloatingMonitorOverlay
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.localizedTitle
import com.example.ui.i18n.tr
import com.example.ui.i18n.trText
import com.example.ui.screens.AppManagerScreen
import com.example.ui.screens.BackgroundProcessesScreen
import com.example.ui.screens.BatteryScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.CpuGpuScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceScreen
import com.example.ui.screens.HardwareTestsScreen
import com.example.ui.screens.LocationScreen
import com.example.ui.screens.NetworkScreen
import com.example.ui.screens.SensorsScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.StorageAnalysisScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.screens.ThermalScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.DeviceInfoTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: DeviceInfoViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalAppLanguage provides uiState.preferences.languagePreference) {
                DeviceInfoTheme(themePreference = uiState.preferences.themePreference) {
                    DeviceInfoApp(
                        uiState = uiState,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceInfoApp(
    uiState: DeviceInfoUiState,
    viewModel: DeviceInfoViewModel
) {
    val tabs = AppTab.entries
    val lang = LocalAppLanguage.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Sync overlay permission & foreground service whenever returning from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOverlayPermissionAndSyncService()
                viewModel.refreshBackgroundProcesses()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep ViewModel selectedTab synced with HorizontalPager
    LaunchedEffect(pagerState.currentPage) {
        viewModel.selectTab(tabs[pagerState.currentPage])
    }

    // Back press returns to Dashboard when on secondary tabs
    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    // Show feedback snackbar
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (uiState.showOverlayPermissionDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissOverlayPermissionDialog,
            title = {
                Text(tr("Cấp quyền hiển thị trên ứng dụng khác", "Allow Display Over Other Apps"))
            },
            text = {
                Text(
                    tr(
                        "Để khung Giám sát nổi tiếp tục chạy ngầm và hiển thị khi bạn thoát ra ngoài màn hình chính hoặc mở ứng dụng khác, vui lòng cho phép Device Info quyền \"Hiển thị trên ứng dụng khác\".",
                        "To keep the Floating Monitor visible over your home screen and other apps after exiting, please allow \"Display over other apps\" for Device Info."
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissOverlayPermissionDialog()
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text(tr("Mở cài đặt cấp quyền", "Open Settings"))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissOverlayPermissionDialog) {
                    Text(tr("Chỉ dùng trong app", "In-App Only"))
                }
            }
        )
    }

    // Live FPS tracker using Choreographer when Floating Monitor is enabled
    val floatingEnabled = uiState.preferences.floatingConfig.enabled
    DisposableEffect(floatingEnabled) {
        if (!floatingEnabled) return@DisposableEffect onDispose {}
        var frameCount = 0
        var lastWindowNs = System.nanoTime()
        val choreographer = Choreographer.getInstance()
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frameCount++
                val diff = frameTimeNanos - lastWindowNs
                if (diff >= 1_000_000_000L) {
                    val fps = ((frameCount * 1_000_000_000L) / diff).toInt().coerceIn(1, 240)
                    viewModel.updateFps(fps)
                    frameCount = 0
                    lastWindowNs = frameTimeNanos
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose {
            choreographer.removeFrameCallback(callback)
        }
    }

    if (uiState.showSettingsSheet) {
        SettingsSheet(
            uiState = uiState,
            onDismiss = { viewModel.toggleSettingsSheet(false) },
            onLanguageChange = viewModel::setLanguagePreference,
            onThemeChange = viewModel::setThemePreference,
            onRefreshIntervalChange = viewModel::setRefreshIntervalMs,
            onToggleFloating = viewModel::setFloatingEnabled,
            onFloatingScaleChange = viewModel::setFloatingScale,
            onToggleFloatingMetric = viewModel::toggleFloatingMetric
        )
    }

    val navigateToTab: (AppTab) -> Unit = { target ->
        val index = tabs.indexOf(target)
        if (index >= 0) {
            scope.launch { pagerState.animateScrollToPage(index) }
        }
    }

    val onCopied: (String) -> Unit = { label ->
        viewModel.showMessage(trText(lang, "Đã sao chép $label", "Copied $label"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeveloperBoard,
                                        contentDescription = "Device Info",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Device Info",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = tabs[pagerState.currentPage].localizedTitle(lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navigateToTab(AppTab.APPS) },
                                modifier = Modifier.testTag("top_search_apps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = tr("Tìm ứng dụng", "Search Apps")
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setFloatingEnabled(!floatingEnabled) },
                                modifier = Modifier.testTag("top_floating_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = tr("Bật hoặc tắt giám sát nổi", "Toggle Floating Monitor"),
                                    tint = if (floatingEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleSettingsSheet(true) },
                                modifier = Modifier.testTag("top_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = tr("Cài đặt", "Settings")
                                )
                            }
                        }
                    )

                    PrimaryScrollableTabRow(
                        selectedTabIndex = pagerState.currentPage,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        edgePadding = 12.dp
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val selected = pagerState.currentPage == index
                            Tab(
                                selected = selected,
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                                modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                                text = {
                                    Text(
                                        text = tab.localizedTitle(lang),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) { page ->
                when (tabs[page]) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        uiState = uiState,
                        onNavigateTab = navigateToTab,
                        onShowFloatingMonitor = { viewModel.setFloatingEnabled(true) }
                    )
                    AppTab.DEVICE -> DeviceScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.SYSTEM -> SystemScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.CPU_GPU -> CpuGpuScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.BATTERY -> BatteryScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.NETWORK -> NetworkScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.STORAGE -> StorageAnalysisScreen(
                        uiState = uiState,
                        onPickFolderUri = viewModel::analyzeStorageTree,
                        onDeleteFile = viewModel::deleteAnalyzedFile
                    )
                    AppTab.SENSORS -> SensorsScreen(
                        uiState = uiState,
                        onSearchChange = viewModel::updateSensorSearch,
                        onToggleSensorLive = viewModel::toggleSensorLive
                    )
                    AppTab.APPS -> AppManagerScreen(
                        uiState = uiState,
                        onSearchChange = viewModel::updateAppSearch,
                        onFilterChange = viewModel::updateAppFilter,
                        onSortChange = viewModel::updateAppSort,
                        onCopied = onCopied
                    )
                    AppTab.BACKGROUND -> BackgroundProcessesScreen(
                        uiState = uiState,
                        onRefresh = viewModel::refreshBackgroundProcesses,
                        onFilterChange = viewModel::updateBackgroundFilter,
                        onSearchChange = viewModel::updateBackgroundSearch,
                        onStopSingle = viewModel::stopSingleBackgroundApp,
                        onStopAllBackground = viewModel::stopAllBackgroundApps,
                        onDismissActionMessage = viewModel::clearBackgroundActionMessage
                    )
                    AppTab.TESTS -> HardwareTestsScreen(
                        uiState = uiState,
                        onOpenStorageTab = { navigateToTab(AppTab.STORAGE) },
                        onSetTestStatus = viewModel::setHardwareTestStatus,
                        observeSensor = viewModel::observeSensorFlow,
                        hasSensor = viewModel::hasSensor,
                        onShowMessage = viewModel::showMessage
                    )
                    AppTab.LOCATION -> LocationScreen(
                        uiState = uiState,
                        onRefreshLocation = viewModel::refreshLocationUpdates,
                        onCopied = onCopied
                    )
                    AppTab.CAMERA -> CameraScreen(
                        uiState = uiState,
                        onCopied = onCopied
                    )
                    AppTab.THERMAL -> ThermalScreen(uiState = uiState)
                    AppTab.TOOLS -> ToolsScreen(
                        uiState = uiState,
                        onLanguageChange = viewModel::setLanguagePreference,
                        onThemeChange = viewModel::setThemePreference,
                        onToggleFloating = viewModel::setFloatingEnabled,
                        onToggleFloatingCompact = viewModel::setFloatingCompact,
                        onFloatingScaleChange = viewModel::setFloatingScale,
                        onToggleFloatingMetric = viewModel::toggleFloatingMetric,
                        onToggleNotificationMonitor = viewModel::setNotificationMonitorEnabled,
                        onBuildReport = viewModel::buildDeviceReportText
                    )
                }
            }
        }

        FloatingMonitorOverlay(
            uiState = uiState,
            onClose = { viewModel.setFloatingEnabled(false) }
        )
    }
}
