package com.snuff.glaze.ui.guard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.CollapsibleTopAppBarDefaults
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.guard.GuardPermissionHelper
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.delay

/** 统一渐进式权限中心（冷启动零打扰，按需逐项授权、防卸载冷静期关闭与厂商指南）。 */
@Composable
fun GuardPermissionCenterScreen(
    useDynamicBg: Boolean,
    isProtectionWindowActive: Boolean = false,
    onOpenVendorGuide: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val lifecycleOwner = LocalLifecycleOwner.current
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    var status by remember { mutableStateOf(GuardPermissionHelper.checkStatus(context)) }
    var showDisableAdminDialog by remember { mutableStateOf(false) }
    var disableBlockedNotice by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = GuardPermissionHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topBarH = statusTop + CollapsibleTopAppBarDefaults.CollapsedHeight

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, status, settleTick),
                        mustRecord = { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f },
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .scrollEdge(listState, scrollBehavior)
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            top = topBarContentTopPadding(scrollBehavior),
                            start = 16.dp,
                            end = 16.dp,
                            bottom = navBottom + 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "perm_core_title") {
                            SmallTitle("核心守护权限（M1 已启用）")
                        }
                        item(key = "perm_usage") {
                            PermissionRowCard(
                                title = "使用情况访问权限",
                                summary = "用于读取前台应用切换与近 7 天日均使用时长",
                                granted = status.usageStatsGranted,
                                badgeColor = if (status.usageStatsGranted) semantics.positive else semantics.warning,
                                onClick = { GuardPermissionHelper.openUsageStatsSettings(context) },
                            )
                        }
                        item(key = "perm_overlay") {
                            PermissionRowCard(
                                title = "悬浮窗 / 上层显示",
                                summary = "用于打开受限应用时弹出深呼吸拦截盾牌与迷你计时浮窗",
                                granted = status.overlayGranted,
                                badgeColor = if (status.overlayGranted) semantics.positive else semantics.warning,
                                onClick = { GuardPermissionHelper.openOverlaySettings(context) },
                            )
                        }
                        item(key = "perm_notif") {
                            PermissionRowCard(
                                title = "通知与实况胶囊权限",
                                summary = "用于专注计时与临时放行倒计时实况胶囊",
                                granted = status.notificationGranted,
                                badgeColor = if (status.notificationGranted) semantics.positive else semantics.warning,
                                onClick = { GuardPermissionHelper.openNotificationSettings(context) },
                            )
                        }
                        item(key = "perm_battery") {
                            PermissionRowCard(
                                title = "忽略电池优化（后台守护）",
                                summary = "减少系统清理守护服务（息屏仍自动休眠零偷跑）",
                                granted = status.batteryUnrestricted,
                                badgeColor = if (status.batteryUnrestricted) semantics.positive else scheme.primary,
                                onClick = { GuardPermissionHelper.requestIgnoreBatteryOptimizations(context) },
                            )
                        }
                        item(key = "perm_vendor_guide") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                                onClick = onOpenVendorGuide,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        NexioText(
                                            text = "9 大厂商后台保活与实况指南",
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                        )
                                        NexioText(
                                            text = "自动识别本机品牌，分步开启流体云 / 焦点通知 / 灵动胶囊与自启动",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    NexioText(
                                        text = "查看 →",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.primary,
                                    )
                                }
                            }
                        }
                        item(key = "perm_m2_title") {
                            SmallTitle("深度守护权限（按需启用）")
                        }
                        item(key = "perm_accessibility") {
                            PermissionRowCard(
                                title = "浏览器网址拦截（无障碍服务）",
                                summary = "仅在主流浏览器读取地址栏域名，拦截受限网站",
                                granted = status.accessibilityGranted,
                                badgeColor = if (status.accessibilityGranted) semantics.positive else scheme.primary,
                                onClick = { GuardPermissionHelper.openAccessibilitySettings(context) },
                            )
                        }
                        item(key = "perm_notif_listener") {
                            PermissionRowCard(
                                title = "小窗/画中画媒体驱离（通知监听）",
                                summary = "受限应用开启小窗播放视频/音频时自动暂停并温和驱离",
                                granted = status.notificationListenerGranted,
                                badgeColor = if (status.notificationListenerGranted) semantics.positive else scheme.primary,
                                onClick = { GuardPermissionHelper.openNotificationListenerSettings(context) },
                            )
                        }
                        item(key = "perm_device_admin") {
                            PermissionRowCard(
                                title = "防卸载保护（设备管理器）",
                                summary = "零锁屏、零抹除权限；仅在专注/限制时段防误卸载，关闭需冷静期确认",
                                granted = status.deviceAdminGranted,
                                badgeColor = if (status.deviceAdminGranted) semantics.positive else scheme.primary,
                                onClick = {
                                    if (!status.deviceAdminGranted) {
                                        GuardPermissionHelper.requestEnableDeviceAdmin(context)
                                    } else if (isProtectionWindowActive) {
                                        disableBlockedNotice = true
                                    } else {
                                        showDisableAdminDialog = true
                                    }
                                },
                            )
                        }
                    }
                }
            }

            if (disableBlockedNotice) {
                OverlayDialog(
                    show = true,
                    title = "暂时无法关闭防卸载保护",
                    summary = "当前正在专注会话或处于定时屏蔽时段内，请先完成当前专注或等待时段结束后再关闭。",
                    onDismissRequest = { disableBlockedNotice = false },
                    liquidGlassBackdrop = dialogBackdrop,
                ) {
                    Button(
                        onClick = { disableBlockedNotice = false },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        NexioText(text = "我知道了", color = scheme.onPrimary)
                    }
                }
            }

            if (showDisableAdminDialog) {
                var cooldown by remember { mutableIntStateOf(10) }
                LaunchedEffect(Unit) {
                    while (cooldown > 0) {
                        delay(1000L)
                        cooldown--
                    }
                }
                OverlayDialog(
                    show = true,
                    title = "关闭防卸载保护？",
                    summary = if (cooldown > 0) {
                        "冷静期倒计时 ${cooldown} 秒。关闭后即可按需卸载 Glaze。"
                    } else {
                        "冷静期已结束，可确认关闭设备管理器保护。"
                    },
                    onDismissRequest = { showDisableAdminDialog = false },
                    liquidGlassBackdrop = dialogBackdrop,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "继续保留",
                            onClick = { showDisableAdminDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = cooldown <= 0,
                            onClick = {
                                GuardPermissionHelper.disableDeviceAdmin(context)
                                status = GuardPermissionHelper.checkStatus(context)
                                showDisableAdminDialog = false
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(
                                text = if (cooldown > 0) "等待 ${cooldown}s" else "确认关闭",
                                color = scheme.onPrimary,
                            )
                        }
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                height = topBarH,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}
            CollapsibleTopAppBar(
                title = "守护权限中心",
                scrollBehavior = scrollBehavior,
                startAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    summary: String,
    granted: Boolean,
    badgeColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                NexioText(
                    text = summary,
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .continuousBackground(
                        color = badgeColor.copy(alpha = 0.16f),
                        cornerRadius = 999.dp,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = if (granted) "已授权" else "去开启",
                    style = NexioTheme.textStyles.footnote2,
                    color = badgeColor,
                )
            }
        }
    }
}
