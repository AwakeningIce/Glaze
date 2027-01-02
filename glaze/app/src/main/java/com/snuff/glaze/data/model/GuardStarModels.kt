package com.snuff.glaze.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** 守护与拦截日志动作类型。 */
@Serializable
enum class GuardActionType(val label: String) {
    INTERCEPTED("触发拦截"),
    RESTRAINED_EXIT("克制退出"),
    JUMPED_SUGGESTED("跳转想多用"),
    TEMP_UNLOCK("临时放行"),
    EXTRA_GRANT("额外缓冲"),
    FORCE_RELOCK("立即上锁"),
}

/** 星星获取来源（与 Glaze 全站业务打通）。 */
@Serializable
enum class StarSourceType(val label: String) {
    FOCUS("完成专注"),
    EXIT("克制退出"),
    JUMP("正向跳转"),
    STREAK("规则连胜"),
    TODO("完成待办"),
    HABIT("习惯打卡"),
    TUTORIAL("完成引导"),
}

/** 5 颗稀有宝石星（概率掉落，含天文冷知识故事）。 */
@Serializable
enum class RareGemType(
    val title: String,
    val starName: String,
    val colorArgb: Long,
    val accentArgb: Long,
    val story: String,
) {
    OBSIDIAN(
        title = "黑曜石",
        starName = "北极星",
        colorArgb = 0xFF3E445A,
        accentArgb = 0xFF8EA8FF,
        story = "夜空中看起来几乎一动不动的北极星，其实一直在“呼吸”。它的直径约为太阳的 46 倍，每四天就会变大、变小一次。",
    ),
    PARAIBA(
        title = "帕拉伊巴碧玺",
        starName = "天狼星",
        colorArgb = 0xFF19C6D6,
        accentArgb = 0xFF7CF7FF,
        story = "天狼星为什么是夜空中最亮的恒星？本身比它亮的恒星都比它远，离我们更近的恒星又都没它那么亮。",
    ),
    PINK_DIAMOND(
        title = "粉钻",
        starName = "织女星",
        colorArgb = 0xFFF27FB6,
        accentArgb = 0xFFFFC2DE,
        story = "如果你今年刚好 25 岁，今晚从织女星抵达地球的那束光，和你差不多同龄。",
    ),
    RUBY(
        title = "红宝石",
        starName = "参宿四",
        colorArgb = 0xFFE84855,
        accentArgb = 0xFFFF9AA2,
        story = "参宿四是一颗红超巨星，直径约为太阳的 700 倍。如果把它放在太阳的位置，即使搬到火星上，你也还在它的肚子里。",
    ),
    TANZANITE(
        title = "坦桑石",
        starName = "牛郎与织女",
        colorArgb = 0xFF6B6BFF,
        accentArgb = 0xFFB8B8FF,
        story = "如果牛郎给织女写一封情书，即使以光速传递，收到回信也要等上约 30 年。",
    ),
}

/** 7 枚里程碑 3D 徽章定义。 */
@Serializable
enum class BadgeMilestone(
    val requiredDays: Int,
    val title: String,
    val subtitle: String,
    val primaryColorArgb: Long,
    val secondaryColorArgb: Long,
) {
    DAY_0(0, "启程", "今天，少分心了一点", 0xFFDCBAA9, 0xFFF4E1D6),
    DAY_3(3, "初燃", "已经连续 3 天达标", 0xFF4AA3F0, 0xFFBCE4FF),
    DAY_7(7, "成习", "坚持满一周，节奏初成", 0xFF3FD09A, 0xFFB8F8DF),
    DAY_21(21, "火炬", "二十一天，习惯正在扎根", 0xFFF28CB1, 0xFFFFD1E3),
    DAY_60(60, "守望", "两个月持续自律与专注", 0xFF8C7CFF, 0xFFD5CEFF),
    DAY_180(180, "长燃", "半年守望，定力成光", 0xFFFFA94D, 0xFFFFDFB5),
    DAY_360(360, "时间之冠", "一整年的星光加冕", 0xFFFFD43B, 0xFFFFF2B2),
}

/** 星空渲染画质分级（M3/M4 GLES 3.0 渲染器直接消费）。 */
@Serializable
enum class StarQualityLevel(val label: String, val summary: String) {
    ULTRA("极致", "满血 6 次折射、HDR 泛光与水面实时涟漪"),
    BALANCED("均衡", "高画质渲染与功耗平衡，推荐多数设备"),
    SAVER("省电", "降采样与 30fps 节能渲染，延长续航"),
}

/** 专注音频播放模式（V5-M2）。 */
@Serializable
enum class AudioPlayMode(val label: String) {
    REPEAT_ONE("单曲循环"),
    REPEAT_ALL("列表循环"),
    SHUFFLE("随机播放"),
}

/** 「想少用」应用限制规则（支持编辑后次日 05:00 生效）。 */
@Immutable
@Serializable
data class GuardAppRule(
    val id: String = newId(),
    val packageName: String,
    val appLabel: String,
    val dailyMaxOpens: Int = 5, // 0 表示不限制次数
    val dailyMaxMinutes: Int = 30, // 0 表示不限制时长
    val pendingMaxOpens: Int? = null,
    val pendingMaxMinutes: Int? = null,
    val pendingEffectiveDate: String? = null, // yyyy-MM-dd（次日 05:00 结算切换）
    val streakDays: Int = 0,
    val lastSettledDate: String? = null,
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
) {
    fun hasPendingChange(): Boolean = pendingEffectiveDate != null
}

/** 「想多用」正向替代应用。 */
@Immutable
@Serializable
data class GuardSuggestedApp(
    val id: String = newId(),
    val packageName: String,
    val appLabel: String,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 定时屏蔽时段（对「想少用」应用列表生效）。 */
@Immutable
@Serializable
data class GuardTimedSchedule(
    val id: String = newId(),
    val name: String,
    val startMinute: Int, // 0..1439
    val endMinute: Int, // 0..1439（可跨午夜）
    val weekdayMask: Int = 0b1111111, // bit0=周一..bit6=周日
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
) {
    fun formatRange(): String = "%02d:%02d - %02d:%02d".format(
        startMinute / 60,
        startMinute % 60,
        endMinute / 60,
        endMinute % 60,
    )
}

/** 浏览器网址域名拦截规则（M2 无障碍生效，M1 先建表预留）。 */
@Immutable
@Serializable
data class GuardWebsiteRule(
    val id: String = newId(),
    val domain: String,
    val dailyMaxOpens: Int = 5,
    val dailyMaxMinutes: Int = 20,
    val enabled: Boolean = true,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 自定义拦截盾牌文案与视觉主题预设。 */
@Immutable
@Serializable
data class GuardShieldPreset(
    val id: String = newId(),
    val title: String,
    val subtitle: String,
    val themeKey: String = "aurora_night",
    val isSelected: Boolean = false,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 拦截触发、克制退出、临时放行与正向跳转日志。 */
@Immutable
@Serializable
data class GuardUnlockLog(
    val id: String = newId(),
    val packageName: String,
    val appLabel: String,
    val actionType: GuardActionType,
    val purpose: String = "",
    val grantMinutes: Int = 0,
    val grantExpireAt: Long = 0L,
    val isExtraGrant: Boolean = false,
    val businessDate: String, // yyyy-MM-dd（05:00 结算日）
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 星星收获明细记录（88 星座顺序点亮 + 稀有宝石掉落）。 */
@Immutable
@Serializable
data class StarCollectionRecord(
    val id: String = newId(),
    val ordinal: Int,
    val sourceType: StarSourceType,
    val sourceLabel: String,
    val constellationIndex: Int, // 0..87
    val constellationName: String,
    val slotIndex: Int,
    val rareGemType: RareGemType? = null,
    val businessDate: String, // yyyy-MM-dd
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 总连胜、冻结状态与徽章/行星解锁进度单例状态。 */
@Immutable
@Serializable
data class StarMilestoneState(
    val id: String = SINGLETON_ID,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val isFrozen: Boolean = false,
    val frozenDate: String? = null,
    val lastEvaluatedDate: String? = null,
    val unlockedBadges: List<BadgeMilestone> = listOf(BadgeMilestone.DAY_0),
    val unlockedPlanets: List<String> = emptyList(),
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
) {
    companion object {
        const val SINGLETON_ID = "glaze_star_milestone_singleton"
    }
}

/** 音频离线频谱缓存索引（M2 频谱提取器使用）。 */
@Immutable
@Serializable
data class AudioSpectrumCache(
    val id: String = newId(),
    val audioKey: String,
    val sourceUri: String,
    val fps: Int = 30,
    val bandCount: Int = 6,
    val durationMs: Long = 0L,
    val spectrumBlobPath: String,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = createdAt,
    val deletedAt: Long? = null,
)

/** 88 星座精简基础名录（M3 完整天文星表与神话图鉴在此索引上扩展）。 */
object StarConstellationCatalog {
    val NAMES: List<String> = listOf(
        "仙女座", "唧筒座", "天燕座", "宝瓶座", "天鹰座", "天坛座", "白羊座", "御夫座",
        "牧夫座", "雕具座", "鹿豹座", "巨蟹座", "猎犬座", "大犬座", "小犬座", "摩羯座",
        "船底座", "仙后座", "半人马座", "仙王座", "鲸鱼座", "蝘蜓座", "圆规座", "天鸽座",
        "后发座", "南冕座", "北冕座", "乌鸦座", "巨爵座", "南十字座", "天鹅座", "海豚座",
        "剑鱼座", "天龙座", "小马座", "波江座", "天炉座", "双子座", "天鹤座", "武仙座",
        "时钟座", "长蛇座", "水蛇座", "印第安座", "蝎虎座", "狮子座", "小狮座", "天兔座",
        "天秤座", "豺狼座", "天猫座", "天琴座", "山案座", "显微镜座", "麒麟座", "苍蝇座",
        "矩尺座", "南极座", "蛇夫座", "猎户座", "孔雀座", "飞马座", "英仙座", "凤凰座",
        "绘架座", "双鱼座", "南鱼座", "船尾座", "罗盘座", "网罟座", "天箭座", "人马座",
        "天蝎座", "玉夫座", "盾牌座", "巨蛇座", "六分仪座", "金牛座", "望远镜座", "三角座",
        "南三角座", "杜鹃座", "大熊座", "小熊座", "船帆座", "室女座", "飞鱼座", "狐狸座",
    )

    const val STARS_PER_CONSTELLATION = 7
    const val TOTAL_STARS_FOR_ALL = 88 * STARS_PER_CONSTELLATION

    fun constellationIndexForOrdinal(ordinal: Int): Int =
        ((ordinal - 1).coerceAtLeast(0) / STARS_PER_CONSTELLATION) % NAMES.size

    fun slotIndexForOrdinal(ordinal: Int): Int =
        (ordinal - 1).coerceAtLeast(0) % STARS_PER_CONSTELLATION

    fun nameAt(index: Int): String = NAMES[index.coerceIn(0, NAMES.lastIndex)]
}
