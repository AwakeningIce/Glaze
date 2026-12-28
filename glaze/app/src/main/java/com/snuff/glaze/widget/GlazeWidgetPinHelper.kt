package com.snuff.glaze.widget

import android.app.AppOpsManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** 一键请求将小组件固定至桌面（含 Xiaomi HyperOS 桌面快捷方式权限检测与正规引导）。 */
object GlazeWidgetPinHelper {

    private const val MIUI_OP_INSTALL_SHORTCUT = 10017

    fun isPinSupported(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported
    }

    /** 只读检测小米澎湃OS / MIUI 的「桌面快捷方式」权限（10017）是否被拒绝。 */
    fun isMiuiShortcutPermissionDenied(context: Context): Boolean {
        val brand = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        if (!brand.contains("xiaomi") && !brand.contains("redmi") && !brand.contains("poco")) {
            return false
        }
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val method = AppOpsManager::class.java.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java,
            )
            val mode = method.invoke(
                appOps,
                MIUI_OP_INSTALL_SHORTCUT,
                Process.myUid(),
                context.packageName,
            ) as? Int ?: return false
            mode == AppOpsManager.MODE_IGNORED || mode == AppOpsManager.MODE_ERRORED
        }.getOrDefault(false)
    }

    /** 正规跳转系统权限设置页，引导用户手动开启「桌面快捷方式」权限。 */
    fun openShortcutPermissionSettings(context: Context) {
        val miuiIntent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
            putExtra("extra_pkgname", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(miuiIntent)
            true
        }.getOrDefault(false)
        if (!opened) {
            runCatching {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }.getOrNull()
        }
    }

    fun requestPin(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        label: String,
        onNeedShortcutPermission: () -> Unit = {},
        onUnsupported: () -> Unit,
    ): Boolean {
        if (isMiuiShortcutPermissionDenied(context)) {
            onNeedShortcutPermission()
            return false
        }
        val manager = AppWidgetManager.getInstance(context)
        if (!isPinSupported(context)) {
            onUnsupported()
            return false
        }
        val provider = ComponentName(context, providerClass)
        val callbackIntent = Intent(context, WidgetPinResultReceiver::class.java).apply {
            action = GlazeWidgetConstants.ACTION_PIN_SUCCESS
            putExtra(GlazeWidgetConstants.EXTRA_PIN_WIDGET_LABEL, label)
        }
        val callbackPi = PendingIntent.getBroadcast(
            context,
            providerClass.name.hashCode(),
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val requested = runCatching {
            manager.requestPinAppWidget(provider, null, callbackPi)
        }.getOrDefault(false)
        if (!requested) {
            onUnsupported()
        }
        return requested
    }
}

/** 桌面小组件钉选成功回调：立即提示并同步一次最新数据。 */
class WidgetPinResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GlazeWidgetConstants.ACTION_PIN_SUCCESS) return
        val label = intent.getStringExtra(GlazeWidgetConstants.EXTRA_PIN_WIDGET_LABEL) ?: "小组件"
        Toast.makeText(context.applicationContext, "已添加「$label」到桌面", Toast.LENGTH_SHORT).show()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                GlazeWidgetUpdater.updateAllWidgets(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}
