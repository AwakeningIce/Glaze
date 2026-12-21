package com.snuff.glaze.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.diag.GlazeDiagnostics
import com.snuff.glaze.ui.components.LocalGlazeSnackbar
import com.snuff.glaze.ui.theme.glazeSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 实时诊断日志查看 / 一键复制 / 导出弹窗（用于真机排查材质页打不开问题）。 */
@Composable
fun DiagLogDialog(
    show: Boolean,
    pageBackdrop: GlassBackdrop,
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalGlazeSnackbar.current
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)

    var logText by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    LaunchedEffect(show) {
        if (show) {
            logText = withContext(Dispatchers.IO) { GlazeDiagnostics.readAll() }
            // 自动滚到底部查看最新日志
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val content = GlazeDiagnostics.readAll()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("无法打开目标文件")
                }
            }
            res.onSuccess {
                snackbar?.show("诊断日志已导出")
            }.onFailure { err ->
                snackbar?.show("导出失败：${err.message ?: "未知错误"}")
            }
        }
    }

    OverlayDialog(
        show = show,
        title = "诊断日志",
        summary = "复现材质页问题后可一键复制或导出文件",
        liquidGlassBackdrop = dialogBackdrop,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = "日志路径：${GlazeDiagnostics.externalLogPath()}",
                style = NexioTheme.textStyles.footnote2,
                color = scheme.onSurfaceVariantSummary,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 200.dp)
                    .continuousBackground(semantics.nestedSurface, 14.dp)
                    .padding(10.dp)
                    .verticalScroll(scrollState),
            ) {
                SelectionContainer {
                    NexioText(
                        text = logText.ifBlank { "暂无日志记录" },
                        style = NexioTheme.textStyles.footnote2.copy(
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlatTextButton(
                    text = "复制",
                    onClick = {
                        val content = GlazeDiagnostics.readAll()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("GlazeDiagLog", content))
                        snackbar?.show("已复制全部诊断日志")
                    },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "导出",
                    onClick = {
                        exportLauncher.launch("glaze-diag.txt")
                    },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "清空",
                    onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) { GlazeDiagnostics.clear() }
                            logText = "日志已清空。"
                            snackbar?.show("诊断日志已清空")
                        }
                    },
                    textColor = scheme.error,
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = "关闭",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
