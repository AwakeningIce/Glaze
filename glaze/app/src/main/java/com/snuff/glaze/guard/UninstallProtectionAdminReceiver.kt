package com.snuff.glaze.guard

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * 防误卸载保护设备管理器接收器。
 *
 * XML 声明为空策略 `<uses-policies />`，绝不申请锁屏、修改密码或清除数据等高危权限。
 */
class UninstallProtectionAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "如需关闭防卸载保护，请在 Glaze「守护 → 权限中心」完成冷静期确认后再关闭。"
    }
}
