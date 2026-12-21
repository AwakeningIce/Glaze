package com.snuff.glaze.ui.todo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.checkboxpreference.CheckboxLocation
import com.haooz.nexioui.checkboxpreference.CheckboxPreference
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.snuff.glaze.data.model.TodoItem

@Composable
fun MergeTodoDialog(
    show: Boolean,
    sourceTodo: TodoItem?,
    allTodos: List<TodoItem>,
    pageBackdrop: GlassBackdrop,
    onConfirmMerge: (targetId: String, sourceId: String, mergedTitle: String) -> Unit,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val candidates = remember(sourceTodo, allTodos) {
        if (sourceTodo == null) emptyList() else allTodos.filter { it.id != sourceTodo.id }
    }
    var selectedTargetId by remember(sourceTodo?.id) { mutableStateOf(candidates.firstOrNull()?.id) }
    var mergedTitle by remember(sourceTodo?.id) { mutableStateOf(candidates.firstOrNull()?.title ?: "") }

    LaunchedEffect(selectedTargetId) {
        val target = candidates.firstOrNull { it.id == selectedTargetId }
        if (target != null && mergedTitle.isBlank()) {
            mergedTitle = target.title
        }
    }

    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scheme = NexioTheme.colorScheme

    OverlayDialog(
        show = show && sourceTodo != null,
        title = "合并待办",
        summary = sourceTodo?.let { "将「${it.title}」的记录并入目标待办后移除" },
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        if (sourceTodo != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (candidates.isEmpty()) {
                    NexioText(
                        text = "当前没有其他可合并的待办。",
                        style = NexioTheme.textStyles.body2,
                        color = scheme.onSurfaceVariantSummary,
                    )
                } else {
                    NexioText(
                        text = "选择合并目标",
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        candidates.forEachIndexed { idx, candidate ->
                            CheckboxPreference(
                                title = candidate.title,
                                summary = candidate.type.label,
                                checked = candidate.id == selectedTargetId,
                                onCheckedChange = {
                                    selectedTargetId = candidate.id
                                    mergedTitle = candidate.title
                                },
                                checkboxLocation = CheckboxLocation.End,
                            )
                            if (idx != candidates.lastIndex) HorizontalDivider()
                        }
                    }
                    TextField(
                        value = mergedTitle,
                        onValueChange = { mergedTitle = it },
                        label = "合并后的名称",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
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
                        text = "开始合并",
                        onClick = {
                            val targetId = selectedTargetId
                            if (targetId != null && mergedTitle.isNotBlank()) {
                                onConfirmMerge(targetId, sourceTodo.id, mergedTitle.trim())
                            }
                        },
                        enabled = selectedTargetId != null && mergedTitle.isNotBlank(),
                        textColor = scheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
