package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FloatingMetric
import com.example.ui.DeviceInfoUiState
import com.example.ui.i18n.LanguagePreference
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.localizedLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.MonoMetricMedium
import com.example.ui.theme.ThemePreference

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    uiState: DeviceInfoUiState,
    onDismiss: () -> Unit,
    onLanguageChange: (LanguagePreference) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onRefreshIntervalChange: (Long) -> Unit,
    onToggleFloating: (Boolean) -> Unit,
    onFloatingScaleChange: (Float) -> Unit,
    onToggleFloatingMetric: (FloatingMetric) -> Unit
) {
    val prefs = uiState.preferences
    val lang = LocalAppLanguage.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                tr("Cài đặt ứng dụng", "App Settings"),
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                tr("Ngôn ngữ (Language)", "Language"),
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.languagePreference == LanguagePreference.VI,
                    onClick = { onLanguageChange(LanguagePreference.VI) },
                    label = { Text("Tiếng Việt") },
                    modifier = Modifier.testTag("lang_vi")
                )
                FilterChip(
                    selected = prefs.languagePreference == LanguagePreference.EN,
                    onClick = { onLanguageChange(LanguagePreference.EN) },
                    label = { Text("English") },
                    modifier = Modifier.testTag("lang_en")
                )
            }

            HorizontalDivider()

            Text(
                tr("Giao diện (Theme)", "Appearance (Theme)"),
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.themePreference == ThemePreference.LIGHT,
                    onClick = { onThemeChange(ThemePreference.LIGHT) },
                    label = { Text(tr("Sáng", "Light")) },
                    modifier = Modifier.testTag("theme_light")
                )
                FilterChip(
                    selected = prefs.themePreference == ThemePreference.DARK,
                    onClick = { onThemeChange(ThemePreference.DARK) },
                    label = { Text(tr("Tối", "Dark")) },
                    modifier = Modifier.testTag("theme_dark")
                )
                FilterChip(
                    selected = prefs.themePreference == ThemePreference.SYSTEM,
                    onClick = { onThemeChange(ThemePreference.SYSTEM) },
                    label = { Text(tr("Hệ thống", "System")) },
                    modifier = Modifier.testTag("theme_system")
                )
            }

            HorizontalDivider()

            Text(
                tr("Tần suất cập nhật thông số trực tiếp", "Live Telemetry Refresh Rate"),
                style = MaterialTheme.typography.titleSmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    1000L to tr("1 giây", "1 sec"),
                    1500L to tr("1.5 giây", "1.5 sec"),
                    3000L to tr("3 giây", "3 sec")
                ).forEach { (ms, label) ->
                    FilterChip(
                        selected = prefs.refreshIntervalMs == ms,
                        onClick = { onRefreshIntervalChange(ms) },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("Giám sát nổi (Chạy ngầm)", "Floating Monitor (Background)"),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        tr(
                            "Hiển thị thông số nổi ngay cả khi thoát ra màn hình chính",
                            "Keep floating metrics visible over home screen & other apps"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = prefs.floatingConfig.enabled,
                    onCheckedChange = onToggleFloating
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Kích thước giám sát nổi", "Floating Monitor Size"),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "${(prefs.floatingConfig.scaleFactor * 100).toInt()}%",
                    style = MonoMetricMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = prefs.floatingConfig.scaleFactor,
                onValueChange = onFloatingScaleChange,
                valueRange = 0.75f..1.4f
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FloatingMetric.entries.forEach { metric ->
                    FilterChip(
                        selected = metric in prefs.floatingConfig.enabledMetrics,
                        onClick = { onToggleFloatingMetric(metric) },
                        label = { Text(metric.localizedLabel(lang)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tr(
                    "Device Info • Thông tin kỹ thuật, cảm biến, lưu trữ và kiểm tra phần cứng Android.",
                    "Device Info • Hardware specs, system telemetry, storage analyzer, sensors & diagnostics."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
