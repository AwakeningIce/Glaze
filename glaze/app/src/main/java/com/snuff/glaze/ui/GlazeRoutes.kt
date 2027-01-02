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
    // V0.5 守护与专注星空路由
    data class GuardAppPicker(val mode: String) : GlazeRoute("guard_app_picker_$mode")
    data object GuardShieldSettings : GlazeRoute("guard_shield_settings")
    data object GuardPermissionCenter : GlazeRoute("guard_permission_center")
    data object GuardVendorGuide : GlazeRoute("guard_vendor_guide")
    data object StarArchive : GlazeRoute("star_archive")
    data object PlanetArchive : GlazeRoute("planet_archive")
    // V5-M4 稀有宝石展示台、3D 徽章、陪伴星灵与扩展包
    data class GemShowcase(val initialGem: String = "") : GlazeRoute("gem_showcase_$initialGem")
    data object BadgeShowcase : GlazeRoute("badge_showcase")
    data object CompanionPicker : GlazeRoute("companion_picker")
    data object StarExpansionPacks : GlazeRoute("star_expansion_packs")
}
