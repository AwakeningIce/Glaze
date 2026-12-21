package com.snuff.glaze.ui.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.searchbar.InputField
import com.haooz.nexioui.searchbar.SearchBar
import com.haooz.nexioui.icon.extended.Alarm
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Info
import com.haooz.nexioui.icon.extended.Music
import com.haooz.nexioui.icon.extended.Notes
import com.haooz.nexioui.icon.extended.Report
import com.haooz.nexioui.icon.extended.Tasks
import com.haooz.nexioui.icon.extended.Theme
import com.haooz.nexioui.icon.extended.Timer
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.R
import com.snuff.glaze.data.prefs.GlazeSettings
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.theme.glazeSemanticColors

/** 共享设置搜索条目元数据（供 MeMainTab 分组卡片与 GlazeApp 液态玻璃搜索覆盖层共用）。 */
data class MeSettingEntry(
    val title: String,
    val summary: String,
    val keywords: String,
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color,
    val trailingText: String? = null,
    val group: Int = 0, // 0=核心体验, 1=待办与日程, 2=数据与关于
    val onClick: () -> Unit,
)

@Composable
fun rememberMeSettingEntries(
    settings: GlazeSettings,
    mottoCount: Int,
    onOpenAppearance: () -> Unit,
    onOpenTimerSettings: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenTodoPreferences: () -> Unit,
    onOpenMottos: () -> Unit,
    onOpenClockOnThresholds: () -> Unit,
    onOpenBackupAndData: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
): List<MeSettingEntry> {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val palette = semantics.chartPalette
    val wakeStr = "%02d:%02d".format(settings.wakeUpThresholdMinutes / 60, settings.wakeUpThresholdMinutes % 60)
    val sleepStr = "%02d:%02d".format(settings.sleepThresholdMinutes / 60, settings.sleepThresholdMinutes % 60)

    return remember(
        settings.materialLevel,
        settings.clockStyle,
        mottoCount,
        wakeStr,
        sleepStr,
        palette,
        scheme.primary,
        semantics.onAccentSurface,
        onOpenAppearance,
        onOpenTimerSettings,
        onOpenAudioSettings,
        onOpenTodoPreferences,
        onOpenMottos,
        onOpenClockOnThresholds,
        onOpenBackupAndData,
        onOpenDiagnostics,
        onOpenAbout,
    ) {
        listOf(
            // 分组 0：核心体验
            MeSettingEntry(
                title = "外观与玻璃材质",
                summary = "四档材质、深浅色与主题配色",
                keywords = "外观 材质 玻璃 柔光 液态 磨砂 纯色 深色 浅色 主题 颜色 背景",
                icon = NexioIcons.Theme,
                containerColor = palette[0],
                iconTint = semantics.onAccentSurface,
                trailingText = settings.materialLevel.label,
                group = 0,
                onClick = onOpenAppearance,
            ),
            MeSettingEntry(
                title = "专注计时与时钟",
                summary = "4 套时钟风格、背景模式、沉浸防烧屏与午夜模式",
                keywords = "专注 计时 时钟 翻页 表盘 数码管 现代 午夜 常亮 防烧屏 暂停 休息",
                icon = NexioIcons.Timer,
                containerColor = palette[5],
                iconTint = semantics.onAccentSurface,
                trailingText = settings.clockStyle.label,
                group = 0,
                onClick = onOpenTimerSettings,
            ),
            MeSettingEntry(
                title = "白噪音与提示音",
                summary = "6 套离线白噪音、结束铃声与本地导入",
                keywords = "白噪音 音频 声音 提示音 铃声 音量 震动 导入 音乐",
                icon = NexioIcons.Music,
                containerColor = palette[3],
                iconTint = semantics.onAccentSurface,
                group = 0,
                onClick = onOpenAudioSettings,
            ),
            // 分组 1：待办与日程
            MeSettingEntry(
                title = "待办列表偏好",
                summary = "次日隐藏、固定排序、划线与待办集折叠记忆",
                keywords = "待办 列表 偏好 排序 固定排序 划横线 次日不显示 待办集 展开",
                icon = NexioIcons.Tasks,
                containerColor = palette[6],
                iconTint = semantics.onAccentSurface,
                group = 1,
                onClick = onOpenTodoPreferences,
            ),
            MeSettingEntry(
                title = "专注格言库",
                summary = "管理内置与自定义格言",
                keywords = "格言 语录 文案 励志 计时页",
                icon = NexioIcons.Notes,
                containerColor = palette[1],
                iconTint = semantics.onAccentSurface,
                trailingText = "$mottoCount 条",
                group = 1,
                onClick = onOpenMottos,
            ),
            MeSettingEntry(
                title = "作息打卡分界线",
                summary = "调整早起与早睡的达标目标时间",
                keywords = "作息 打卡 起床 睡眠 早起 早睡 分界线 时间",
                icon = NexioIcons.Alarm,
                containerColor = palette[2],
                iconTint = semantics.onAccentSurface,
                trailingText = "$wakeStr / $sleepStr",
                group = 1,
                onClick = onOpenClockOnThresholds,
            ),
            // 分组 2：数据与关于
            MeSettingEntry(
                title = "数据备份与导出",
                summary = "JSON 全量备份恢复、CSV 专注记录导出",
                keywords = "数据 备份 恢复 导出 导入 json csv 同步",
                icon = NexioIcons.Backup,
                containerColor = scheme.primary,
                iconTint = semantics.onAccentSurface,
                group = 2,
                onClick = onOpenBackupAndData,
            ),
            MeSettingEntry(
                title = "运行诊断日志",
                summary = "查看实时运行日志，支持复制或导出",
                keywords = "诊断 日志 崩溃 闪退 报错 排查 材质 调试 log",
                icon = NexioIcons.Report,
                containerColor = palette[4],
                iconTint = semantics.onAccentSurface,
                group = 2,
                onClick = onOpenDiagnostics,
            ),
            MeSettingEntry(
                title = "关于应用",
                summary = "版本信息、欢迎引导与本地隐私说明",
                keywords = "关于 版本 更新 引导 欢迎 隐私 开源 许可 glaze",
                icon = NexioIcons.Info,
                containerColor = palette[7],
                iconTint = semantics.onAccentSurface,
                trailingText = BuildConfig.VERSION_NAME,
                group = 2,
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

    // 原地一体化 SearchBar：与列表同处同一背景与滚动流，展开时原生水滴按钮滑出，下方直接过渡为搜索结果，彻底消除两套页面割裂感。
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .scrollEdge(listState, scrollBehavior)
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            top = topPadding,
            start = startPadding,
            end = endPadding,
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
                            searchHits.forEachIndexed { idx, entry ->
                                if (idx > 0) HorizontalDivider()
                                MeSettingCategoryRow(
                                    entry = entry,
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
            // 品牌概览独立卡片（点击直达独立关于页）
            item(key = "brand_card") {
                Card(
                    onClick = onOpenAbout,
                    pressFeedbackType = PressFeedbackType.Sink,
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(ContinuousRoundedRectangle(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_background),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = "Glaze 图标",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NexioText(
                                    text = "Glaze",
                                    style = NexioTheme.textStyles.headline1,
                                    color = scheme.onSurface,
                                )
                                GlazeTag(text = BuildConfig.VERSION_NAME)
                            }
                            Spacer(Modifier.height(2.dp))
                            NexioText(
                                text = "通透本地专注空间",
                                style = NexioTheme.textStyles.footnote1,
                                color = scheme.onSurfaceVariantSummary,
                            )
                        }
                        Icon(
                            imageVector = NexioIcons.ChevronForward,
                            contentDescription = null,
                            tint = scheme.onSurfaceVariantActions,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 各功能大类独立纯白卡片（无 SmallTitle 与厚重分割线，对齐参考图结构）
            groupedEntries.forEachIndexed { groupIdx, groupItems ->
                item(key = "group_$groupIdx") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(vertical = 2.dp),
                    ) {
                        groupItems.forEach { entry ->
                            MeSettingCategoryRow(entry = entry, onClick = entry.onClick)
                        }
                    }
                }
            }
        }
    }
}

/** 分类设置行（单行清爽布局：32.dp G2 彩色圆角图标块 + 标题 + 轻尾值与箭头）。 */
@Composable
fun MeSettingCategoryRow(
    entry: MeSettingEntry,
    onClick: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    ArrowPreference(
        title = entry.title,
        summary = null,
        startAction = {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .continuousBackground(entry.containerColor, 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = entry.iconTint,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        endActions = {
            if (entry.trailingText != null) {
                NexioText(
                    text = entry.trailingText,
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantActions,
                )
            }
        },
        onClick = onClick,
    )
}
