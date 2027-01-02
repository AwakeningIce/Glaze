package com.snuff.glaze.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

/**
 * 导航栏实心填充图标集合：
 * 与 NexioUI 的 [com.haooz.nexioui.icon.extended.Home] 和 [com.haooz.nexioui.icon.extended.Recent]
 * 保持一致的饱满实心视觉重量，几何曲线直接复用 `NexioIcons.Regular.GridView` 与 `Settings` 原生外轮廓。
 */
object GlazeNavIcons {

    /** 统计页实心四宫格图标（复用 `NexioIcons.Regular.GridView` 外轮廓并去除内部挖空）。 */
    val StatsFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "Glaze.StatsFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 1120.8f,
            viewportHeight = 1120.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1120.8f) {
                addPath(
                    pathData = listOf(
                        // 左上超椭圆方块外轮廓
                        PathNode.MoveTo(447.8f, 601.9f),
                        PathNode.QuadTo(471.8f, 610.1f, 489.4f, 628.7f),
                        PathNode.QuadTo(507.1f, 647.2f, 517.6f, 672.1f),
                        PathNode.QuadTo(524.6f, 689.1f, 526.5f, 710.7f),
                        PathNode.QuadTo(528.5f, 732.4f, 528.5f, 767.9f),
                        PathNode.VerticalTo(803.1f),
                        PathNode.QuadTo(528.5f, 838.6f, 526.5f, 860.0f),
                        PathNode.QuadTo(524.6f, 881.5f, 517.6f, 898.6f),
                        PathNode.QuadTo(507.1f, 923.4f, 489.4f, 941.9f),
                        PathNode.QuadTo(471.8f, 960.5f, 447.8f, 969.2f),
                        PathNode.QuadTo(418.8f, 979.2f, 373.4f, 979.2f),
                        PathNode.HorizontalTo(297.8f),
                        PathNode.QuadTo(252.5f, 979.2f, 223.5f, 969.2f),
                        PathNode.QuadTo(199.5f, 960.5f, 181.6f, 941.8f),
                        PathNode.QuadTo(163.8f, 923.0f, 153.8f, 898.6f),
                        PathNode.QuadTo(146.7f, 881.5f, 144.8f, 860.0f),
                        PathNode.QuadTo(142.8f, 838.6f, 142.8f, 803.1f),
                        PathNode.VerticalTo(767.9f),
                        PathNode.QuadTo(142.8f, 732.4f, 144.8f, 710.7f),
                        PathNode.QuadTo(146.7f, 689.1f, 153.8f, 672.1f),
                        PathNode.QuadTo(163.8f, 647.6f, 181.6f, 628.8f),
                        PathNode.QuadTo(199.5f, 610.1f, 223.5f, 601.9f),
                        PathNode.QuadTo(251.1f, 591.8f, 297.8f, 591.8f),
                        PathNode.HorizontalTo(373.4f),
                        PathNode.QuadTo(420.6f, 591.8f, 447.8f, 601.9f),
                        PathNode.Close,
                        // 右上超椭圆方块外轮廓
                        PathNode.MoveTo(897.3f, 601.9f),
                        PathNode.QuadTo(921.2f, 610.1f, 939.1f, 628.8f),
                        PathNode.QuadTo(957.0f, 647.6f, 967.0f, 672.1f),
                        PathNode.QuadTo(974.1f, 689.1f, 976.0f, 710.7f),
                        PathNode.QuadTo(978.0f, 732.4f, 978.0f, 767.9f),
                        PathNode.VerticalTo(803.1f),
                        PathNode.QuadTo(978.0f, 838.6f, 976.0f, 860.0f),
                        PathNode.QuadTo(974.1f, 881.5f, 967.0f, 898.6f),
                        PathNode.QuadTo(957.0f, 923.0f, 939.1f, 941.8f),
                        PathNode.QuadTo(921.2f, 960.5f, 897.3f, 969.2f),
                        PathNode.QuadTo(868.2f, 979.2f, 822.9f, 979.2f),
                        PathNode.HorizontalTo(747.3f),
                        PathNode.QuadTo(702.0f, 979.2f, 673.0f, 969.2f),
                        PathNode.QuadTo(649.0f, 960.5f, 631.3f, 941.9f),
                        PathNode.QuadTo(613.6f, 923.4f, 603.2f, 898.6f),
                        PathNode.QuadTo(596.2f, 881.5f, 594.3f, 860.0f),
                        PathNode.QuadTo(592.3f, 838.6f, 592.3f, 803.1f),
                        PathNode.VerticalTo(767.9f),
                        PathNode.QuadTo(592.3f, 732.4f, 594.3f, 710.7f),
                        PathNode.QuadTo(596.2f, 689.1f, 603.2f, 672.1f),
                        PathNode.QuadTo(613.6f, 647.2f, 631.3f, 628.7f),
                        PathNode.QuadTo(649.0f, 610.1f, 673.0f, 601.9f),
                        PathNode.QuadTo(700.6f, 591.8f, 747.3f, 591.8f),
                        PathNode.HorizontalTo(822.9f),
                        PathNode.QuadTo(870.1f, 591.8f, 897.3f, 601.9f),
                        PathNode.Close,
                        // 左下超椭圆方块外轮廓
                        PathNode.MoveTo(447.8f, 151.6f),
                        PathNode.QuadTo(471.8f, 160.3f, 489.4f, 178.9f),
                        PathNode.QuadTo(507.1f, 197.4f, 517.6f, 222.2f),
                        PathNode.QuadTo(524.6f, 239.3f, 526.5f, 260.8f),
                        PathNode.QuadTo(528.5f, 282.2f, 528.5f, 317.7f),
                        PathNode.VerticalTo(352.9f),
                        PathNode.QuadTo(528.5f, 388.3f, 526.5f, 410.0f),
                        PathNode.QuadTo(524.6f, 431.7f, 517.6f, 448.7f),
                        PathNode.QuadTo(507.1f, 473.6f, 489.4f, 492.1f),
                        PathNode.QuadTo(471.8f, 510.7f, 447.8f, 518.9f),
                        PathNode.QuadTo(420.6f, 529.0f, 373.4f, 529.0f),
                        PathNode.HorizontalTo(297.8f),
                        PathNode.QuadTo(251.1f, 529.0f, 223.5f, 518.9f),
                        PathNode.QuadTo(199.5f, 510.7f, 181.6f, 491.9f),
                        PathNode.QuadTo(163.8f, 473.2f, 153.8f, 448.7f),
                        PathNode.QuadTo(146.7f, 431.7f, 144.8f, 410.0f),
                        PathNode.QuadTo(142.8f, 388.3f, 142.8f, 352.9f),
                        PathNode.VerticalTo(317.7f),
                        PathNode.QuadTo(142.8f, 282.2f, 144.8f, 260.8f),
                        PathNode.QuadTo(146.7f, 239.3f, 153.8f, 222.2f),
                        PathNode.QuadTo(163.8f, 197.7f, 181.6f, 179.0f),
                        PathNode.QuadTo(199.5f, 160.3f, 223.5f, 151.6f),
                        PathNode.QuadTo(252.5f, 141.6f, 297.8f, 141.6f),
                        PathNode.HorizontalTo(373.4f),
                        PathNode.QuadTo(418.8f, 141.6f, 447.8f, 151.6f),
                        PathNode.Close,
                        // 右下超椭圆方块外轮廓
                        PathNode.MoveTo(897.3f, 151.6f),
                        PathNode.QuadTo(921.2f, 160.3f, 939.1f, 179.0f),
                        PathNode.QuadTo(957.0f, 197.7f, 967.0f, 222.2f),
                        PathNode.QuadTo(974.1f, 239.3f, 976.0f, 260.8f),
                        PathNode.QuadTo(978.0f, 282.2f, 978.0f, 317.7f),
                        PathNode.VerticalTo(352.9f),
                        PathNode.QuadTo(978.0f, 388.3f, 976.0f, 410.0f),
                        PathNode.QuadTo(974.1f, 431.7f, 967.0f, 448.7f),
                        PathNode.QuadTo(957.0f, 473.2f, 939.1f, 491.9f),
                        PathNode.QuadTo(921.2f, 510.7f, 897.3f, 518.9f),
                        PathNode.QuadTo(870.1f, 529.0f, 822.9f, 529.0f),
                        PathNode.HorizontalTo(747.3f),
                        PathNode.QuadTo(700.6f, 529.0f, 673.0f, 518.9f),
                        PathNode.QuadTo(649.0f, 510.7f, 631.3f, 492.1f),
                        PathNode.QuadTo(613.6f, 473.6f, 603.2f, 448.7f),
                        PathNode.QuadTo(596.2f, 431.7f, 594.3f, 410.0f),
                        PathNode.QuadTo(592.3f, 388.3f, 592.3f, 352.9f),
                        PathNode.VerticalTo(317.7f),
                        PathNode.QuadTo(592.3f, 282.2f, 594.3f, 260.8f),
                        PathNode.QuadTo(596.2f, 239.3f, 603.2f, 222.2f),
                        PathNode.QuadTo(613.6f, 197.4f, 631.3f, 178.9f),
                        PathNode.QuadTo(649.0f, 160.3f, 673.0f, 151.6f),
                        PathNode.QuadTo(702.0f, 141.6f, 747.3f, 141.6f),
                        PathNode.HorizontalTo(822.9f),
                        PathNode.QuadTo(868.2f, 141.6f, 897.3f, 151.6f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
    }

    /** 我的/设置页实心六角螺母图标（复用 `NexioIcons.Regular.Settings` 外六边形并采用 EvenOdd 镂空中心圆孔）。 */
    val SettingsFilled: ImageVector by lazy {
        val cx = 619.8f
        val cy = 619.3f
        val r = 165.0f
        ImageVector.Builder(
            name = "Glaze.SettingsFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 1239.6f,
            viewportHeight = 1239.6f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1239.6f) {
                addPath(
                    pathData = listOf(
                        // 外六边形圆角轮廓
                        PathNode.MoveTo(643.8f, 108.3f),
                        PathNode.QuadTo(653.8f, 110.3f, 666.8f, 116.3f),
                        PathNode.QuadTo(679.8f, 122.3f, 694.8f, 131.3f),
                        PathNode.LineTo(712.8f, 141.3f),
                        PathNode.LineTo(993.8f, 299.3f),
                        PathNode.QuadTo(1023.8f, 316.3f, 1037.3f, 324.8f),
                        PathNode.QuadTo(1050.8f, 333.3f, 1059.8f, 343.3f),
                        PathNode.QuadTo(1077.8f, 362.3f, 1084.8f, 386.3f),
                        PathNode.QuadTo(1088.8f, 398.3f, 1089.8f, 418.3f),
                        PathNode.QuadTo(1090.8f, 438.3f, 1090.8f, 465.3f),
                        PathNode.VerticalTo(774.3f),
                        PathNode.QuadTo(1090.8f, 801.3f, 1089.8f, 820.8f),
                        PathNode.QuadTo(1088.8f, 840.3f, 1084.8f, 852.3f),
                        PathNode.QuadTo(1077.8f, 875.3f, 1059.8f, 896.3f),
                        PathNode.QuadTo(1051.8f, 905.3f, 1038.3f, 913.8f),
                        PathNode.QuadTo(1024.8f, 922.3f, 1005.8f, 932.3f),
                        PathNode.LineTo(993.8f, 939.3f),
                        PathNode.LineTo(712.8f, 1098.3f),
                        PathNode.QuadTo(690.8f, 1111.3f, 673.3f, 1119.8f),
                        PathNode.QuadTo(655.8f, 1128.3f, 643.8f, 1130.3f),
                        PathNode.QuadTo(619.8f, 1136.3f, 595.8f, 1130.3f),
                        PathNode.QuadTo(583.8f, 1128.3f, 566.3f, 1119.8f),
                        PathNode.QuadTo(548.8f, 1111.3f, 526.8f, 1098.3f),
                        PathNode.LineTo(245.8f, 939.3f),
                        PathNode.QuadTo(238.8f, 935.3f, 230.8f, 931.3f),
                        PathNode.QuadTo(213.8f, 921.3f, 200.3f, 912.8f),
                        PathNode.QuadTo(186.8f, 904.3f, 179.8f, 896.3f),
                        PathNode.QuadTo(161.8f, 875.3f, 154.8f, 852.3f),
                        PathNode.QuadTo(150.8f, 840.3f, 149.8f, 820.8f),
                        PathNode.QuadTo(148.8f, 801.3f, 148.8f, 774.3f),
                        PathNode.VerticalTo(465.3f),
                        PathNode.QuadTo(148.8f, 438.3f, 149.8f, 418.3f),
                        PathNode.QuadTo(150.8f, 398.3f, 154.8f, 386.3f),
                        PathNode.QuadTo(161.8f, 362.3f, 179.8f, 343.3f),
                        PathNode.QuadTo(187.8f, 334.3f, 201.8f, 325.3f),
                        PathNode.QuadTo(215.8f, 316.3f, 234.8f, 305.3f),
                        PathNode.LineTo(245.8f, 299.3f),
                        PathNode.LineTo(526.8f, 141.3f),
                        PathNode.LineTo(544.8f, 131.3f),
                        PathNode.QuadTo(559.8f, 122.3f, 572.8f, 116.3f),
                        PathNode.QuadTo(585.8f, 110.3f, 595.8f, 108.3f),
                        PathNode.QuadTo(619.8f, 103.3f, 643.8f, 108.3f),
                        PathNode.Close,
                        // 居中圆润通孔（EvenOdd 清晰镂空）
                        PathNode.MoveTo(cx - r, cy),
                        PathNode.ArcTo(r, r, 0f, true, false, cx + r, cy),
                        PathNode.ArcTo(r, r, 0f, true, false, cx - r, cy),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.EvenOdd,
                )
            }
        }.build()
    }

    /**
     * 外观与玻璃材质实心油漆刷图标：
     * 复用 `NexioIcons.Regular.Theme` 原生外轮廓拆分为上下两段独立闭合实心块（`NonZero` 无毛刺），
     * 中间 `y = 712..772` 留出干净贯通的透底横槽，风格与「我的」页其余白色实心图标完全统一。
     */
    val ThemeFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "Glaze.ThemeFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 1264.8f,
            viewportHeight = 1264.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1264.8f) {
                addPath(
                    pathData = listOf(
                        // 上块：实心刷头（y = 772.0..1159.4）
                        PathNode.MoveTo(1042.4f, 772.0f),
                        PathNode.LineTo(1052.9f, 961.4f),
                        PathNode.QuadTo(1056.9f, 1017.4f, 1055.9f, 1036.4f),
                        PathNode.QuadTo(1051.9f, 1076.4f, 1034.9f, 1102.4f),
                        PathNode.QuadTo(1022.9f, 1117.4f, 1014.9f, 1123.4f),
                        PathNode.QuadTo(991.9f, 1144.4f, 951.9f, 1151.4f),
                        PathNode.QuadTo(930.9f, 1154.4f, 879.9f, 1156.4f),
                        PathNode.HorizontalTo(876.9f),
                        PathNode.QuadTo(785.9f, 1159.4f, 630.9f, 1159.4f),
                        PathNode.QuadTo(507.9f, 1159.4f, 387.9f, 1155.4f),
                        PathNode.HorizontalTo(384.9f),
                        PathNode.QuadTo(333.9f, 1153.4f, 312.9f, 1150.4f),
                        PathNode.QuadTo(275.9f, 1145.4f, 249.9f, 1123.4f),
                        PathNode.QuadTo(235.9f, 1111.4f, 229.9f, 1101.4f),
                        PathNode.QuadTo(210.9f, 1074.4f, 208.9f, 1034.4f),
                        PathNode.QuadTo(207.9f, 1007.4f, 210.9f, 959.4f),
                        PathNode.LineTo(224.0f, 772.0f),
                        PathNode.HorizontalTo(1042.4f),
                        PathNode.Close,
                        // 下块：实心刷座 + 收腰颈部 + 圆头手柄（y = 105.4..712.0）
                        PathNode.MoveTo(228.2f, 712.0f),
                        PathNode.LineTo(229.9f, 687.4f),
                        PathNode.QuadTo(231.9f, 657.4f, 235.9f, 633.4f),
                        PathNode.QuadTo(240.9f, 602.4f, 256.9f, 584.4f),
                        PathNode.QuadTo(274.9f, 564.4f, 302.9f, 553.4f),
                        PathNode.QuadTo(319.9f, 547.4f, 353.9f, 538.4f),
                        PathNode.LineTo(473.9f, 508.4f),
                        PathNode.QuadTo(490.9f, 503.4f, 500.4f, 489.4f),
                        PathNode.QuadTo(509.9f, 475.4f, 507.9f, 458.4f),
                        PathNode.LineTo(482.9f, 273.4f),
                        PathNode.QuadTo(476.9f, 229.4f, 495.4f, 190.9f),
                        PathNode.QuadTo(513.9f, 152.4f, 549.9f, 128.9f),
                        PathNode.QuadTo(585.9f, 105.4f, 629.9f, 105.4f),
                        PathNode.QuadTo(673.9f, 105.4f, 709.9f, 128.9f),
                        PathNode.QuadTo(745.9f, 152.4f, 764.4f, 190.9f),
                        PathNode.QuadTo(782.9f, 229.4f, 776.9f, 273.4f),
                        PathNode.LineTo(752.9f, 458.4f),
                        PathNode.QuadTo(750.9f, 475.4f, 760.4f, 489.4f),
                        PathNode.QuadTo(769.9f, 503.4f, 786.9f, 508.4f),
                        PathNode.LineTo(910.9f, 538.4f),
                        PathNode.LineTo(922.9f, 541.4f),
                        PathNode.QuadTo(933.9f, 544.4f, 944.9f, 546.9f),
                        PathNode.QuadTo(955.9f, 549.4f, 964.9f, 553.4f),
                        PathNode.QuadTo(994.9f, 564.4f, 1010.9f, 584.4f),
                        PathNode.QuadTo(1027.9f, 605.4f, 1032.9f, 636.4f),
                        PathNode.QuadTo(1035.9f, 651.4f, 1035.9f, 669.4f),
                        PathNode.LineTo(1037.9f, 691.4f),
                        PathNode.LineTo(1039.0f, 712.0f),
                        PathNode.HorizontalTo(228.2f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
    }

    /** 守护页实心圆角盾牌图标（与 StatsFilled / SettingsFilled 视觉重量一致）。 */
    val GuardFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "Glaze.GuardFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = listOf(
                    PathNode.MoveTo(12f, 2.3f),
                    PathNode.CurveTo(12.4f, 2.3f, 12.8f, 2.4f, 13.1f, 2.5f),
                    PathNode.LineTo(18.6f, 4.7f),
                    PathNode.CurveTo(19.6f, 5.1f, 20.3f, 6.0f, 20.3f, 7.1f),
                    PathNode.LineTo(20.3f, 11.4f),
                    PathNode.CurveTo(20.3f, 16.3f, 16.9f, 20.1f, 12.6f, 21.6f),
                    PathNode.CurveTo(12.2f, 21.7f, 11.8f, 21.7f, 11.4f, 21.6f),
                    PathNode.CurveTo(7.1f, 20.1f, 3.7f, 16.3f, 3.7f, 11.4f),
                    PathNode.LineTo(3.7f, 7.1f),
                    PathNode.CurveTo(3.7f, 6.0f, 4.4f, 5.1f, 5.4f, 4.7f),
                    PathNode.LineTo(10.9f, 2.5f),
                    PathNode.CurveTo(11.2f, 2.4f, 11.6f, 2.3f, 12f, 2.3f),
                    PathNode.Close,
                ),
                fill = SolidColor(Color.Black),
                fillAlpha = 1f,
                pathFillType = PathFillType.NonZero,
            )
        }.build()
    }

    /** 星空页实心四角星芒图标（与底部导航圆润饱满语言统一）。 */
    val StarFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "Glaze.StarFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = listOf(
                    PathNode.MoveTo(12f, 2.2f),
                    PathNode.CurveTo(12.5f, 2.2f, 12.9f, 2.5f, 13.1f, 3.0f),
                    PathNode.LineTo(15.0f, 8.2f),
                    PathNode.CurveTo(15.1f, 8.6f, 15.4f, 8.9f, 15.8f, 9.0f),
                    PathNode.LineTo(21.0f, 10.9f),
                    PathNode.CurveTo(21.5f, 11.1f, 21.8f, 11.5f, 21.8f, 12.0f),
                    PathNode.CurveTo(21.8f, 12.5f, 21.5f, 12.9f, 21.0f, 13.1f),
                    PathNode.LineTo(15.8f, 15.0f),
                    PathNode.CurveTo(15.4f, 15.1f, 15.1f, 15.4f, 15.0f, 15.8f),
                    PathNode.LineTo(13.1f, 21.0f),
                    PathNode.CurveTo(12.9f, 21.5f, 12.5f, 21.8f, 12.0f, 21.8f),
                    PathNode.CurveTo(11.5f, 21.8f, 11.1f, 21.5f, 10.9f, 21.0f),
                    PathNode.LineTo(9.0f, 15.8f),
                    PathNode.CurveTo(8.9f, 15.4f, 8.6f, 15.1f, 8.2f, 15.0f),
                    PathNode.LineTo(3.0f, 13.1f),
                    PathNode.CurveTo(2.5f, 12.9f, 2.2f, 12.5f, 2.2f, 12.0f),
                    PathNode.CurveTo(2.2f, 11.5f, 2.5f, 11.1f, 3.0f, 10.9f),
                    PathNode.LineTo(8.2f, 9.0f),
                    PathNode.CurveTo(8.6f, 8.9f, 8.9f, 8.6f, 9.0f, 8.2f),
                    PathNode.LineTo(10.9f, 3.0f),
                    PathNode.CurveTo(11.1f, 2.5f, 11.5f, 2.2f, 12.0f, 2.2f),
                    PathNode.Close,
                ),
                fill = SolidColor(Color.Black),
                fillAlpha = 1f,
                pathFillType = PathFillType.NonZero,
            )
        }.build()
    }
}
