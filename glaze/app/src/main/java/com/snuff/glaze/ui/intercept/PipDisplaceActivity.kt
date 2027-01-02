package com.snuff.glaze.ui.intercept

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * 透明无动画过渡 Activity：用于在受限应用处于小窗/画中画（PiP）时温和夺回焦点并返回桌面。
 */
class PipDisplaceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        Handler(Looper.getMainLooper()).postDelayed({
            val home = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { startActivity(home) }
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }, 60L)
    }
}
