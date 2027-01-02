package com.snuff.glaze.widget

/** 桌面小组件统一广播 Action 与 Intent 参数常量（兼容 Android 原生与 Xiaomi HyperOS）。 */
object GlazeWidgetConstants {
    // Xiaomi HyperOS / MIUI 展现与重置刷新广播
    const val ACTION_MIUI_WIDGET_UPDATE = "miui.appwidget.action.APPWIDGET_UPDATE"

    // 应用内/小组件自定义交互广播
    const val ACTION_TOGGLE_TODO = "com.snuff.glaze.widget.ACTION_TOGGLE_TODO"
    const val ACTION_REFRESH_ALL = "com.snuff.glaze.widget.ACTION_REFRESH_ALL"
    const val ACTION_ITEM_CLICK = "com.snuff.glaze.widget.ACTION_ITEM_CLICK"
    const val ACTION_PIN_SUCCESS = "com.snuff.glaze.widget.ACTION_PIN_SUCCESS"

    // RemoteViews ListView 行内点击区分
    const val EXTRA_TODO_ID = "widget_todo_id"
    const val EXTRA_ROW_ACTION = "widget_row_action"
    const val ROW_ACTION_TOGGLE = "toggle"
    const val ROW_ACTION_OPEN = "open"

    // 深度跳转至 MainActivity
    const val EXTRA_OPEN_TODO_DETAIL_ID = "widget_open_todo_detail_id"
    const val EXTRA_QUICK_ADD_TODO = "widget_quick_add_todo"
    const val EXTRA_OPEN_COUNTDOWNS = "widget_open_countdowns"
    const val EXTRA_OPEN_STAR_TAB = "com.snuff.glaze.widget.EXTRA_OPEN_STAR_TAB"
    const val EXTRA_PIN_WIDGET_LABEL = "widget_pin_label"
}
