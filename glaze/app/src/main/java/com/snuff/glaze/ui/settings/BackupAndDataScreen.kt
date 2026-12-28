package com.snuff.glaze.ui.settings

import android.net.Uri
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.File
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.backup.GlazeBackupManager
import com.snuff.glaze.data.backup.LocalStorageStats
import com.snuff.glaze.data.backup.formatStorageSize
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.parseIsoDateOrNull
import com.snuff.glaze.sync.CloudSyncManager
import com.snuff.glaze.sync.CloudSyncUiState
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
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
    collectionsCount: Int = 0,
    countdownsCount: Int = 0,
    sessions: List<FocusSession>,
    clockOnRecords: List<ClockOnRecord> = emptyList(),
    clockOnCount: Int = clockOnRecords.size,
    checkInCount: Int,
    remindersCount: Int = 0,
    mottosCount: Int = 0,
    subtasksCount: Int = 0,
    tagsCount: Int = 0,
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
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()

    var importMergeMode by remember { mutableStateOf(true) }
    var includePrefsInExport by remember { mutableStateOf(true) }
    var restorePrefsOnImport by remember { mutableStateOf(false) }
    var pendingOverwriteUri by remember { mutableStateOf<Uri?>(null) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }

    // CSV 导出选项：0=专注记录, 1=作息打卡；范围：0=本周, 1=本月, 2=今年, 3=全部
    var csvType by remember { mutableIntStateOf(0) }
    var csvRange by remember { mutableIntStateOf(1) }

    var busyMessage by remember { mutableStateOf("") }
    var lastResult by remember { mutableStateOf("") }
    var storageStats by remember { mutableStateOf(LocalStorageStats()) }
    var showPurgeConfirm by remember { mutableStateOf(false) }

    fun refreshStorageStats() {
        scope.launch {
            storageStats = backupManager.computeLocalStorageStats()
        }
    }

    LaunchedEffect(todosCount, sessions.size, clockOnCount, checkInCount, collectionsCount, countdownsCount) {
        storageStats = backupManager.computeLocalStorageStats()
    }

    val today = LocalDate.now()
    val (rangeStart, rangeEnd) = remember(csvRange, today) {
        when (csvRange) {
            0 -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) to today
            1 -> today.withDayOfMonth(1) to today
            2 -> today.withDayOfYear(1) to today
            else -> null to null
        }
    }
    val estimatedCsvCount = remember(csvType, sessions, clockOnRecords, rangeStart, rangeEnd) {
        if (csvType == 0) {
            sessions.count { s ->
                val d = parseIsoDateOrNull(s.businessDate) ?: return@count false
                (rangeStart == null || !d.isBefore(rangeStart)) && (rangeEnd == null || !d.isAfter(rangeEnd))
            }
        } else {
            clockOnRecords.count { r ->
                val d = parseIsoDateOrNull(r.businessDate) ?: return@count false
                (rangeStart == null || !d.isBefore(rangeStart)) && (rangeEnd == null || !d.isAfter(rangeEnd))
            }
        }
    }

    fun executeJsonImport(uri: Uri, mergeMode: Boolean) {
        scope.launch {
            busyMessage = "正在恢复 JSON 数据…"
            val res = runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("无法读取所选文件")
                backupManager.importJson(
                    inputStream = input,
                    mergeMode = mergeMode,
                    restorePreferences = restorePrefsOnImport,
                    restoreDevicePreferences = false,
                ).getOrThrow()
            }
            busyMessage = ""
            res.onSuccess { r ->
                val modeText = if (mergeMode) "合并" else "覆盖"
                val prefText = if (r.restoredPreferences) "，已同步还原跨端偏好" else ""
                lastResult = "${modeText}恢复完成：更新 ${r.appliedCount}/${r.totalRecordsInFile} 条，重排 ${r.rescheduledReminders} 条提醒$prefText"
                snackbar?.show(lastResult)
                refreshStorageStats()
            }.onFailure { err ->
                lastResult = "恢复失败：${err.message ?: "文件格式无效"}"
                snackbar?.show(lastResult)
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyMessage = "正在导出 JSON 备份…"
            val res = runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("无法打开目标文件")
                backupManager.exportJson(out, includePreferences = includePrefsInExport).getOrThrow()
            }
            busyMessage = ""
            res.onSuccess { count ->
                val prefText = if (includePrefsInExport) "（含偏好快照）" else ""
                lastResult = "JSON 备份成功：共导出 $count 条记录$prefText"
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
        if (importMergeMode) {
            executeJsonImport(uri, mergeMode = true)
        } else {
            pendingOverwriteUri = uri
            showOverwriteConfirm = true
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyMessage = "正在导出 CSV 表格…"
            val res = runCatching {
                val out = context.contentResolver.openOutputStream(uri)
                    ?: error("无法打开目标文件")
                if (csvType == 0) {
                    backupManager.exportFocusSessionsCsv(out, sessions, rangeStart, rangeEnd).getOrThrow()
                } else {
                    backupManager.exportClockOnCsv(out, clockOnRecords, rangeStart, rangeEnd).getOrThrow()
                }
            }
            busyMessage = ""
            val typeLabel = if (csvType == 0) "专注记录" else "作息打卡"
            res.onSuccess { count ->
                lastResult = "CSV 导出成功：共 $count 条${typeLabel}（UTF-8 BOM）"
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
            val settleTick = rememberScrollSettleTick(listState)
            val auroraVersion = rememberGlazeAuroraVersion()
            val pageRecordKey = listOf(
                isDark,
                useDynamicBg,
                auroraVersion,
                todosCount,
                collectionsCount,
                countdownsCount,
                sessions.size,
                clockOnCount,
                checkInCount,
                remindersCount,
                mottosCount,
                subtasksCount,
                tagsCount,
                importMergeMode,
                includePrefsInExport,
                restorePrefsOnImport,
                csvType,
                csvRange,
                estimatedCsvCount,
                busyMessage,
                lastResult,
                storageStats,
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
                    // 1. 云端同步快捷卡
                    item(key = "cloud_sync_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(vertical = 2.dp),
                        ) {
                            ArrowPreference(
                                title = "账号与云同步",
                                summary = if (syncState.loggedIn) {
                                    "${syncState.nickname.ifBlank { syncState.username }} · ${CloudSyncManager.formatSyncTime(syncState.lastSyncAt)}"
                                } else {
                                    "支持 Gitee / GitHub 私有仓库与 WebDAV 多端加密同步"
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

                    // 2. 本地数据概览（完整 10 张业务表 + 数据库体积）
                    item(key = "local_overview") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("本地数据概览")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                DataCountRow("待办 / 目标 / 习惯", "$todosCount 条")
                                DataCountRow("待办集", "$collectionsCount 个")
                                DataCountRow("未来倒数日", "$countdownsCount 个")
                                DataCountRow("专注记录", "${sessions.size} 条")
                                DataCountRow("习惯打卡", "$checkInCount 条")
                                DataCountRow("作息打卡", "$clockOnCount 条")
                                DataCountRow("定时提醒", "$remindersCount 条")
                                DataCountRow("专注格言", "$mottosCount 条")
                                DataCountRow("待办子步骤", "$subtasksCount 条")
                                DataCountRow("待办标签", "$tagsCount 个")
                                DataCountRow("本地数据库体积", formatStorageSize(storageStats.dbSizeBytes))
                            }
                        }
                    }

                    if (busyMessage.isNotEmpty() || lastResult.isNotEmpty()) {
                        item(key = "status_banner") {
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

                    // 3. JSON 全量备份与恢复
                    item(key = "json_backup") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("JSON 全量备份与恢复")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "完整数据快照",
                                    summary = "包含全部 10 张业务表与软删除标记，可选附带偏好设置",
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
                                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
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
                                            color = scheme.onPrimary,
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
                                    liquidGlassBackdrop = dialogBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                SwitchPreference(
                                    checked = includePrefsInExport,
                                    onCheckedChange = { includePrefsInExport = it },
                                    title = "导出时包含偏好设置",
                                    summary = "一并备份配色、DIY 时钟、界面自定义与材质设置",
                                )
                                SwitchPreference(
                                    checked = restorePrefsOnImport,
                                    onCheckedChange = { restorePrefsOnImport = it },
                                    title = "恢复时同步还原偏好",
                                    summary = "仅当备份含偏好快照时生效，保留本机设备专属材质",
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

                    // 4. 表格导出（CSV · UTF-8 BOM）
                    item(key = "csv_export") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("表格导出（CSV · UTF-8 BOM）")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = "导出 Excel 兼容表格",
                                    summary = "自动写入 UTF-8 BOM，Excel 与 WPS 打开中文均不乱码",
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
                                    title = "导出内容",
                                    entry = DropdownEntry(
                                        items = listOf("专注记录", "作息打卡").mapIndexed { idx, label ->
                                            DropdownItem(
                                                text = label,
                                                selected = csvType == idx,
                                                onClick = { csvType = idx },
                                            )
                                        },
                                    ),
                                    liquidGlassBackdrop = dialogBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OptionDropdownMenu(
                                    title = "导出范围",
                                    entry = DropdownEntry(
                                        items = listOf("本周", "本月", "今年", "全部").mapIndexed { idx, label ->
                                            DropdownItem(
                                                text = label,
                                                selected = csvRange == idx,
                                                onClick = { csvRange = idx },
                                            )
                                        },
                                    ),
                                    liquidGlassBackdrop = dialogBackdrop,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                ) {
                                    NexioText(
                                        text = "当前范围共 $estimatedCsvCount 条记录",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                }
                                Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp)) {
                                    FlatTextButton(
                                        text = if (csvType == 0) "导出专注记录 CSV" else "导出作息打卡 CSV",
                                        onClick = {
                                            val typeTag = if (csvType == 0) "focus" else "clockon"
                                            val rangeTag = when (csvRange) {
                                                0 -> "week"
                                                1 -> "month"
                                                2 -> "year"
                                                else -> "all"
                                            }
                                            exportCsvLauncher.launch("glaze-$typeTag-$rangeTag-${LocalDate.now()}.csv")
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    // 5. 空间与维护
                    item(key = "storage_maintenance") {
                        Column(Modifier.fillMaxWidth()) {
                            SmallTitle("空间与维护")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                ArrowPreference(
                                    title = "清理本地缓存",
                                    summary = "清理更新安装包与过期临时文件，不影响任何待办与记录",
                                    endActions = {
                                        NexioText(
                                            text = formatStorageSize(storageStats.cacheBytes),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = {
                                        scope.launch {
                                            val freed = backupManager.clearLocalCaches()
                                            refreshStorageStats()
                                            val msg = if (freed > 0L) {
                                                "已清理缓存，释放 ${formatStorageSize(freed)}"
                                            } else {
                                                "本地缓存已经很干净了"
                                            }
                                            lastResult = msg
                                            snackbar?.show(msg)
                                        }
                                    },
                                )
                                ArrowPreference(
                                    title = "清理历史已删除记录",
                                    summary = "物理移除 30 天前的软删除墓碑并压缩数据库体积",
                                    startAction = {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .continuousBackground(semantics.nestedSurface, 10.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = NexioIcons.Delete,
                                                contentDescription = null,
                                                tint = scheme.onSurfaceSecondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    },
                                    endActions = {
                                        NexioText(
                                            text = "${storageStats.softDeletedCount} 条",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = { showPurgeConfirm = true },
                                )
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

            // 清空覆盖恢复二次确认弹窗
            OverlayDialog(
                show = showOverwriteConfirm,
                title = "确认清空覆盖本地数据？",
                summary = "此操作将清空本机现有的所有待办、记录、打卡、提醒与格言，并完全替换为所选备份文件中的内容。建议提前导出备份或执行云同步。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = {
                    showOverwriteConfirm = false
                    pendingOverwriteUri = null
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = {
                            showOverwriteConfirm = false
                            pendingOverwriteUri = null
                        },
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "取消",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onSecondaryVariant,
                        )
                    }
                    Button(
                        onClick = {
                            val targetUri = pendingOverwriteUri
                            showOverwriteConfirm = false
                            pendingOverwriteUri = null
                            if (targetUri != null) {
                                executeJsonImport(targetUri, mergeMode = false)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            color = scheme.error,
                            contentColor = semantics.onAccentSurface,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "确认覆盖",
                            style = NexioTheme.textStyles.button,
                            color = semantics.onAccentSurface,
                        )
                    }
                }
            }

            // 清理 30 天前软删除墓碑确认弹窗
            OverlayDialog(
                show = showPurgeConfirm,
                title = "清理历史已删除记录",
                summary = "将物理移除 30 天前删除的墓碑标记并执行数据库检查点压缩。多设备使用时建议先完成一次云同步，避免旧设备上的已删除项被误恢复。",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showPurgeConfirm = false },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { showPurgeConfirm = false },
                        colors = ButtonDefaults.buttonColors(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "取消",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onSecondaryVariant,
                        )
                    }
                    Button(
                        onClick = {
                            showPurgeConfirm = false
                            scope.launch {
                                val removed = backupManager.purgeOldSoftDeleted(30)
                                refreshStorageStats()
                                val msg = if (removed > 0) {
                                    "已清理 $removed 条历史记录并压缩数据库"
                                } else {
                                    "暂无 30 天前的历史已删除记录"
                                }
                                lastResult = msg
                                snackbar?.show(msg)
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = "开始清理",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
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
