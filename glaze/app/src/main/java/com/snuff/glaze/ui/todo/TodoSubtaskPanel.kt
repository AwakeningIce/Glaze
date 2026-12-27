package com.snuff.glaze.ui.todo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.checkbox.Checkbox
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.snuff.glaze.data.model.TodoSubtask
import com.snuff.glaze.ui.theme.glazeSemanticColors

/** 供待办列表卡片原地 [com.haooz.nexioui.cardexpand.CardExpand] 展开的紧凑子步骤勾选区。 */
@Composable
fun TodoSubtaskInlineExpand(
    subtasks: List<TodoSubtask>,
    onToggleSubtask: (String) -> Unit,
    onAddSubtask: ((String) -> Unit)? = null,
) {
    val scheme = NexioTheme.colorScheme
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        subtasks.forEach { st ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Checkbox(
                    state = if (st.completed) ToggleableState.On else ToggleableState.Off,
                    onClick = { onToggleSubtask(st.id) },
                )
                NexioText(
                    text = st.title,
                    style = NexioTheme.textStyles.body2.copy(
                        textDecoration = if (st.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (st.completed) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (onAddSubtask != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = "添加子步骤",
                    singleLine = true,
                    maxLength = 60,
                    modifier = Modifier.weight(1f),
                )
                FlatIconButton(
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddSubtask(trimmed)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank(),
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

/** 供 [TodoDetailScreen] 使用的完整子步骤管理卡片（含进度条、勾选、排序与快速添加）。 */
@Composable
fun TodoSubtaskCardSection(
    subtasks: List<TodoSubtask>,
    onAddSubtask: (String) -> Unit,
    onToggleSubtask: (String) -> Unit,
    onDeleteSubtask: (String) -> Unit,
    onMoveSubtask: (id: String, up: Boolean) -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    var newTitle by remember { mutableStateOf("") }
    val doneCount = subtasks.count { it.completed }
    val ratio = if (subtasks.isEmpty()) 0f else doneCount.toFloat() / subtasks.size.toFloat()

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SmallTitle("子步骤")
            if (subtasks.isNotEmpty()) {
                NexioText(
                    text = "已完成 $doneCount / ${subtasks.size}",
                    style = NexioTheme.textStyles.footnote1,
                    color = if (doneCount == subtasks.size) scheme.primary else scheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (subtasks.isNotEmpty()) {
                    ProgressBar(progress = ratio)
                    subtasks.forEachIndexed { idx, st ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                state = if (st.completed) ToggleableState.On else ToggleableState.Off,
                                onClick = { onToggleSubtask(st.id) },
                            )
                            NexioText(
                                text = st.title,
                                style = NexioTheme.textStyles.body2.copy(
                                    textDecoration = if (st.completed) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                color = if (st.completed) scheme.onSurfaceVariant else scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (subtasks.size > 1) {
                                FlatIconButton(
                                    onClick = { onMoveSubtask(st.id, true) },
                                    enabled = idx > 0,
                                    backgroundColor = semantics.nestedSurface,
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.ChevronForward,
                                        contentDescription = "上移",
                                        tint = if (idx > 0) scheme.onSurfaceSecondary else scheme.onSurfaceVariant.copy(alpha = 0.3f),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(-90f),
                                    )
                                }
                                FlatIconButton(
                                    onClick = { onMoveSubtask(st.id, false) },
                                    enabled = idx < subtasks.lastIndex,
                                    backgroundColor = semantics.nestedSurface,
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.ChevronForward,
                                        contentDescription = "下移",
                                        tint = if (idx < subtasks.lastIndex) scheme.onSurfaceSecondary else scheme.onSurfaceVariant.copy(alpha = 0.3f),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .rotate(90f),
                                    )
                                }
                            }
                            FlatIconButton(
                                onClick = { onDeleteSubtask(st.id) },
                                backgroundColor = semantics.nestedSurface,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = NexioIcons.Delete,
                                    contentDescription = "删除子步骤",
                                    tint = scheme.error,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                } else {
                    NexioText(
                        text = "把大任务拆成几个小步骤，推进更轻松",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = "输入新步骤",
                        singleLine = true,
                        maxLength = 60,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val trimmed = newTitle.trim()
                            if (trimmed.isNotEmpty()) {
                                onAddSubtask(trimmed)
                                newTitle = ""
                            }
                        },
                        enabled = newTitle.isNotBlank(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        NexioText(
                            text = "添加",
                            style = NexioTheme.textStyles.button,
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

/** 供 [com.snuff.glaze.ui.timer.FocusTimerScreen] 使用的液态玻璃子步骤快捷勾选弹窗。 */
@Composable
fun FocusTimerSubtaskDialog(
    show: Boolean,
    todoTitle: String,
    subtasks: List<TodoSubtask>,
    dialogBackdrop: GlassBackdrop,
    onToggleSubtask: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val doneCount = subtasks.count { it.completed }
    val ratio = if (subtasks.isEmpty()) 0f else doneCount.toFloat() / subtasks.size.toFloat()

    OverlayDialog(
        show = show,
        title = "子步骤进度",
        summary = if (todoTitle.isNotBlank()) "$todoTitle · 已完成 $doneCount / ${subtasks.size}" else "已完成 $doneCount / ${subtasks.size}",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (subtasks.isNotEmpty()) {
                ProgressBar(progress = ratio)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (subtasks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "当前待办暂无子步骤",
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    subtasks.forEach { st ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Checkbox(
                                state = if (st.completed) ToggleableState.On else ToggleableState.Off,
                                onClick = { onToggleSubtask(st.id) },
                            )
                            NexioText(
                                text = st.title,
                                style = NexioTheme.textStyles.body2.copy(
                                    textDecoration = if (st.completed) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                color = if (st.completed) scheme.onSurfaceVariant else scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                NexioText(
                    text = "继续专注",
                    style = NexioTheme.textStyles.button,
                    color = scheme.onPrimary,
                )
            }
        }
    }
}
