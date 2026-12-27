package com.snuff.glaze.ui.todo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Tune
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.TodoTag
import com.snuff.glaze.ui.components.glazeContinuousBorder
import com.snuff.glaze.ui.theme.glazeSemanticColors

/** 8 套柔和低饱和标签色板，贴合 NexioUI 通透现代风格。 */
val GLAZE_TAG_PALETTE: List<Long> = listOf(
    0xFF3482FF, // 晴空蓝
    0xFF28A97C, // 青岚绿
    0xFF8B6CF6, // 柔光紫
    0xFFEC7A43, // 暖阳橙
    0xFFE55C7C, // 莓果粉
    0xFF1CA3B8, // 湖水青
    0xFFC99220, // 琥珀黄
    0xFF6B778C, // 石墨灰
)

/** 无边框连续圆角染色标签胶囊。 */
@Composable
fun TodoTagPill(
    tag: TodoTag,
    compact: Boolean = true,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val accent = Color(tag.colorArgb.toInt())
    val bgColor = if (selected) accent else accent.copy(alpha = 0.14f)
    val fgColor = if (selected) Color.White else accent
    val shape = remember { ContinuousCapsule() }
    val baseModifier = Modifier
        .clip(shape)
        .continuousBackground(bgColor, 12.dp)
        .let { m ->
            if (onClick != null) {
                val interaction = remember { MutableInteractionSource() }
                val sink = remember { SinkFeedback() }
                m.clickable(
                    interactionSource = interaction,
                    indication = sink,
                    onClick = onClick,
                )
            } else m
        }
        .padding(
            horizontal = if (compact) 8.dp else 12.dp,
            vertical = if (compact) 2.dp else 6.dp,
        )

    Box(modifier = baseModifier, contentAlignment = Alignment.Center) {
        NexioText(
            text = tag.name,
            style = if (compact) NexioTheme.textStyles.footnote2 else NexioTheme.textStyles.footnote1,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 列表顶部多标签横向筛选胶囊栏（仅在已创建标签时展示）。 */
@Composable
fun TodoTagFilterRow(
    tags: List<TodoTag>,
    selectedTagIds: Set<String>,
    onToggleTag: (String) -> Unit,
    onOpenTagManager: () -> Unit,
) {
    if (tags.isEmpty()) return
    val scheme = NexioTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tags.forEach { tag ->
                TodoTagPill(
                    tag = tag,
                    compact = false,
                    selected = tag.id in selectedTagIds,
                    onClick = { onToggleTag(tag.id) },
                )
            }
        }
        FlatIconButton(
            onClick = onOpenTagManager,
            backgroundColor = scheme.surfaceContainer,
            modifier = Modifier.size(34.dp),
        ) {
            Icon(
                imageVector = NexioIcons.Tune,
                contentDescription = "管理标签",
                tint = scheme.onSurfaceSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** 供 [TodoEditorSheet] 使用的标签多选区。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodoTagSelectorSection(
    tags: List<TodoTag>,
    selectedTagIds: Set<String>,
    onToggleTagId: (String) -> Unit,
    onOpenTagManager: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = "标签（可多选）",
                style = NexioTheme.textStyles.body2,
                color = scheme.onSurface,
            )
            FlatIconButton(
                onClick = onOpenTagManager,
                backgroundColor = scheme.tertiaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (tags.isEmpty()) NexioIcons.Add else NexioIcons.Tune,
                    contentDescription = "管理标签",
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        if (tags.isEmpty()) {
            NexioText(
                text = "还没有标签，点右上角 + 创建一个吧",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    TodoTagPill(
                        tag = tag,
                        compact = false,
                        selected = tag.id in selectedTagIds,
                        onClick = { onToggleTagId(tag.id) },
                    )
                }
            }
        }
    }
}

/** 液态玻璃标签管理弹窗（新建 / 重命名 / 选色 / 删除）。 */
@Composable
fun TodoTagManagerDialog(
    show: Boolean,
    tags: List<TodoTag>,
    dialogBackdrop: GlassBackdrop,
    onUpsertTag: (TodoTag) -> Unit,
    onDeleteTag: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    var editingTagId by remember { mutableStateOf<String?>(null) }
    var nameDraft by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(GLAZE_TAG_PALETTE.first()) }

    fun resetDraft() {
        editingTagId = null
        nameDraft = ""
        selectedColor = GLAZE_TAG_PALETTE.first()
    }

    OverlayDialog(
        show = show,
        title = "管理待办标签",
        summary = "创建彩色标签，方便在待办列表中快速筛选归类",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = {
            resetDraft()
            onDismiss()
        },
        onDismissFinished = { resetDraft() },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tags.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { tag ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TodoTagPill(tag = tag, compact = false)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FlatIconButton(
                                    onClick = {
                                        editingTagId = tag.id
                                        nameDraft = tag.name
                                        selectedColor = tag.colorArgb
                                    },
                                    backgroundColor = semantics.nestedSurface,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Edit,
                                        contentDescription = "编辑标签",
                                        tint = scheme.onSurfaceSecondary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                FlatIconButton(
                                    onClick = {
                                        if (editingTagId == tag.id) resetDraft()
                                        onDeleteTag(tag.id)
                                    },
                                    backgroundColor = semantics.nestedSurface,
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = NexioIcons.Delete,
                                        contentDescription = "删除标签",
                                        tint = scheme.error,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            TextField(
                value = nameDraft,
                onValueChange = { nameDraft = it.take(12) },
                label = if (editingTagId == null) "新标签名称（如 考研）" else "修改标签名称",
                singleLine = true,
                maxLength = 12,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GLAZE_TAG_PALETTE.forEach { argb ->
                    val color = Color(argb.toInt())
                    val isSelected = selectedColor == argb
                    val interaction = remember { MutableInteractionSource() }
                    val sink = remember { SinkFeedback() }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(ContinuousCapsule())
                            .continuousBackground(color, 15.dp)
                            .then(
                                if (isSelected) {
                                    Modifier.glazeContinuousBorder(2.dp, scheme.onSurface, 15.dp)
                                } else Modifier,
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = sink,
                            ) { selectedColor = argb },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = NexioIcons.Basic.Check,
                                contentDescription = "已选中",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        resetDraft()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(),
                    modifier = Modifier.weight(1f),
                ) {
                    NexioText(
                        text = "完成",
                        style = NexioTheme.textStyles.button,
                        color = scheme.onSecondaryVariant,
                    )
                }
                Button(
                    onClick = {
                        val trimmed = nameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            val existing = tags.firstOrNull { it.id == editingTagId }
                            val updated = existing?.copy(
                                name = trimmed,
                                colorArgb = selectedColor,
                            ) ?: TodoTag(
                                name = trimmed,
                                colorArgb = selectedColor,
                            )
                            onUpsertTag(updated)
                            resetDraft()
                        }
                    },
                    enabled = nameDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    NexioText(
                        text = if (editingTagId == null) "添加标签" else "保存修改",
                        style = NexioTheme.textStyles.button,
                        color = scheme.onPrimary,
                    )
                }
            }
        }
    }
}
