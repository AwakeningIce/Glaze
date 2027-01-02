package com.snuff.glaze.guard

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** 已安装可启动应用信息（含近 7 天日均使用时长与打开次数）。 */
@Immutable
data class InstalledAppSummary(
    val packageName: String,
    val label: String,
    val avgDailyMinutes: Int,
    val avgDailyOpens: Int,
    val isSystemApp: Boolean,
)

/** 权限状态快照（供统一权限中心实时刷新）。 */
@Immutable
data class GuardPermissionStatus(
    val usageStatsGranted: Boolean,
    val overlayGranted: Boolean,
    val notificationGranted: Boolean,
    val batteryUnrestricted: Boolean,
    val accessibilityGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val deviceAdminGranted: Boolean = false,
) {
    val coreGuardReady: Boolean
        get() = usageStatsGranted && overlayGranted
}

object GuardPermissionHelper {

    fun checkStatus(context: Context): GuardPermissionStatus = GuardPermissionStatus(
        usageStatsGranted = hasUsageStatsPermission(context),
        overlayGranted = Settings.canDrawOverlays(context),
        notificationGranted = hasNotificationPermission(context),
        batteryUnrestricted = isBatteryUnrestricted(context),
        accessibilityGranted = isAnyAppAccessibilityEnabled(context),
        notificationListenerGranted = isNotificationListenerEnabled(context),
        deviceAdminGranted = isAnyDeviceAdminEnabled(context),
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!enabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun isBatteryUnrestricted(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    private fun isAnyAppAccessibilityEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        return flat.contains(context.packageName)
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ).orEmpty()
        return flat.contains(context.packageName)
    }

    private fun isAnyDeviceAdminEnabled(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admins: List<ComponentName> = dpm.activeAdmins.orEmpty()
        return admins.any { it.packageName == context.packageName }
    }

    fun openUsageStatsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }
    }

    fun isDeviceAdminActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val cn = ComponentName(context, UninstallProtectionAdminReceiver::class.java)
        return dpm.isAdminActive(cn)
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestEnableDeviceAdmin(context: Context) {
        val cn = ComponentName(context, UninstallProtectionAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "开启设备管理器仅用于在专注或定时屏蔽时段内防止 Glaze 被误卸载，不包含锁屏、密码或清除数据权限。",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun disableDeviceAdmin(context: Context) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val cn = ComponentName(context, UninstallProtectionAdminReceiver::class.java)
        runCatching { dpm.removeActiveAdmin(cn) }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openVendorAutoStartSettings(context: Context) {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val candidates = when {
            "xiaomi" in manufacturer || "redmi" in manufacturer || "poco" in manufacturer -> listOf(
                ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            )
            "oppo" in manufacturer || "oneplus" in manufacturer || "realme" in manufacturer -> listOf(
                ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerControlActivity"),
            )
            "vivo" in manufacturer || "iqoo" in manufacturer -> listOf(
                ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
                ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            )
            "huawei" in manufacturer -> listOf(
                ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            )
            "honor" in manufacturer -> listOf(
                ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            )
            "meizu" in manufacturer -> listOf(
                ComponentName("com.meizu.safe", "com.meizu.safe.permission.SmartBGActivity"),
            )
            else -> emptyList()
        }
        for (cn in candidates) {
            val intent = Intent().apply {
                component = cn
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
        }
        openAppDetailsSettings(context)
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun goHomeDesktop(context: Context) {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(home) }
    }

    /** 枚举全部可启动应用并聚合最近 7 天日均使用时长与打开次数。 */
    suspend fun loadInstalledAppsWithUsage(context: Context): List<InstalledAppSummary> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val selfPkg = context.packageName
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val usageMap = mutableMapOf<String, Long>()
            val opensMap = mutableMapOf<String, Int>()
            if (hasUsageStatsPermission(context)) {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val end = System.currentTimeMillis()
                val start = end - TimeUnit.DAYS.toMillis(7)
                runCatching {
                    val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                    stats.orEmpty().forEach { s ->
                        usageMap[s.packageName] = (usageMap[s.packageName] ?: 0L) + s.totalTimeInForeground
                    }
                    val events = usm.queryEvents(start, end)
                    val ev = UsageEvents.Event()
                    while (events.hasNextEvent()) {
                        events.getNextEvent(ev)
                        @Suppress("DEPRECATION")
                        val isResumed = ev.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                            ev.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                        if (isResumed && !ev.packageName.isNullOrBlank()) {
                            opensMap[ev.packageName] = (opensMap[ev.packageName] ?: 0) + 1
                        }
                    }
                }
            }

            val seen = mutableSetOf<String>()
            resolveInfos.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg || !seen.add(pkg)) return@mapNotNull null
                val label = info.loadLabel(pm).toString().ifBlank { pkg }
                val totalMs = usageMap[pkg] ?: 0L
                val avgMins = (totalMs / 1000L / 60L / 7L).toInt()
                val avgOpens = ((opensMap[pkg] ?: 0) / 7f).let {
                    if (opensMap[pkg] ?: 0 > 0 && it < 1f) 1 else it.toInt()
                }
                val isSys = (info.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                InstalledAppSummary(
                    packageName = pkg,
                    label = label,
                    avgDailyMinutes = avgMins,
                    avgDailyOpens = avgOpens,
                    isSystemApp = isSys,
                )
            }.sortedWith(
                compareByDescending<InstalledAppSummary> { it.avgDailyMinutes }
                    .thenByDescending { it.avgDailyOpens }
                    .thenBy { it.label.lowercase() },
            )
        }
}
