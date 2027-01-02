package com.snuff.glaze.star.astronomy

import androidx.compose.runtime.Immutable
import com.snuff.glaze.data.model.StarConstellationCatalog
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** 单颗恒星渲染数据（用于 GLES 3.0 VBO 构建）。 */
data class StarVertex(
    val dirX: Float,
    val dirY: Float,
    val dirZ: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val magnitude: Float,
    val phase: Float,
    val isHero: Float, // 1.0=亮星/星座主星（带衍射星芒）, 0.0=背景星
    val constellationIndex: Int = -1,
    val slotIndex: Int = -1,
)

/** 星座档案条目（88 星座完整覆盖，与 StarConstellationCatalog.NAMES 严格同序）。 */
@Immutable
data class ConstellationInfo(
    val index: Int,
    val nameZh: String,
    val nameLatin: String,
    val seasonGroup: String,
    val raCenterDeg: Float,
    val decCenterDeg: Float,
    val summary: String,
    /** 7 个槽位相对于中心点的局部天球偏移 (dYaw, dPitch)。 */
    val nodeOffsets: List<Pair<Float, Float>>,
    /** 7 颗星之间的连线边（0..6 索引对）。 */
    val edges: List<Pair<Int, Int>>,
) {
    /** 将该星座中心映射为统一的天空视线球面角度（确保在湖面之上的优美穹顶内）。 */
    val domeYawRad: Float
        get() = ((index % 16) / 16f * 2f * PI.toFloat()) - PI.toFloat()

    val domePitchRad: Float
        get() {
            val band = index / 16 // 0..5
            return 0.16f + (band / 5f) * 0.52f + ((index % 3) - 1) * 0.03f
        }
}

/** 完整 88 星座目录 + ~2200 颗真实亮星与银河聚集背景恒星生成器。 */
object StarryCatalog {

    private val SHAPES: List<Pair<List<Pair<Float, Float>>, List<Pair<Int, Int>>>> = listOf(
        // 0: 折线弧（猎户/仙后风格）
        listOf(
            -0.06f to 0.02f, -0.03f to -0.02f, 0.0f to 0.01f,
            0.03f to -0.025f, 0.06f to 0.025f, 0.02f to 0.045f, -0.02f to 0.04f,
        ) to listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 2 to 5, 5 to 6, 6 to 0),
        // 1: 斗形（大熊风格）
        listOf(
            -0.07f to 0.01f, -0.045f to 0.025f, -0.02f to 0.015f,
            0.005f to 0.005f, 0.045f to 0.01f, 0.052f to -0.025f, 0.008f to -0.03f,
        ) to listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 3),
        // 2: 十字翼（天鹅风格）
        listOf(
            0.0f to 0.06f, 0.0f to 0.015f, 0.0f to -0.05f,
            -0.055f to 0.01f, 0.055f to 0.01f, -0.028f to -0.018f, 0.028f to -0.018f,
        ) to listOf(0 to 1, 1 to 2, 3 to 1, 1 to 4, 3 to 5, 4 to 6),
        // 3: 沙漏巨人（猎户变体）
        listOf(
            -0.038f to 0.052f, 0.035f to 0.048f, -0.016f to 0.005f,
            0.0f to 0.0f, 0.016f to -0.005f, -0.036f to -0.052f, 0.038f to -0.048f,
        ) to listOf(0 to 1, 0 to 2, 1 to 4, 2 to 3, 3 to 4, 2 to 5, 4 to 6, 5 to 6),
        // 4: 菱冠（北冕/天琴风格）
        listOf(
            0.0f to 0.052f, -0.038f to 0.015f, 0.038f to 0.015f,
            -0.045f to -0.028f, 0.045f to -0.028f, -0.015f to -0.048f, 0.015f to -0.048f,
        ) to listOf(0 to 1, 0 to 2, 1 to 3, 2 to 4, 3 to 5, 4 to 6, 5 to 6),
        // 5: 蝎尾弓（天蝎风格）
        listOf(
            -0.055f to 0.042f, -0.025f to 0.025f, 0.0f to 0.008f,
            0.028f to -0.012f, 0.05f to -0.035f, 0.035f to -0.055f, 0.012f to -0.042f,
        ) to listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6),
    )

    private data class RawMeta(
        val latin: String,
        val season: String,
        val ra: Float,
        val dec: Float,
        val summary: String,
    )

    private val META_88: List<RawMeta> = listOf(
        RawMeta("Andromeda", "秋", 12.1f, 38.0f, "仙女座藏着距银河系最近的大型漩涡星系 M31。"),
        RawMeta("Antlia", "春", 154.0f, -32.0f, "纪念空气泵发明而命名的南天星座，静谧而克制。"),
        RawMeta("Apus", "南", 242.0f, -75.0f, "南极天穹上象征天堂鸟的优雅星群。"),
        RawMeta("Aquarius", "秋", 336.0f, -10.0f, "黄道十二宫之一，如同倾泻清泉的夜空使者。"),
        RawMeta("Aquila", "夏", 295.0f, 3.0f, "牛郎星（河鼓二）镇守夏季银河岸边。"),
        RawMeta("Ara", "夏", 262.0f, -54.0f, "南天银河边缘的祭坛星座，星尘尤为密集。"),
        RawMeta("Aries", "秋", 39.0f, 21.0f, "古老的黄道起点星座，象征重启与春意。"),
        RawMeta("Auriga", "冬", 88.0f, 42.0f, "五车二闪烁着温暖金光，守护冬夜西北天。"),
        RawMeta("Boötes", "春", 218.0f, 31.0f, "大角星是北天最亮的橙色巨星之一。"),
        RawMeta("Caelum", "冬", 70.0f, -38.0f, "刻刀星座，在冬夜微光中低调点缀。"),
        RawMeta("Camelopardalis", "冬", 85.0f, 69.0f, "拱极的静谧星座，几乎全年悬浮在北方夜空。"),
        RawMeta("Cancer", "春", 129.0f, 20.0f, "中央拥有著名的鬼宿星团 M44，宛如蜂巢微光。"),
        RawMeta("Canes Venatici", "春", 198.0f, 40.0f, "漩涡星系 M51 的故乡，春夜观测宝库。"),
        RawMeta("Canis Major", "冬", 101.3f, -22.0f, "夜空第一亮星天狼星所在的璀璨冬夜星座。"),
        RawMeta("Canis Minor", "冬", 114.8f, 6.0f, "南河三与天狼星、参宿四组成冬季大三角。"),
        RawMeta("Capricornus", "秋", 315.0f, -18.0f, "山羊鱼尾的古老黄道星图，稳重而坚韧。"),
        RawMeta("Carina", "南", 132.0f, -63.0f, "老人星是夜空第二亮星，周围星云斑斓。"),
        RawMeta("Cassiopeia", "秋", 15.0f, 62.0f, "鲜明的 W 形轮廓，是寻找北极星的重要路标。"),
        RawMeta("Centaurus", "春", 200.0f, -47.0f, "离太阳最近的恒星系统半人马座 α 位于此处。"),
        RawMeta("Cepheus", "秋", 332.0f, 71.0f, "像一间小屋屹立在北方极圈附近。"),
        RawMeta("Cetus", "秋", 26.0f, -7.0f, "赤道附近辽阔的鲸鱼座，含著名的变星蒭藁增二。"),
        RawMeta("Chamaeleon", "南", 160.0f, -79.0f, "靠近南天极的小型星座，线条玲珑。"),
        RawMeta("Circinus", "南", 224.0f, -63.0f, "圆规座夹在南十字与半人马座的星河之间。"),
        RawMeta("Columba", "冬", 88.0f, -35.0f, "紧随猎户之后升起的鸽子座，寓意平安归航。"),
        RawMeta("Coma Berenices", "春", 190.0f, 23.0f, "银河北极点所在，星系群密布的深空之窗。"),
        RawMeta("Corona Australis", "夏", 285.0f, -41.0f, "人马座下方弯成一串珍珠的南天小冠。"),
        RawMeta("Corona Borealis", "夏", 235.0f, 30.0f, "宝石般的半圆弧环，恰似夏夜的静谧王冠。"),
        RawMeta("Corvus", "春", 186.0f, -18.0f, "四颗亮星组成醒目的梯形风筝，指引角宿一。"),
        RawMeta("Crater", "春", 171.0f, -16.0f, "如同一只盛满星辉的古老高脚酒爵。"),
        RawMeta("Crux", "南", 186.6f, -60.0f, "全天最小却最著名的星座之一，指引正南方向。"),
        RawMeta("Cygnus", "夏", 309.0f, 42.0f, "天津四领航夏季大三角，双翼横跨银河正中。"),
        RawMeta("Delphinus", "夏", 310.0f, 14.0f, "跃出水面的小海豚菱形星群，灵动讨喜。"),
        RawMeta("Dorado", "南", 77.0f, -60.0f, "孕育大麦哲伦星系的主要天区。"),
        RawMeta("Draco", "夏", 250.0f, 67.0f, "蜿蜒环绕小熊座的长龙，见证岁差更迭。"),
        RawMeta("Equuleus", "秋", 318.0f, 8.0f, "全天第二小的星座，常伴飞马座左右。"),
        RawMeta("Eridanus", "冬", 55.0f, -26.0f, "宛若一条从猎户脚边流向南天的长河。"),
        RawMeta("Fornax", "秋", 42.0f, -31.0f, "哈勃超深场拍摄地，凝视百亿年前的星系。"),
        RawMeta("Gemini", "冬", 109.0f, 22.0f, "北河二与北河三肩并肩守望冬夜东天。"),
        RawMeta("Grus", "秋", 336.0f, -45.0f, "优雅展翅的南天长颈鹤，线条舒展。"),
        RawMeta("Hercules", "夏", 258.0f, 32.0f, "拥有北天最壮丽的球状星团 M13。"),
        RawMeta("Horologium", "冬", 51.0f, -53.0f, "纪念摆钟发明的南天星座，寓意珍惜当下。"),
        RawMeta("Hydra", "春", 160.0f, -15.0f, "全天面积最大的星座，绵延横跨百余度。"),
        RawMeta("Hydrus", "南", 35.0f, -70.0f, "游弋于大小麦哲伦云之间的南天微光水蛇。"),
        RawMeta("Indus", "秋", 320.0f, -58.0f, "秋夜南天的安静守望者。"),
        RawMeta("Lacerta", "秋", 337.0f, 44.0f, "嵌在天鹅与仙女之间的细长银河星座。"),
        RawMeta("Leo", "春", 159.0f, 15.0f, "轩辕十四领衔反问号镰刀，是春季王者象征。"),
        RawMeta("Leo Minor", "春", 155.0f, 32.0f, "卧于大熊与狮子之间的清秀小狮。"),
        RawMeta("Lepus", "冬", 83.0f, -19.0f, "安静蜷伏在猎户座脚下的灵动天兔。"),
        RawMeta("Libra", "春", 229.0f, -15.0f, "黄道上唯一非生物象征的星座，寓意平衡。"),
        RawMeta("Lupus", "夏", 228.0f, -42.0f, "紧邻天蝎座的蓝白亮星群，极具立体感。"),
        RawMeta("Lynx", "冬", 120.0f, 48.0f, "据称需要山猫般敏锐的双眼才能辨识。"),
        RawMeta("Lyra", "夏", 282.0f, 36.0f, "织女星耀眼蓝白，与环状星云 M57 共谱夏曲。"),
        RawMeta("Mensa", "南", 82.0f, -78.0f, "全天最暗的星座之一，以南非桌山命名。"),
        RawMeta("Microscopium", "秋", 315.0f, -36.0f, "提醒我们凝望微小时刻与细微进步。"),
        RawMeta("Monoceros", "冬", 104.0f, -2.0f, "隐于冬季银河中的独角兽，玫瑰星云藏身于此。"),
        RawMeta("Musca", "南", 188.0f, -70.0f, "紧贴南十字星南侧的精致六星小群。"),
        RawMeta("Norma", "夏", 242.0f, -52.0f, "银河中心方向的直角尺星座，繁星密布。"),
        RawMeta("Octans", "南", 315.0f, -84.0f, "南天极所在的星座，如同南半球的罗盘。"),
        RawMeta("Ophiuchus", "夏", 258.0f, -8.0f, "黄道穿越的第十三个星座，横跨夏夜中心。"),
        RawMeta("Orion", "冬", 84.0f, 2.0f, "猎户腰带三星排成直线，参宿四与参宿七辉映。"),
        RawMeta("Pavo", "夏", 295.0f, -66.0f, "孔雀座在深邃南天铺开华丽的星羽。"),
        RawMeta("Pegasus", "秋", 342.0f, 20.0f, "秋季四边形如同一扇朝向深空的大窗。"),
        RawMeta("Perseus", "秋", 52.0f, 45.0f, "著名的英仙座流星雨每年夏夜从这里迸发。"),
        RawMeta("Phoenix", "秋", 18.0f, -49.0f, "涅槃重生的凤凰，象征每一次重新出发。"),
        RawMeta("Pictor", "冬", 85.0f, -52.0f, "画架座里潜藏着一颗年轻的系外行星画卷。"),
        RawMeta("Pisces", "秋", 15.0f, 12.0f, "双鱼以丝带相连，春分点就落在这片天域。"),
        RawMeta("Piscis Austrinus", "秋", 340.0f, -31.0f, "秋夜南方的孤星北落师门格外清澈明亮。"),
        RawMeta("Puppis", "冬", 118.0f, -32.0f, "古南船座船尾，冬季银河从这里流过。"),
        RawMeta("Pyxis", "春", 132.0f, -29.0f, "为古老航海者指引方位的船用罗盘。"),
        RawMeta("Reticulum", "冬", 58.0f, -62.0f, "像极了天文目镜里的精密十字分划板。"),
        RawMeta("Sagitta", "夏", 296.0f, 18.0f, "飞过夏季银河的玲珑小箭，造型传神。"),
        RawMeta("Sagittarius", "夏", 285.0f, -28.0f, "银心正位于此，是整片星空最浓郁璀璨之处。"),
        RawMeta("Scorpius", "夏", 252.0f, -30.0f, "赤红的心宿二闪耀在勾状蝎尾之巅。"),
        RawMeta("Sculptor", "秋", 12.0f, -32.0f, "银河南极所在，远离银盘尘埃，视野通透。"),
        RawMeta("Scutum", "夏", 280.0f, -10.0f, "银河明亮的盾牌星云宛如夜空浮岛。"),
        RawMeta("Serpens", "夏", 248.0f, 5.0f, "全天唯一被分成头尾两段的星座。"),
        RawMeta("Sextans", "春", 154.0f, -2.0f, "纪念天文测角仪的春季小星座。"),
        RawMeta("Taurus", "冬", 67.0f, 18.0f, "赤红的毕宿五与晶莹的昴星团 M45 相映成趣。"),
        RawMeta("Telescopium", "夏", 289.0f, -51.0f, "纪念望远镜发明，凝视星海深处。"),
        RawMeta("Triangulum", "秋", 32.0f, 32.0f, "紧邻仙女座的精巧三角，蕴藏漩涡星系 M33。"),
        RawMeta("Triangulum Australe", "南", 238.0f, -65.0f, "三颗等亮星组成的近乎完美的南天等边三角。"),
        RawMeta("Tucana", "秋", 355.0f, -66.0f, "小麦哲伦星系与球状星团 47 Tuc 近在咫尺。"),
        RawMeta("Ursa Major", "春", 168.0f, 55.0f, "北斗七星永远指向北方，是人类最熟悉的指针。"),
        RawMeta("Ursa Minor", "夏", 225.0f, 78.0f, "小熊座尾端的北极星为迷失的心灵指明方向。"),
        RawMeta("Vela", "春", 142.0f, -47.0f, "南天船帆鼓满银河微风，星云层次丰富。"),
        RawMeta("Virgo", "春", 198.0f, -3.0f, "洁白的角宿一领衔春季庞大的室女座星系团。"),
        RawMeta("Volans", "南", 120.0f, -70.0f, "跃出南天星浪的小飞鱼。"),
        RawMeta("Vulpecula", "夏", 302.0f, 24.0f, "夏夜银河中潜藏着迷人的哑铃星云 M27。"),
    )

    val CONSTELLATIONS: List<ConstellationInfo> = List(StarConstellationCatalog.NAMES.size) { idx ->
        val meta = META_88[idx]
        val shape = SHAPES[idx % SHAPES.size]
        // 按索引做轻微缩放与旋转变化，让 88 星座各有辨识度
        val rot = ((idx * 37) % 360) * (PI / 180.0)
        val c = cos(rot).toFloat()
        val s = sin(rot).toFloat()
        val scale = 0.88f + ((idx * 13) % 7) * 0.045f
        val rotatedNodes = shape.first.map { (dx, dy) ->
            val rx = (dx * c - dy * s) * scale
            val ry = (dx * s + dy * c) * scale
            rx to ry
        }
        ConstellationInfo(
            index = idx,
            nameZh = StarConstellationCatalog.nameAt(idx),
            nameLatin = meta.latin,
            seasonGroup = meta.season,
            raCenterDeg = meta.ra,
            decCenterDeg = meta.dec,
            summary = meta.summary,
            nodeOffsets = rotatedNodes,
            edges = shape.second,
        )
    }

    /** 将 (yaw, pitch) 球面角度转为单位 3D 方向向量。 */
    fun domeDir(yawRad: Float, pitchRad: Float): FloatArray {
        val cp = cos(pitchRad)
        return floatArrayOf(
            (cp * sin(yawRad)).toFloat(),
            sin(pitchRad).toFloat(),
            (-cp * cos(yawRad)).toFloat(),
        )
    }

    /** 构建星座主星 + 著名亮星 + ~2200 颗背景银河恒星。 */
    fun buildStarVertices(): List<StarVertex> {
        val stars = ArrayList<StarVertex>(2900)
        val rng = Random(20250501L)

        // 1. 88 × 7 = 616 颗星座节点星（按点亮进度实时发光并带衍射星芒）
        for (c in CONSTELLATIONS) {
            val baseBv = ((c.index * 19) % 100) / 100f * 1.4f - 0.25f
            for (slot in c.nodeOffsets.indices) {
                val (dyaw, dpitch) = c.nodeOffsets[slot]
                val dir = domeDir(c.domeYawRad + dyaw, (c.domePitchRad + dpitch).coerceIn(0.06f, 1.38f))
                val bv = (baseBv + (slot - 3) * 0.14f).coerceIn(-0.35f, 1.6f)
                val (r, g, b) = AstronomyCalculator.bvToRgb(bv)
                stars += StarVertex(
                    dirX = dir[0],
                    dirY = dir[1],
                    dirZ = dir[2],
                    r = r,
                    g = g,
                    b = b,
                    magnitude = 1.6f - (slot % 3) * 0.35f,
                    phase = rng.nextFloat() * 6.28318f,
                    isHero = 1f,
                    constellationIndex = c.index,
                    slotIndex = slot,
                )
            }
        }

        // 2. 著名彩色亮星与 M45 昴星团散射微群（增强真实天文辨识度）
        val heroAnchors = listOf(
            Triple(-0.32f, 0.24f, -0.05f), // 天狼星蓝白
            Triple(0.18f, 0.56f, 0.0f),    // 织女星冰蓝
            Triple(0.42f, 0.41f, 0.22f),   // 河鼓二
            Triple(-0.68f, 0.46f, 1.85f),  // 参宿四暖橙
            Triple(-0.56f, 0.18f, -0.03f), // 参宿七蓝超巨
            Triple(0.84f, 0.29f, 1.83f),   // 心宿二赤红
            Triple(-1.12f, 0.62f, 0.80f),  // 五车二金黄
            Triple(1.38f, 0.58f, 1.23f),   // 大角星橙黄
            Triple(0.0f, 0.68f, 0.60f),    // 北极星方向参考
        )
        for (h in heroAnchors) {
            val dir = domeDir(h.first, h.second)
            val (r, g, b) = AstronomyCalculator.bvToRgb(h.third)
            stars += StarVertex(
                dirX = dir[0],
                dirY = dir[1],
                dirZ = dir[2],
                r = r,
                g = g,
                b = b,
                magnitude = -0.35f,
                phase = rng.nextFloat() * 6.28318f,
                isHero = 1f,
            )
        }
        // M45 昴星团：7 颗紧簇蓝白明珠
        val pleiadesYaw = -0.92f
        val pleiadesPitch = 0.36f
        repeat(10) { i ->
            val a = i * 0.63f + rng.nextFloat() * 0.4f
            val rad = 0.005f + rng.nextFloat() * 0.022f
            val dir = domeDir(pleiadesYaw + cos(a) * rad, pleiadesPitch + sin(a) * rad * 0.7f)
            stars += StarVertex(
                dirX = dir[0],
                dirY = dir[1],
                dirZ = dir[2],
                r = 0.76f,
                g = 0.88f,
                b = 1.0f,
                magnitude = 2.0f + rng.nextFloat() * 1.4f,
                phase = rng.nextFloat() * 6.28318f,
                isHero = if (i < 3) 0.9f else 0.3f,
            )
        }

        // 3. 2,200 颗确定性背景星（向倾斜银河盘面聚集，营造真实深空层次）
        val bgCount = 2200
        repeat(bgCount) { i ->
            val onMilkyWay = i < (bgCount * 0.46).toInt()
            val yaw = (rng.nextFloat() * 2f - 1f) * PI.toFloat()
            val pitch = if (onMilkyWay) {
                // 倾斜约 28° 的银河带
                val bandCenter = 0.44f + sin(yaw + 0.6f) * 0.28f
                val spread = (rng.nextFloat() + rng.nextFloat() - 1f) * 0.22f
                (bandCenter + spread).coerceIn(0.015f, 1.48f)
            } else {
                // 半球均匀分布（asin sqrt 避免极点堆积）
                val u = rng.nextFloat()
                (kotlin.math.asin(u.toDouble()) * 0.96 + 0.015).toFloat()
            }
            val dir = domeDir(yaw, pitch)
            val bv = (rng.nextFloat().pow(1.6f) * 1.85f - 0.25f)
            val (r, g, b) = AstronomyCalculator.bvToRgb(bv)
            val mag = 2.2f + rng.nextFloat().pow(0.75f) * 4.0f
            val hero = if (mag < 2.95f && abs(sin(yaw)) > 0.05f) 0.55f else 0f
            stars += StarVertex(
                dirX = dir[0],
                dirY = dir[1],
                dirZ = dir[2],
                r = r,
                g = g,
                b = b,
                magnitude = mag,
                phase = rng.nextFloat() * 6.28318f,
                isHero = hero,
            )
        }

        return stars
    }

    /** 构建 88 星座连线顶点缓冲元数据（每条边保存 constellationIndex 与两个端点方向）。 */
    data class ConstellationEdgeData(
        val constellationIndex: Int,
        val ax: Float,
        val ay: Float,
        val az: Float,
        val bx: Float,
        val by: Float,
        val bz: Float,
    )

    fun buildConstellationEdges(): List<ConstellationEdgeData> {
        val result = ArrayList<ConstellationEdgeData>(600)
        for (c in CONSTELLATIONS) {
            val dirs = c.nodeOffsets.map { (dyaw, dpitch) ->
                domeDir(c.domeYawRad + dyaw, (c.domePitchRad + dpitch).coerceIn(0.06f, 1.38f))
            }
            for ((a, b) in c.edges) {
                val da = dirs[a]
                val db = dirs[b]
                result += ConstellationEdgeData(
                    constellationIndex = c.index,
                    ax = da[0], ay = da[1], az = da[2],
                    bx = db[0], by = db[1], bz = db[2],
                )
            }
        }
        return result
    }
}
