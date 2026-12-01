package com.example.data.collector

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.FloatingMetric
import com.example.data.model.FloatingMonitorConfig
import com.example.data.model.HardwareTestId
import com.example.data.model.HardwareTestStatus
import com.example.ui.i18n.LanguagePreference
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.deviceInfoDataStore: DataStore<Preferences> by preferencesDataStore(name = "device_info_prefs")

data class UserAppPreferences(
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val languagePreference: LanguagePreference = LanguagePreference.VI,
    val refreshIntervalMs: Long = 1500L,
    val floatingConfig: FloatingMonitorConfig = FloatingMonitorConfig(),
    val notificationMonitorEnabled: Boolean = false,
    val testResults: Map<HardwareTestId, HardwareTestStatus> = emptyMap()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val REFRESH_INTERVAL_MS = longPreferencesKey("refresh_interval_ms")
        val FLOATING_ENABLED = booleanPreferencesKey("floating_enabled")
        val FLOATING_COMPACT = booleanPreferencesKey("floating_compact")
        val FLOATING_SCALE = floatPreferencesKey("floating_scale")
        val FLOATING_METRICS = stringPreferencesKey("floating_metrics")
        val NOTIFICATION_MONITOR = booleanPreferencesKey("notification_monitor")
        fun testKey(id: HardwareTestId) = stringPreferencesKey("hw_test_${id.name}")
    }

    val preferencesFlow: Flow<UserAppPreferences> = context.deviceInfoDataStore.data.map { prefs ->
        val theme = runCatching {
            ThemePreference.valueOf(prefs[Keys.THEME_MODE] ?: ThemePreference.LIGHT.name)
        }.getOrDefault(ThemePreference.LIGHT)

        val language = runCatching {
            LanguagePreference.valueOf(prefs[Keys.APP_LANGUAGE] ?: LanguagePreference.VI.name)
        }.getOrDefault(LanguagePreference.VI)

        val refreshMs = prefs[Keys.REFRESH_INTERVAL_MS] ?: 1500L
        val floatingEnabled = prefs[Keys.FLOATING_ENABLED] ?: false
        val floatingCompact = prefs[Keys.FLOATING_COMPACT] ?: false
        val floatingScale = (prefs[Keys.FLOATING_SCALE] ?: 1.0f).coerceIn(0.75f, 1.4f)

        val metricsStr = prefs[Keys.FLOATING_METRICS]
        val metrics = if (metricsStr != null) {
            metricsStr.split(",")
                .mapNotNull { runCatching { FloatingMetric.valueOf(it) }.getOrNull() }
                .toSet()
                .ifEmpty { FloatingMonitorConfig().enabledMetrics }
        } else {
            FloatingMonitorConfig().enabledMetrics
        }

        val notifEnabled = prefs[Keys.NOTIFICATION_MONITOR] ?: false
        val tests = HardwareTestId.entries.associateWith { id ->
            runCatching {
                HardwareTestStatus.valueOf(prefs[Keys.testKey(id)] ?: HardwareTestStatus.UNTESTED.name)
            }.getOrDefault(HardwareTestStatus.UNTESTED)
        }

        UserAppPreferences(
            themePreference = theme,
            languagePreference = language,
            refreshIntervalMs = refreshMs,
            floatingConfig = FloatingMonitorConfig(
                enabled = floatingEnabled,
                compactMode = floatingCompact,
                scaleFactor = floatingScale,
                enabledMetrics = metrics
            ),
            notificationMonitorEnabled = notifEnabled,
            testResults = tests
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.deviceInfoDataStore.edit { it[Keys.THEME_MODE] = theme.name }
    }

    suspend fun setLanguagePreference(language: LanguagePreference) {
        context.deviceInfoDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setRefreshIntervalMs(intervalMs: Long) {
        context.deviceInfoDataStore.edit { it[Keys.REFRESH_INTERVAL_MS] = intervalMs }
    }

    suspend fun setFloatingEnabled(enabled: Boolean) {
        context.deviceInfoDataStore.edit { it[Keys.FLOATING_ENABLED] = enabled }
    }

    suspend fun setFloatingCompact(compact: Boolean) {
        context.deviceInfoDataStore.edit { it[Keys.FLOATING_COMPACT] = compact }
    }

    suspend fun setFloatingScale(scale: Float) {
        context.deviceInfoDataStore.edit { it[Keys.FLOATING_SCALE] = scale.coerceIn(0.75f, 1.4f) }
    }

    suspend fun toggleFloatingMetric(metric: FloatingMetric) {
        context.deviceInfoDataStore.edit { prefs ->
            val current = prefs[Keys.FLOATING_METRICS]
                ?.split(",")
                ?.mapNotNull { runCatching { FloatingMetric.valueOf(it) }.getOrNull() }
                ?.toMutableSet()
                ?: FloatingMonitorConfig().enabledMetrics.toMutableSet()

            if (current.contains(metric)) {
                if (current.size > 1) current.remove(metric)
            } else {
                current.add(metric)
            }
            prefs[Keys.FLOATING_METRICS] = current.joinToString(",") { it.name }
        }
    }

    suspend fun setNotificationMonitorEnabled(enabled: Boolean) {
        context.deviceInfoDataStore.edit { it[Keys.NOTIFICATION_MONITOR] = enabled }
    }

    suspend fun setHardwareTestResult(id: HardwareTestId, status: HardwareTestStatus) {
        context.deviceInfoDataStore.edit { it[Keys.testKey(id)] = status.name }
    }
}
