# Glaze — 设计规划与实施路线

> 面向个人自用的专注计时与待办管理 Android 应用（包名：`com.snuff.glaze`），UI 严格基于 **NexioUI + SoftGlass（方案 A）** 构建。

---

## 一、版本号规范

- **测试/开发迭代版**：统一使用 **`beta-0.0x`**（例如 `beta-0.01`、`beta-0.02`…`beta-0.27`…，对应 `versionCode` 递增：`1, 2, 3…`）
- **第一版正式发行版**：统一使用 **`re-0.1.0x`**（首版 `re-0.1.0`，后续迭代 `re-0.1.01`、`re-0.1.02`、`re-0.1.03`…）

---

## 二、已确认设计共识（Q1~Q18）

| 决策项 | 结论 |
| --- | --- |
| **Q1 目标平台** | Android 单端（`minSdk 26`，App `compileSdk 37.2`），手机为主并兼容平板宽屏（`isTabletWidth()` 自适应侧栏与平板弹层） |
| **Q2 工程与依赖** | 新建于 `d:\Desktop\GLAZE\glaze`，包名 `com.snuff.glaze`；本地 `includeBuild` 直连 `NexioUI-main` 与 `SoftGlass-main` 源码（零修改上游两库） |
| **Q3 第一版功能范围** | **A**（待办/待办集）+ **B**（专注计时核心）+ **C**（历史时间轴与统计）+ **D**（目标与习惯）+ **E**（未来倒计时）+ **F**（起床/睡眠打卡）；彻底裁剪学霸锁机/无障碍/社区/自习室/排行榜/会员/广告/加固 |
| **Q4 数据与同步** | 第一版纯本地数据库 + JSON 全量备份/恢复 + CSV 导出（UTF-8 BOM）；所有实体预留 UUID + 时间戳 + 软删除字段，V2 接入 WebDAV 自动/手动云同步 |
| **Q5 视觉风格** | 通透现代风，默认 `NexioMaterialLevel.Soft`（支持 `Soft / Liquid / Frosted / None` 四档实时切换），严格遵循 `NexioUI-main/AGENT.md` 全部规范 |
| **Q6 系统通知** | 标准 Android 前台计时通知（进度 + 暂停/恢复控制）+ Android 标准实况通知（`POST_PROMOTED_NOTIFICATIONS`）；暂不做小组件与穿戴/PC 互联 |
| **Q7 顶层导航** | 4 Tab：`待办`（顶部分段切 `待办 | 待办集 | 倒数日`）、`时间轴`（顶部分段切 `时间轴 | 周纵览`）、`统计`、`我的`；手机用 `BottomBar`，平板用 `TabletNavigation` |
| **Q8 计时器与背景** | 纯 Compose 4 套时钟风格（现代数字 / 翻页时钟[1s/5s/30s/1m] / 极简表盘 / 电子数码管）+ `BgEffectBackground` 动态流光 / 纯色 / 本地相册图；横竖屏、常亮、3 秒自动全黑沉浸、35 秒防烧屏微移 |
| **Q9 音频资源** | 自用复用 `base.apk` 解包出的 `res/raw/` 本地白噪音与提示音 + 支持导入本地自定义音频 |
| **Q10 计时规则扩展** | 倒计时（1~180m、自动转续正计时）/ 正计时 / 不计时；循环工作与短休/长休；待办集顺序执行；暂停上限；提前完成与放弃原因；午夜模式（0~4 点归前一天）与跨天拆分；**含**小憩 1 分钟花瓣呼吸引导 + 桌面专注迷你悬浮窗 |
| **Q11 目标/习惯/作息** | 目标支持截止日期 + 总量（分/时/次/自定义量词）；习惯支持日/周/月周期 + 打卡日历 + 连续天数；起床/睡眠打卡参考窗（`02:00-14:00` / `18:00-08:00`）+ 自定义早晚分界线（默认 `08:00` / `23:30`）+ 允许补录修改 |
| **Q12 统计与导出** | 7 项纯 Compose Canvas 图表（累计/当日概览、分布环图、月度趋势图、月度热力图、打断原因分布、作息趋势图、一周纵览 7×24 缩放块）；时间轴支持近 30 天补录与编辑/心得/转移；JSON 备份恢复 & CSV 导出 |
| **Q13 定时提醒** | 轻量待办定时提醒（多提醒时间 + 星期周期，`AlarmManager` 触发标准通知，点击直达对应待办计时） |
| **Q14 SDK 接入** | 补装 `platforms/android-37.1`，在 `glaze/settings.gradle.kts` 中通过 `includeBuild` 映射两个本地库 |
| **Q15 小憩与悬浮窗** | 两者均纳入 V1；悬浮窗首次开启时按需申请 `SYSTEM_ALERT_WINDOW` 权限 |
| **Q16 主题与格言** | 深浅色（跟随系统/浅色/深色）、NexioUI 默认色 + 6 套柔和色板 + `ColorPalette` 自定义取色器、~30 条离线精选格言 + 自定义增删 |
| **Q17 技术栈** | SQLite（`SQLiteOpenHelper` + 统一 DAO/Repository，规避 Kotlin 2.5.0 下 KSP 兼容风险）+ `DataStore Preferences` + `kotlinx.serialization` + 轻量 `AppContainer` + `NexioNavStack` / `MainLayerTransition` / `MorphTransition` |
| **Q18 里程碑节奏** | 分 **M1 → M2 → M3** 推进，每阶段均在 `Medium_Phone` 模拟器安装实测验收 |

---

## 三、核心数据模型（面向 V2 WebDAV 同步友好）

所有实体均包含以下同步基础字段：
- `id: String`（UUID v4）
- `createdAt: Long`（epoch millis）
- `updatedAt: Long`（epoch millis）
- `deletedAt: Long? = null`（软删除时间戳）

核心表（8 张）：
1. `todo_collections`：待办集（名称、顺序执行开关、展开状态、排序、颜色标签）
2. `todo_items`：待办（类型 `NORMAL/GOAL/HABIT`、计时模式 `COUNTDOWN/COUNTUP/NO_TIMER`、时长、短休/长休/循环次数、所属待办集、置顶、完成状态、次日隐藏、目标量/单位/已累计量/截止日、习惯周期/目标量、排序、备注）
3. `habit_check_ins`：习惯打卡记录（`todoId`、业务日期、完成值、备注）
4. `future_countdowns`：未来倒计时（名称、描述、目标日期、是否展示于计时页、是否已完成）
5. `focus_sessions`：专注记录（`todoId`、待办名快照、起止时间、时长秒数、业务日期、状态、放弃/打断原因、心得、是否手动补录）
6. `clock_on_records`：起床/睡眠打卡（类型 `WAKE_UP/SLEEP`、打卡时间、业务日期、早/晚判定）
7. `todo_reminders`：待办定时提醒（`todoId`、小时、分钟、星期位掩码、启用状态）
8. `mottos`：格言（正文、是否内置）

---

## 四、NexioUI + SoftGlass 视觉红线

1. 根节点使用 `NexioTheme`，所有文本使用 `NexioText`，所有颜色取自 `NexioTheme.colorScheme.*`。
2. 严禁混用 `RoundedCornerShape`、`CircleShape`、`drawRoundRect`、Material3 `Button/Switch/Dialog/TextField`；圆角一律走 SoftGlass G2（`ContinuousRoundedRectangle` / `ContinuousCapsule` / `continuousClip`）。
3. 玻璃组件（`BottomBar`、`TabletNavigation`、`SegmentedControl`、`IconButton`、`TextButton` 等）必须位于 `Modifier.layerBackdrop(pageBackdrop)` **之外**（兄弟或更外层节点），严禁自采样。
4. 弹窗与底部弹层统一挂到 `Scaffold` 内置的 `NexioPopupHost`，使用 `OverlayDialog` / `OverlayPopup` / `BlurBottomSheet` / `BlurBottomSheetTablet`。
5. 二级页面统一使用 `NexioNavStack` + `MainLayerTransition`，传实测 `ScreenCornerRadiiPx`。

---

## 五、里程碑计划

- **M1（`beta-0.01`，`versionCode = 1`）**：工程地基 + 双库复合构建 + 同步友好 SQLite & DataStore + 4 Tab 液态玻璃骨架（含平板侧栏）+ 待办（普通/目标/习惯）/待办集/未来倒计时完整 CRUD、排序、筛选、搜索、合并、详情（习惯打卡日历与目标进度累加）+ 快捷作息打卡 + 外观四档材质/主题色设置 + 离线格言管理。
- **M2（`beta-0.02`，`versionCode = 2`）**：全屏专注计时状态机 + 4 套时钟风格 + 动态/纯色/相册背景 + 沉浸防烧屏 + 离线白噪音/提示音与本地导入 + 前台通知与标准实况通知 + 定时提醒 + 小憩花瓣呼吸 + 桌面迷你悬浮窗。
- **M3（`beta-0.03`，`versionCode = 3`）**：折叠月历时间轴 + 30 天补录 + 记录编辑/转移/心得 + 作息打卡完整管理与趋势 + 7 项纯 Compose Canvas 统计图表与一周纵览 + JSON 全量备份恢复 & CSV 导出 + 全面打磨与端到端验收。
- **M4（`beta-0.04`，`versionCode = 4`）**：全站 UI 与 NexioUI / SoftGlass 组件库首轮对齐修复（统一语义色、G2 连续圆角、分页/弹层规范与版本号推进）。
- **M5（`beta-0.05`，`versionCode = 5`）**：琉璃玻璃应用图标重绘、时钟风格实时预览、搜索栏展开占位提示、深色模式状态栏亮白图标、`电子数码管` 芯片完整显示、静止态性能治理与模拟器四档材质/深浅色全检。
- **M6（`beta-0.06`，`versionCode = 6`）**：全量清零 `Glaze-组件库对齐审查.md`（A1–A5、D1–D3、B1–B16、C1–C3、E1–E3 及小米音箱底栏尺寸）：`0.5x` 采样降分辨率、计时状态局部订阅、动态流光恢复、全站统一渐变背景与 `innerPadding` 消费、HyperOS 曲面圆角钳制与材质页关闭融球、主 Tab `CollapsibleTopAppBar` 折叠大标题、移除强制假模糊、`SegmentedControl` 四档材质、全局 G2 `Snackbar`、补齐 `onDismissFinished`、新增首次 OOBE 引导页/关于应用页/我的页搜索与彩色图标块、重排时间轴记录卡片与收紧计时页轻盈同色按钮。
- **M7（`beta-0.07`，`versionCode = 7`）**：根据小米 17 Ultra 真机录屏反馈，待办/时间轴两页取消大标题改为单行与顶部按钮水平对齐；用 `key(activeTab)` 与独立 Tab 顶边距根治时间轴/统计/我的切页高度错位与遮挡；新增 `isLoaded` 消除冷启动闪现「还没有待办」空态；消除「外观与玻璃材质」副标题孤字换行。
- **M8（`beta-0.08`，`versionCode = 8`）**：待办/时间轴页标题放大至与大标题同大（`30.sp`）且固定不动与右侧按钮水平居中对齐；新增实时双写 `GlazeDiagnostics` 诊断日志系统（含 `ApplicationExitInfo` 历史退出/Native 栈抓取与一键复制/导出弹窗）排查真机材质页异常；「我的」页 `SearchBar` 上移至兄弟层恢复 SoftGlass 液态玻璃折射与水滴 `×` 按钮，并联动 `meScrollBehavior.collapse()` 与纯净搜索结果覆盖层复刻参考视频展开动效。
- **M9（`beta-0.09`，`versionCode = 9`）**：根治小米 17 Ultra（Android 17 / HyperOS 4）真机日志实锤的「外观与玻璃材质」页 `ClassCastException`（`Outline$Rounded cannot be cast to Outline$Generic` @ `ShapeModifiersKt.toPath:185`），在 `CommonComponents.kt` 实现安全缓存版 `Modifier.glazeContinuousBorder` 并全项目替换全部 9 处 `continuousBorder`；「统计」与「我的」页 `CollapsibleTopAppBar` 改为 `titleStartAligned = wide`（手机端展开左对齐、折叠小标题水平居中，与组件库标准写法一致）；在 `GlazeTheme`（`LocalNexioPredictiveBackEnabled = false`）、`NexioNavStack`（`predictiveBackEnabled = { false }`）与 `AndroidManifest.xml`（`enableOnBackInvokedCallback="false"`）全链路关闭预测返回手势。
- **M10（`beta-0.10`，`versionCode = 10`）**：修复引导页底部玻璃按钮外层叠加 `graphicsLayer` 导致的花屏截断并升级为 4 页 `HorizontalPager` 交互式设置引导（欢迎/外观材质/专注时钟/待办习惯，实时持久化）；新增 `TodoPreferencesScreen.kt` 并将「我的」页重构为干净的多组纯白卡片单行布局（32.dp 彩色圆角图标 + 标题 + 轻尾值与箭头）；时间轴起止时间取消大小字号混排统一 `body2` 等宽数字右对齐；全项目零视觉损失性能与耗电治理——全站 `BgEffectBackground` 改为静态单帧极光（`dynamicBackground = false`）并保留完整极光色彩与玻璃折射，新增 `rememberScrollSettleTick` 彻底移除 `recordKey` 中全部 `firstVisibleItem*` 组合期像素读取与 `mustRecord` 永动条件，静止态实现 0fps 重录与 0 次模糊重算，切 Tab 仅绘相邻 2 页并在二级页展开时冻结底层采样。
- **M11（`beta-0.11`，`versionCode = 11`）**：修复 4 张真机截图渲染缺陷并深化功耗/掉帧治理：① `ClockFaces.kt` 4 套时钟新增 `compact` 模式并严格按 `minOf(w,h)` 绘制 1:1 正圆进度环，彻底消除预览框压扁椭圆，`TimerSettingsScreen` 抽离 `ClockStylePreviewStage` 隔离跳秒重组；② `AppearanceSettingsScreen` 采用 `bgBackdrop` + `pageBackdrop` 双无环兄弟层，修复顶栏渐进模糊横切按钮；③ `FocusTimerScreen` 关闭融球组、移除顶部/底部玻璃按钮父层 `graphicsLayer alpha` 根治白色弧形下巴，并加入 `BoxWithConstraints` 横屏自适应；④ `GlazeFloatingGlassCapsule` 移除硬黑框线、玻璃态置 `onDrawSurface = null` 并关融球，移除 `AnimatedVisibility` 且将每秒倒计时下沉为 `FloatingTimerClockText`；⑤ 全站启用 `LocalUseFakeProgressiveBlur = true`、`recordScale = 0.35f`、主 4 Tab 首访懒挂载、`FocusTimerEngine` 整秒对齐唤醒、`FocusForegroundService` 节流与反射/PI 缓存、`GlazeDiagnostics` 单线程异步落盘。
- **M12（`beta-0.12`，`versionCode = 12`）**：根治滚动与切页 GPU/CPU 高能耗掉帧：① 在 `CommonComponents.kt` 新增 `GlazeStaticAuroraBackground`，将 `BgEffectBackground(dynamicBackground = false)`（含全屏 Perlin 噪声与 HSV 变换 AGSL 着色器）离屏渲染 1 帧后通过 `GraphicsLayer.toImageBitmap()` 固化为 `ImageBitmap` 纹理贴图，后续滚动、切 Tab 与 `layerBackdrop` 重录零 AGSL 着色器重算；② `GlazeApp` 主内容 4 Tab 包裹 `GlassMeltGroup(enabled = false)` 消除滚动期间熔球几何扫描开销；③ `StatsCharts.kt` `FocusTrendChart` 改用 `Modifier.drawWithCache` 缓存 `Path` / `PathEffect` / 渐变 `Brush` 与坐标点，消除绘制期每帧对象分配。
- **M13（`beta-0.13`，`versionCode = 13`）**：根治全站列表上下滑动阻尼卡顿问题——排查发现 NexioUI 的 `Modifier.scrollEdge(listState, scrollBehavior)` 默认（`overscroll = true`）已内置完整 `OverscrollEngine`，而全站 14 个页面（16 处 `LazyColumn`）在其后又重复叠加了 `.overScrollVertical(scrollBehavior.edge)`，导致双层弹簧阻尼引擎互相抢占 `NestedScroll` 偏移与惯性速度并覆盖 `overScrollPx`。已全量移除重复的 `.overScrollVertical(scrollBehavior.edge)`，恢复单层丝滑回弹与顶栏联动。
- **M14（`beta-0.14`，`versionCode = 14`）**：全面落实用户反馈与第二轮监督测试报告剩余项：① 优化 `FocusTimerScreen` 与 `ClockFaces` 审美与布局——`ModernClockFace` 升级为柔光内盘 + 60 分度外圈刻度 + 渐变进度弧与指示端点，时钟在舞台中央**严格垂直居中**，底部改为双主要玻璃胶囊 + 轻量 `FlatTextButton`「放弃本次计时」消除三胶囊厚重投影（B12）；② `GlazeStaticAuroraBackground` 升级为进程级 `AuroraBitmapCache` 共享缓存，并全量接入 10 个二级页面，开闭二级页面首帧即命中缓存零 AGSL 着色器重算；③ 修复 N1/B14——将「我的」页 `SearchBar` 移入 `MeMainTab` `LazyColumn` 首项随列表滚动彻底消除上滑叠字，搭配纯背景独立 `meSearchBgBackdrop` 避免自采样且 `insideMargin = DpSize(0.dp, 0.dp)`；④ 修复 N3——`rememberGlazeSampleBackdrop` 回调至 `recordScale = 0.5f` 平衡清晰度与性能。
- **M15（`beta-0.15`，`versionCode = 15`）**：① 焕新「关于应用」页面（`AboutScreen.kt`）为居中品牌图标 + 标题版本号 + 分组卡片布局，并接入组件库 `BgEffectBackground(dynamicBackground = true, effectBackground = true)` 恒定动态流光背景（不随全局背景开关变化）；② `GlazeChoiceChip` 接入 SoftGlass `drawBackdrop` + `applySoftGlass` + `InteractiveHighlight` 液态玻璃材质（由 `LocalGlazeAuroraBackdrop` 统一供源），待办筛选胶囊（全部/普通/目标/习惯）等同类芯片按钮同步升级为组件库玻璃材质。
- **M16（`beta-0.16`，`versionCode = 16`）**：① 专注计时页「放弃本次计时」移除灰底阴影框，保留纯净红色文字按钮；② 修复「我的」页 `SearchBar` 沉入顶栏渐进模糊区域（移除大标题页 `ProgressiveBlurTopBar` 多余 `8.dp` 溢出并增加 `meTopPadding` `extraTop = 8.dp`）；③ 「关于应用」页改用通透半透明 `CardColors`、无分割线单行排布与左上角 `FlatIconButton` 严格对齐参考图；④ 修复关闭极光背景时冷启动首帧因 `settingsReady` 未就绪闪现彩虹背景的问题。
- **M17（`beta-0.17`，`versionCode = 17`）**：① 结构性流畅度优化——启动后 450ms 逐帧静默预热未挂载 Tab 消除首次切页冷组合掉帧，并为 `StatsMainTab` 全量 `LazyColumn` 项补充稳定 `key`；② 删除「我的」页搜索覆盖层中的全部「快捷搜索」胶囊；③ `GlazeSettings.useDynamicBg` 默认改为 `false`（关闭彩色壁纸，在「外观与玻璃材质」手动开启）；④ 为全屏专注计时页（启动待办 / 点击悬浮胶囊）接入 `folmeSpring` 垂直滑入滑出过渡动画；⑤ 降低「我的」页搜索栏 `shadowAlpha` 至 `0.15f` 并在展开搜索时联动收起大标题顶栏。
- **M18（`beta-0.18`，`versionCode = 18`）**：① 修复「我的」页展开态 `SearchBar` 底部裁切问题（将结果区迁入 `SearchBar` `content` 槽并恢复 `insideMargin = DpSize(0.dp, 6.dp)`）；② 移除「关于应用」页顶部 `ProgressiveBlurTopBar`，根治动态极光背景上方的横切模糊线；③ 切页性能结构性飞跃——主 4 Tab 切换改用纯 GPU `graphicsLayer { translationX }` 替代布局阶段 `.offset`、切页动画期间暂停 `pageBackdrop` 重录并在落定帧通过 `tabSettleTick` 刷新 1 帧、且关闭极光背景时 `GlazeChoiceChip` 零额外 `drawBackdrop` 着色器开销。
- **M19（`beta-0.19`，`versionCode = 19`）**：在「关于应用」页补充作者信息 `Awakening_Ice`。
- **M20（`beta-0.20`，`versionCode = 20`）**：将「我的」页展开态 `SearchBar` 改为独立上层 `Box` 悬浮于搜索结果滚动区之上，彻底根治底部圆角与水滴 `×` 按钮被结果区背景裁切的问题。
- **M21（`beta-0.21`，`versionCode = 21`）**：① 消除切页弹簧结束瞬间的尾顿感（`tabShift.animateTo` 结束后延迟 `120ms` 再触发 `tabSettleTick++` 刷新玻璃采样）；② 冷启动后错峰预热（900ms 后分批 250ms 间隔静默挂载「我的 → 时间轴 → 统计」Tab，保障首页首秒零抢占）；③ 「我的」页展开态 `SearchBar` 统一 `insideMargin = DpSize(0.dp, 6.dp)`；④ 「关于应用」页改用 `CardDefaults.defaultColors(...)` 并在实际滚动后按需显示 `ProgressiveBlurTopBar`。
- **M22（`beta-0.22`，`versionCode = 22`）**：纯色背景下「我的」页 `SearchBar` 自动切换为组件库原生实色胶囊（`backdropAlpha = 0f`），消除无极光底图时的离屏采样裁切与多余着色器开销。
- **M23（`beta-0.23`，`versionCode = 23`）**：将「我的」页展开态搜索顶栏改用 `Row(InputField.weight(1f) + IconButton(Close))`，彻底根除 `SearchBar` 展开态内部高度导致的底部圆角与按钮裁切。
- **M24（`beta-0.24`，`versionCode = 24`）**：在「我的」页搜索展开态隐藏主 Tab 的 `ProgressiveBlurTopBar`，彻底消除 `[0,0][1080,342]` 顶栏渐变遮罩对展开态搜索输入行与关闭按钮底部的覆盖裁切。
- **M25（`beta-0.25`，`versionCode = 25`）**：① 冷启动性能治理——`GlazeDiagnostics.init()` 后台异步化（主线程零 I/O、零跨进程 IPC）、`GlazeApplication` 启动即并发预加载 SQLite 与 DataStore、移除冷启动 900ms 后台强制挂载炸弹；② 重写「我的」页一体化原生 `SearchBar`，移除割裂全屏覆盖层，实现原地水滴关闭按钮与同背景搜索结果流无缝衔接。
- **M26（`beta-0.26`，`versionCode = 26`）**：彻底移除自定义双页状态机（`prevTab`/`tabAnim`/`drawWithContent`），严格按 NexioUI `GalleryApp` 标准写法重写主 Tab 切换（`BoxWithConstraints` + `shift.animateTo(activeTab.toFloat(), pageSpring)` + `.offset { IntOffset(...) }` 四页横向平铺），根治快速切页后手势划不动的问题，同时完整保留冷启动异步化、并发预加载与降分辨率采样等全部性能优化。
- **V1 发行版（`re-0.1.0`，`versionCode = 27`）**：正式定版发行，生成本机 Release 签名并配置「关于应用」GitHub Releases 更新检测（`AwakeningIce/Glaze`），推送至 GitHub 仓库并发布首版 Release。
- **V1.01 发行版（`re-0.1.01`，`versionCode = 28`）**：开启 Release R8 代码混淆压缩与资源收缩（`isMinifyEnabled = true`、`isShrinkResources = true`），移除所有测试期诊断日志 UI 入口并在 Release 版静默调试日志，发布至 GitHub Releases 供端内更新检测验证。
- **V1.02 发行版（`re-0.1.02`，`versionCode = 29`）**：新增端内应用内更新（`AppUpdater` 直链下载 GitHub Release `.apk` + `FileProvider` 自动调起系统安装器覆盖升级），并按 NexioUI 组件库重构更新弹窗排版（版本胶囊对比、滚动日志卡片、锥光 `ProgressBar` 进度条与等宽主次按钮）。
- **个性化更新（`beta-0.27`，`versionCode = 30`）**：① 全站日历统一重构（`CommonComponents.kt` 抽出 `GlazeCalendarHeader` / `GlazeCalendarWeekRow` / `GlazeCalendarDayCell`，统一时间轴周/月历与习惯详情打卡日历审美）；② 重设计紧凑精致月度热力图（24.dp 高密度方阵 + 点击日期查看当日专注时长）；③ 「我的」页设置图标与底块配色严格对照 HyperOS 设置参考图复用 `NexioIcons` 选配；发布至 GitHub Releases（预发布 `prerelease = true`）供测试验证。（原错号 `beta-1.00` 已归位）
- **质感升级（`beta-0.28`，`versionCode = 31`）**：① 「我的」页 8 个类别图标全部重制为 48dp/96vb 超清 `VectorDrawable` 矢量图（零白边、任意 DPI 锐利）；② 重绘原有 4 套时钟并新增 `星轨日晷`、`大字极简`、`胶囊流体` 共 7 套高审美时钟样式；③ 通透极光背景随 6 套预设色与自定义取色自动生成浅/深色 `BgEffectConfig.Config` 并以 420ms 交叉淡入平滑切换；④ 全站 17 个文件清零所有卡片与列表间 `HorizontalDivider`。（原错号 `beta-1.01` 已归位）
- **玻璃时钟重构与 DIY 工坊（`beta-0.29`，`versionCode = 32`）**：① 深度结合 SoftGlass 新增统一玻璃底座 `GlazeClockGlassSurface`（接入真实 `drawBackdrop` + `blur` + `applySoftGlass` + `glassShadow`）；② 扩充至 10 套高定玻璃预设（新增`双行堆叠`、`点阵像素`、`分体晶块`）+ 6 维自由 DIY 积木工坊（底层容器×数字排版×进度指示×字体气质×色彩光泽×字号比例/百分比/冒号呼吸，支持基于预设拆解进入 DIY 与随机灵感）；③ 全站轻提示切换为 Android 系统原生 Toast。（原错号 `beta-1.02` 已归位）
- **体验与交互精修（`beta-0.30`，`versionCode = 33`）**：① 时钟设置页拆分为独立兄弟 `pageBgBackdrop`（跟随全局极光开关）与 `stageBgBackdrop`（仅服务预览舞台内玻璃时钟），彻底修复按钮在无背景时透出彩色；② 主页 4 Tab 重构为 Compose `HorizontalPager` + 首屏后错峰预热 + 单向 `settledPage` 同步 + `Crossfade` 顶栏柔和切换 + 滑动期 `mainMustRecord` 玻璃折射实时同步；③ 专注页升级 8 点平滑 OLED 防烧屏偏移（全面覆盖标题、时钟、标签与退出提示）并记忆化放弃按钮交互实例；④ 重构专注页横屏黄金左右双栏布局（`safeDrawing` 避让挖孔/状态栏，左栏大时钟 + 右栏信息与控制按钮）。（原错号 `beta-1.03` 已归位）
- **细节打磨（`beta-0.31`，`versionCode = 34`）**：① DIY 面板「随机灵感 / 重置」缩小为卡片内右上角紧凑 G2 胶囊小按钮，释放一屏空间；② 专注沉浸模式通过 `WindowInsetsControllerCompat` 真正隐藏系统状态栏与导航条（退出/销毁自动恢复）并平滑过渡内边距；③ 移除主页顶栏 `Crossfade`，按 4 个 Tab 彻底拆分顶栏分支并平滑过渡渐进模糊高度，根治统计页切回时间轴时分段栏上下跳动闪现。（原错号 `beta-1.04` 已归位）
- **V1.03 发行版（`re-0.1.03`，`versionCode = 37`）**：统一版本号规范并清理错号 `re-1.05` / `re-1.06`，修复 `AppUpdater` 中 `beta-0.xx` 与 `re-0.1.0x` 的版本比较规则；汇总 `beta-0.27`–`beta-0.31` 全部能力及更新弹窗原生 Compose `GlazeMarkdownText` 渲染（标题、列表、引用块、代码块、粗/斜/删除线/行内代码/可点击链接及「已是最新版本」日志展示）发布 GitHub 正式版 Release（`prerelease = false`）。

---

## 六、V2 规划与实施路线（Q1–Q12 已确认共识）

| 维度 | 共识方案 |
| --- | --- |
| **四大模块** | ① 免费多账号云同步 ② 3 款通透风桌面小组件 ③ 统计与复盘增强 3 件套 ④ 全 4 Tab 平板宽屏双栏适配 |
| **云同步架构** | 统一双向合并引擎 + 双后端（GitHub 私有仓库 `AwakeningIce/glaze-cloud` 多账号目录隔离 + 标准 WebDAV）；仅同步 8 张 SQLite 核心业务表与账号昵称/压缩头像；外观与偏好设置各端独立 |
| **触发与安全** | 手动一键同步 + 智能自动同步（启动/切后台/本地变动防抖，含「仅 Wi-Fi 自动同步」开关）+ 应急强制覆盖；凭证经 Android Keystore 加密存储，支持 `GLAZE-AUTH-V1` 加密口令串跨设备直登 |
| **账号入口 UI** | 复刻 HyperOS 设置顶卡：在「我的」页搜索框下方第一张卡片最顶行放置「48dp 圆形头像 + 昵称/同步副标题 + 右箭头」，无分割线紧接「外观与玻璃材质」 |
| **桌面小组件** | 原生 `RemoteViews` 半透明圆角通透风（跟随浅/深色与主题色）：今日待办清单（4×2）、今日专注概览与快捷启动（4×2）、未来倒数日（2×2） |
| **统计增强** | 年度 52 周热力图 + 连续专注连胜统计；周/月环比对比 + 24 小时高效时段分布；按待办集/待办深度排行与历史心得下钻 |
| **平板双栏** | 宽屏全 4 Tab 适配：待办左列表+右详情、时间轴左月历记录+右详情（周纵览铺满）、统计双列图表网格、我的左菜单+右设置直展 |
| **版本与节奏** | **`beta-0.32`**（云同步与账号）→ **`beta-0.33`**（桌面小组件）→ **`beta-0.34`**（统计增强）→ **`beta-0.35`**（平板双栏）→ **`re-0.2.0`**（V2 正式版） |

- **V2-M1（`beta-0.32`，`versionCode = 39`）**：① 创建 GitHub 私有同步仓库 `AwakeningIce/glaze-cloud`；② 新增 `com.snuff.glaze.sync` 多账号云同步模块（`SyncCrypto` Keystore/PBKDF2/口令串、`GitHubStorageAdapter`、`GiteeStorageAdapter`、`WebDavStorageAdapter` 三渠道与 `CloudSyncManager` 防抖自动同步/前后台触发/双向合并/应急覆盖）；③ `AppUpdater`、`GlazePreferences` 与 `AboutScreen` 新增 GitHub / Gitee 双渠道应用内更新与一键切渠道重试（国内网络友好）；④ `GlazeRepository` 补齐 `dataChangeTick` 变动钩子与内置格言去重；⑤ 严格基于 NexioUI + SoftGlass 新建 `CloudSyncScreen`（双无环兄弟采样层、预填框浮动标签），改造 `MeMainTab` 第一张卡片顶行为 HyperOS 风格账号入口，并在 `BackupAndDataScreen` 增加云同步入口。
- **V2-M2（`beta-0.33`，`versionCode = 42`）**：新增 3 款桌面小组件（`TodoListWidgetProvider`、`FocusOverviewWidgetProvider`、`CountdownWidgetProvider`）+ `TodoWidgetRemoteViewsService` + `GlazeWidgetUpdater` / `GlazeWidgetThemeHelper` / `GlazeWidgetPinHelper`（含 `MIUIOP(10017)` 正规权限检测与跳转引导）+ `WidgetSettingsScreen`（实时预览与一键添加），完整保留 HyperOS 小组件元数据与「小部件堆叠」原生支持；修复 `RemoteViews` 对双色矢量误染色问题并完成小米 17 Ultra 真机验收。
- **V2-M3（`beta-0.34`，`versionCode = 43`）**：全站筛选胶囊 `GlazeChoiceChip` 重构为无边框 `ContinuousCapsule` 饱满胶囊；新建 `StatsAnalytics.kt` 与 `StatsEnhancedCharts.kt`，落地连续专注连胜 + 单 `Canvas` 横滑年度 52 周热力图、周/月环比对比、24 小时高效时段分布、待办/待办集深度排行及液态玻璃 `RankingDrillDownDialog` 下钻复盘。
- **V2-M4（`beta-0.35`，`versionCode = 44`）**：① `AppUpdater` 改用 `/releases` 列表接口（含 Beta 预发布与正式版）并统一按 `versionCode` 精确比对（保留无 `versionCode` 回退保护）；② 全 4 Tab 平板宽屏双栏适配（`maxWidth >= 840dp`：待办 `0.45/0.55` 左列表右详情及倒数日双列网格、时间轴 `0.43/0.57` 左月历汇总右记录流、统计双列图表网格、我的 `0.38/0.62` 左常驻菜单右直展设置页），新增 `LocalEmbeddedInSplitPane` 与 `LocalOverlayDialogBackdrop` 根治跨分栏弹窗穿透与文字重影，移除「我的」页顶部多余模糊延伸；③ 新增 **外观与玻璃材质 → 宽屏与平板 → 侧栏默认收起为图标轨** 持久化开关（默认展开）。
- **V2 正式版（`re-0.2.0`，`versionCode = 45`）**：① 无损性能优化（零视觉与动效改动）：全模型与统计 DTO 标注 `@Immutable`、零异常 `parseIsoDateOrNull()`、`TodoMainTab` 预建索引去 `O(N*M)` 扫描、SQLite WAL `NORMAL` + `DB_VERSION = 2` 复合索引升级与 `reloadAll()` 读事务合并、极光缓存 LRU 收敛至 4 与 `onTrimMemory` 回收、`mainRecordKey` 改用 `dataChangeTick`、`beyondViewportPageCount = 1`；② 重构整理 `BackupAndDataScreen` 为 5 大清晰模块（云端同步快捷卡、完整 8 表概览+数据库体积、JSON 备份与覆盖二次确认弹窗、专注/作息双类型 CSV 导出与条数实时预估、清理本地缓存与 30 天前软删除墓碑维护）；③ 编译双变体包（公开包 `Glaze-re-0.2.0-vc45.apk`，`5.15 MB`，零令牌），提交 `4cf36c7` 并同步推送标签 `re-0.2.0` 与双仓 GitHub / Gitee 正式 Release（正文首行标注 `versionCode: 45`）。

---

## 七、V3 规划与实施路线（Q1–Q8 已确认共识）

> **核心主轴**：纯粹聚焦 **方向 E** —— **「用起来顺手 + 全特效下流畅省电 + 高度自定义 + 干净代码架构」**，不掺杂学霸锁机、小组件扩充、多轨混音、海报勋章等其他模块。

### 7.1 已确认设计共识（Q1–Q8）

| 维度 | 最终共识 |
| --- | --- |
| **Q1 总体范围** | 纯粹聚焦方向 E（多端自定义 + 待办效率增强 + 全特效流畅低功耗），保持克制不摊大 |
| **Q2 待办顺手 3 件套** | ① **待办子步骤清单（Checklist）** ② **轻量标签与颜色标记（Tags）** ③ **列表快捷手势操作** |
| **Q3 Checklist 勾选入口** | 列表卡片展示精简进度（如 `子步骤 2/5`），点击可原地 `CardExpand` 小展开直接勾选；同时在待办详情页完整管理，并在专注计时页内支持快捷勾选当前步骤 |
| **Q4 手势冲突策略** | 默认开启**「左滑露出快捷按钮（编辑 / 置顶 / 删除）」**，右滑保留给 `HorizontalPager` 切换主页 4 个 Tab；同时支持在「待办列表偏好」中自定义左/右滑动作，或关闭滑动手势改用长按液态玻璃快捷菜单 |
| **Q5 4 维度高度自定义** | ① **统计页模块定制**：8 大图表自由勾选显隐并调整展示顺序<br>② **导航与启动页定制**：自选冷启动默认进入的 Tab、4 个 Tab 显示顺序与可选隐藏（护栏：`待办` 与 `我的` 至少保留）<br>③ **待办卡片密度与元素定制**：紧凑 / 标准 / 宽松三档密度，自由控制备注、标签、子步骤进度、置顶/合并快捷按钮显隐<br>④ **专注计时页交互定制**：顶栏快捷按钮显隐 + 单击/双击屏幕手势动作自定义（如双击暂停/切换沉浸） |
| **Q6 多端偏好分层云同步** | 带总开关的分层同步：<br>• **跨端通用配置**（主题配色、DIY 时钟、计时规则、待办偏好、统计模块排序、导航与卡片定制）随云端自动双向合并<br>• **本机设备专属**（玻璃材质档位、极光背景、侧栏默认收起）手机与平板各自独立，并提供「一键强制同步全部设置」选项 |
| **Q7 全特效硬核流畅与省电** | **拒绝通过“关特效开关”凑省电**。在四档玻璃、极光与全动效全开前提下做系统级底层治理：Baseline Profiles + Startup Profiles AOT 预编译、统计/热力图/筛选下沉 `Dispatchers.Default` 后台异步计算、全站 `layerBackdrop` 与 `Canvas` 零每帧分配审计、专注运行期与实况通知利用原生 `Chronometer` 大幅降低后台唤醒、真机 `adb shell dumpsys gfxinfo` 帧率/Jank 实测验收 |
| **Q8 里程碑顺序与防屎山红线** | 1. **性能总攻放在最后收官**（确保全部 V3 功能定型后整体压榨最终流畅度）<br>2. **100% 向后兼容 V2**：数据库平滑增量升级（`DB_VERSION = 3`），旧版 JSON 备份与 V2 云端快照无痛导入<br>3. **反屎山架构红线**：严禁继续向近 2000 行的 `GlazeApp.kt` 或 `TodoMainTab.kt` 堆砌新逻辑；按职责拆分为独立文件与清晰状态持有者，推进过程中顺手拆解 `GlazeApp.kt` 的顶栏、弹窗宿主与导航路由 |

### 7.2 V3 新增数据模型与同步兼容设计

- **SQLite `DB_VERSION = 3`**（沿用 UUID 主键、`created_at`、`updated_at`、`deleted_at` 软删除字段，完整纳入备份与云同步）：
  1. `todo_subtasks`：待办子步骤（`id`、`todo_id`、`title`、`completed`、`sort_order`、`created_at`、`updated_at`、`deleted_at`）
  2. `todo_tags`：轻量标签定义（`id`、`name`、`color_argb`、`sort_order`、`created_at`、`updated_at`、`deleted_at`）
  3. `todo_tag_refs`（或在 `todo_items` 增量加 `tag_ids_json` 列并兼容空默认值）：待办与标签多对多关联，优先保证旧备份零失败平滑升级。
- **偏好云同步载荷 `PreferenceSyncPayload`**：
  - 与业务表解耦的独立 JSON 文件，包含 `schemaVersion`、`updatedAt`、分层开关与字段映射（`sharedPreferences` 跨端通用配置 + 可选 `devicePreferences` 强制全量覆盖）；
  - 兼容 V2 老版本地 JSON 备份与云端快照（缺失新字段/新表一律按空集合或默认值安全兜底）。

### 7.3 V3 里程碑路线图（目标正式版 `re-0.3.0`）

- **V3-M1（`beta-0.36`，`versionCode = 46`）— 待办顺手 3 件套（已完成）**
  - 数据库增量升至 `DB_VERSION = 3`，补齐 `todo_subtasks` / `todo_tags` 索引、CRUD 与备份/云同步映射。
  - 按单一职责拆出独立文件：`TodoSubtaskPanel.kt`、`TodoTagComponents.kt`、`TodoSwipeItemCard.kt`。
  - 落地：待办卡片原地 `CardExpand` 勾选子步骤 + 详情页管理 + 专注计时页内快捷勾选；彩色标签管理与多标签筛选；默认左滑快捷动作（编辑/置顶/删除），支持自定义左/右滑动作及切换长按液态玻璃快捷菜单。
- **V3-M2（`beta-0.37`，`versionCode = 47`）— 4 维度高度自定义 & `GlazeApp` 拆解瘦身（已完成）**
  - 借机拆分 `GlazeApp.kt`（抽离 `GlazeMainTopBar.kt`、`GlazeMainDialogs.kt`、`GlazeRoutes.kt`），新建独立 `InterfaceCustomizationScreen.kt`。
  - 落地：统计页 10 大图表显隐与顺序调整；冷启动默认 Tab、底栏/侧栏顺序与可选隐藏；待办卡片三档密度及信息元素显隐；专注计时页顶栏工具显隐与单击/双击屏幕手势动作自定义；封装零重排纯位移跟手拖拽组件 `GlazeReorderableList.kt` 并修复待办卡片静止态右缘红边露出。
- **V3-M3（`beta-0.38`，`versionCode = 48`）— 多端偏好分层云同步（已完成）**
  - 在 `com.snuff.glaze.sync` 新增独立 `PreferenceSyncModels.kt`（`PreferenceSyncPayload` / `SharedPreferencesSnapshot` / `DevicePreferencesSnapshot`）与独立云端文件 `accounts/<username>/preferences.json`，跨端通用配置自动双向合并、本机设备专属各端隔离、支持「一键推送/拉取全部设置」。
  - 升级 `BackupAndDataScreen` 支持本地 JSON 备份可选包含/还原偏好设置快照，并统一修正 10 张业务表概览文案。
- **V3-M4（`beta-0.39`，`versionCode = 49`）— 全特效硬核流畅度与系统级省电总攻（已完成）**
  - **后台计时与实况通知零刷屏**：`FocusForegroundService` 接入系统原生 `Chronometer`（保留 `PROMOTED_ONGOING` 实况通知），取消每秒 `nm.notify()` 与反射 `recoverBuilder`；`FocusTimerEngine` 按前后台/悬浮窗状态智能切换整秒对齐与事件对齐低功耗唤醒（纯后台静默期 60 次/分 → ≤1 次/分，切回前台 0ms 误差同步）。
  - **专注跳秒重组隔离与时钟绘制缓存**：`FocusTimerScreen` 抽离 `TimerScreenShellState` / `LiveClockFaceSlot` / `LivePausedLimitHint`，修复沉浸模式底提示 `28.dp` 安全距；`ClockFaces` 全量 `drawWithCache` 预计算 60 刻度线、分针 `Path`、静态光栅/铰链与渐变 `Brush`。
  - **独立 `StatsComputeEngine` 异步快照与图表缓存**：新建 `StatsComputeEngine.kt` 将 10 大统计模块计算全量下沉 `Dispatchers.Default`；`YearHeatmapData` 预计算 `dayLevels` 与 `todayIndex`；`FocusDonutChart`、`SleepWakeTrendChart`、`YearHeatmapCanvas`、`HourlyDistributionCard`、`WeekOverviewSection` 全量 `drawWithCache` 化并清理重复导入。
  - **根层原子快照、无重组折叠让位与无损渲染减负**：`GlazeRepository` 新增 `GlazeDataSnapshot` 单一流订阅；`GlazePreferences` 新增内存 `cachedSettings` + `warmUp()`；`AppContainer` 延迟非首帧云同步预热；`GlazeApp` 移除全部组合期 `currentHeightPx` 读取（`StatsMainTab`/`MeMainTab` 改用官方 `Modifier.collapsibleTopInset`），`pageBackdrop` 调至 `recordScale = 0.35f`，纯色底跳过 `meSearchBgBackdrop` 与重复底色填充；`TodoSwipeItemCard` 移除 `IntrinsicSize.Min` 双倍测量并改用 `derivedStateOf`。
  - **Baseline / Startup Profiles AOT 预编译**：接入 `androidx.profileinstaller:1.4.1`，新建 `baseline-prof.txt` 与 `startup-prof.txt`，验证双变体 APK 均打包 `assets/dexopt/baseline.prof`（`9,069/9,070` bytes），体积 `5.15 MB → 5.02 MB`。
  - **小米 17 Ultra（`4a0fe7e4`，120Hz，全特效保持）优化前（`beta-0.38`）vs 优化后（`beta-0.39`）真机实测对比**：
    - 4 Tab 切换 + 统计快滑 `Janky frames (legacy 16ms)`：`454/1664 (27.28%)` → **`112/1668 (6.71%)`（-75.4%）**
    - 帧耗时 `90th / 95th percentile`：`17ms / 18ms` → **`13ms / 16ms`**
    - GPU 耗时 `50th / 90th / 95th`：`10ms / 16ms / 16ms` → **`9ms / 10ms / 12ms`（P90 降 37.5%）**
    - `Dalvik Heap` 堆内存：`17.6 MB` → **`10.2 MB`（-42.0%）**
    - 纯静止 5 秒待办页：`0 帧`（绝对 `0.0 FPS`）；退后台专注 15 秒实测通知 IPC 刷屏：`15 次 → 0 次`（原 60 次/分 → ≤1 次/分，降 **98.3%**）
- **V3 正式版（`re-0.3.0`，`versionCode = 50`）（已完成发布）**
  - 重构整理「数据备份与导出」页面（2×2 紧凑概览 + 可折叠 10 表明细、导出/恢复独立分区卡片、CSV 按钮内嵌条数预估、空间维护排版统一）。
  - 修复开启「通透极光背景」后二级页面首帧缓存异步回填导致的顶部纯灰白硬切块（`AuroraBitmapCache.findCompatible` 同步命中 + `rememberGlazeAuroraVersion()` 全站 15 页自动补录）。
  - 编译双变体包（公开包 `Glaze-re-0.3.0-vc50.apk` 严格零令牌），打标 `re-0.3.0` 并发布 GitHub & Gitee 双仓正式 Release（正文首行标注 `versionCode: 50`）。

---

## 八、V4 规划与实施路线（V4-Q1–Q5 已确认共识）

> **核心主轴**：方向 A 极简小升级 —— 纯粹聚焦 **「今天 / 聚焦」视图**，保持克制不摊大，为 V5 融合预留清晰节奏。

### 8.1 已确认设计共识（V4-Q1–Q5）

| 维度 | 最终共识 |
| --- | --- |
| **V4-Q1 核心范围** | 纯粹聚焦 **「今天 / 聚焦」视图**（保持极简克制，不引入多余模块） |
| **V4-Q2 入口形态** | 待办 Tab 顶部分段由 3 项扩展为 **`今天 \| 待办 \| 待办集 \| 倒数日`**，并支持在设置中自选进入待办 Tab 时默认落点为「今天」或「待办」 |
| **V4-Q3 入选与跨天规则** | ① **手动标记「加入今天」**（左滑/详情/菜单一键加入或移出，也支持在「今天」页从现有待办勾选加入），支持设置**跨天自动顺延（默认）或次日自动清空**<br>② **自动收拢**「今日未完成习惯」与「7 天内临近未完成倒数日」 |
| **V4-Q4 版面与排期** | 顶部一张轻量**今日进度概览卡**（今日已专注时长 + 今日清单完成度 + 快捷作息状态），下方三分区展示：**今日必做（支持零闪烁拖拽排执行顺序） / 今日习惯 / 临近倒数**，不做重型小时级时间块 |
| **V4-Q5 同步与小组件联动** | 纳入多端云同步与 JSON 全量备份（`DB_VERSION = 4`，100% 兼容 V3 旧备份与云端快照）；桌面「今日待办」小组件新增可选开关「**仅显示今日聚焦清单**」（默认关闭，保持原有行为） |

### 8.2 数据模型增量设计（`DB_VERSION = 4`）

- 在 `todo_items` 增量添加今日聚焦字段（兼容 V3 旧备份与云端快照，缺失字段一律按默认值安全兜底）：
  - `today_date` / `in_today`：标记是否加入「今天」及所属业务日期（配合跨天顺延或自动清空策略）
  - `today_sort_order`：今日必做独立拖拽排序权重，不影响主「待办」列表既有顺序
- 偏好层增量：`defaultTodoSegment`（进入待办 Tab 默认落点：`今天` / `待办`）、`todayCarryOver`（跨天未完成项策略：顺延 / 清空）、`todoWidgetTodayOnly`（桌面「今日待办」小组件仅显示今日聚焦开关）。

### 8.3 V4 里程碑路线图（目标正式版 `re-0.4.0`）

- **V4-M1（`beta-0.40`，`versionCode = 51`）**：`DB_VERSION = 4` 增量迁移与云同步/JSON 兼容映射；落地「今天」视图核心页面、顶部分段扩展与默认落点自定义、顶部轻量今日进度概览卡、三分区清单（今日必做零闪烁拖拽排序 / 今日习惯 / 7 天内临近倒数）及跨天顺延/清空逻辑。
- **V4-M2（`beta-0.41`，`versionCode = 52`）**：平板宽屏双栏适配、桌面「今日待办」小组件聚焦过滤开关、真机全量回归验收。
- **V4 正式版（`re-0.4.0`，`versionCode = 53`）**：双变体编译（公开包严格零令牌），推送双仓与注解标签 `re-0.4.0` 并发布正式 Release（正文首行标注 `versionCode: 53`）。

---

## 九、V5 规划与实施路线（V5-Q1–Q6 已确认共识）

> **核心主轴**：无损融合 `d:\DEVELOPER`（`abstain-from-anything` / `NSMH`），补齐「少做消耗自己的事」负向自律闭环，同时严格守住 **隐私防窥、纯本机哈希链孤岛、轻构建零 KSP** 三条底线。

### 9.1 已确认设计共识（V5-Q1–Q6）

| 维度 | 最终共识 |
| --- | --- |
| **V5-Q1 入口与隐私防窥** | **默认隐藏**，在「我的」设置中按需开启；开启后可从「我的」进入，也可自选加入主底栏 Tab；支持自定义中性名称（如「这一段」）+ 可选系统生物识别/锁屏密码保护 |
| **V5-Q2 数据与云同步边界** | **严格本机孤岛**：独立数据库 **`abstain.db`** + 完整 **SHA-256 哈希链留痕**，**永不接入 Glaze 云同步与覆盖恢复**；保留独立「只审不覆」SAF 快照导出/导入通道，支持**直接无损迁入旧 NSMH JSON 备份**续接历史档案 |
| **V5-Q3 视觉主题策略** | 常规浏览页默认复用 Glaze 主题与四档玻璃材质，并提供「**独立冷静暗色**（纯黑底 + 墨绿/雾蓝/石墨/灰紫四档低饱和色）」可选开关；**全屏「救援页」默认强制纯黑低刺激模式** |
| **V5-Q4 功能范围与内部导航** | 核心业务 **100% 无损保留**（多类目参数化与封存档案、双轨计数、3 天内留痕改期、三分支救援页、7×24 高危预警闹钟、封印每日日志、画像与记录统计、160 条离线出处文案）；去掉重复外壳与「文案包在线更新」，**实现戒断模块彻底零联网**；工作区内部采用 **`概览 \| 统计 \| 日志`** 顶部分段 + 顶栏「档案 / 戒断设置」入口 |
| **V5-Q5 存储与架构红线** | 独立隔离包 `com.snuff.glaze.abstain.*`（零侵入 `GlazeApp` 主逻辑）；6 张表（`profile`/`relapse`/`urge`/`journal`/`integrity`/`meta`）改用轻量原生 `SQLiteOpenHelper` 接管（只提供 `INSERT`/`SELECT` + 唯一留痕改期通道），**不引入 Room/KSP**，保持 Glaze `minSdk 26`、轻体积与高编译速度；完整迁移原项目 **91 个单元测试** |
| **V5-Q6 急救直达与切日规则** | 开启隐私锁时，点击高危预警通知**免解锁直达全屏「救援页」**（救援页不暴露历史日记与敏感档案名，退出回浏览页再鉴权）；戒断切日**独立固定凌晨 `04:00`**（不随 Glaze 午夜模式变动，守护哈希链账本一致性） |

### 9.2 隔离存储与迁入兼容设计（`abstain.db`）

- 独立数据库文件 `abstain.db`（与 Glaze 主库及云同步目录完全隔离，不参与 GitHub/Gitee/WebDAV 同步、不参与 Glaze 全量 JSON 覆盖恢复）：
  1. `profile`（开档/封存档案，仅开档定型字段入链）
  2. `relapse`（破戒记录，无通用更新/删除通道，仅留 3 天内 `relapse-time` 追加留痕改期窄通道）
  3. `urge`（欲望/救援事件）
  4. `journal`（封印每日日志，写入即只读）
  5. `integrity`（SHA-256 哈希链条目，兼容 `v1`/`v2` payload 与 `migration:` / `import:` / `relapse-time:` 接缝类型）
  6. `meta`（首次启动与非业务元信息）
- 独立 SAF 快照导入严格遵循「先审后收、只审不覆」：空库允许完整恢复原链与档案；非空库仅以只读历史导入并钉住 `import:<源链头>`；完全兼容原 NSMH（`com.sunff.nosemorehealth`）导出的 JSON 备份。

### 9.3 V5 里程碑路线图（目标正式版 `re-0.5.0`）

- **V5-M1（`beta-0.42`，`versionCode = 54`）**：独立包 `com.snuff.glaze.abstain.*` + 原生 SQLite `abstain.db` + SHA-256 哈希链、`Snapshot`/`Importer` 审计导入器（实测兼容旧 NSMH 备份）、纯领域算法与 160 条离线文案 + **91 条单元测试全绿**。
- **V5-M2（`beta-0.43`，`versionCode = 55`）**：隐私按需入口、中性改名、底栏接入与生物识别锁 + `概览 | 统计 | 日志` 工作区骨架、开档/封存档案面板、3 天留痕改期 + 全屏纯黑三分支「救援页」（60s 呼吸 / 10 分钟倒计时 / 算账）。
- **V5-M3（`beta-0.44`，`versionCode = 56`）**：7×24 高危时段提前 30 分钟精确预警闹钟（`minSdk 26` 分支兼容 + 开机/改时重排 + 通知免解锁直达救援）+ 封印每日日志 + 画像/记录统计 + 平板双栏适配 + 云同步/覆盖恢复绝对隔离验证。
- **V5 正式版（`re-0.5.0`，`versionCode = 57`）**：小米 17 Ultra 真机全流程与旧 NSMH 快照迁入实测验收，双变体编译、推送打标并发布 GitHub & Gitee 双仓正式 Release。
