package com.snuff.glaze.ui.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.basic.Check
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.TodoItem
import com.snuff.glaze.ui.components.GlazeDragHandle
import com.snuff.glaze.ui.components.GlazeReorderableColumn
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick

@Composable
fun SortTodoScreen(
    todos: List<TodoItem>,
    useDynamicBg: Boolean,
    onSaveOrder: (List<String>) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val items = remember(todos) {
        mutableStateListOf<TodoItem>().apply { addAll(todos) }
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
                items.map { it.id },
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
                        bottom = 32.dp + innerPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "sort_hint") {
                        NexioText(
                            text = "按住左侧手柄或长按卡片拖动排序，点击右上角保存",
                            style = NexioTheme.textStyles.footnote1,
                            color = scheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    item(key = "todo_reorder_list") {
                        GlazeReorderableColumn(
                            items = items.toList(),
                            key = { it.id },
                            itemSpacing = 10.dp,
                            parentListState = listState,
                            elevateOnDrag = false,
                            dragCornerRadius = 20.dp,
                            enableLongPress = true,
                            onReorderFinished = { reordered ->
                                items.clear()
                                items.addAll(reordered)
                            },
                        ) { _, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(start = 6.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GlazeDragHandle(
                                        modifier = dragHandleModifier,
                                        active = isDragging,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            NexioText(
                                                text = item.title,
                                                style = NexioTheme.textStyles.headline2,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                            )
                                            if (item.pinned) GlazeTag(text = "置顶")
                                        }
                                        NexioText(
                                            text = "${item.type.label} · ${item.timerMode.label}",
                                            style = NexioTheme.textStyles.footnote2,
                                            color = scheme.onSurfaceVariant,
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
                title = "编辑排序",
                largeTitle = "编辑排序",
                titleStartAligned = isTabletWidth(),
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
                endAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = { onSaveOrder(items.map { it.id }) },
                        backdrop = pageBackdrop,
                        icon = NexioIcons.Basic.Check,
                        contentDescription = "保存排序",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )
        }
    }
}
