package com.snuff.glaze.ui.timeline

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.data.model.FocusSession
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.GlazeTimeWheelPicker
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** 手动补录专注记录弹窗（使用 NumberPicker 滚轮选开始时间，限制近 30 天、1~480 分钟）。 */
@Composable
fun ManualSessionDialog(
    show: Boolean,
    initialDate: LocalDate,
    todos: List<TodoItem>,
    pageBackdrop: GlassBackdrop,
    onSave: (
        todo: TodoItem?,
        customTitle: String,
        startAt: Long,
        durationMinutes: Int,
        reflection: String,
    ) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scheme = NexioTheme.colorScheme
    val today = LocalDate.now()

    var selectedDate by remember(show, initialDate) {
        mutableStateOf(
            when {
                initialDate.isAfter(today) -> today
                initialDate.isBefore(today.minusDays(30)) -> today.minusDays(30)
                else -> initialDate
            },
        )
    }
    var selectedTodoId by remember(show) {
        mutableStateOf(todos.firstOrNull { !it.completed }?.id ?: todos.firstOrNull()?.id)
    }
    var customTitle by remember(show) { mutableStateOf("") }
    var startHour by remember(show) { mutableIntStateOf(9) }
    var startMinute by remember(show) { mutableIntStateOf(0) }
    var durationText by remember(show) { mutableStateOf("25") }
    var reflection by remember(show) { mutableStateOf("") }
    var errorHint by remember(show) { mutableStateOf("") }

    OverlayDialog(
        show = show,
        title = "补录专注记录",
        summary = "支持近 30 天内补录，单次 1～480 分钟",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText("日期", style = NexioTheme.textStyles.body2, color = scheme.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlazeChoiceChip(
                        label = "−1天",
                        selected = false,
                        onClick = {
                            val prev = selectedDate.minusDays(1)
                            if (!prev.isBefore(today.minusDays(30))) selectedDate = prev
                        },
                    )
                    NexioText(
                        text = selectedDate.format(DATE_FMT),
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurface,
                    )
                    GlazeChoiceChip(
                        label = "+1天",
                        selected = false,
                        onClick = {
                            val next = selectedDate.plusDays(1)
                            if (!next.isAfter(today)) selectedDate = next
                        },
                    )
                }
            }

            NexioText("关联待办", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlazeChoiceChip(
                    label = "无关联待办",
                    selected = selectedTodoId == null,
                    onClick = { selectedTodoId = null },
                )
                todos.take(20).forEach { todo ->
                    GlazeChoiceChip(
                        label = todo.title,
                        selected = selectedTodoId == todo.id,
                        onClick = { selectedTodoId = todo.id },
                    )
                }
            }

            if (selectedTodoId == null) {
                TextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = "事项名称（可选）",
                )
            }

            NexioText("开始时间", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
            GlazeTimeWheelPicker(
                hour = startHour,
                minute = startMinute,
                onHourChange = { startHour = it },
                onMinuteChange = { startMinute = it },
            )

            TextField(
                value = durationText,
                onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                label = "时长（分钟）",
                singleLine = true,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(15, 25, 45, 60, 90).forEach { m ->
                    GlazeChoiceChip(
                        label = "${m}分",
                        selected = durationText == m.toString(),
                        onClick = { durationText = m.toString() },
                    )
                }
            }

            TextField(
                value = reflection,
                onValueChange = { reflection = it },
                label = "专注心得（可选）",
            )

            if (errorHint.isNotEmpty()) {
                NexioText(
                    text = errorHint,
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.error,
                )
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "保存补录",
                    onClick = {
                        val d = durationText.toIntOrNull()
                        if (d == null || d !in 1..480) {
                            errorHint = "时长需在 1～480 分钟之间"
                        } else {
                            errorHint = ""
                            val startAt = selectedDate.atTime(startHour, startMinute)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                            val targetTodo = todos.firstOrNull { it.id == selectedTodoId }
                            onSave(targetTodo, customTitle, startAt, d, reflection)
                        }
                    },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** 编辑专注记录弹窗（独立 show + onDismissFinished 保留完整退场动画）。 */
@Composable
fun SessionEditDialog(
    show: Boolean,
    session: FocusSession?,
    todos: List<TodoItem>,
    pageBackdrop: GlassBackdrop,
    onSave: (id: String, newDurationSeconds: Int, newTodoId: String?, newTitle: String, reflection: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val maxMinutes = ((session?.durationSeconds ?: 60) / 60).coerceAtLeast(1)

    var selectedTodoId by remember(session?.id) { mutableStateOf(session?.todoId) }
    var durationText by remember(session?.id) { mutableStateOf(maxMinutes.toString()) }
    var reflection by remember(session?.id) { mutableStateOf(session?.reflection ?: "") }
    var confirmDelete by remember(session?.id) { mutableStateOf(false) }

    val timeSummary = remember(session?.id) {
        if (session == null) "" else {
            val zone = ZoneId.systemDefault()
            val startStr = Instant.ofEpochMilli(session.startAt).atZone(zone).toLocalTime().format(TIME_FMT)
            val endStr = Instant.ofEpochMilli(session.endAt).atZone(zone).toLocalTime().format(TIME_FMT)
            "${session.businessDate} · $startStr – $endStr"
        }
    }

    OverlayDialog(
        show = show && session != null,
        title = "编辑专注记录",
        summary = if (session?.isManual == true) "$timeSummary（手动补录）" else timeSummary,
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        if (session != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (session.abandonReason.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .continuousBackground(semantics.nestedSurface, 12.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NexioText("打断原因", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                        NexioText(session.abandonReason, style = NexioTheme.textStyles.footnote1, color = scheme.onSurface)
                    }
                }

                TextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                    label = "时长（分钟，最多可改为 $maxMinutes 分钟）",
                )

                NexioText("所属待办（可转移）", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlazeChoiceChip(
                        label = "保持原名称",
                        selected = selectedTodoId == null,
                        onClick = { selectedTodoId = null },
                    )
                    todos.take(20).forEach { todo ->
                        GlazeChoiceChip(
                            label = todo.title,
                            selected = selectedTodoId == todo.id,
                            onClick = { selectedTodoId = todo.id },
                        )
                    }
                }

                TextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    label = "专注心得",
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FlatTextButton(
                        text = if (confirmDelete) "确认删除" else "删除记录",
                        onClick = {
                            if (confirmDelete) {
                                onDelete(session.id)
                            } else {
                                confirmDelete = true
                            }
                        },
                        textColor = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    FlatTextButton(
                        text = "保存修改",
                        onClick = {
                            val mins = (durationText.toIntOrNull() ?: maxMinutes).coerceIn(1, maxMinutes)
                            val newTodo = todos.firstOrNull { it.id == selectedTodoId }
                            val newTitle = newTodo?.title ?: session.todoTitleSnapshot
                            onSave(session.id, mins * 60, newTodo?.id, newTitle, reflection)
                        },
                        textColor = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** 作息打卡补录 / 修改 / 删除弹窗（使用官方 NumberPicker 滚轮选择器）。 */
@Composable
fun ClockOnBackfillDialog(
    show: Boolean,
    initialDate: LocalDate,
    initialType: ClockOnType,
    existingRecord: ClockOnRecord? = null,
    pageBackdrop: GlassBackdrop,
    onSave: (type: ClockOnType, date: LocalDate, hour: Int, minute: Int) -> Unit,
    onDelete: (id: String) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scheme = NexioTheme.colorScheme
    val today = LocalDate.now()

    var type by remember(show, existingRecord?.id, initialType) { mutableStateOf(existingRecord?.type ?: initialType) }
    var selectedDate by remember(show, existingRecord?.id, initialDate) {
        mutableStateOf(
            if (existingRecord != null) {
                runCatching { LocalDate.parse(existingRecord.businessDate) }.getOrDefault(initialDate)
            } else {
                initialDate.coerceAtMost(today)
            },
        )
    }
    var hour by remember(show, existingRecord?.id, initialType) {
        mutableIntStateOf(
            if (existingRecord != null) {
                Instant.ofEpochMilli(existingRecord.timestamp).atZone(ZoneId.systemDefault()).hour
            } else {
                if (initialType == ClockOnType.WAKE_UP) 7 else 23
            },
        )
    }
    var minute by remember(show, existingRecord?.id, initialType) {
        mutableIntStateOf(
            if (existingRecord != null) {
                Instant.ofEpochMilli(existingRecord.timestamp).atZone(ZoneId.systemDefault()).minute
            } else {
                30
            },
        )
    }

    LaunchedEffect(type, existingRecord?.id) {
        if (existingRecord == null) {
            hour = if (type == ClockOnType.WAKE_UP) 7 else 23
            minute = if (type == ClockOnType.WAKE_UP) 30 else 0
        }
    }

    OverlayDialog(
        show = show,
        title = if (existingRecord == null) "补录作息打卡" else "修改作息打卡",
        summary = "滚动选择日期、类型与时间",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClockOnType.entries.forEach { t ->
                    GlazeChoiceChip(
                        label = t.label,
                        selected = type == t,
                        onClick = { type = t },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText("日期", style = NexioTheme.textStyles.body2, color = scheme.onSurfaceVariant)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlazeChoiceChip(
                        label = "−1天",
                        selected = false,
                        onClick = { selectedDate = selectedDate.minusDays(1) },
                    )
                    NexioText(
                        text = selectedDate.format(DATE_FMT),
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurface,
                    )
                    GlazeChoiceChip(
                        label = "+1天",
                        selected = false,
                        onClick = {
                            val next = selectedDate.plusDays(1)
                            if (!next.isAfter(today)) selectedDate = next
                        },
                    )
                }
            }

            GlazeTimeWheelPicker(
                hour = hour,
                minute = minute,
                onHourChange = { hour = it },
                onMinuteChange = { minute = it },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (existingRecord != null) {
                    FlatTextButton(
                        text = "删除",
                        onClick = { onDelete(existingRecord.id) },
                        textColor = scheme.error,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    FlatTextButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
                FlatTextButton(
                    text = "保存",
                    onClick = { onSave(type, selectedDate, hour, minute) },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
