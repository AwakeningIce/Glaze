package com.snuff.glaze.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.PressFeedbackType
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.searchbar.SearchBar
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.NotesFill
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.icon.extended.UploadCloud
import com.haooz.nexioui.icon.extended.VolumeUp
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.collapsibleTopInset
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.R
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.sync.CloudSyncUiState
import com.snuff.glaze.ui.components.GlazeNavIcons
import com.snuff.glaze.ui.theme.glazeSemanticColors

/** 共享设置搜索条目元数据（供 MeMainTab 分组卡片与 GlazeApp 液态玻璃搜索覆盖层共用）。 */
@Immutable
data class MeSettingEntry(
    val title: String,
    val summary: String,
    val keywords: String,
    @DrawableRes val iconRes: Int,
    val iconVector: ImageVector? = null,
    val iconBgColor: Color = Color.Transparent,
    val trailingText: String? = null,
    val group: Int = 0, // 0=核心体验, 1=待办与日程, 2=数据与关于
    val routeKey: String? = null,
    val onClick: () -> Unit,
)

@Composable
fun rememberMeSettingEntries(
    settings: GlazeSettings,
    mottoCount: Int,
    onOpenAppearance: () -> Unit,
    onOpenInterfaceCustomization: () -> Unit = {},
    onOpenTimerSettings: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenTodoPreferences: () -> Unit,
    onOpenMottos: () -> Unit,
    onOpenClockOnThresholds: () -> Unit,
    onOpenBackupAndData: () -> Unit,
    onOpenUpdate: () -> Unit = {},
    onOpenAbout: () -> Unit,
    onOpenCloudSync: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenPermissionCenter: () -> Unit = {},
    onOpenShieldSettings: () -> Unit = {},
): List<MeSettingEntry> {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val palette = semantics.chartPalette
    val wakeStr = "%02d:%02d".format(settings.wakeUpThresholdMinutes / 60, settings.wakeUpThresholdMinutes % 60)
    val sleepStr = "%02d:%02d".format(settings.sleepThresholdMinutes / 60, settings.sleepThresholdMinutes % 60)

    return remember(
        settings.materialLevel,
        settings.todoCardDensity,
        settings.clockStyle,
        mottoCount,
        wakeStr,
        sleepStr,
        palette,
        scheme.primary,
        semantics.onAccentSurface,
        onOpenAppearance,
        onOpenInterfaceCustomization,
        onOpenTimerSettings,
        onOpenAudioSettings,
        onOpenTodoPreferences,
        onOpenMottos,
        onOpenClockOnThresholds,
        onOpenBackupAndData,
        onOpenUpdate,
        onOpenAbout,
        onOpenCloudSync,
        onOpenWidgets,
        onOpenPermissionCenter,
        onOpenShieldSettings,
    ) {
        listOf(
            // 搜索直达入口：账号与云同步（主页展示于第一张卡片顶行）
            MeSettingEntry(
                title = "账号与云同步",
                summary = "多账号云端同步、自动合并与跨设备口令",
                keywords = "账号 云同步 同步 github webdav 登录 注册 头像 昵称 口令",
                iconRes = R.drawable.ic_me_backup,
                group = -1,
                routeKey = "cloud_sync",
                onClick = onOpenCloudSync,
            ),
            // 分组 0：核心体验（直接选用参考图片中的对应类别图标）
            MeSettingEntry(
                title = "外观与玻璃材质",
                summary = "四档材质、深浅色与主题配色",
                keywords = "外观 材质 玻璃 柔光 液态 磨砂 纯色 深色 浅色 主题 颜色 背景 平板 宽屏 侧栏 图标轨 收起 展开",
                iconRes = R.drawable.ic_me_appearance,
                iconVector = GlazeNavIcons.ThemeFilled,
                iconBgColor = Color(0xFF7B61FF),
                trailingText = settings.materialLevel.label,
                group = 0,
                routeKey = "appearance",
                onClick = onOpenAppearance,
            ),
            MeSettingEntry(
                title = "界面与交互自定义",
                summary = "导航排序与启动页、统计图表、待办密度与计时手势",
                keywords = "自定义 导航 底栏 排序 启动页 统计 图表 隐藏 密度 紧凑 宽松 卡片 手势 单击 双击 工具栏",
                iconRes = R.drawable.ic_me_customize,
                trailingText = settings.todoCardDensity.label,
                group = 0,
                routeKey = "interface_customization",
                onClick = onOpenInterfaceCustomization,
            ),
            MeSettingEntry(
                title = "桌面小组件",
                summary = "待办清单、专注概览、倒数日、星座进度与星星总数小组件预览及一键添加",
                keywords = "小组件 桌面 widget hyperos 小米 卡片 倒数日 待办 专注 星座 星星 添加",
                iconRes = R.drawable.ic_me_widgets,
                trailingText = "5 款",
                group = 0,
                routeKey = "widgets",
                onClick = onOpenWidgets,
            ),
            MeSettingEntry(
                title = "专注计时与时钟",
                summary = "4 套时钟风格、背景模式、沉浸防烧屏与午夜模式",
                keywords = "专注 计时 时钟 翻页 表盘 数码管 现代 午夜 常亮 防烧屏 暂停 休息",
                iconRes = R.drawable.ic_me_timer,
                trailingText = settings.clockStyle.label,
                group = 0,
                routeKey = "timer_settings",
                onClick = onOpenTimerSettings,
            ),
            MeSettingEntry(
                title = "白噪音与提示音",
                summary = "6 套离线白噪音、结束铃声与本地导入",
                keywords = "白噪音 音频 声音 提示音 铃声 音量 震动 导入 音乐",
                iconRes = R.drawable.ic_me_audio,
                group = 0,
                routeKey = "audio_settings",
                onClick = onOpenAudioSettings,
            ),
            MeSettingEntry(
                title = "守护权限中心",
                summary = "使用统计、悬浮窗、通知与电池优化按需授权",
                keywords = "权限 守护 拦截 使用统计 悬浮窗 电池 后台 无障碍 通知监听",
                iconRes = R.drawable.ic_me_todo,
                group = 1,
                routeKey = "guard_permission_center",
                onClick = onOpenPermissionCenter,
            ),
            MeSettingEntry(
                title = "拦截盾牌与文案",
                summary = "自定义深呼吸读秒、盾牌文案与待办星星上限",
                keywords = "盾牌 拦截 文案 读秒 冷静期 星星 防刷 守护",
                iconRes = R.drawable.ic_me_motto,
                group = 1,
                routeKey = "guard_shield_settings",
                onClick = onOpenShieldSettings,
            ),
            // 分组 1：待办与日程
            MeSettingEntry(
                title = "待办列表偏好",
                summary = "次日隐藏、固定排序、划线与待办集折叠记忆",
                keywords = "待办 列表 偏好 排序 固定排序 划横线 次日不显示 待办集 展开",
                iconRes = R.drawable.ic_me_todo,
                group = 1,
                routeKey = "todo_preferences",
                onClick = onOpenTodoPreferences,
            ),
            MeSettingEntry(
                title = "专注格言库",
                summary = "管理内置与自定义格言",
                keywords = "格言 语录 文案 励志 计时页",
                iconRes = R.drawable.ic_me_motto,
                trailingText = "$mottoCount 条",
                group = 1,
                routeKey = "mottos",
                onClick = onOpenMottos,
            ),
            MeSettingEntry(
                title = "作息打卡分界线",
                summary = "调整早起与早睡的达标目标时间",
                keywords = "作息 打卡 起床 睡眠 早起 早睡 分界线 时间",
                iconRes = R.drawable.ic_me_clockon,
                trailingText = "$wakeStr / $sleepStr",
                group = 1,
                routeKey = "clock_on",
                onClick = onOpenClockOnThresholds,
            ),
            // 分组 2：数据与关于
            MeSettingEntry(
                title = "数据备份与导出",
                summary = "JSON 全量备份恢复、CSV 专注记录导出",
                keywords = "数据 备份 恢复 导出 导入 json csv 同步",
                iconRes = R.drawable.ic_me_backup,
                group = 2,
                routeKey = "backup_and_data",
                onClick = onOpenBackupAndData,
            ),
            MeSettingEntry(
                title = "更新",
                summary = "检查新版本、切换 GitHub / Gitee 渠道与查看更新日志",
                keywords = "更新 检查更新 版本 下载 升级 渠道 github gitee beta 正式版 日志",
                iconRes = R.drawable.ic_me_update,
                trailingText = BuildConfig.VERSION_NAME,
                group = 2,
                routeKey = "app_update",
                onClick = onOpenUpdate,
            ),
            MeSettingEntry(
                title = "关于应用",
                summary = "作者信息、开源协议、特别致谢与隐私说明",
                keywords = "关于 引导 欢迎 隐私 开源 许可 致谢 作者 glaze",
                iconRes = R.drawable.ic_me_about,
                group = 2,
                routeKey = "about",
                onClick = onOpenAbout,
            ),
        )
    }
}

@Composable
fun MeMainTab(
    entries: List<MeSettingEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    searchBackdrop: GlassBackdrop,
    searchBackdropAlpha: Float,
    topPadding: Dp,
    bottomPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    onOpenAbout: () -> Unit,
    syncState: CloudSyncUiState = CloudSyncUiState(),
    onOpenCloudSync: () -> Unit = {},
    selectedRouteKey: String? = null,
    isWide: Boolean = false,
    rightSettingPane: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: SharedScrollBehavior = rememberSharedScrollBehavior(),
) {
    val scheme = NexioTheme.colorScheme
    val groupedEntries = remember(entries) {
        listOf(
            entries.filter { it.group == 0 },
            entries.filter { it.group == 1 },
            entries.filter { it.group == 2 },
        ).filter { it.isNotEmpty() }
    }
    val searchHits = remember(searchQuery, entries) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else entries.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.summary.contains(q, ignoreCase = true) ||
                it.keywords.contains(q, ignoreCase = true)
        }
    }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            listState.animateScrollToItem(0)
        }
    }

    val splitMode = isWide && rightSettingPane != null
    val listStartPadding = if (splitMode) 16.dp else startPadding
    val listEndPadding = if (splitMode) 10.dp else endPadding
    val navRailInset = (startPadding - 16.dp).coerceAtLeast(0.dp)

    val menuList: @Composable (Modifier) -> Unit = { listModifier ->
        // 原地一体化 SearchBar：与列表同处同一背景与滚动流，展开时原生水滴按钮滑出，下方直接过渡为搜索结果，彻底消除两套页面割裂感。
        LazyColumn(
            state = listState,
            modifier = listModifier
                .collapsibleTopInset(scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .scrollEdge(listState, scrollBehavior)
                .scrollEndHaptic(),
            contentPadding = PaddingValues(
                top = topPadding,
                start = listStartPadding,
                end = listEndPadding,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "me_search_bar") {
                SearchBar(
                    inputField = {
                        InputField(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onSearch = {},
                            expanded = searchExpanded,
                            onExpandedChange = onSearchExpandedChange,
                            label = "搜索设置项",
                            backdrop = searchBackdrop,
                            backdropAlpha = searchBackdropAlpha,
                            shadowAlpha = 0.15f,
                        )
                    },
                    expanded = searchExpanded,
                    onExpandedChange = onSearchExpandedChange,
                    actionIcon = NexioIcons.Basic.Close,
                    onActionClick = {
                        onSearchExpandedChange(false)
                        onSearchQueryChange("")
                    },
                    backdrop = searchBackdrop,
                    backdropAlpha = searchBackdropAlpha,
                    insideMargin = DpSize(0.dp, 6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {}
            }

            if (searchExpanded) {
                item(key = "me_search_results") {
                    AnimatedVisibility(
                        visible = searchExpanded,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        if (searchQuery.isBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "输入设置项名称或关键词",
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        } else if (searchHits.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = "未找到相关设置项",
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurfaceVariantSummary,
                                )
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(vertical = 2.dp),
                            ) {
                                searchHits.forEach { entry ->
                                    MeSettingCategoryRow(
                                        entry = entry,
                                        selected = splitMode && entry.routeKey != null && entry.routeKey == selectedRouteKey,
                                        onClick = {
                                            onSearchExpandedChange(false)
                                            onSearchQueryChange("")
                                            entry.onClick()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // 第一张卡片：最顶行为 HyperOS 风格账号与云同步入口，无分割线紧接核心体验（「外观与玻璃材质」等）
                groupedEntries.forEachIndexed { groupIdx, groupItems ->
                    item(key = "group_$groupIdx") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(vertical = 2.dp),
                        ) {
                            if (groupIdx == 0) {
                                val displayName = if (syncState.loggedIn) {
                                    syncState.nickname.ifBlank { syncState.username }
                                } else {
                                    "登录 Glaze 账号"
                                }
                                val syncSummary = when {
                                    !syncState.loggedIn -> "账号、云同步与多端数据管理"
                                    syncState.syncing -> "正在与云端双向同步…"
                                    syncState.lastSyncError.isNotBlank() -> "同步异常，点此查看详情"
                                    syncState.lastSyncAt > 0L -> "${syncState.backend.label} · ${CloudSyncManager.formatSyncTime(syncState.lastSyncAt)}"
                                    else -> "${syncState.backend.label} · 已连接"
                                }
                                val cloudSelected = splitMode && selectedRouteKey == "cloud_sync"
                                val cloudModifier = if (cloudSelected) {
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .continuousBackground(scheme.tertiaryContainer, 12.dp)
                                } else {
                                    Modifier.fillMaxWidth()
                                }
                                Box(modifier = cloudModifier) {
                                    ArrowPreference(
                                        title = displayName,
                                        summary = syncSummary,
                                        insideMargin = PaddingValues(
                                            horizontal = if (cloudSelected) 10.dp else 16.dp,
                                            vertical = 14.dp,
                                        ),
                                        startAction = {
                                            CloudAccountAvatar(
                                                avatarBase64 = if (syncState.loggedIn) syncState.avatarBase64 else "",
                                                displayName = if (syncState.loggedIn) displayName else "",
                                                sizeDp = 48,
                                            )
                                        },
                                        onClick = onOpenCloudSync,
                                    )
                                }
                            }
                            groupItems.forEach { entry ->
                                MeSettingCategoryRow(
                                    entry = entry,
                                    selected = splitMode && entry.routeKey != null && entry.routeKey == selectedRouteKey,
                                    onClick = entry.onClick,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (splitMode) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = navRailInset),
        ) {
            menuList(
                Modifier
                    .weight(0.38f)
                    .fillMaxHeight(),
            )
            Box(
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight(),
            ) {
                rightSettingPane()
            }
        }
    } else {
        menuList(Modifier.fillMaxSize())
    }
}

/** 分类设置行（单行清爽布局：32.dp 连续圆角图片图标 + 标题 + 轻尾值与箭头，宽屏分栏支持选中态高亮）。 */
@Composable
fun MeSettingCategoryRow(
    entry: MeSettingEntry,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val rowModifier = if (selected) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .continuousBackground(scheme.tertiaryContainer, 12.dp)
    } else {
        Modifier.fillMaxWidth()
    }
    Box(modifier = rowModifier) {
        ArrowPreference(
            title = entry.title,
            summary = null,
            insideMargin = if (selected) {
                PaddingValues(horizontal = 10.dp, vertical = 14.dp)
            } else {
                PaddingValues(horizontal = 16.dp, vertical = 16.dp)
            },
            startAction = {
                if (entry.iconVector != null) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .continuousBackground(entry.iconBgColor, 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = entry.iconVector,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else {
                    Image(
                        painter = painterResource(id = entry.iconRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(ContinuousRoundedRectangle(9.dp)),
                    )
                }
            },
            endActions = {
                if (entry.trailingText != null) {
                    NexioText(
                        text = entry.trailingText,
                        style = NexioTheme.textStyles.footnote1,
                        color = if (selected) scheme.primary else scheme.onSurfaceVariantActions,
                    )
                }
            },
            onClick = onClick,
        )
    }
}
