package com.example.data.collector

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.model.AppAnalysisSummary
import com.example.data.model.InstalledAppInfo
import java.io.File
import java.util.zip.ZipFile

class AppManagerCollector(private val context: Context) {

    fun loadInstalledApps(): Pair<List<InstalledAppInfo>, AppAnalysisSummary> {
        val pm = context.packageManager
        val seenPackages = linkedMapOf<String, ApplicationInfo>()

        // 1. Launcher activities declared in <queries>
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }
        resolveList.forEach { ri ->
            val appInfo = ri.activityInfo?.applicationInfo
            if (appInfo != null) {
                seenPackages[appInfo.packageName] = appInfo
            }
        }

        // 2. Also include visible installed packages returned by PackageManager
        val installedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        installedList.forEach { appInfo ->
            seenPackages.putIfAbsent(appInfo.packageName, appInfo)
        }

        val deviceSupports64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val apps = seenPackages.values.map { appInfo ->
            val pkgInfo = getPackageInfoSafe(pm, appInfo.packageName)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val apkFile = appInfo.sourceDir?.let { File(it) }
            val apkSize = if (apkFile != null && apkFile.exists()) apkFile.length() else 0L
            val is64Bit = detect64Bit(appInfo, apkFile, deviceSupports64Bit)
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrDefault(appInfo.packageName)
            val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.longVersionCode ?: 0L
            } else {
                @Suppress("DEPRECATION")
                (pkgInfo?.versionCode?.toLong() ?: 0L)
            }
            val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appInfo.minSdkVersion
            } else {
                0
            }
            val permissions = pkgInfo?.requestedPermissions?.toList() ?: emptyList()

            InstalledAppInfo(
                appName = label,
                packageName = appInfo.packageName,
                versionName = pkgInfo?.versionName ?: "1.0",
                versionCode = versionCode,
                targetSdk = appInfo.targetSdkVersion,
                minSdk = minSdk,
                isSystemApp = isSystem,
                is64Bit = is64Bit,
                apkSizeBytes = apkSize,
                firstInstallTimeMs = pkgInfo?.firstInstallTime ?: 0L,
                lastUpdateTimeMs = pkgInfo?.lastUpdateTime ?: 0L,
                permissions = permissions,
                icon = icon
            )
        }.sortedBy { it.appName.lowercase() }

        val userCount = apps.count { !it.isSystemApp }
        val systemCount = apps.count { it.isSystemApp }
        val sixtyFourCount = apps.count { it.is64Bit }
        val thirtyTwoCount = apps.size - sixtyFourCount
        val sdkBuckets = apps
            .groupBy { "API ${it.targetSdk}" }
            .map { (k, v) -> k to v.size }
            .sortedByDescending { it.second }
            .take(8)

        val summary = AppAnalysisSummary(
            totalCount = apps.size,
            userCount = userCount,
            systemCount = systemCount,
            sixtyFourBitCount = sixtyFourCount,
            thirtyTwoBitCount = thirtyTwoCount,
            targetSdkBuckets = sdkBuckets,
            totalApkSizeBytes = apps.sumOf { it.apkSizeBytes }
        )

        return apps to summary
    }

    private fun getPackageInfoSafe(pm: PackageManager, packageName: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
        }.getOrNull()
    }

    private fun detect64Bit(
        appInfo: ApplicationInfo,
        apkFile: File?,
        deviceSupports64Bit: Boolean
    ): Boolean {
        val nativeDir = appInfo.nativeLibraryDir.orEmpty()
        if (nativeDir.contains("arm64") || nativeDir.contains("x86_64")) {
            return true
        }
        if (nativeDir.contains("arm/") || nativeDir.endsWith("/arm") || nativeDir.contains("x86/")) {
            return false
        }
        if (apkFile != null && apkFile.exists() && apkFile.canRead()) {
            val hasNative64 = runCatching {
                ZipFile(apkFile).use { zip ->
                    var found64 = false
                    var foundAnyLib = false
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name
                        if (name.startsWith("lib/")) {
                            foundAnyLib = true
                            if (name.startsWith("lib/arm64-v8a/") || name.startsWith("lib/x86_64/")) {
                                found64 = true
                                break
                            }
                        }
                    }
                    if (foundAnyLib) found64 else deviceSupports64Bit
                }
            }.getOrNull()
            if (hasNative64 != null) return hasNative64
        }
        return deviceSupports64Bit
    }
}
