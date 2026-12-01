package com.example.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.model.AppTab
import com.example.data.model.FloatingMetric
import com.example.data.model.HardwareTestId
import com.example.data.model.HardwareTestStatus

enum class LanguagePreference(val code: String, val displayName: String) {
    VI("vi", "Tiếng Việt"),
    EN("en", "English")
}

val LocalAppLanguage = staticCompositionLocalOf { LanguagePreference.VI }

@Composable
fun tr(vi: String, en: String): String {
    return if (LocalAppLanguage.current == LanguagePreference.EN) en else vi
}

fun trText(lang: LanguagePreference, vi: String, en: String): String {
    return if (lang == LanguagePreference.EN) en else vi
}

fun AppTab.localizedTitle(lang: LanguagePreference): String = when (this) {
    AppTab.DASHBOARD -> trText(lang, "Bảng điều khiển", "Dashboard")
    AppTab.DEVICE -> trText(lang, "Thiết bị", "Device")
    AppTab.SYSTEM -> trText(lang, "Hệ thống", "System")
    AppTab.CPU_GPU -> "CPU & GPU"
    AppTab.BATTERY -> trText(lang, "Pin", "Battery")
    AppTab.NETWORK -> trText(lang, "Mạng", "Network")
    AppTab.STORAGE -> trText(lang, "Bộ nhớ", "Storage")
    AppTab.SENSORS -> trText(lang, "Cảm biến", "Sensors")
    AppTab.APPS -> trText(lang, "Ứng dụng", "Apps")
    AppTab.BACKGROUND -> trText(lang, "Chạy ngầm", "Background")
    AppTab.TESTS -> trText(lang, "Kiểm tra", "Tests")
    AppTab.LOCATION -> trText(lang, "Vị trí", "Location")
    AppTab.CAMERA -> trText(lang, "Máy ảnh", "Camera")
    AppTab.THERMAL -> trText(lang, "Nhiệt độ", "Thermal")
    AppTab.TOOLS -> trText(lang, "Công cụ", "Tools")
}

fun FloatingMetric.localizedLabel(lang: LanguagePreference): String = when (this) {
    FloatingMetric.PERFORMANCE -> trText(lang, "Hiệu năng", "Performance")
    FloatingMetric.RAM -> "RAM"
    FloatingMetric.STORAGE -> trText(lang, "Bộ nhớ trống", "Free Storage")
    FloatingMetric.BATTERY_PCT -> trText(lang, "Pin %", "Battery %")
    FloatingMetric.BATTERY_TEMP -> trText(lang, "Nhiệt độ pin", "Battery Temp")
    FloatingMetric.BATTERY_VOLT -> trText(lang, "Điện áp", "Voltage")
    FloatingMetric.BATTERY_CURRENT -> trText(lang, "Dòng điện", "Current")
    FloatingMetric.CPU_FREQ -> trText(lang, "Xung nhịp CPU", "CPU Freq")
    FloatingMetric.NETWORK -> trText(lang, "Tốc độ mạng", "Net Speed")
    FloatingMetric.FPS -> "FPS"
}

fun FloatingMetric.localizedShortChipLabel(lang: LanguagePreference): String = when (this) {
    FloatingMetric.PERFORMANCE -> trText(lang, "Hiệu năng", "Performance")
    FloatingMetric.RAM -> "RAM"
    FloatingMetric.STORAGE -> trText(lang, "Trống", "Free")
    FloatingMetric.BATTERY_PCT -> trText(lang, "Pin", "Bat")
    FloatingMetric.BATTERY_TEMP -> trText(lang, "Nhiệt độ", "Temp")
    FloatingMetric.BATTERY_VOLT -> trText(lang, "Điện áp", "Volt")
    FloatingMetric.BATTERY_CURRENT -> trText(lang, "Dòng", "Curr")
    FloatingMetric.CPU_FREQ -> "CPU"
    FloatingMetric.NETWORK -> trText(lang, "Mạng", "Net")
    FloatingMetric.FPS -> "FPS"
}

fun HardwareTestId.localizedTitle(lang: LanguagePreference): String = when (this) {
    HardwareTestId.STORAGE -> trText(lang, "Phân tích bộ nhớ", "Storage Analysis")
    HardwareTestId.DISPLAY -> trText(lang, "Màn hình", "Display")
    HardwareTestId.FLASHLIGHT -> trText(lang, "Đèn pin", "Flashlight")
    HardwareTestId.SPEAKER -> trText(lang, "Loa ngoài", "Loudspeaker")
    HardwareTestId.EARPIECE -> trText(lang, "Loa thoại", "Earpiece")
    HardwareTestId.MICROPHONE -> trText(lang, "Micro", "Microphone")
    HardwareTestId.PROXIMITY -> trText(lang, "Tiệm cận", "Proximity")
    HardwareTestId.LIGHT -> trText(lang, "Cảm biến ánh sáng", "Light Sensor")
    HardwareTestId.VIBRATION -> trText(lang, "Bộ rung", "Vibration")
}

fun HardwareTestId.localizedSubtitle(lang: LanguagePreference): String = when (this) {
    HardwareTestId.STORAGE -> trText(lang, "Kiểm tra không gian lưu trữ & nhóm tệp", "Analyze storage space & file categories")
    HardwareTestId.DISPLAY -> trText(lang, "Kiểm tra điểm ảnh chết, dải màu & hiển thị", "Check dead pixels, colors & display uniformity")
    HardwareTestId.FLASHLIGHT -> trText(lang, "Bật/tắt đèn Flash LED phần cứng", "Toggle hardware LED flashlight")
    HardwareTestId.SPEAKER -> trText(lang, "Phát âm thanh kiểm tra qua loa ngoài", "Play test tone through loudspeaker")
    HardwareTestId.EARPIECE -> trText(lang, "Kiểm tra âm thanh qua loa nghe gọi", "Play test tone through earpiece speaker")
    HardwareTestId.MICROPHONE -> trText(lang, "Đo cường độ âm thanh & thu phát thử", "Measure audio dBFS level with microphone")
    HardwareTestId.PROXIMITY -> trText(lang, "Kiểm tra phản hồi cảm biến tiệm cận", "Test proximity sensor near/far response")
    HardwareTestId.LIGHT -> trText(lang, "Quan sát cường độ ánh sáng (Lux)", "Observe ambient light intensity (Lux)")
    HardwareTestId.VIBRATION -> trText(lang, "Kiểm tra phản hồi rung xúc giác", "Trigger haptic vibration test")
}

fun HardwareTestStatus.localizedLabel(lang: LanguagePreference): String = when (this) {
    HardwareTestStatus.UNTESTED -> trText(lang, "Chưa kiểm tra", "Untested")
    HardwareTestStatus.PASSED -> trText(lang, "Đạt", "Passed")
    HardwareTestStatus.FAILED -> trText(lang, "Không đạt", "Failed")
}
