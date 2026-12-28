package com.snuff.glaze.ui.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.haooz.nexioui.background.BgEffectBackground
import com.snuff.glaze.ui.components.GlazeStaticAuroraBackground
import com.haooz.nexioui.button.FlatIconButton
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.nexioui.window.isTabletWidth
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.snuff.glaze.data.model.MottoItem
import com.snuff.glaze.ui.components.GlazeTag
import com.snuff.glaze.ui.components.LocalEmbeddedInSplitPane
import com.snuff.glaze.ui.components.rememberGlazeAuroraVersion
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.components.rememberScrollSettleTick
import com.snuff.glaze.ui.theme.glazeSemanticColors

@Composable
fun MottoScreen(
    mottos: List<MottoItem>,
    useDynamicBg: Boolean,
    onAddMotto: (String) -> Unit,
    onDeleteMotto: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val isDark = NexioTheme.isDark
    val layoutDirection = LocalLayoutDirection.current
    val pageBackdrop = rememberGlazeSampleBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()
    val dynamicOn = LocalPageVisible.current && !LocalContentFrozen.current && useDynamicBg
    var showAddDialog by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    val customMottos = remember(mottos) { mottos.filter { !it.isBuiltIn } }
    val builtInMottos = remember(mottos) { mottos.filter { it.isBuiltIn } }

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
                mottos,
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
                    if (customMottos.isNotEmpty()) {
                        item { SmallTitle("自定义格言 (${customMottos.size})") }
                        items(customMottos, key = { it.id }) { motto ->
                            Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        NexioText(
                                            text = motto.content,
                                            style = NexioTheme.textStyles.body2,
                                            color = scheme.onSurface,
                                        )
                                    }
                                    FlatIconButton(
                                        onClick = { onDeleteMotto(motto.id) },
                                        backgroundColor = semantics.nestedSurface,
                                    ) {
                                        Icon(
                                            imageVector = NexioIcons.Delete,
                                            contentDescription = "删除",
                                            tint = scheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { SmallTitle("内置精选 (${builtInMottos.size})") }
                    items(builtInMottos, key = { it.id }) { motto ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(16.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = motto.content,
                                    style = NexioTheme.textStyles.body2,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                GlazeTag(
                                    text = "内置",
                                    containerColor = semantics.nestedSurface,
                                    contentColor = scheme.onSurfaceVariant,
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
                title = "格言管理",
                largeTitle = "格言管理",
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
                endAction = { backdropAlpha, shadowAlpha ->
                    IconButton(
                        onClick = {
                            draft = ""
                            showAddDialog = true
                        },
                        backdrop = pageBackdrop,
                        icon = NexioIcons.Add,
                        contentDescription = "添加格言",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                },
            )

            val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
            OverlayDialog(
                show = showAddDialog,
                title = "添加自定义格言",
                summary = "将在专注计时页上方随机展示",
                liquidGlassBackdrop = dialogBackdrop,
                onDismissRequest = { showAddDialog = false },
                onDismissFinished = { draft = "" },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = "输入格言内容",
                        maxLength = 150,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showAddDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        FlatTextButton(
                            text = "添加",
                            enabled = draft.isNotBlank(),
                            onClick = {
                                onAddMotto(draft)
                                showAddDialog = false
                            },
                            textColor = scheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
