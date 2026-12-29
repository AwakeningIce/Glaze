package com.snuff.glaze.ui

/** Glaze 二级页面统一路由定义。 */
internal sealed class GlazeRoute(val key: String) {
    data class TodoDetail(val todoId: String) : GlazeRoute("todo_detail_$todoId")
    data object SortTodos : GlazeRoute("sort_todos")
    data object Appearance : GlazeRoute("appearance")
    data object InterfaceCustomization : GlazeRoute("interface_customization")
    data object Widgets : GlazeRoute("widgets")
    data object TimerSettings : GlazeRoute("timer_settings")
    data object AudioSettings : GlazeRoute("audio_settings")
    data object TodoPreferences : GlazeRoute("todo_preferences")
    data object Mottos : GlazeRoute("mottos")
    data object BackupAndData : GlazeRoute("backup_and_data")
    data object CloudSync : GlazeRoute("cloud_sync")
    data object Breathe : GlazeRoute("breathe")
    data object AppUpdate : GlazeRoute("app_update")
    data object About : GlazeRoute("about")
}
