package com.example.data.collector

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.example.data.model.BackgroundProcessInfo
import com.example.data.model.BackgroundProcessState
import com.example.data.model.BackgroundScanResult
import java.util.concurrent.ConcurrentHashMap

data class KillBackgroundResult(
    val requestedCount: Int,
    val clearedFromListCount: Int,
    val persistentServiceCount: Int,
    val freedBytes: Long,
    val isAndroid14PlusRestriction: Boolean
)

class BackgroundProcessCollector(private val context: Context) {

    // Tracks timestamps when user requested "Dừng nền" so already-paused cached apps
    // don't keep showing up as active unless a newer launch/service event occurs.
    private val killedAtByPkg = ConcurrentHashMap<String, Long>()

    fun hasUsageAccess(): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun scanBackgroundProcesses(): BackgroundScanResult {
        val nowMs = System.currentTimeMillis()
        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val usageAccess = hasUsageAccess()

        // 1. Live processes & services exposed by ActivityManager
        val runningProcs = runCatching { am?.runningAppProcesses.orEmpty() }.getOrDefault(emptyList())
        val pidByPackage = mutableMapOf<String, Int>()
        val procPids = mutableListOf<Int>()
        runningProcs.forEach { proc ->
            proc.pkgList?.forEach { pkg ->
                pidByPackage.putIfAbsent(pkg, proc.pid)
            }
            if (proc.pid > 0) procPids.add(proc.pid)
        }
        val canSeeExternalProcesses = runningProcs.any { proc ->
            proc.pkgList?.any { it != context.packageName } == true
        }

        val pssByPid = mutableMapOf<Int, Long>()
        if (am != null && procPids.isNotEmpty()) {
            runCatching {
                val distinctPids = procPids.distinct().toIntArray()
                val memInfos = am.getProcessMemoryInfo(distinctPids)
                distinctPids.forEachIndexed { idx, pid ->
                    val kb = memInfos.getOrNull(idx)?.totalPss ?: 0
                    if (kb > 0) {
                        pssByPid[pid] = kb.toLong() * 1024L
                    }
                }
            }
        }

        @Suppress("DEPRECATION")
        val runningServices = runCatching { am?.getRunningServices(100).orEmpty() }.getOrDefault(emptyList())
        val serviceCountByPkg = mutableMapOf<String, Int>()
        runningServices.forEach { srv ->
            val pkg = srv.service?.packageName ?: return@forEach
            serviceCountByPkg[pkg] = (serviceCountByPkg[pkg] ?: 0) + 1
            if (srv.pid > 0 && pidByPackage[pkg] == null) {
                pidByPackage[pkg] = srv.pid
            }
        }

        // 2. Query real UsageEvents (avoid stale daily buckets & unused apps)
        val activeForegroundServicePkgs = mutableSetOf<String>()
        val lastActiveEventByPkg = mutableMapOf<String, Long>()
        val fgsWindowCutoffMs = nowMs - 24 * 60 * 60 * 1000L
        val recentActivityCutoffMs = nowMs - 60 * 60 * 1000L // Last 60 minutes of real usage/activity

        if (usageAccess) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                runCatching {
                    val events = usm.queryEvents(fgsWindowCutoffMs, nowMs)
                    val ev = UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(ev)
                        val pkg = ev.packageName ?: continue
                        val type = ev.eventType

                        val isInteractiveEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            type == UsageEvents.Event.ACTIVITY_RESUMED ||
                                type == UsageEvents.Event.ACTIVITY_PAUSED ||
                                type == UsageEvents.Event.USER_INTERACTION ||
                                type == UsageEvents.Event.FOREGROUND_SERVICE_START
                        } else {
                            @Suppress("DEPRECATION")
                            (type == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                                type == UsageEvents.Event.MOVE_TO_BACKGROUND ||
                                type == UsageEvents.Event.USER_INTERACTION)
                        }

                        if (isInteractiveEvent && ev.timeStamp >= recentActivityCutoffMs) {
                            val prev = lastActiveEventByPkg[pkg] ?: 0L
                            if (ev.timeStamp > prev) {
                                lastActiveEventByPkg[pkg] = ev.timeStamp
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            when (type) {
                                UsageEvents.Event.FOREGROUND_SERVICE_START -> {
                                    activeForegroundServicePkgs.add(pkg)
                                    val prev = lastActiveEventByPkg[pkg] ?: 0L
                                    if (ev.timeStamp > prev) {
                                        lastActiveEventByPkg[pkg] = ev.timeStamp
                                    }
                                }
                                UsageEvents.Event.FOREGROUND_SERVICE_STOP -> {
                                    activeForegroundServicePkgs.remove(pkg)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Gather visible packages via PackageManager
        val seenPackages = linkedMapOf<String, ApplicationInfo>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }
        resolveList.forEach { ri ->
            ri.activityInfo?.applicationInfo?.let { seenPackages[it.packageName] = it }
        }
        val installedList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }
        installedList.forEach { seenPackages.putIfAbsent(it.packageName, it) }

        val items = seenPackages.values.map { appInfo ->
            val pkg = appInfo.packageName
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isStopped = (appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0
            val pid = pidByPackage[pkg]
            val pss = pid?.let { pssByPid[it] }
            val srvCount = serviceCountByPkg[pkg] ?: 0
            val lastActive = lastActiveEventByPkg[pkg]

            // Clear stale kill marker if app opened or started a service again after being killed
            val killedAt = killedAtByPkg[pkg]
            if (killedAt != null && lastActive != null && lastActive > killedAt) {
                killedAtByPkg.remove(pkg)
            }
            val stillKilledSinceLastUse = killedAt != null && (lastActive == null || lastActive <= killedAt)

            val hasActiveFgs = (pkg in activeForegroundServicePkgs || srvCount > 0) && !stillKilledSinceLastUse

            val state = when {
                isStopped -> {
                    killedAtByPkg.remove(pkg)
                    BackgroundProcessState.FORCE_STOPPED
                }
                hasActiveFgs -> BackgroundProcessState.FOREGROUND_SERVICE
                pid != null -> BackgroundProcessState.RUNNING_PROCESS
                lastActive != null && !stillKilledSinceLastUse -> BackgroundProcessState.RECENTLY_ACTIVE
                else -> BackgroundProcessState.NOT_STOPPED
            }

            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg)
            val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()

            BackgroundProcessInfo(
                packageName = pkg,
                appName = label,
                icon = icon,
                isSystemApp = isSystem,
                state = state,
                pid = pid,
                memoryPssBytes = pss,
                lastActiveTimeMs = lastActive,
                activeServiceCount = srvCount,
                isCurrentApp = pkg == context.packageName
            )
        }.sortedWith(
            compareBy<BackgroundProcessInfo> { statePriority(it.state) }
                .thenBy { it.isSystemApp }
                .thenByDescending { it.lastActiveTimeMs ?: 0L }
                .thenBy { it.appName.lowercase() }
        )

        val activeUserCount = items.count { !it.isSystemApp && it.state.isActiveBackground }
        val activeSystemCount = items.count { it.isSystemApp && it.state.isActiveBackground }
        val forceStoppedCount = items.count { it.state == BackgroundProcessState.FORCE_STOPPED }

        return BackgroundScanResult(
            hasUsageAccess = usageAccess,
            canSeeExternalProcesses = canSeeExternalProcesses,
            processes = items,
            activeUserCount = activeUserCount,
            activeSystemCount = activeSystemCount,
            forceStoppedCount = forceStoppedCount,
            scannedAtMs = nowMs
        )
    }

    fun killBackgroundProcess(
        packageName: String,
        state: BackgroundProcessState?
    ): KillBackgroundResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return KillBackgroundResult(0, 0, 0, 0L, Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        runCatching { am.killBackgroundProcesses(packageName) }
        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        val freed = (after - before).coerceAtLeast(0L)

        val isPersistentFgs = state == BackgroundProcessState.FOREGROUND_SERVICE
        val clearedCount = if (!isPersistentFgs) {
            killedAtByPkg[packageName] = System.currentTimeMillis()
            1
        } else {
            // Active foreground services cannot be stopped via killBackgroundProcesses;
            // user must use OS Force Stop unless the FGS actually closes.
            0
        }

        return KillBackgroundResult(
            requestedCount = 1,
            clearedFromListCount = clearedCount,
            persistentServiceCount = if (isPersistentFgs) 1 else 0,
            freedBytes = freed,
            isAndroid14PlusRestriction = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        )
    }

    fun killAllBackgroundProcesses(targets: List<BackgroundProcessInfo>): KillBackgroundResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return KillBackgroundResult(0, 0, 0, 0L, Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        val nowMs = System.currentTimeMillis()
        var requested = 0
        var cleared = 0
        var persistentFgs = 0

        targets.forEach { proc ->
            if (!proc.isCurrentApp && proc.state.isActiveBackground) {
                runCatching { am.killBackgroundProcesses(proc.packageName) }
                requested++
                if (proc.state == BackgroundProcessState.FOREGROUND_SERVICE) {
                    persistentFgs++
                } else {
                    killedAtByPkg[proc.packageName] = nowMs
                    cleared++
                }
            }
        }

        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
        val freed = (after - before).coerceAtLeast(0L)

        return KillBackgroundResult(
            requestedCount = requested,
            clearedFromListCount = cleared,
            persistentServiceCount = persistentFgs,
            freedBytes = freed,
            isAndroid14PlusRestriction = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        )
    }

    private fun statePriority(state: BackgroundProcessState): Int = when (state) {
        BackgroundProcessState.FOREGROUND_SERVICE -> 0
        BackgroundProcessState.RUNNING_PROCESS -> 1
        BackgroundProcessState.RECENTLY_ACTIVE -> 2
        BackgroundProcessState.NOT_STOPPED -> 3
        BackgroundProcessState.FORCE_STOPPED -> 4
    }
}
