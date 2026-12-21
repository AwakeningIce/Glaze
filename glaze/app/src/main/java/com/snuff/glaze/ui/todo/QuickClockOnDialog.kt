package com.snuff.glaze.ui.todo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.cardexpand.CardExpand
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.data.model.ClockOnRecord
import com.snuff.glaze.data.model.ClockOnType
import com.snuff.glaze.ui.components.GlazeTimeWheelPicker
import com.snuff.glaze.ui.theme.glazeSemanticColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun QuickClockOnDialog(
    show: Boolean,
    records: List<ClockOnRecord>,
    wakeThresholdMinutes: Int,
    sleepThresholdMinutes: Int,
    pageBackdrop: GlassBackdrop,
    onClockOn: (ClockOnType) -> Unit,
    onUpdateThresholds: (wakeMinutes: Int, sleepMinutes: Int) -> Unit = { _, _ -> },
    onRequestBackfill: () -> Unit = {},
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    val today = LocalDate.now().toString()
    val todayWake = records.firstOrNull { it.businessDate == today && it.type == ClockOnType.WAKE_UP }
    val todaySleep = records.firstOrNull { it.businessDate == today && it.type == ClockOnType.SLEEP }
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val scheme = NexioTheme.colorScheme
    var showThresholdEditor by remember(show) { mutableStateOf(false) }

    val wakeTargetText = LocalTime.of(wakeThresholdMinutes / 60, wakeThresholdMinutes % 60).format(HH_MM)
    val sleepTargetText = LocalTime.of(sleepThresholdMinutes / 60, sleepThresholdMinutes % 60).format(HH_MM)

    OverlayDialog(
        show = show,
        title = "作息打卡",
        summary = "早起分界 $wakeTargetText · 早睡分界 $sleepTargetText",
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
            ClockOnStatusRow(
                label = "今日起床",
                record = todayWake,
                earlyText = "早起",
                lateText = "晚起",
            )
            HorizontalDivider()
            ClockOnStatusRow(
                label = "今日睡眠",
                record = todaySleep,
                earlyText = "早睡",
                lateText = "晚睡",
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onClockOn(ClockOnType.WAKE_UP) },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    NexioText(
                        text = if (todayWake == null) "起床打卡" else "更新起床",
                        style = NexioTheme.textStyles.button,
                    )
                }
                Button(
                    onClick = { onClockOn(ClockOnType.SLEEP) },
                    colors = ButtonDefaults.buttonColors(),
                    modifier = Modifier.weight(1f).height(46.dp),
                ) {
                    NexioText(
                        text = if (todaySleep == null) "睡眠打卡" else "更新睡眠",
                        style = NexioTheme.textStyles.button,
                    )
                }
            }

            // 官方 CardExpand + NumberPicker 滚轮分界线设置
            CardExpand(visible = showThresholdEditor) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider()
                    NexioText("早起目标时间", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                    GlazeTimeWheelPicker(
                        hour = (wakeThresholdMinutes / 60).coerceIn(4, 12),
                        minute = wakeThresholdMinutes % 60,
                        hourRange = 4..12,
                        minuteStep = 5,
                        onHourChange = { h -> onUpdateThresholds((h * 60 + wakeThresholdMinutes % 60).coerceIn(4 * 60, 12 * 60), sleepThresholdMinutes) },
                        onMinuteChange = { m -> onUpdateThresholds(((wakeThresholdMinutes / 60) * 60 + m).coerceIn(4 * 60, 12 * 60), sleepThresholdMinutes) },
                    )
                    NexioText("早睡目标时间", style = NexioTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                    GlazeTimeWheelPicker(
                        hour = (sleepThresholdMinutes / 60).coerceIn(19, 23),
                        minute = sleepThresholdMinutes % 60,
                        hourRange = 19..23,
                        minuteStep = 5,
                        onHourChange = { h -> onUpdateThresholds(wakeThresholdMinutes, (h * 60 + sleepThresholdMinutes % 60).coerceIn(19 * 60, 23 * 60 + 55)) },
                        onMinuteChange = { m -> onUpdateThresholds(wakeThresholdMinutes, ((sleepThresholdMinutes / 60) * 60 + m).coerceIn(19 * 60, 23 * 60 + 55)) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlatTextButton(
                    text = "补录往日",
                    onClick = {
                        onDismiss()
                        onRequestBackfill()
                    },
                    modifier = Modifier.weight(1f),
                )
                FlatTextButton(
                    text = if (showThresholdEditor) "收起分界" else "分界设置",
                    onClick = { showThresholdEditor = !showThresholdEditor },
                    textColor = scheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }

            FlatTextButton(
                text = "关闭",
                onClick = onDismiss,
                textColor = scheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ClockOnStatusRow(
    label: String,
    record: ClockOnRecord?,
    earlyText: String,
    lateText: String,
) {
    val scheme = NexioTheme.colorScheme
    val semantics = glazeSemanticColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body1,
            color = scheme.onSurface,
        )
        if (record == null) {
            NexioText(
                text = "未打卡",
                style = NexioTheme.textStyles.footnote1,
                color = scheme.onSurfaceVariantSummary,
            )
        } else {
            val timeStr = Instant.ofEpochMilli(record.timestamp)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(HH_MM)
            val badgeColor = if (record.isEarly) semantics.positive else semantics.warning
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = timeStr,
                    style = NexioTheme.textStyles.body1,
                    color = scheme.onSurface,
                )
                Box(
                    modifier = Modifier
                        .continuousBackground(badgeColor.copy(alpha = 0.14f), 8.dp)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    NexioText(
                        text = if (record.isEarly) earlyText else lateText,
                        style = NexioTheme.textStyles.footnote2,
                        color = badgeColor,
                    )
                }
            }
        }
    }
}
