package com.snuff.glaze.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Backup
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.CloudFill
import com.haooz.nexioui.icon.extended.File
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.backup.GlazeBackupManager
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.sync.CloudSyncUiState
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun BackupAndDataScreen(
    backupManager: GlazeBackupManager,
    todosCount: Int,
    sessions: List<FocusSession>,
    clockOnCount: Int,
    checkInCount: Int,
    useDynamicBg: Boolean,
    scope: CoroutineScope,
    onBack: () -> Unit,
    syncState: CloudSyncUiState = CloudSyncUiState(),
    onOpenCloudSync: () -> Unit = {},
) {
    val context = LocalContext.current
    val snackbar = LocalGlazeSnackbar.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current && useDynamicBg

    var importMergeMode by remember { mutableStateOf(true) }
    // 0=本周, 1=本月, 2=全部
    var csvRange by remember { mutableIntStateOf(1) }
    var busyMessage by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf("") }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyMessage = "正在导出 JSON 备份…"
            val res = runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("无法打开目标文件")
                backupManager.exportJson(out).getOrThrow()
            }
            busyMessage = ""
            res.onSuccess { count ->
                lastResult = "JSON 备份成功：共导出 $count 条记录"
                snackbar?.show(lastResult)
            }.onFailure { err ->
                lastResult = "备份失败：${err.message ?: "未知错误"}"
                snackbar?.show(lastResult)
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyMessage = "正在恢复 JSON 数据…"
            val res = runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("无法读取所选文件")
                backupManager.importJson(input, mergeMode = importMergeMode).getOrThrow()
            }
            busyMessage = ""
            res.onSuccess { r ->
                val modeText = if (importMergeMode) "合并" else "覆盖"
                lastResult = "${modeText}恢复完成：更新 ${r.appliedCount}/${r.totalRecordsInFile} 条，重排 ${r.rescheduledReminders} 条提醒"
                snackbar?.show(lastResult)
            }.onFailure { err ->
                lastResult = "恢复失败：${err.message ?: "文件格式无效"}"
                snackbar?.show(lastResult)
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyMessage = "正在导出 CSV 表格…"
            val today = LocalDate.now()
            val (start, end) = when (csvRange) {
                0 -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today
                1 -> today.withDayOfMonth(1) to today
                else -> null to null
            }
            val res = runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("无法打开目标文件")
                backupManager.exportFocusSessionsCsv(out, sessions, start, end).getOrThrow()
            }
            busyMessage = ""
            res.onSuccess { count ->
                lastResult = "CSV 导出成功：共 $count 条专注记录（UTF-8 BOM）"
                snackbar?.show(lastResult)
            }.onFailure { err ->
                lastResult = "导出失败：${err.message ?: "未知错误"}"
                snackbar?.show(lastResult)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.surface,
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            // 列表内全部使用 Button / FlatTextButton，按需录制供顶栏真玻璃折射
            val settleTick = rememberScrollSettleTick(listState)
            val pageRecordKey = listOf(
                isDark,
                useDynamicBg,
                todosCount,
                sessions.size,
                clockOnCount,
                checkInCount,
                importMergeMode,
                csvRange,
                busyMessage,
                lastResult,
                settleTick,
            )
            val pageMustRecord = remember(listState, scrollBehavior) {
                { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scheme.surface)
                    .layerBackdrop(
                        backdrop = pageBackdrop,
                        recordKey = pageRecordKey,
                        mustRecord = pageMustRecord,
                    ),
            ) {
                GlazeStaticAuroraBackground(
                    isFullSize = true,
                    isDark = isDark,
                    effectBackground = useDynamicBg,
                    modifier = Modifier.fillMaxSize(),
                ) {}

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .scrollEdge(listState, scrollBehavior)
                        .scrollEndHaptic(),
                    contentPadding = PaddingValues(
                        top = topBarContentTopPadding(scrollBehavior),
                        start = 16.dp + innerPadding.calculateStartPadding(layoutDirection),
                        end = 16.dp + innerPadding.calculateEndPadding(layoutDirection),
                        bottom = 36.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 云同步快捷入口
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(vertical = 2.dp),
                        ) {
                            ArrowPreference(
                                title = "账号与云同步",
                                summary = if (syncState.loggedIn) {
                                    "${syncState.nickname.ifBlank { syncState.username }} · ${CloudSyncManager.formatSyncTime(syncState.lastSyncAt)}"
                                } else {
                                    "登录免费 GitHub 私有库或 WebDAV 多端同步"
                                },
                                endActions = {
                                    GlazeTag(
                                        text = if (syncState.loggedIn) syncState.backend.label else "未登录",
                                    )
                                },
                                onClick = onOpenCloudSync,
                            )
                        }
                    }

                    // 本地数据概览（官方 BasicComponent 分组卡）
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("本地数据概览")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                DataCountRow("待办 / 目标 / 习惯", "$todosCount 条")
                                DataCountRow("专注记录", "${sessions.size} 条")
                                DataCountRow("习惯打卡", "$checkInCount 条")
                                DataCountRow("作息打卡", "$clockOnCount 条")
                            }
                        }
                    }

                    if (busyMessage.isNotEmpty() || lastResult.isNotEmpty()) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                NexioText(
                                    text = busyMessage.ifEmpty { lastResult },
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }

                    // JSON 全量备份与恢复
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("JSON 全量备份与恢复")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "完整数据快照",
                                    summary = "含待办、待办集、倒数日、专注、打卡、提醒与格言（含软删除标记）",
                                    startAction = {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .continuousBackground(scheme.tertiaryContainer, 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.Backup,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                    Button(
                                        onClick = {
                                            exportJsonLauncher.launch("glaze-backup-${LocalDate.now()}.json")
                                        },
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        NexioText(
                                            text = "导出 JSON 备份",
                                            style = NexioTheme.textStyles.button,
                                        )
                                    }
                                }
                                OptionDropdownMenu(
                                    title = "恢复模式",
                                    entry = DropdownEntry(
                                        items = listOf(
                                            DropdownItem(
                                                text = "按时间合并",
                                                selected = importMergeMode,
                                                onClick = { importMergeMode = true },
                                            ),
                                            DropdownItem(
                                                text = "清空覆盖",
                                                selected = !importMergeMode,
                                                onClick = { importMergeMode = false },
                                            ),
                                        ),
                                    ),
                                    liquidGlassBackdrop = pageBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                    FlatTextButton(
                                        text = if (importMergeMode) "选择备份并合并恢复" else "选择备份并覆盖恢复",
                                        onClick = {
                                            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // CSV 导出
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("专注记录 CSV 导出")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "导出 Excel 兼容表格",
                                    summary = "自动写入 UTF-8 BOM，Excel 打开中文无乱码",
                                    startAction = {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .continuousBackground(scheme.tertiaryContainer, 12.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.File,
                                                contentDescription = null,
                                                tint = scheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    },
                                )
                                OptionDropdownMenu(
                                    title = "导出范围",
                                    entry = DropdownEntry(
                                        items = listOf("本周", "本月", "全部").mapIndexed { idx, label ->
                                            DropdownItem(
                                                text = label,
                                                selected = csvRange == idx,
                                                onClick = { csvRange = idx },
                                            )
                                        },
                                    ),
                                    liquidGlassBackdrop = pageBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                    FlatTextButton(
                                        text = "导出专注记录 CSV",
                                        onClick = {
                                            val rangeTag = when (csvRange) {
                                                0 -> "week"
                                                1 -> "month"
                                                else -> "all"
                                            }
                                            exportCsvLauncher.launch("glaze-focus-$rangeTag-${LocalDate.now()}.csv")
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // V2 WebDAV 同步预告
                    item {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("云同步路线")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .continuousBackground(semantics.nestedSurface, 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = NexioIcons.CloudFill,
                                            contentDescription = null,
                                            tint = scheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            NexioText("WebDAV 云同步", style = NexioTheme.textStyles.body1, color = scheme.onSurface)
                                            GlazeTag(
                                                text = "V2 计划",
                                                containerColor = semantics.nestedSurface,
                                                contentColor = scheme.onSurfaceSecondary,
                                            )
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        NexioText(
                                            "当前所有数据表均已预置 UUID 主键、updated_at 与软删除标记，后续版本可无痛开启坚果云 / 自建 WebDAV 自动同步。",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ProgressiveBlurTopBar(
                backdrop = pageBackdrop,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            ) {}

            CollapsibleTopAppBar(
                title = "数据备份与导出",
                largeTitle = "数据备份与导出",
                titleStartAligned = isTabletWidth(),
                scrollBehavior = scrollBehavior,
                startAction = if (LocalEmbeddedInSplitPane.current) null else { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = onBack,
                        backdrop = pageBackdrop,
                        icon = NexioIcons.ChevronBackward,
                        contentDescription = "返回",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )
        }
    }
}

@Composable
private fun DataCountRow(label: String, value: String) {
    BasicComponent(
        title = label,
        endActions = {
            NexioText(
                text = value,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantActions,
                textAlign = TextAlign.End,
            )
        },
    )
}
