package com.snuff.glaze.ui.guard

import android.os.Build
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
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

private data class VendorGuide(
    val id: String,
    val name: String,
    val keywords: List<String>,
    val liveNotifName: String,
    val steps: List<String>,
)

private val VENDOR_GUIDES = listOf(
    VendorGuide(
        id = "xiaomi",
        name = "小米 / Redmi（HyperOS · MIUI）",
        keywords = listOf("xiaomi", "redmi", "poco"),
        liveNotifName = "焦点通知 / 超级岛",
        steps = listOf(
            "应用信息 → 省电策略 → 选择「无限制」",
            "权限管理 → 开启「后台弹出界面」与「显示悬浮窗」",
            "自启动管理 → 开启 Glaze 后台自启动",
            "通知管理 → 允许通知与「焦点通知」以展示倒计时胶囊",
        ),
    ),
    VendorGuide(
        id = "oppo",
        name = "OPPO / 一加 / realme（ColorOS）",
        keywords = listOf("oppo", "oneplus", "realme"),
        liveNotifName = "流体云实时活动",
        steps = listOf(
            "应用详情 → 耗电管理 → 开启「允许完全后台行为」与「自启动」",
            "通知管理 → 先开启「允许通知」，再打开「流体云显示实时活动」",
            "其他权限 → 允许悬浮窗与后台弹出界面",
        ),
    ),
    VendorGuide(
        id = "vivo",
        name = "vivo / iQOO（OriginOS）",
        keywords = listOf("vivo", "iqoo"),
        liveNotifName = "原子岛 / 实况通知",
        steps = listOf(
            "电池 → 后台耗电管理 → 找到 Glaze 设为「允许后台高耗电」",
            "权限 → 开启「自启动」「悬浮窗」「后台弹出界面」",
            "通知与状态栏 → 允许通知并开启实时状态展示",
        ),
    ),
    VendorGuide(
        id = "huawei",
        name = "华为（EMUI / HarmonyOS）",
        keywords = listOf("huawei"),
        liveNotifName = "实况窗",
        steps = listOf(
            "设置 → 应用和服务 → 应用启动管理 → 关闭「自动管理」，全开自启动/关联启动/后台活动",
            "权限 → 允许「在其他应用上层显示」",
            "通知 → 开启「允许通知」与「实况窗」",
        ),
    ),
    VendorGuide(
        id = "honor",
        name = "荣耀（MagicOS）",
        keywords = listOf("honor"),
        liveNotifName = "灵动胶囊",
        steps = listOf(
            "应用启动管理 → 改为「手动管理」并全开三项开关",
            "通知和状态栏 → 灵动胶囊 → 应用服务 → 打开 Glaze",
            "悬浮窗管理 → 允许 Glaze 显示悬浮窗",
        ),
    ),
    VendorGuide(
        id = "meizu",
        name = "魅族（Flyme）",
        keywords = listOf("meizu"),
        liveNotifName = "实况通知",
        steps = listOf(
            "手机管家 → 权限管理 → 后台管理 → 设为「允许后台运行」",
            "开启自启动、悬浮窗与后台弹出界面权限",
        ),
    ),
    VendorGuide(
        id = "samsung",
        name = "三星（OneUI）",
        keywords = listOf("samsung"),
        liveNotifName = "实时通知（Live Notifications）",
        steps = listOf(
            "应用程序 → Glaze → 电池 → 选择「不受限制」",
            "通知 → 开启「允许通知」，若支持则开启「实时通知」",
            "特殊访问权限 → 开启「出现在顶部」与「使用情况访问权限」",
        ),
    ),
    VendorGuide(
        id = "moto",
        name = "摩托罗拉（MyUI）",
        keywords = listOf("motorola", "moto"),
        liveNotifName = "系统实况通知",
        steps = listOf(
            "应用信息 → 电池 → 设为「无限制」",
            "允许通知与在其他应用上层显示",
        ),
    ),
    VendorGuide(
        id = "pixel",
        name = "Google Pixel / 原生 Android",
        keywords = listOf("google", "pixel"),
        liveNotifName = "Android 16 实况通知（Live Updates）",
        steps = listOf(
            "应用信息 → 应用电池用量 → 选择「不受限制」",
            "通知 → 允许通知并启用实时进度提醒",
        ),
    ),
)

/** 9 大厂商后台保活与实况通知分步指南（自动识别并置顶当前设备品牌）。 */
@Composable
fun GuardVendorGuideScreen(
    useDynamicBg: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val pageBackdrop = rememberGlazeSampleBackdrop(recordScale = 0.35f)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val settleTick = rememberScrollSettleTick(listState)
    val auroraVersion = rememberGlazeAuroraVersion()

    val orderedGuides = remember {
        val m = Build.MANUFACTURER.lowercase()
        val matched = VENDOR_GUIDES.firstOrNull { g -> g.keywords.any { it in m } }
        if (matched != null) listOf(matched) + VENDOR_GUIDES.filterNot { it.id == matched.id }
        else VENDOR_GUIDES
    }
    val currentVendorId = remember {
        val m = Build.MANUFACTURER.lowercase()
        VENDOR_GUIDES.firstOrNull { g -> g.keywords.any { it in m } }?.id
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
                        recordKey = listOf(isDark, useDynamicBg, auroraVersion, settleTick),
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
                        items(orderedGuides, key = { it.id }) { guide ->
                            val isMine = guide.id == currentVendorId
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NexioText(
                                            text = guide.name,
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isMine) {
                                            Box(
                                                modifier = Modifier
                                                    .continuousBackground(
                                                        color = scheme.primary.copy(alpha = 0.16f),
                                                        cornerRadius = 999.dp,
                                                    )
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                NexioText(
                                                    text = "当前设备",
                                                    style = NexioTheme.textStyles.footnote2,
                                                    color = scheme.primary,
                                                )
                                            }
                                        }
                                    }
                                    NexioText(
                                        text = "实况通知形态：${guide.liveNotifName}",
                                        style = NexioTheme.textStyles.footnote2,
                                        color = scheme.primary,
                                    )
                                    guide.steps.forEachIndexed { idx, step ->
                                        NexioText(
                                            text = "${idx + 1}. $step",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    if (isMine) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            FlatTextButton(
                                                text = "打开自启动",
                                                onClick = { GuardPermissionHelper.openVendorAutoStartSettings(context) },
                                            )
                                            FlatTextButton(
                                                text = "应用信息",
                                                onClick = { GuardPermissionHelper.openAppDetailsSettings(context) },
                                            )
                                            FlatTextButton(
                                                text = "通知设置",
                                                onClick = { GuardPermissionHelper.openNotificationSettings(context) },
                                            )
                                        }
                                    }
                                }
                            }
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
                title = "厂商保活与实况指南",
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
