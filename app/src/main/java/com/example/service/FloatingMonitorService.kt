package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.collector.FormatUtils
import com.example.data.collector.LiveTelemetryCollector
import com.example.data.collector.PreferencesRepository
import com.example.data.collector.StorageAnalyzer
import com.example.data.collector.SystemHardwareCollector
import com.example.data.collector.UserAppPreferences
import com.example.data.model.FloatingMetric
import com.example.ui.i18n.localizedShortChipLabel
import com.example.ui.i18n.trText
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingMonitorService : Service() {

    companion object {
        private const val CHANNEL_ID = "floating_monitor_service_channel"
        private const val NOTIFICATION_ID = 4109
        const val ACTION_STOP = "com.example.service.ACTION_STOP_FLOATING"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var systemCollector: SystemHardwareCollector
    private lateinit var liveCollector: LiveTelemetryCollector
    private lateinit var storageAnalyzer: StorageAnalyzer

    private var wrapperContainer: FrameLayout? = null
    private var cardContainer: LinearLayout? = null
    private var closeBtn: TextView? = null
    private var metricsContainer: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var currentPrefs: UserAppPreferences = UserAppPreferences()
    private var lastSnapshot: OverlayMetricsSnapshot? = null
    private var isControlsVisible: Boolean = false
    private var currentFps: Int = 60
    private var loopJob: Job? = null
    private var choreographerCallback: Choreographer.FrameCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefsRepo = PreferencesRepository(applicationContext)
        systemCollector = SystemHardwareCollector(applicationContext)
        liveCollector = LiveTelemetryCollector(applicationContext)
        storageAnalyzer = StorageAnalyzer(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                prefsRepo.setFloatingEnabled(false)
                stopSelf()
            }
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundNotification()
        if (wrapperContainer == null) {
            createOverlayView()
            startFpsTracker()
            observePrefsAndTelemetry()
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_floating),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_floating_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val lang = currentPrefs.languagePreference
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(trText(lang, "Giám sát nổi đang hoạt động", "Floating Monitor Active"))
            .setContentText(trText(lang, "Hiển thị thông số hệ thống trên màn hình", "Showing live telemetry overlay"))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(0, trText(lang, "Tắt giám sát", "Stop Monitor"), stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createOverlayView() {
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(120)
        }
        layoutParams = params

        val wrapper = FrameLayout(this)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        container.addView(grid)

        // Minimalist floating close button shown ONLY when tapped
        val closeButton = TextView(this).apply {
            text = "✕"
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            visibility = View.GONE
            setOnClickListener {
                serviceScope.launch {
                    prefsRepo.setFloatingEnabled(false)
                    stopSelf()
                }
            }
        }

        val cardLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            val m = dp(6)
            setMargins(m, m, m, m)
        }
        val closeLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
        }

        wrapper.addView(container, cardLp)
        wrapper.addView(closeButton, closeLp)

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var dragging = false

        wrapper.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    if (isControlsVisible) {
                        isControlsVisible = false
                        applyCardThemeAndScale(currentPrefs)
                    }
                    false
                }
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).roundToInt()
                    val dy = (event.rawY - touchStartY).roundToInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        dragging = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        runCatching { windowManager.updateViewLayout(wrapper, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        isControlsVisible = !isControlsVisible
                        applyCardThemeAndScale(currentPrefs)
                    }
                    true
                }
                else -> false
            }
        }

        wrapperContainer = wrapper
        cardContainer = container
        closeBtn = closeButton
        metricsContainer = grid

        applyCardThemeAndScale(currentPrefs)
        windowManager.addView(wrapper, params)
    }

    private fun observePrefsAndTelemetry() {
        serviceScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                currentPrefs = prefs
                if (!prefs.floatingConfig.enabled) {
                    stopSelf()
                    return@collect
                }
                applyCardThemeAndScale(prefs)
                lastSnapshot?.let { renderMetrics(it) }
            }
        }

        loopJob = serviceScope.launch {
            while (isActive) {
                val interval = currentPrefs.refreshIntervalMs.coerceIn(500L, 10_000L)
                val snapshot = withContext(Dispatchers.IO) {
                    val ram = liveCollector.collectRamInfo()
                    val bat = liveCollector.collectBatteryInfo()
                    val net = liveCollector.collectNetworkInfo()
                    val cpu = systemCollector.collectCpuInfo()
                    val (internalStorage, _) = storageAnalyzer.collectVolumeStats()
                    val cpuPct = liveCollector.collectCpuUsagePercent(cpu)
                    val gpuPct = liveCollector.collectGpuUsagePercent()
                    OverlayMetricsSnapshot(ram, bat, net, cpu, internalStorage.freeBytes, cpuPct, gpuPct)
                }
                lastSnapshot = snapshot
                renderMetrics(snapshot)
                delay(interval)
            }
        }
    }

    private data class OverlayMetricsSnapshot(
        val ram: com.example.data.model.RamInfo,
        val battery: com.example.data.model.BatteryInfo,
        val network: com.example.data.model.NetworkInfo,
        val cpu: com.example.data.model.CpuInfo,
        val freeStorageBytes: Long,
        val cpuUsagePercent: Int?,
        val gpuUsagePercent: Int?
    )

    private sealed class ServiceChip {
        data class Single(val label: String, val value: String) : ServiceChip()
        data class ThreeRows(val label: String, val rows: List<Pair<String, String>>) : ServiceChip()
    }

    private fun applyCardThemeAndScale(prefs: UserAppPreferences) {
        val container = cardContainer ?: return
        val closeButton = closeBtn ?: return
        val scale = prefs.floatingConfig.scaleFactor.coerceIn(0.75f, 1.4f)
        val isDark = when (prefs.themePreference) {
            ThemePreference.DARK -> true
            ThemePreference.LIGHT -> false
            ThemePreference.SYSTEM -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }

        val bgColor = if (isDark) Color.argb(236, 19, 30, 28) else Color.argb(242, 255, 255, 255)
        val idleBorderColor = if (isDark) Color.argb(120, 45, 212, 191) else Color.argb(115, 0, 137, 123)
        val activeBorderColor = if (isDark) Color.parseColor("#5EEAD4") else Color.parseColor("#00BFA5")

        val strokePx = if (isControlsVisible) {
            (dp(2) * 1.4f).roundToInt().coerceAtLeast(3)
        } else {
            dp(1).coerceAtLeast(1)
        }

        container.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12) * scale
            setColor(bgColor)
            setStroke(strokePx, if (isControlsVisible) activeBorderColor else idleBorderColor)
        }
        container.elevation = if (isControlsVisible) dp(8).toFloat() else dp(2).toFloat()

        val pad = (dp(7) * scale).roundToInt()
        container.setPadding(pad, pad, pad, pad)

        closeButton.visibility = if (isControlsVisible) View.VISIBLE else View.GONE
        val closeSize = (dp(20) * scale).roundToInt().coerceAtLeast(dp(18))
        closeButton.layoutParams = (closeButton.layoutParams as FrameLayout.LayoutParams).apply {
            width = closeSize
            height = closeSize
        }
        closeButton.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(activeBorderColor)
        }
        closeButton.setTextColor(if (isDark) Color.parseColor("#003731") else Color.WHITE)
        closeButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f * scale)
    }

    private fun renderMetrics(snapshot: OverlayMetricsSnapshot) {
        val grid = metricsContainer ?: return
        val config = currentPrefs.floatingConfig
        val lang = currentPrefs.languagePreference
        val scale = config.scaleFactor.coerceIn(0.75f, 1.4f)
        val isDark = when (currentPrefs.themePreference) {
            ThemePreference.DARK -> true
            ThemePreference.LIGHT -> false
            ThemePreference.SYSTEM -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }

        val chipBg = if (isDark) Color.parseColor("#1C2B28") else Color.parseColor("#EBF2F0")
        val labelColor = if (isDark) Color.parseColor("#9AB0AB") else Color.parseColor("#52636D")
        val valueColor = if (isDark) Color.parseColor("#ECF4F2") else Color.parseColor("#0F172A")
        val accentColor = if (isDark) Color.parseColor("#2DD4BF") else Color.parseColor("#00897B")

        val entries = mutableListOf<ServiceChip>()
        val enabled = config.enabledMetrics
        if (FloatingMetric.PERFORMANCE in enabled) {
            entries.add(
                ServiceChip.ThreeRows(
                    label = FloatingMetric.PERFORMANCE.localizedShortChipLabel(lang),
                    rows = listOf(
                        "RAM" to "${snapshot.ram.usedPercent.toInt()}%",
                        "GPU" to (snapshot.gpuUsagePercent?.let { "$it%" } ?: "N/A"),
                        "CPU" to (snapshot.cpuUsagePercent?.let { "$it%" } ?: "N/A")
                    )
                )
            )
        }
        if (FloatingMetric.RAM in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.RAM.localizedShortChipLabel(lang),
                    "${snapshot.ram.usedPercent.toInt()}% (${FormatUtils.formatBytes(snapshot.ram.usedBytes)})"
                )
            )
        }
        if (FloatingMetric.STORAGE in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.STORAGE.localizedShortChipLabel(lang),
                    FormatUtils.formatBytes(snapshot.freeStorageBytes)
                )
            )
        }
        if (FloatingMetric.BATTERY_PCT in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.BATTERY_PCT.localizedShortChipLabel(lang),
                    "${snapshot.battery.levelPercent}%"
                )
            )
        }
        if (FloatingMetric.BATTERY_TEMP in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.BATTERY_TEMP.localizedShortChipLabel(lang),
                    String.format(Locale.getDefault(), "%.1f°C", snapshot.battery.temperatureC)
                )
            )
        }
        if (FloatingMetric.BATTERY_VOLT in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.BATTERY_VOLT.localizedShortChipLabel(lang),
                    "${snapshot.battery.voltageMv} mV"
                )
            )
        }
        if (FloatingMetric.BATTERY_CURRENT in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.BATTERY_CURRENT.localizedShortChipLabel(lang),
                    snapshot.battery.currentNowMa?.let { "$it mA" } ?: "N/A"
                )
            )
        }
        if (FloatingMetric.CPU_FREQ in enabled) {
            val maxKhz = snapshot.cpu.cores.mapNotNull { it.currentFreqKhz }.maxOrNull()
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.CPU_FREQ.localizedShortChipLabel(lang),
                    FormatUtils.formatFreqKhz(maxKhz)
                )
            )
        }
        if (FloatingMetric.NETWORK in enabled) {
            val dl = FormatUtils.formatSpeedBps(snapshot.network.downloadSpeedBps)
            val ul = FormatUtils.formatSpeedBps(snapshot.network.uploadSpeedBps)
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.NETWORK.localizedShortChipLabel(lang),
                    "↓$dl  ↑$ul"
                )
            )
        }
        if (FloatingMetric.FPS in enabled) {
            entries.add(
                ServiceChip.Single(
                    FloatingMetric.FPS.localizedShortChipLabel(lang),
                    "$currentFps fps"
                )
            )
        }

        val shown = if (config.compactMode) entries.take(3) else entries
        val columns = if (config.compactMode) 3 else 2

        grid.removeAllViews()
        val gap = (dp(4) * scale).roundToInt()
        val chipPadH = (dp(6) * scale).roundToInt()
        val chipPadV = (dp(3) * scale).roundToInt()

        shown.chunked(columns).forEachIndexed { rowIdx, rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            rowItems.forEachIndexed { idx, item ->
                val chip = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(7) * scale
                        setColor(chipBg)
                    }
                    setPadding(chipPadH, chipPadV, chipPadH, chipPadV)
                }
                when (item) {
                    is ServiceChip.Single -> {
                        val lblTv = TextView(this).apply {
                            text = item.label
                            setTextColor(labelColor)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.0f * scale)
                        }
                        val valTv = TextView(this).apply {
                            text = item.value
                            setTextColor(valueColor)
                            typeface = Typeface.MONOSPACE
                            setTypeface(typeface, Typeface.BOLD)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f * scale)
                        }
                        chip.addView(lblTv)
                        chip.addView(valTv)
                    }
                    is ServiceChip.ThreeRows -> {
                        val headerTv = TextView(this).apply {
                            text = item.label
                            setTextColor(accentColor)
                            typeface = Typeface.DEFAULT_BOLD
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.0f * scale)
                        }
                        chip.addView(headerTv)
                        item.rows.forEach { (rName, rVal) ->
                            val rLayout = LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER_VERTICAL
                            }
                            val nameTv = TextView(this).apply {
                                text = rName
                                setTextColor(labelColor)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f * scale)
                                setPadding(0, 0, (dp(8) * scale).roundToInt(), 0)
                            }
                            val valTv = TextView(this).apply {
                                text = rVal
                                setTextColor(valueColor)
                                typeface = Typeface.MONOSPACE
                                setTypeface(typeface, Typeface.BOLD)
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.0f * scale)
                                gravity = Gravity.END
                            }
                            rLayout.addView(nameTv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                            rLayout.addView(valTv)
                            chip.addView(rLayout)
                        }
                    }
                }

                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) marginStart = gap
                    if (rowIdx > 0) topMargin = gap
                }
                row.addView(chip, lp)
            }
            grid.addView(row)
        }
    }

    private fun startFpsTracker() {
        var frames = 0
        var lastNs = System.nanoTime()
        val choreographer = Choreographer.getInstance()
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                frames++
                val diff = frameTimeNanos - lastNs
                if (diff >= 1_000_000_000L) {
                    currentFps = ((frames * 1_000_000_000L) / diff).toInt().coerceIn(1, 240)
                    frames = 0
                    lastNs = frameTimeNanos
                }
                choreographer.postFrameCallback(this)
            }
        }
        choreographerCallback = callback
        choreographer.postFrameCallback(callback)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        super.onDestroy()
        loopJob?.cancel()
        choreographerCallback?.let { Choreographer.getInstance().removeFrameCallback(it) }
        wrapperContainer?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        wrapperContainer = null
        cardContainer = null
        closeBtn = null
        serviceScope.cancel()
    }
}
