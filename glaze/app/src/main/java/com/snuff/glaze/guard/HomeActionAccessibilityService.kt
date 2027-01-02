package com.snuff.glaze.guard

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.snuff.glaze.GlazeApplication
import com.snuff.glaze.ui.intercept.InterceptActivity
import java.lang.ref.WeakReference

/**
 * 浏览器网址域名级拦截无障碍服务：
 * - 严格仅过滤已知主流浏览器包名；
 * - 提取地址栏文本中的域名并与启用的 `GuardWebsiteRule` 匹配；
 * - 未处于临时放行窗口时拉起 InterceptActivity（`packageName = "web:<domain>"`）。
 */
class HomeActionAccessibilityService : AccessibilityService() {

    private var lastMatchedDomain: String = ""
    private var lastInterceptAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instanceRef?.get() === this) instanceRef = null
        return super.onUnbind(intent)
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in BROWSER_PACKAGES) return

        val app = application as? GlazeApplication ?: return
        val settings = app.container.preferences.cachedSettings.value
        if (settings?.guardGlobalEnabled == false) return
        val websiteRules = app.container.guardStarRepository.websiteRules.value
        if (websiteRules.none { it.enabled }) return

        val root = rootInActiveWindow ?: return
        val urlText = extractAddressBarUrl(pkg, root) ?: return
        val domain = app.container.guardStarRepository.normalizeDomain(urlText) ?: return

        val matchedRule = websiteRules.firstOrNull { rule ->
            rule.enabled && (domain == rule.domain || domain.endsWith(".${rule.domain}"))
        } ?: return

        val webKey = "web:${matchedRule.domain}"
        val stats = app.container.guardStarRepository.getTodayStatsForApp(webKey)
        val now = System.currentTimeMillis()
        if (stats.isTempUnlocked(now)) return
        if (matchedRule.domain == lastMatchedDomain && now - lastInterceptAtMs < 3000L) return

        lastMatchedDomain = matchedRule.domain
        lastInterceptAtMs = now

        val isFocusing = app.container.timerEngine.state.value.isActive
        val reason = if (isFocusing) GuardBlockReason.FOCUS_SESSION else GuardBlockReason.APP_RULE
        val launch = Intent(this, InterceptActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(InterceptActivity.EXTRA_PACKAGE_NAME, webKey)
            putExtra(InterceptActivity.EXTRA_APP_LABEL, matchedRule.domain)
            putExtra(InterceptActivity.EXTRA_REASON, reason.name)
            putExtra(InterceptActivity.EXTRA_SCHEDULE_NAME, "浏览器网址")
        }
        runCatching { startActivity(launch) }
    }

    private fun extractAddressBarUrl(pkg: String, root: AccessibilityNodeInfo): String? {
        val knownIds = BROWSER_URL_BAR_IDS[pkg].orEmpty()
        for (id in knownIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id)
            if (!nodes.isNullOrEmpty()) {
                val txt = nodes.firstOrNull()?.text?.toString()?.trim()
                if (!txt.isNullOrEmpty() && txt.contains('.')) return txt
            }
        }
        // 兜底查找常见 url_bar 文本（限制递归深度防止卡顿）
        return findUrlLikeNode(root, 0)
    }

    private fun findUrlLikeNode(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 5) return null
        val vid = node.viewIdResourceName.orEmpty().lowercase()
        val txt = node.text?.toString()?.trim().orEmpty()
        if ((vid.contains("url") || vid.contains("address") || vid.contains("omnibox")) &&
            txt.contains('.') && !txt.contains(' ')
        ) {
            return txt
        }
        for (i in 0 until node.childCount.coerceAtMost(12)) {
            val found = findUrlLikeNode(node.getChild(i), depth + 1)
            if (found != null) return found
        }
        return null
    }

    companion object {
        private var instanceRef: WeakReference<HomeActionAccessibilityService>? = null

        fun performGlobalHome(): Boolean =
            instanceRef?.get()?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false

        private val BROWSER_PACKAGES = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.chrome.dev",
            "com.microsoft.emmx",
            "org.mozilla.firefox",
            "com.quark.browser",
            "com.UCMobile",
            "com.tencent.mtt",
            "com.brave.browser",
            "com.opera.browser",
            "com.sec.android.app.sbrowser",
            "com.huawei.browser",
            "com.heytap.browser",
            "com.coloros.browser",
            "com.vivo.browser",
            "com.android.browser",
        )

        private val BROWSER_URL_BAR_IDS = mapOf(
            "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
            "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
            "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view"),
            "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
            "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
            "com.android.browser" to listOf("com.android.browser:id/url"),
            "com.heytap.browser" to listOf("com.heytap.browser:id/url_bar"),
            "com.vivo.browser" to listOf("com.vivo.browser:id/url_bar"),
            "com.quark.browser" to listOf("com.quark.browser:id/url_text"),
            "com.tencent.mtt" to listOf("com.tencent.mtt:id/search_bar_input"),
        )
    }
}
