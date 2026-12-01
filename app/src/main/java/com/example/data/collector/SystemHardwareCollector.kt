package com.example.data.collector

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.example.data.model.CpuCoreInfo
import com.example.data.model.CpuInfo
import com.example.data.model.DeviceIdentityInfo
import com.example.data.model.GpuInfo
import com.example.data.model.SystemOsInfo
import java.io.File
import java.util.Locale
import java.util.TimeZone
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.opengles.GL10
import kotlin.math.sqrt

class SystemHardwareCollector(private val context: Context) {

    fun collectDeviceIdentity(): DeviceIdentityInfo {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display: Display? = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        if (display != null) {
            display.getRealMetrics(metrics)
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.defaultDisplay?.getRealMetrics(metrics)
        }

        val widthPx = metrics.widthPixels.coerceAtLeast(1)
        val heightPx = metrics.heightPixels.coerceAtLeast(1)
        val dpi = metrics.densityDpi.coerceAtLeast(160)
        val xdpi = if (metrics.xdpi > 0f) metrics.xdpi else dpi.toFloat()
        val ydpi = if (metrics.ydpi > 0f) metrics.ydpi else dpi.toFloat()
        val widthInches = widthPx / xdpi
        val heightInches = heightPx / ydpi
        val diagonalInches = sqrt(widthInches * widthInches + heightInches * heightInches)

        val refreshRate = display?.refreshRate ?: 60f
        val hdrSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && display != null) {
            @Suppress("DEPRECATION")
            (display.hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true)
        } else {
            false
        }
        val wideColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && display != null) {
            display.isWideColorGamut
        } else {
            false
        }

        val socManufacturer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: "Không cung cấp"
        } else {
            "Không cung cấp"
        }
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }

        return DeviceIdentityInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            brand = Build.BRAND.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            device = Build.DEVICE,
            product = Build.PRODUCT,
            board = Build.BOARD,
            hardware = Build.HARDWARE,
            socManufacturer = socManufacturer,
            socModel = socModel,
            displayResolution = "$widthPx × $heightPx px",
            densityDpi = dpi,
            densityBucket = densityBucketLabel(dpi),
            refreshRateHz = refreshRate,
            screenInches = String.format(Locale.getDefault(), "%.2f\"", diagonalInches),
            hdrSupported = hdrSupported,
            wideColorGamut = wideColor
        )
    }

    fun collectSystemOsInfo(): SystemOsInfo {
        val sdk = Build.VERSION.SDK_INT
        val (versionName, releaseDate) = mapAndroidVersionMeta(sdk)
        val securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Build.VERSION.SECURITY_PATCH
        } else {
            "Không khả dụng"
        }
        val baseband = Build.getRadioVersion()?.takeIf { it.isNotBlank() } ?: "Không cung cấp"
        val (rooted, rootReason) = checkRootStatus()
        val kernel = readProcVersion() ?: System.getProperty("os.version") ?: "Không rõ"
        val vmName = System.getProperty("java.vm.name") ?: "ART"
        val vmVersion = System.getProperty("java.vm.version") ?: ""

        return SystemOsInfo(
            androidVersion = Build.VERSION.RELEASE ?: sdk.toString(),
            versionName = versionName,
            releaseDate = releaseDate,
            apiLevel = sdk,
            sdkInt = sdk,
            buildNumber = Build.DISPLAY,
            buildTime = FormatUtils.formatDateTime(Build.TIME),
            buildId = Build.ID,
            securityPatch = securityPatch,
            bootloader = Build.BOOTLOADER.takeIf { it.isNotBlank() } ?: "Không rõ",
            baseband = baseband,
            language = Locale.getDefault().let { "${it.displayLanguage} (${it.toLanguageTag()})" },
            timezone = TimeZone.getDefault().let { "${it.id} (${it.displayName})" },
            isRooted = rooted,
            rootReason = rootReason,
            kernelVersion = kernel,
            javaVm = "$vmName $vmVersion".trim(),
            uptimeFormatted = FormatUtils.formatDurationMs(SystemClock.elapsedRealtime())
        )
    }

    fun collectCpuInfo(): CpuInfo {
        val cpuInfoText = runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("")
        val parsed = parseCpuInfo(cpuInfoText)
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val cores = (0 until coreCount).map { index ->
            CpuCoreInfo(
                coreIndex = index,
                currentFreqKhz = readSysLong("/sys/devices/system/cpu/cpu$index/cpufreq/scaling_cur_freq"),
                minFreqKhz = readSysLong("/sys/devices/system/cpu/cpu$index/cpufreq/cpuinfo_min_freq"),
                maxFreqKhz = readSysLong("/sys/devices/system/cpu/cpu$index/cpufreq/cpuinfo_max_freq"),
                governor = readSysString("/sys/devices/system/cpu/cpu$index/cpufreq/scaling_governor")
            )
        }
        val abis = Build.SUPPORTED_ABIS.toList()
        val is64 = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val socName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            Build.SOC_MODEL.isNotBlank() && Build.SOC_MODEL != Build.UNKNOWN
        ) {
            "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()
        } else {
            parsed["Hardware"] ?: parsed["model name"] ?: Build.HARDWARE
        }

        return CpuInfo(
            processorName = socName,
            architecture = System.getProperty("os.arch") ?: abis.firstOrNull() ?: "Không rõ",
            supportedAbis = abis,
            is64Bit = is64,
            coreCount = coreCount,
            cores = cores,
            bogomips = parsed["BogoMIPS"] ?: parsed["bogomips"],
            features = parsed["Features"] ?: parsed["flags"]
        )
    }

    fun collectGpuInfo(): GpuInfo {
        return runCatching { queryEglGpuInfo() }.getOrElse {
            GpuInfo(
                vendor = "Không truy xuất được",
                renderer = "OpenGL ES (bị giới hạn ngữ cảnh)",
                glVersion = "OpenGL ES",
                extensionsCount = 0,
                sampleExtensions = emptyList()
            )
        }
    }

    private fun queryEglGpuInfo(): GpuInfo {
        val egl = EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        egl.eglInitialize(display, version)
        val configSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4,
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        egl.eglChooseConfig(display, configSpec, configs, 1, numConfig)
        val config = configs.firstOrNull() ?: throw IllegalStateException("No EGLConfig")

        val attribList = intArrayOf(0x3098, 2, EGL10.EGL_NONE)
        val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, attribList)
        val surfaceAttribs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
        val surface = egl.eglCreatePbufferSurface(display, config, surfaceAttribs)

        return try {
            egl.eglMakeCurrent(display, surface, surface, eglContext)
            val gl = eglContext.gl as GL10
            val vendor = gl.glGetString(GL10.GL_VENDOR) ?: "Không rõ"
            val renderer = gl.glGetString(GL10.GL_RENDERER) ?: "Không rõ"
            val glVersion = gl.glGetString(GL10.GL_VERSION) ?: "OpenGL ES"
            val extensionsRaw = gl.glGetString(GL10.GL_EXTENSIONS).orEmpty()
            val extList = extensionsRaw.split(" ").filter { it.isNotBlank() }
            GpuInfo(
                vendor = vendor,
                renderer = renderer,
                glVersion = glVersion,
                extensionsCount = extList.size,
                sampleExtensions = extList.take(24)
            )
        } finally {
            egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
            egl.eglDestroySurface(display, surface)
            egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)
        }
    }

    private fun parseCpuInfo(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                if (key.isNotEmpty() && value.isNotEmpty() && !map.containsKey(key)) {
                    map[key] = value
                }
            }
        }
        return map
    }

    private fun readSysLong(path: String): Long? {
        return runCatching {
            File(path).takeIf { it.exists() && it.canRead() }?.readText()?.trim()?.toLongOrNull()
        }.getOrNull()
    }

    private fun readSysString(path: String): String? {
        return runCatching {
            File(path).takeIf { it.exists() && it.canRead() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun readProcVersion(): String? {
        return runCatching {
            File("/proc/version").takeIf { it.exists() && it.canRead() }?.readText()?.trim()
                ?.substringBefore(" (")
        }.getOrNull()
    }

    private fun checkRootStatus(): Pair<Boolean, String> {
        val suPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/system/app/Superuser.apk",
            "/data/local/xbin/su",
            "/data/local/bin/su"
        )
        val foundPath = suPaths.firstOrNull { File(it).exists() }
        if (foundPath != null) {
            return true to "Phát hiện tệp nhị phân quản trị ($foundPath)"
        }
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) {
            return false to "Bản dựng sử dụng test-keys (chưa phát hiện su)"
        }
        return false to "Không phát hiện quyền Root"
    }

    private fun densityBucketLabel(dpi: Int): String = when {
        dpi <= 120 -> "ldpi ($dpi dpi)"
        dpi <= 160 -> "mdpi ($dpi dpi)"
        dpi <= 240 -> "hdpi ($dpi dpi)"
        dpi <= 320 -> "xhdpi ($dpi dpi)"
        dpi <= 480 -> "xxhdpi ($dpi dpi)"
        else -> "xxxhdpi ($dpi dpi)"
    }

    private fun mapAndroidVersionMeta(sdk: Int): Pair<String, String> = when (sdk) {
        36 -> "Android 16 (Baklava)" to "2025"
        35 -> "Android 15 (Vanilla Ice Cream)" to "10/2024"
        34 -> "Android 14 (Upside Down Cake)" to "10/2023"
        33 -> "Android 13 (Tiramisu)" to "08/2022"
        32 -> "Android 12L" to "03/2022"
        31 -> "Android 12 (Snow Cone)" to "10/2021"
        30 -> "Android 11 (Red Velvet Cake)" to "09/2020"
        29 -> "Android 10 (Quince Tart)" to "09/2019"
        28 -> "Android 9 (Pie)" to "08/2018"
        27 -> "Android 8.1 (Oreo)" to "12/2017"
        26 -> "Android 8.0 (Oreo)" to "08/2017"
        25 -> "Android 7.1 (Nougat)" to "12/2016"
        24 -> "Android 7.0 (Nougat)" to "08/2016"
        else -> "Android API $sdk" to "Không rõ"
    }
}
