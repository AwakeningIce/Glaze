package com.snuff.glaze.ui.intercept

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.continuousBackground
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.data.model.AppMaterialLevel
import com.snuff.glaze.data.model.GuardActionType
import com.snuff.glaze.data.model.StarSourceType
import com.snuff.glaze.data.model.ThemeMode
import com.snuff.glaze.guard.GuardBlockReason
import com.snuff.glaze.guard.GuardPermissionHelper
import com.snuff.glaze.guard.GuardUnlockLiveNotification
import com.snuff.glaze.ui.components.GlazeChoiceChip
import com.snuff.glaze.ui.components.rememberGlazeSampleBackdrop
import com.snuff.glaze.ui.theme.GlazeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 独立全屏轻阻断拦截盾牌页（100% NexioUI + SoftGlass + 深呼吸光环动效舞台）：
 * - 深呼吸等待读秒后才允许「申请使用」；
 * - 主按钮「克制退出 · 点亮星星」回到桌面并收获星星；
 * - 展示「想多用」正向替代应用，一键跳转并点亮星星；
 * - 申请使用时必须输入目的与放行分钟，自动开启实况倒计时胶囊；
 * - 额度耗尽提供「额外缓冲」与连胜冻结二次确认。
 */
class InterceptActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GlazeApplication
        val targetPkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val targetLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty().ifBlank { targetPkg }
        val reason = runCatching {
            GuardBlockReason.valueOf(intent.getStringExtra(EXTRA_REASON).orEmpty())
        }.getOrDefault(GuardBlockReason.APP_RULE)
        val scheduleName = intent.getStringExtra(EXTRA_SCHEDULE_NAME).orEmpty()

        setContent {
            val settings by app.container.preferences.settingsFlow.collectAsState(
                initial = app.container.preferences.cachedSettings.value
                    ?: com.snuff.glaze.data.prefs.GlazeSettings(
                        themeMode = ThemeMode.DARK,
                        materialLevel = AppMaterialLevel.SOFT,
                    ),
            )
            // 盾牌页固定以沉静深空色为底营造呼吸专注氛围，控件严格走 NexioUI + SoftGlass
            GlazeTheme(settings = settings.copy(themeMode = ThemeMode.DARK)) {
                InterceptShieldContent(
                    app = app,
                    packageName = targetPkg,
                    appLabel = targetLabel,
                    reason = reason,
                    scheduleName = scheduleName,
                    delaySeconds = settings.guardDelaySeconds,
                    extraGrantMinutes = settings.guardExtraGrantMinutes,
                    onExitToHome = {
                        GuardPermissionHelper.goHomeDesktop(this)
                        finish()
                    },
                    onLaunchAllowed = {
                        GuardPermissionHelper.launchApp(this, targetPkg)
                        finish()
                    },
                    onLaunchSuggested = { pkg ->
                        GuardPermissionHelper.launchApp(this, pkg)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_LABEL = "extra_label"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_SCHEDULE_NAME = "extra_schedule"
    }
}

@Composable
private fun InterceptShieldContent(
    app: GlazeApplication,
    packageName: String,
    appLabel: String,
    reason: GuardBlockReason,
    scheduleName: String,
    delaySeconds: Int,
    extraGrantMinutes: Int,
    onExitToHome: () -> Unit,
    onLaunchAllowed: () -> Unit,
    onLaunchSuggested: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = NexioTheme.colorScheme
    val repo = app.container.guardStarRepository

    val rules by repo.appRules.collectAsState()
    val suggested by repo.suggestedApps.collectAsState()
    val shieldPresets by repo.shieldPresets.collectAsState()
    val milestone by repo.milestoneState.collectAsState()

    val rule = remember(rules, packageName) { rules.firstOrNull { it.packageName == packageName } }
    val preset = remember(shieldPresets) { repo.selectedShieldPreset() }
    val stats = remember(packageName) { repo.getTodayStatsForApp(packageName) }

    var remainingWait by remember(delaySeconds) { mutableIntStateOf(delaySeconds.coerceAtLeast(3)) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showViolationDialog by remember { mutableStateOf(false) }
    var purposeText by remember { mutableStateOf("") }
    var selectedMinutes by remember { mutableIntStateOf(5) }

    // 记录触发拦截日志（仅进入时记一次）
    LaunchedEffect(packageName) {
        if (packageName.isNotBlank()) {
            repo.recordGuardAction(
                packageName = packageName,
                appLabel = appLabel,
                actionType = GuardActionType.INTERCEPTED,
            )
        }
    }

    // 深呼吸等待读秒
    LaunchedEffect(delaySeconds) {
        var cur = delaySeconds.coerceAtLeast(3)
        remainingWait = cur
        while (cur > 0) {
            delay(1000L)
            cur--
            remainingWait = cur
        }
    }

    // 返回键直接视为克制退出回桌面，不绕过拦截
    BackHandler {
        scope.launch {
            repo.recordGuardAction(packageName, appLabel, GuardActionType.RESTRAINED_EXIT)
            repo.awardStar(StarSourceType.EXIT, "退出 $appLabel")
            onExitToHome()
        }
    }

    val breatheTransition = rememberInfiniteTransition(label = "ShieldBreathe")
    val breathePhase by breatheTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "BreatheScale",
    )

    val pageBackdrop = rememberGlazeSampleBackdrop()
    val dialogBackdrop = overlayDialogBackdrop(pageBackdrop)
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val isQuotaExhausted = rule != null && (
        (rule.dailyMaxOpens > 0 && stats.openedCount >= rule.dailyMaxOpens) ||
            (rule.dailyMaxMinutes > 0 && stats.usedMinutes >= rule.dailyMaxMinutes)
        )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFF070B18),
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. 深空呼吸动效舞台（被采样层）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF090F24),
                                Color(0xFF0C1530),
                                Color(0xFF070A16),
                            ),
                        ),
                    )
                    .layerBackdrop(backdrop = pageBackdrop),
            ) {
                // 动态呼吸极光星环
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.31f
                    val baseR = minOf(size.width, size.height) * 0.34f
                    val rOuter = baseR * (1.0f + 0.16f * breathePhase)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                scheme.primary.copy(alpha = 0.28f + 0.10f * breathePhase),
                                Color(0xFF5E6BFF).copy(alpha = 0.10f),
                                Color.Transparent,
                            ),
                            center = Offset(cx, cy),
                            radius = rOuter * 1.45f,
                        ),
                        radius = rOuter * 1.45f,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = baseR * (0.72f + 0.10f * breathePhase),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    val waitFraction = if (delaySeconds > 0) {
                        1f - (remainingWait.toFloat() / delaySeconds.coerceAtLeast(1).toFloat())
                    } else 1f
                    drawArc(
                        color = scheme.primary.copy(alpha = 0.85f),
                        startAngle = -90f,
                        sweepAngle = 360f * waitFraction.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(cx - baseR * 0.58f, cy - baseR * 0.58f),
                        size = androidx.compose.ui.geometry.Size(baseR * 1.16f, baseR * 1.16f),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            // 2. 前景内容层（兄弟层，零自采样）
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        top = statusTop + 28.dp,
                        bottom = navBottom + 24.dp,
                        start = 24.dp,
                        end = 24.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 顶部原因胶囊
                Box(
                    modifier = Modifier
                        .continuousBackground(
                            color = Color.White.copy(alpha = 0.10f),
                            cornerRadius = 999.dp,
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    val badgeText = when (reason) {
                        GuardBlockReason.FOCUS_SESSION -> "专注计时进行中 · $appLabel 已屏蔽"
                        GuardBlockReason.TIMED_SCHEDULE -> "限制时段${if (scheduleName.isNotBlank()) "「$scheduleName」" else ""} · $appLabel"
                        GuardBlockReason.QUOTA_EXCEEDED -> "$appLabel · 今日额度已用完"
                        GuardBlockReason.APP_RULE -> "$appLabel · 轻柔停顿"
                    }
                    NexioText(
                        text = badgeText,
                        style = NexioTheme.textStyles.footnote1,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }

                Spacer(Modifier.height(52.dp))

                // 呼吸读秒中心数字
                NexioText(
                    text = if (remainingWait > 0) "${remainingWait}s" else "已就绪",
                    fontSize = if (remainingWait > 0) 56.sp else 34.sp,
                    fontWeight = FontWeight.Light,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                NexioText(
                    text = if (remainingWait > 0) "跟着光环深呼吸" else "想好后再决定",
                    style = NexioTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.68f),
                )

                Spacer(Modifier.height(56.dp))

                // 自定义盾牌文案
                NexioText(
                    text = preset.title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 32.sp,
                )
                Spacer(Modifier.height(10.dp))
                NexioText(
                    text = preset.subtitle,
                    style = NexioTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.68f),
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(22.dp))

                // 今日已用统计
                val openText = if (rule != null && rule.dailyMaxOpens > 0) {
                    "今日打开 ${stats.openedCount}/${rule.dailyMaxOpens} 次"
                } else "今日已打开 ${stats.openedCount} 次"
                val minText = if (rule != null && rule.dailyMaxMinutes > 0) {
                    "已用 ${stats.usedMinutes}/${rule.dailyMaxMinutes} 分钟"
                } else "今日已用 ${stats.usedMinutes} 分钟"
                NexioText(
                    text = "$openText  ·  $minText",
                    style = NexioTheme.textStyles.footnote1,
                    color = Color.White.copy(alpha = 0.72f),
                )

                Spacer(Modifier.height(30.dp))

                // 主操作：克制退出并点亮一颗星
                Button(
                    onClick = {
                        scope.launch {
                            repo.recordGuardAction(packageName, appLabel, GuardActionType.RESTRAINED_EXIT)
                            repo.awardStar(StarSourceType.EXIT, "退出 $appLabel")
                            onExitToHome()
                        }
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    NexioText(text = "克制退出 · 点亮星星", color = scheme.onPrimary)
                }

                Spacer(Modifier.height(12.dp))

                // 次操作：申请使用（等待读秒结束才可点击）
                FlatTextButton(
                    text = if (remainingWait > 0) "请稍等 ${remainingWait} 秒…" else {
                        if (isQuotaExhausted) "仍要临时打开（缓冲/冻结提示）" else "申请临时使用"
                    },
                    onClick = {
                        if (remainingWait <= 0) {
                            if (isQuotaExhausted) {
                                showViolationDialog = true
                            } else {
                                showUnlockDialog = true
                            }
                        }
                    },
                    enabled = remainingWait <= 0,
                    modifier = Modifier.fillMaxWidth(),
                )

                // 想多用正向替代应用推荐
                if (suggested.isNotEmpty()) {
                    Spacer(Modifier.height(26.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            NexioText(
                                text = "不如改用这些「想多用」的应用",
                                style = NexioTheme.textStyles.footnote1,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                suggested.take(3).forEach { appItem ->
                                    GlazeChoiceChip(
                                        label = appItem.appLabel,
                                        selected = false,
                                        onClick = {
                                            scope.launch {
                                                repo.recordGuardAction(
                                                    packageName = appItem.packageName,
                                                    appLabel = appItem.appLabel,
                                                    actionType = GuardActionType.JUMPED_SUGGESTED,
                                                )
                                                repo.awardStar(StarSourceType.JUMP, "跳转 ${appItem.appLabel}")
                                                onLaunchSuggested(appItem.packageName)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 申请临时使用弹窗（输入目的 + 放行时长 → 开启实况胶囊）
            OverlayDialog(
                show = showUnlockDialog,
                title = "申请临时使用 $appLabel",
                summary = "写下本次使用目的，倒计时结束后将自动重新拦截。",
                onDismissRequest = { showUnlockDialog = false },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = purposeText,
                        onValueChange = { purposeText = it },
                        label = "例如：回复重要消息 / 查资料",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(3, 5, 10, 15).forEach { mins ->
                            GlazeChoiceChip(
                                label = "${mins}分钟",
                                selected = selectedMinutes == mins,
                                onClick = { selectedMinutes = mins },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlatTextButton(
                            text = "取消",
                            onClick = { showUnlockDialog = false },
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    val expireAt = System.currentTimeMillis() + selectedMinutes * 60_000L
                                    repo.recordGuardAction(
                                        packageName = packageName,
                                        appLabel = appLabel,
                                        actionType = GuardActionType.TEMP_UNLOCK,
                                        purpose = purposeText.ifBlank { "临时使用" },
                                        grantMinutes = selectedMinutes,
                                        grantExpireAt = expireAt,
                                    )
                                    GuardUnlockLiveNotification.show(
                                        context = context,
                                        packageName = packageName,
                                        appLabel = appLabel,
                                        expireAtEpochMs = expireAt,
                                        openedCount = stats.openedCount + 1,
                                        maxOpens = rule?.dailyMaxOpens ?: 0,
                                        usedMinutes = stats.usedMinutes + selectedMinutes,
                                        maxMinutes = rule?.dailyMaxMinutes ?: 0,
                                    )
                                    showUnlockDialog = false
                                    onLaunchAllowed()
                                }
                            },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        ) {
                            NexioText(text = "确认放行", color = scheme.onPrimary)
                        }
                    }
                }
            }

            // 4. 额度耗尽缓冲 / 连胜冻结确认弹窗
            OverlayDialog(
                show = showViolationDialog,
                title = if (!stats.extraGrantUsed) "今日最后用一次" else "此操作会影响总连胜",
                summary = if (!stats.extraGrantUsed) {
                    "今日额度已用完，还可额外缓冲 ${extraGrantMinutes} 分钟，不影响总连胜。"
                } else if (!milestone.isFrozen) {
                    "你已坚持 ${milestone.currentStreakDays} 天连胜。继续使用将先冻结连胜，另一天再次违规才会清零。"
                } else {
                    "当前总连胜已处于冻结状态，继续使用将清零连胜天数（已解锁徽章永久保留）。"
                },
                onDismissRequest = { showViolationDialog = false },
                liquidGlassBackdrop = dialogBackdrop,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlatTextButton(
                        text = "还是退出吧",
                        onClick = {
                            showViolationDialog = false
                            scope.launch {
                                repo.recordGuardAction(packageName, appLabel, GuardActionType.RESTRAINED_EXIT)
                                repo.awardStar(StarSourceType.EXIT, "守住额度 · $appLabel")
                                onExitToHome()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val grantMins = if (!stats.extraGrantUsed) extraGrantMinutes else 5
                                val expireAt = System.currentTimeMillis() + grantMins * 60_000L
                                if (!stats.extraGrantUsed) {
                                    repo.recordGuardAction(
                                        packageName = packageName,
                                        appLabel = appLabel,
                                        actionType = GuardActionType.EXTRA_GRANT,
                                        purpose = "额度缓冲",
                                        grantMinutes = grantMins,
                                        grantExpireAt = expireAt,
                                        isExtraGrant = true,
                                    )
                                } else {
                                    repo.recordStreakViolation()
                                    repo.recordGuardAction(
                                        packageName = packageName,
                                        appLabel = appLabel,
                                        actionType = GuardActionType.TEMP_UNLOCK,
                                        purpose = "超额放行",
                                        grantMinutes = grantMins,
                                        grantExpireAt = expireAt,
                                    )
                                }
                                GuardUnlockLiveNotification.show(
                                    context = context,
                                    packageName = packageName,
                                    appLabel = appLabel,
                                    expireAtEpochMs = expireAt,
                                    openedCount = stats.openedCount + 1,
                                    maxOpens = rule?.dailyMaxOpens ?: 0,
                                    usedMinutes = stats.usedMinutes + grantMins,
                                    maxMinutes = rule?.dailyMaxMinutes ?: 0,
                                )
                                showViolationDialog = false
                                onLaunchAllowed()
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = if (!stats.extraGrantUsed) "缓冲 ${extraGrantMinutes} 分钟" else "确认继续",
                            color = scheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}
