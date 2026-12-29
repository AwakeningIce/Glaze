package com.snuff.glaze.ui.todo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheetTablet
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.cardexpand.cardContentSize
import com.haooz.nexioui.daterangecalendar.CalendarMode
import com.haooz.nexioui.daterangecalendar.DateRangeCalendar
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.basic.Close
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.data.model.FutureCountdown
import com.snuff.glaze.data.model.GoalUnitType
import com.snuff.glaze.data.model.HabitPeriod
import com.snuff.glaze.data.model.TimerMode
import com.snuff.glaze.data.model.TodoCollection
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.data.model.TodoType
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Delete
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.theme.glazeNestedCardColors
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.datetime.LocalDate as KxLocalDate

/**
 * 通用响应式底部弹层（严格对齐 NexioUI Gallery SheetDemo / TabletSheetDemo）：
 * - 手机使用 [BlurBottomSheet]，平板自动切换 [BlurBottomSheetTablet]（居中 560dp）；
 * - 标题栏两端对称放置玻璃 [IconButton]（Close / Ok）；
 * - 启用 `dimBackground = true` 与 `contentRecordKey = true`。
 */
@Composable
fun ResponsiveSheet(
    show: Boolean,
    title: String,
    pageBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    canConfirm: Boolean = true,
    onConfirm: (() -> Unit)? = null,
    content: @Composable (isTablet: Boolean) -> Unit,
) {
    val backdrop = overlayDialogBackdrop(pageBackdrop)
    val tablet = isTabletWidth()

    val startAction: @Composable () -> Unit = {
        IconButton(
            onClick = onDismiss,
            backdrop = LocalSheetContentBackdrop.current ?: backdrop,
            icon = NexioIcons.Basic.Close,
            contentDescription = "关闭",
            modifier = Modifier.padding(start = 16.dp),
            iconSize = 24.dp,
        )
    }
    val endAction: (@Composable () -> Unit)? = if (onConfirm != null) {
        {
            IconButton(
                onClick = onConfirm,
                enabled = canConfirm,
                backdrop = LocalSheetContentBackdrop.current ?: backdrop,
                icon = NexioIcons.Ok,
                contentDescription = "保存",
                modifier = Modifier.padding(end = 16.dp),
                iconSize = 25.dp,
            )
        }
    } else null

    if (tablet) {
        BlurBottomSheetTablet(
            show = show,
            title = title,
            dimBackground = true,
            sheetMaxWidth = 560.dp,
            onDismissRequest = onDismiss,
            startAction = startAction,
            endAction = endAction,
            liquidGlassBackdrop = backdrop,
            contentRecordKey = true,
            content = { content(true) },
        )
    } else {
        BlurBottomSheet(
            show = show,
            title = title,
            dimBackground = true,
            onDismissRequest = onDismiss,
            startAction = startAction,
            endAction = endAction,
            liquidGlassBackdrop = backdrop,
            contentRecordKey = true,
            content = { content(false) },
        )
    }
}

/** 新建 / 编辑待办（普通 / 目标 / 习惯）。 */
@Composable
fun TodoEditorSheet(
    show: Boolean,
    editing: TodoItem?,
    initialCollectionId: String?,
    defaultInToday: Boolean = false,
    defaultHideNextDay: Boolean,
    defaultFocusMinutes: Int,
    defaultShortBreakMinutes: Int,
    defaultLongBreakMinutes: Int,
    collections: List<TodoCollection>,
    tags: List<TodoTag> = emptyList(),
    pageBackdrop: GlassBackdrop,
    onOpenTagManager: () -> Unit = {},
    onSave: (TodoItem, initialSubtasks: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TodoType.NORMAL) }
    var timerMode by remember { mutableStateOf(TimerMode.COUNTDOWN) }
    var durationText by remember { mutableStateOf("25") }
    var shortBreakText by remember { mutableStateOf("5") }
    var longBreakText by remember { mutableStateOf("15") }
    var cycleText by remember { mutableStateOf("1") }
    var collectionId by remember { mutableStateOf<String?>(null) }
    var hideNextDay by remember { mutableStateOf(false) }
    var pinned by remember { mutableStateOf(false) }
    var inToday by remember { mutableStateOf(false) }
    // 目标
    var goalTargetText by remember { mutableStateOf("100") }
    var goalUnitType by remember { mutableStateOf(GoalUnitType.MINUTES) }
    var goalCustomUnit by remember { mutableStateOf("") }
    var goalDeadline by remember { mutableStateOf<KxLocalDate?>(null) }
    var showDeadlinePicker by remember { mutableStateOf(false) }
    // 习惯
    var habitPeriod by remember { mutableStateOf(HabitPeriod.DAILY) }
    var habitTargetText by remember { mutableStateOf("1") }
    var habitUnitType by remember { mutableStateOf(GoalUnitType.TIMES) }
    var habitCustomUnit by remember { mutableStateOf("") }
    // 标签与新建时预填子步骤
    var selectedTagIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var draftSubtaskText by remember { mutableStateOf("") }
    var draftSubtasks by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(show, editing?.id, initialCollectionId, defaultInToday) {
        if (!show) return@LaunchedEffect
        showDeadlinePicker = false
        if (editing != null) {
            title = editing.title
            note = editing.note
            type = editing.type
            timerMode = editing.timerMode
            durationText = editing.durationMinutes.toString()
            shortBreakText = editing.shortBreakMinutes.toString()
            longBreakText = editing.longBreakMinutes.toString()
            cycleText = editing.cycleCount.toString()
            collectionId = editing.collectionId
            hideNextDay = editing.hideNextDay
            pinned = editing.pinned
            inToday = editing.inToday
            goalTargetText = if (editing.goalTarget % 1.0 == 0.0) {
                editing.goalTarget.toInt().toString()
            } else editing.goalTarget.toString()
            goalUnitType = editing.goalUnitType
            goalCustomUnit = editing.goalCustomUnit
            goalDeadline = editing.goalDeadlineDate?.let { runCatching { KxLocalDate.parse(it) }.getOrNull() }
            habitPeriod = editing.habitPeriod
            habitTargetText = editing.habitTargetValue.toString()
            habitUnitType = editing.habitUnitType
            habitCustomUnit = editing.habitCustomUnit
            selectedTagIds = editing.tagIds.toSet()
            draftSubtaskText = ""
            draftSubtasks = emptyList()
        } else {
            title = ""
            note = ""
            type = TodoType.NORMAL
            timerMode = TimerMode.COUNTDOWN
            durationText = defaultFocusMinutes.toString()
            shortBreakText = defaultShortBreakMinutes.toString()
            longBreakText = defaultLongBreakMinutes.toString()
            cycleText = "1"
            collectionId = initialCollectionId
            hideNextDay = defaultHideNextDay
            pinned = false
            inToday = defaultInToday
            goalTargetText = "100"
            goalUnitType = GoalUnitType.MINUTES
            goalCustomUnit = ""
            goalDeadline = null
            habitPeriod = HabitPeriod.DAILY
            habitTargetText = "1"
            habitUnitType = GoalUnitType.TIMES
            habitCustomUnit = ""
            selectedTagIds = emptySet()
            draftSubtaskText = ""
            draftSubtasks = emptyList()
        }
    }

    val canSave = title.isNotBlank() &&
        (type != TodoType.GOAL || (goalTargetText.toDoubleOrNull() ?: 0.0) > 0.0)

    ResponsiveSheet(
        show = show,
        title = if (editing == null) "新建待办" else "编辑待办",
        pageBackdrop = pageBackdrop,
        onDismiss = onDismiss,
        canConfirm = canSave,
        onConfirm = {
            val duration = durationText.toIntOrNull()?.coerceIn(1, 180) ?: 25
            val shortBreak = shortBreakText.toIntOrNull()?.coerceIn(1, 50) ?: 5
            val longBreak = longBreakText.toIntOrNull()?.coerceIn(1, 100) ?: 15
            val cycles = cycleText.toIntOrNull()?.coerceIn(1, 50) ?: 1
            val base = editing ?: TodoItem(title = title.trim())
            val effectiveInToday = if (type == TodoType.HABIT) false else inToday
            val effectiveTodayDate = when {
                !effectiveInToday -> ""
                editing != null && editing.inToday && editing.todayDate.isNotBlank() -> editing.todayDate
                else -> java.time.LocalDate.now().toString()
            }
            onSave(
                base.copy(
                    title = title.trim(),
                    note = note.trim(),
                    type = type,
                    timerMode = timerMode,
                    durationMinutes = duration,
                    shortBreakMinutes = shortBreak,
                    longBreakMinutes = longBreak,
                    cycleCount = cycles,
                    collectionId = collectionId,
                    pinned = pinned,
                    inToday = effectiveInToday,
                    todayDate = effectiveTodayDate,
                    hideNextDay = if (type == TodoType.NORMAL) hideNextDay else false,
                    goalTarget = goalTargetText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0,
                    goalUnitType = goalUnitType,
                    goalCustomUnit = goalCustomUnit.trim(),
                    goalDeadlineDate = goalDeadline?.toString(),
                    habitPeriod = habitPeriod,
                    habitTargetValue = habitTargetText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    habitUnitType = habitUnitType,
                    habitCustomUnit = habitCustomUnit.trim(),
                    tagIds = selectedTagIds.toList(),
                ),
                draftSubtasks,
            )
        },
    ) { tablet ->
        val sheetBackdrop = LocalSheetContentBackdrop.current ?: overlayDialogBackdrop(pageBackdrop)
        val nestedColors = glazeNestedCardColors()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .overScrollVertical()
                .scrollEndHaptic()
                .padding(start = 16.dp, end = 16.dp, bottom = 65.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 标题栏浮在正文上：顶部必须让位，彻底避免首项被标题栏遮挡
            Spacer(Modifier.height(if (tablet) 64.dp else 66.dp))

            // 名称与备注
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
                colors = nestedColors,
            ) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "待办名称",
                    singleLine = true,
                    maxLength = 40,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                TextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "备注（选填）",
                    maxLength = 150,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 核心属性（OptionDropdownMenu 分组卡）
            Column(Modifier.fillMaxWidth()) {
                SmallTitle("基本设置")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                    colors = nestedColors,
                ) {
                    if (editing == null) {
                        OptionDropdownMenu(
                            title = "待办类型",
                            entry = DropdownEntry(
                                items = TodoType.entries.map { t ->
                                    DropdownItem(
                                        text = when (t) {
                                            TodoType.NORMAL -> "普通待办"
                                            TodoType.GOAL -> "目标"
                                            TodoType.HABIT -> "习惯"
                                        },
                                        selected = type == t,
                                        onClick = { type = t },
                                    )
                                },
                            ),
                            liquidGlassBackdrop = sheetBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OptionDropdownMenu(
                        title = "计时方式",
                        entry = DropdownEntry(
                            items = TimerMode.entries.map { m ->
                                DropdownItem(
                                    text = m.label,
                                    selected = timerMode == m,
                                    onClick = { timerMode = m },
                                )
                            },
                        ),
                        liquidGlassBackdrop = sheetBackdrop,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (collections.isNotEmpty()) {
                        OptionDropdownMenu(
                            title = "所属待办集",
                            entry = DropdownEntry(
                                items = buildList {
                                    add(
                                        DropdownItem(
                                            text = "独立待办",
                                            selected = collectionId == null,
                                            onClick = { collectionId = null },
                                        ),
                                    )
                                    collections.forEach { col ->
                                        add(
                                            DropdownItem(
                                                text = col.name,
                                                selected = collectionId == col.id,
                                                onClick = { collectionId = col.id },
                                            ),
                                        )
                                    }
                                },
                            ),
                            liquidGlassBackdrop = sheetBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 倒计时时长配置
            if (timerMode == TimerMode.COUNTDOWN) {
                Column(Modifier.fillMaxWidth()) {
                    SmallTitle("专注与休息时长")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                        colors = nestedColors,
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(15, 25, 35, 45, 60, 90).forEach { min ->
                                GlazeChoiceChip(
                                    label = "${min}分",
                                    selected = durationText == min.toString(),
                                    onClick = { durationText = min.toString() },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextField(
                                value = durationText,
                                onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                                label = "专注(分)",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            TextField(
                                value = shortBreakText,
                                onValueChange = { shortBreakText = it.filter(Char::isDigit).take(2) },
                                label = "短休(分)",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            TextField(
                                value = cycleText,
                                onValueChange = { cycleText = it.filter(Char::isDigit).take(2) },
                                label = "循环次",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        TextField(
                            value = longBreakText,
                            onValueChange = { longBreakText = it.filter(Char::isDigit).take(3) },
                            label = "循环结束后长休息（分钟）",
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 目标专属设置
            if (type == TodoType.GOAL) {
                Column(Modifier.fillMaxWidth()) {
                    SmallTitle("目标设定")
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cardContentSize(),
                        insideMargin = PaddingValues(0.dp),
                        colors = nestedColors,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TextField(
                                    value = goalTargetText,
                                    onValueChange = { goalTargetText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                    label = "目标总量",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                if (goalUnitType == GoalUnitType.CUSTOM) {
                                    TextField(
                                        value = goalCustomUnit,
                                        onValueChange = { goalCustomUnit = it.take(5) },
                                        label = "单位(如页/章)",
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        OptionDropdownMenu(
                            title = "计量单位",
                            entry = DropdownEntry(
                                items = GoalUnitType.entries.map { u ->
                                    DropdownItem(
                                        text = u.label,
                                        selected = goalUnitType == u,
                                        onClick = { goalUnitType = u },
                                    )
                                },
                            ),
                            liquidGlassBackdrop = sheetBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        ArrowPreference(
                            title = "截止日期",
                            endActions = {
                                NexioText(
                                    text = goalDeadline?.toString() ?: "不设截止",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = if (goalDeadline != null) scheme.primary else scheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = { showDeadlinePicker = !showDeadlinePicker },
                        )
                        CardExpand(visible = showDeadlinePicker) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                DateRangeCalendar(
                                    selectedStart = goalDeadline,
                                    selectedEnd = null,
                                    mode = CalendarMode.Single,
                                    initialMonth = goalDeadline ?: run {
                                        val now = java.time.LocalDate.now()
                                        KxLocalDate(now.year, now.monthValue, now.dayOfMonth)
                                    },
                                    onRangeSelected = { picked, _ ->
                                        goalDeadline = picked
                                        showDeadlinePicker = false
                                    },
                                    contentPadding = 0.dp,
                                )
                            }
                        }
                    }
                }
            }

            // 习惯专属设置
            if (type == TodoType.HABIT) {
                Column(Modifier.fillMaxWidth()) {
                    SmallTitle("习惯设定")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = nestedColors,
                    ) {
                        OptionDropdownMenu(
                            title = "习惯周期",
                            entry = DropdownEntry(
                                items = HabitPeriod.entries.map { p ->
                                    DropdownItem(
                                        text = p.label,
                                        selected = habitPeriod == p,
                                        onClick = { habitPeriod = p },
                                    )
                                },
                            ),
                            liquidGlassBackdrop = sheetBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OptionDropdownMenu(
                            title = "计量单位",
                            entry = DropdownEntry(
                                items = GoalUnitType.entries.map { u ->
                                    DropdownItem(
                                        text = u.label,
                                        selected = habitUnitType == u,
                                        onClick = { habitUnitType = u },
                                    )
                                },
                            ),
                            liquidGlassBackdrop = sheetBackdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextField(
                                value = habitTargetText,
                                onValueChange = { habitTargetText = it.filter(Char::isDigit).take(4) },
                                label = "每周期目标量",
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            if (habitUnitType == GoalUnitType.CUSTOM) {
                                TextField(
                                    value = habitCustomUnit,
                                    onValueChange = { habitCustomUnit = it.take(5) },
                                    label = "自定义单位",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 标签多选区
            Column(Modifier.fillMaxWidth()) {
                SmallTitle("标签")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                    colors = nestedColors,
                ) {
                    TodoTagSelectorSection(
                        tags = tags,
                        selectedTagIds = selectedTagIds,
                        onToggleTagId = { tid ->
                            selectedTagIds = if (tid in selectedTagIds) selectedTagIds - tid else selectedTagIds + tid
                        },
                        onOpenTagManager = onOpenTagManager,
                    )
                }
            }

            // 仅新建时提供快捷预填子步骤（编辑时统一在详情页管理）
            if (editing == null) {
                Column(Modifier.fillMaxWidth()) {
                    SmallTitle("子步骤（选填）")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                        colors = nestedColors,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            draftSubtasks.forEachIndexed { idx, step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = "${idx + 1}. $step",
                                        style = NexioTheme.textStyles.body2,
                                        color = scheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FlatIconButton(
                                        onClick = {
                                            draftSubtasks = draftSubtasks.toMutableList().apply { removeAt(idx) }
                                        },
                                        backgroundColor = scheme.secondaryContainer.copy(alpha = 0.6f),
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = NexioIcons.Delete,
                                            contentDescription = "移除步骤",
                                            tint = scheme.error,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TextField(
                                    value = draftSubtaskText,
                                    onValueChange = { draftSubtaskText = it },
                                    label = "输入子步骤后点 +",
                                    singleLine = true,
                                    maxLength = 60,
                                    modifier = Modifier.weight(1f),
                                )
                                FlatIconButton(
                                    onClick = {
                                        val trimmed = draftSubtaskText.trim()
                                        if (trimmed.isNotEmpty()) {
                                            draftSubtasks = draftSubtasks + trimmed
                                            draftSubtaskText = ""
                                        }
                                    },
                                    enabled = draftSubtaskText.isNotBlank(),
                                    backgroundColor = scheme.tertiaryContainer,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Add,
                                        contentDescription = "添加子步骤",
                                        tint = scheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 显示选项
            Column(Modifier.fillMaxWidth()) {
                SmallTitle("选项")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                    colors = nestedColors,
                ) {
                    SwitchPreference(
                        checked = pinned,
                        onCheckedChange = { pinned = it },
                        title = "置顶到列表顶部",
                    )
                    if (type != TodoType.HABIT) {
                        SwitchPreference(
                            checked = inToday,
                            onCheckedChange = { inToday = it },
                            title = "加入「今天」聚焦清单",
                        )
                    }
                    if (type == TodoType.NORMAL) {
                        SwitchPreference(
                            checked = hideNextDay,
                            onCheckedChange = { hideNextDay = it },
                            title = "完成后第二天不显示",
                        )
                    }
                }
            }
        }
    }
}

/** 新建 / 编辑待办集。 */
@Composable
fun CollectionEditorSheet(
    show: Boolean,
    editing: TodoCollection?,
    pageBackdrop: GlassBackdrop,
    onSave: (TodoCollection) -> Unit,
    onDismiss: () -> Unit,
) {
    val swatches = remember {
        listOf(
            0xFF3482FFL, 0xFF0EA5E9L, 0xFF10B981L,
            0xFF8B5CF6L, 0xFFEC4899L, 0xFFF97316L,
        )
    }
    var name by remember { mutableStateOf("") }
    var colorArgb by remember { mutableStateOf(swatches.first()) }
    var sequential by remember { mutableStateOf(false) }
    val semantics = glazeSemanticColors()
    val scheme = NexioTheme.colorScheme

    LaunchedEffect(show, editing?.id) {
        if (!show) return@LaunchedEffect
        if (editing != null) {
            name = editing.name
            colorArgb = editing.colorArgb
            sequential = editing.sequentialExecution
        } else {
            name = ""
            colorArgb = swatches.first()
            sequential = false
        }
    }

    ResponsiveSheet(
        show = show,
        title = if (editing == null) "新建待办集" else "编辑待办集",
        pageBackdrop = pageBackdrop,
        onDismiss = onDismiss,
        canConfirm = name.isNotBlank(),
        onConfirm = {
            val base = editing ?: TodoCollection(name = name.trim())
            onSave(
                base.copy(
                    name = name.trim(),
                    colorArgb = colorArgb,
                    sequentialExecution = sequential,
                ),
            )
        },
    ) { tablet ->
        val nestedColors = glazeNestedCardColors()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .overScrollVertical()
                .scrollEndHaptic()
                .padding(start = 16.dp, end = 16.dp, bottom = 65.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(if (tablet) 64.dp else 66.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
                colors = nestedColors,
            ) {
                TextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "待办集名称",
                    singleLine = true,
                    maxLength = 30,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Column(Modifier.fillMaxWidth()) {
                SmallTitle("标识色")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(16.dp),
                    colors = nestedColors,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        swatches.forEach { argb ->
                            val selected = colorArgb == argb
                            val capsuleShape = remember { ContinuousCapsule() }
                            val interactionSource = remember { MutableInteractionSource() }
                            val sink = remember { SinkFeedback() }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(capsuleShape)
                                    .continuousBackground(Color(argb.toInt()), 17.dp)
                                    .then(
                                        if (selected) {
                                            Modifier.glazeContinuousBorder(2.5.dp, scheme.onSurface, 17.dp)
                                        } else Modifier,
                                    )
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = sink,
                                        onClick = { colorArgb = argb },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = NexioIcons.Basic.Check,
                                        contentDescription = "已选中",
                                        tint = semantics.onAccentSurface,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
                colors = nestedColors,
            ) {
                SwitchPreference(
                    checked = sequential,
                    onCheckedChange = { sequential = it },
                    title = "顺序连续执行",
                    summary = "开启后按列表顺序依次推进子待办",
                )
            }
        }
    }
}

/** 新建 / 编辑未来倒计时。 */
@Composable
fun FutureCountdownEditorSheet(
    show: Boolean,
    editing: FutureCountdown?,
    pageBackdrop: GlassBackdrop,
    onSave: (FutureCountdown) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var targetDate by remember {
        val d = java.time.LocalDate.now().plusDays(30)
        mutableStateOf(KxLocalDate(d.year, d.monthValue, d.dayOfMonth))
    }
    var showOnTimer by remember { mutableStateOf(false) }

    LaunchedEffect(show, editing?.id) {
        if (!show) return@LaunchedEffect
        if (editing != null) {
            title = editing.title
            desc = editing.description
            targetDate = runCatching { KxLocalDate.parse(editing.targetDate) }
                .getOrElse {
                    val d = java.time.LocalDate.now().plusDays(30)
                    KxLocalDate(d.year, d.monthValue, d.dayOfMonth)
                }
            showOnTimer = editing.showOnTimer
        } else {
            title = ""
            desc = ""
            val d = java.time.LocalDate.now().plusDays(30)
            targetDate = KxLocalDate(d.year, d.monthValue, d.dayOfMonth)
            showOnTimer = false
        }
    }

    ResponsiveSheet(
        show = show,
        title = if (editing == null) "新建倒数日" else "编辑倒数日",
        pageBackdrop = pageBackdrop,
        onDismiss = onDismiss,
        canConfirm = title.isNotBlank(),
        onConfirm = {
            val base = editing ?: FutureCountdown(
                title = title.trim(),
                targetDate = targetDate.toString(),
            )
            onSave(
                base.copy(
                    title = title.trim(),
                    description = desc.trim(),
                    targetDate = targetDate.toString(),
                    showOnTimer = showOnTimer,
                ),
            )
        },
    ) { tablet ->
        val nestedColors = glazeNestedCardColors()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .overScrollVertical()
                .scrollEndHaptic()
                .padding(start = 16.dp, end = 16.dp, bottom = 65.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(if (tablet) 64.dp else 66.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(16.dp),
                colors = nestedColors,
            ) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "名称（如：考研初试）",
                    singleLine = true,
                    maxLength = 30,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                TextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = "描述（选填）",
                    singleLine = true,
                    maxLength = 60,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
                colors = nestedColors,
            ) {
                SwitchPreference(
                    checked = showOnTimer,
                    onCheckedChange = { showOnTimer = it },
                    title = "在计时页格言下方显示",
                )
            }

            Column(Modifier.fillMaxWidth()) {
                SmallTitle("目标日期：$targetDate")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(12.dp),
                    colors = nestedColors,
                ) {
                    DateRangeCalendar(
                        selectedStart = targetDate,
                        selectedEnd = null,
                        mode = CalendarMode.Single,
                        initialMonth = targetDate,
                        onRangeSelected = { picked, _ -> targetDate = picked },
                        contentPadding = 0.dp,
                    )
                }
            }
        }
    }
}
