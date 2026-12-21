# `base.apk`（番茄ToDo / TomaTodo）全量功能分析文档

> 本文档面向自用软件 **Glaze** 的需求调研与架构设计编写，所有结论均基于对 `d:\Downloads\base.apk` 的**标准静态解包**（未进行任何脱壳、破解或动态篡改）。

---

## 一、软件概览与技术画像

### 1.1 基本信息

| 项目 | 实测值 |
| --- | --- |
| 应用名称 | **番茄ToDo**（英文默认标签：`TomaTodo`） |
| 包名 | `com.plan.kot32.tomatotime` |
| 版本 | `10.2.9.528`（`versionCode = 980`） |
| SDK 配置 | `minSdkVersion = 23` / `targetSdkVersion = 30` / `compileSdkVersion = 31` |
| APK 文件大小 | 82,913,057 bytes（约 **79.07 MB** / 82.91 MB 十进制） |
| ZIP 条目数 | 2,648 个 |
| 资源统计 | `drawable` 1,213 / `layout` 416 / `string` 1,675 / `color` 1,657 / `dimen` 513 / `style` 463 / `menu` 23 / `xml` 26 / `raw` 22 / `array` 21 / `assets` 122 |
| 备案信息（帮助页内置） | `沪ICP备2021011958号-6A` |

### 1.2 APK 体积构成（解压后 Top 项）

| 路径 | 体积 | 说明 |
| --- | --- | --- |
| `res/drawable-xxhdpi-v4/` | 43.88 MB | 小组件背景图（`widget_bg*` 74张/5.16MB）、白噪音封面（`ic_bgm*` 51张/3.67MB）、默认/本地/插画海报、热力图皮肤、权限指引 GIF 等 |
| `classes.dex` | 7.66 MB | 加固壳代码（360 加固） |
| `assets/fonts/` | 6.49 MB | 格言/时钟/UI 内置字体（其中 `WisdomType.ttf` 5.74 MB） |
| `res/raw/` | 5.24 MB | 本地内置白噪音、完成提示音、木鱼、滴答声、动画视频、敏感词库 |
| `assets/garden/` | 4.74 MB | 庭院/锦鲤 3D WebGL 着色器与二进制模型资源 |
| `resources.arsc` | 1.88 MB | 编译后的资源索引表 |
| `assets/cosmos/` | 1.87 MB | 宇宙/地球/火星/海王星/银河 WebGL 着色器与纹理源 |
| `assets/libjgcpkt*.so` + `lib/` | 约 8.4 MB | 加固运行时库、Bmob、Fresco/Gif、Bug/Spy 监控等原生库 |
| `assets/cal_1_0/` | 0.70 MB | 内置 HTML/JS 计算器（含 `math.js`） |
| `assets/three.min.js` + `assets/script.js` | 0.70 MB | 3D 成就徽章墙（Three.js + 混淆脚本） |
| `src-gons2.2.4/` | 0.40 MB | 被误打进包内的 Gson 2.2.4 Java 源码 |
| `assets/cottage/` + `assets/firework/` | 0.28 MB | 小屋雪景、烟花 3D/Shader 渲染资源 |

### 1.3 加固与分析边界说明

- `AndroidManifest.xml` 中 `<application android:name="emitotamot.tok.nalp.moc.StubApp">`（包名倒写），且 `assets/` 下存在 `.jgapp` 与 `libjgcpkt*.so`，表明 **`classes.dex` 使用了 360 加固**。
- 本分析严格遵守不脱壳/不破解边界，**100% 基于未加密的以下官方静态内容梳理**：
  - `AndroidManifest.xml`（全部 94 个业务 Activity、1 个 ActivityAlias、13 个 Service、23 个 Receiver、权限与 meta-data）
  - `resources.arsc`（1,597 条过滤后的业务文案、21 组 array、全部资源索引）
  - 全部 50 个 `res/menu/*.xml` 与 `res/xml/*.xml`
  - 285 个业务 `res/layout/*.xml` 的硬编码文案扫描（在 135 个布局中提取出关键 UI 文本）
  - `assets/`、`res/raw/`、`res/drawable-xxhdpi-v4/` 文件清单及可读文本（`index.html`、`cal_1_0/`、`supplierconfig.json`、`functions.properties` 等）
- 因此，文档中的每一项功能均有明确的组件/资源/文案证据支撑；但具体服务端接口字段、本地数据库表结构、算法公式与运行时动态下发的在线海报/白噪音列表无法从静态未脱壳包中直接读取。

### 1.4 权限矩阵与系统能力映射

| 权限 | 用途说明 |
| --- | --- |
| `FOREGROUND_SERVICE` / `WAKE_LOCK` / `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` / `RECEIVE_BOOT_COMPLETED` | 保证专注计时、定时提醒、定时锁机在后台与开机后持续稳定运行 |
| `SYSTEM_ALERT_WINDOW` / `SYSTEM_OVERLAY_WINDOW` | 专注悬浮窗、学霸模式与锁机覆盖层界面 |
| `PACKAGE_USAGE_STATS` | 学霸模式/锁机拦截非白名单应用、统计「App 前台运行时间」与趋势 |
| `QUERY_ALL_PACKAGES` | 枚举已安装应用以配置白名单 |
| `BIND_ACCESSIBILITY_SERVICE`（`MyAccessibilityService`） | 「自动屏蔽关闭软件的操作 / 强制防卸载」 |
| `BIND_NOTIFICATION_LISTENER_SERVICE`（`BlockNotifyService`） | 专注/锁机期间拦截非白名单应用通知 |
| `SET_WALLPAPER` + `BIND_WALLPAPER`（`KeepRunningWallpaperService`） | 「桌面壁纸加固」，加速自启动并保活后台 |
| `VIBRATE` | 计时结束、定时提醒/锁机前震动反馈 |
| `POST_NOTIFICATIONS` | Android 13+ 常规通知权限 |
| `POST_PROMOTED_NOTIFICATIONS` | 实况通知 / 流体云 / 超级岛 / 灵动胶囊等实时状态通知 |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | 账号登录、云备份同步、自习室、在线海报/白噪音下载、支付与更新 |
| `REQUEST_INSTALL_PACKAGES` | 应用内更新安装包 |
| `oplus.ocs.wearengine.permission.P2P_DATA_EXCHANGE` / `P2P_DEVICE_INFO` | OPPO / 一加穿戴设备互联（伴随包名 `com.kot32.tomatodo.android.watch`） |
| `com.plan.kot32.tomatotime.permission.MIPUSH_RECEIVE` | 小米推送接收权限 |
| `com.google.android.gms.permission.AD_ID` / `freemme.permission.msa` | 广告标识与国内 MSA OAID（友盟/归因等） |

### 1.5 第三方 SDK 与厂商生态集成

- **后端/云服务**：Bmob（`cn.bmob.v3.util.BmobContentProvider`、`libbmob.so`）、LeanCloud 意见反馈遗留（`avoscloud_feedback_*`、`AVBroadcastReceiver`、`leancloud=4NEWVERSION`）
- **客服**：美洽在线客服（`com.meiqia.*`，含图文/语音/表单/评价完整 UI）
- **推送与统计监控**：小米推送（`com.xiaomi.mipush.*`，`5.9.9-C`）、友盟/UMonitor（`libumeng-spy.so`、`libucrash*.so`、`UMonitorService`）
- **支付**：Ping++ 聚合支付（`com.pingplusplus.*`）+ 支付宝 SDK（`com.alipay.sdk.*`）+ 微信登录/分享/支付（`WXEntryActivity` / `WXPayEntryActivity`）+ 文案中含 Google Play 支付兼容提示
- **图片选择与裁剪**：知乎 `Matisse`、`soundcloud/android-crop`、Fresco（`libimagepipeline.so`、`libgifimage.so`）
- **文档导出**：Excel 导出引擎（根目录下包含多语言 `functions*.properties` Excel 公式名映射）
- **穿戴与系统生态**：
  - OPPO / 一加 WearEngine（`com.oplus.ocs` / `com.coloros.ocs.opencapabilityservice`）
  - 小米穿戴 / 小米健康（`com.xiaomi.wearable` / `com.mi.health`，伴随包名 `com.kot32.tomatodo.android.watch`）
  - 荣耀锁屏小组件（`com.hihonor.widget.type=keyguard_panel`）
  - OPPO Breeno 语音直达（scheme `tomatodojump://`）
  - PC 桌面端轻量专注助手互联（通过连接码配对）

---

## 二、整体信息架构与页面清单

### 2.1 顶层导航与入口结构

从 `fragment_*.xml`、`activity_custom_main_page.xml` 及文案 `tips759~780` 可见，首页底部导航支持**自定义模块显隐**，完整模块包括：

1. **待办**（`fragment_todo.xml`，必选之一）
2. **待办集**（`fragment_tasks.xml`，与待办至少保留一个）
3. **数据统计**（`fragment_statistic.xml`）
4. **历史记录时间轴**（`fragment_history.xml`，含一周纵览/一周总结）
5. **未来倒计时**（`fragment_futrue_task.xml`）
6. **自习室 | 许愿墙**（`fragment_study_room.xml`）
7. **我的**（`fragment_my.xml`）

主界面顶栏/快捷菜单（`menu_main.xml`、`view_top_header.xml`、`pop_up_main_menu.xml`）包含：
- 添加（`+`）、编辑排序、学霸模式菜单、锁机 | 小憩、早起/睡眠打卡、我的成就、历史记录时间轴、自习室、数据统计设置、主题与外观、设置、帮助、防后台清理/锁机权限检查。

### 2.2 全部 94 个业务 Activity 分类清单

| 模块 | Activity 类名（省略 `com.plan.kot32.tomatotime`） | 功能说明 |
| --- | --- | --- |
| **启动与路由** | `.activity.SplashActivity` | 默认启动页 |
| | `.activity.SplashWithHideActivity` | 隐藏桌面图标时的备用入口（默认 `enabled=false`） |
| | `.activity.SplashWithURLStartedActivity` | 处理 `tomatodo://` DeepLink 启动 |
| | `.activity.OpenWithBreeno` | 处理 `tomatodojump://` Breeno 语音跳转 |
| | `.activity.OnlyReadActivity` | 隐私协议未同意时的「仅使用基本功能」只读模式 |
| | `.activity.MainActivity` | 主容器界面（底部 Tab 导航） |
| | `.activity.WebViewActivity` | 内置浏览器（帮助/协议/捐赠人列表等） |
| | `.activity.TextActivity` | 番茄提示文本展示页 |
| | `.activity.ShareActivity` | 专注/打卡分享海报预览与保存 |
| **专注计时与小憩** | `.activity.CountDownActivity` | 核心专注计时页（倒计时/正计时/横竖屏/沉浸/工具栏） |
| | `.activity.CountActivity` | 辅助/不计时/正计时相关界面 |
| | `.activity.RelaxActivity` | 小憩深呼吸冥想页（跟着花瓣深呼吸 1 分钟放松） |
| | `.activity.SleepActivity` | 睡眠/锁机相关界面 |
| | `.activity.ScreenLockActivity` | 锁屏番茄钟覆盖界面 |
| | `.activity.RelaxAndLockPhoneActivity` | 锁机 | 小憩主页面（快速锁机与定时锁机列表） |
| | `.activity.BubbleActivity` | 专注泡泡页面 |
| | `.activity.EncourageActivity`（`.activity.encourage.EncourageActivity`） | 鼓励/继续提示页 |
| **待办与未来倒计时** | `.activity.add.AddAndEditActivity` | 新建/编辑待办（普通/目标/习惯三种类型） |
| | `.activity.AddEditTaskActivity` | 新建/编辑待办集 |
| | `.activity.sort.SortTaskActivity` | 拖拽排序待办与待办集内部待办 |
| | `.activity.TapInfoActivity` | 单个待办/待办集详情统计（含周热力图） |
| | `.activity.NoTimerStatActivity` | 不计时待办统计页 |
| | `.activity.FutureTaskActivity` | 未来倒计时列表页 |
| | `.activity.AddFutureTaskActivity` | 新建未来倒计时 |
| | `.activity.FutureTaskInfoActivity` | 未来倒计时详情（标记完成/显示到计时页） |
| **历史、统计与打卡** | `.activity.StatisticActivity` | 数据统计页 |
| | `.activity.history.HistoryActivity` | 历史记录时间轴（按日历浏览/补记/导出 Excel） |
| | `.activity.history.HistoryRecordInfoActivity` | 单条专注记录详情（修改时长/转移待办/心得） |
| | `.activity.history.WeekViewActivity` | 一周专注纵览 & 一周总结 |
| | `.activity.history.WeekViewHelpActivity` | 一周纵览帮助 |
| | `.activity.YearReviewActivity` | 年度回顾页面 |
| | `.activity.AddExpActivity` | 填写/编辑专注心得 |
| | `.clockon.ClockOnActivity` | 打卡总入口（早起/专注时长/睡眠） |
| | `.clockon.GetUpClockOnActivity` | 起床/睡眠打卡页 |
| | `.activity.AchieveActivity` | 我的成就列表（旧版） |
| | `.activity.achieve.NewAchieveActivity` | 3D 成就徽章墙（WebView + Three.js） |
| **学霸模式、锁机与提醒** | `.activity.view.XuebaActivity` | 学霸模式设置菜单 |
| | `.activity.view.XuebaControlSelfActivity` | 提升锁机强制性选项（防关闭/壁纸加固/设备管理器等） |
| | `.activity.view.HideIconActivity` | 隐藏桌面图标防卸载引导 |
| | `.activity.view.PreventKillActivity` | 无障碍自动防关闭/防杀后台设置 |
| | `.activity.WhiteListActivity` | 应用白名单选择（全局/独立，区分系统/第三方 App） |
| | `.activity.ReminderActivity` | 定时提醒弹出页 |
| | `.activity.TipsActivity` | 提醒/提示全屏页 |
| | `.remind.addremind.RemindListActivity` | 待办定时提醒/定时学霸列表 |
| | `.remind.addremind.SetRemindActivity` | 新增/编辑定时提醒或定时学霸 |
| | `.remind.lock.AddLockRemindActivity` | 新增/编辑定时锁机时间段 |
| | `.remind.lock.LockPermissionActivity` | 锁机权限检查页 |
| | `.remind.lock.view.JumpToWhiteAppActivity` | 锁机期间跳转白名单应用中转页 |
| | `.activity.LockAdvanceSettingsActivity` | 锁机高级设置 |
| **社交、自习室与排行** | `.activity.studyroom.StudyRoomActivity` | 自习室 | 许愿墙主页面（含微信读书入口） |
| | `.activity.studyroom.AddEditStudyRoomActivity` | 创建/编辑自习室 |
| | `.activity.studyroom.PublicStudyRoomListActivity` | 浏览/搜索公开自习室 |
| | `.activity.RankingActivity` | 全球番茄排行榜 |
| | `.activity.settings.SettingRankingPageActivity` | 排行榜显示与屏蔽高时长用户设置 |
| **账号、云同步与会员** | `.activity.LoginActivity` | 邮箱/微信登录与注册、忘记密码 |
| | `.activity.MyActivity` | 个人资料（头像/昵称/签名/微信绑定/可见性/下载副本/注销） |
| | `.activity.AsyncActivity` | 备份 / 恢复 / 自动云同步 |
| | `.activity.RemoveAdActivity` | 季度卡会员开通与权益展示 |
| | `.wxapi.WXEntryActivity` | 微信登录/分享回调（另含别名 `WXPayEntryActivity` 指向 Ping++） |
| **设置与个性化** | `.activity.settings.NewSettingsActivity` | 新版设置入口 |
| | `.activity.TomatoSettingActivity` | 专注计时核心设置 |
| | `.activity.settings.TimingSettingsActivity` | 计时器风格与沉浸显示设置 |
| | `.activity.settings.TimingStabilitySettingsActivity` | 降低计时稳定性选项（省电/低频拦截） |
| | `.activity.settings.LabOptionsSettingsActivity` | 实验室选项 |
| | `.activity.ThemeSettingActivity` | 外观主题设置（含深色模式/背景） |
| | `.activity.ThemeSettingsActivity` | 主题与名言相关设置 |
| | `.activity.MotoSettingActivity` | 番茄名言设置（在线/本地/混合随机） |
| | `.activity.AddLocalMotoActivity` | 添加自定义格言 |
| | `.activity.view.RingtonSettingActivity` | 铃声与震动设置 |
| | `.activity.MoreSettingActivity` | 更多设置（清缓存/清统计/语言等） |
| | `.activity.settings.CustomMainPageActivity` | 自定义底栏与主界面模块 |
| | `.activity.settings.CustomStatisticsPageActivity` | 自定义数据统计页显示模块与样式 |
| | `.activity.view.WallPaperOpenActivity` | 桌面壁纸加固设置 |
| | `.activity.ListPermissionActivity` | 系统权限管理汇总 |
| | `.activity.help.CheckPermissionActivity` | 防后台清理权限向导 |
| **小组件配置** | `.activity.WidgetActivity` | 桌面小组件总览与引导 |
| | `.activity.WidgetSettingsActivity` | 通用小组件外观/点击动作设置 |
| | `.activity.HabitWidgetActivity` | 习惯小组件专属配置 |
| | `.widget.futuretaskwidget.FutureTaskWidgetConfigureActivity` | 单个未来倒计时小组件选择页 |
| | `.widget.wisdomwidget.WisdomConfigureActivity` | 桌面一句格言小组件配置页 |
| | `.widget.collectionwidget.CollectionWidgetConfigureActivity` | 单个待办集小组件选择页 |
| **帮助与反馈** | `.activity.AboutActivity` | 关于番茄ToDo |
| | `.activity.help.NewHelpActivity` | 新版帮助中心与各品牌系统常见问题 |
| | `.activity.help.HelpActivity` | 旧版帮助页面 |
| | `.activity.help.PersonalInfoCollectionActivity` | 个人信息收集清单 |
| | `.activity.view.AsyncHelpActivity` | 备份同步帮助 |
| | `.activity.view.XuebaHelpActivity` | 学霸模式帮助 |
| | `.activity.view.WhiteListHelpActivity` | 白名单帮助 |
| | `.activity.view.BlockNotifyHelpActivity` | 通知拦截帮助（Manifest 中重复声明了两次） |
| | `.activity.settings.PosterHelpActivity` | 海报和背景帮助 |
| | `.activity.studyroom.StudyRoomHelpActivity` | 自习室帮助 |
| | `.widget.feedback.ThreadActivity` | 用户反馈会话页 |
| **锁屏路由** | `.widget.honorlockscreenwidget.HonorLockScreenWidgetProvider$FutureTaskRouteActivity` | 荣耀锁屏未来倒计时点击路由 |

---

## 三、全量功能模块拆解

### 3.1 待办、待办集与任务管理

1. **三类待办模型**（新建时不可互改类型）：
   - **普通番茄钟（待办）**：支持「**倒计时**」（默认 25 / 35 分钟或自定义）、「**正向计时**」（适合碎片时间，随用随计）、「**不计时**」（适合取快递、喝水等一键完成事项）。
   - **目标（Plan）**：设定**截止日期** + **总完成量**（支持自定义量词，如页、章、公里，或小时/分钟）+ 单次专注时长，带完成进度与到期倒计时。
   - **习惯（Habit）**：设定**周期频率**（每天 / 每周 / 每月）+ 周期目标量（分钟或次数），配独立习惯日历与打卡记录；实验室选项支持将分钟量词转为小时显示。
2. **待办字段与操作**：
   - 名称、任务备注（≤150 字）、单次预期循环次数（≤50 次，严格模式下禁无限循环且上限 10 次）、自定义休息时长（1~50 分钟，长休息上限 100 分钟）。
   - **「完成后第二天不再显示」**（可配置新建普通待办默认勾选）。
   - **置顶 / 取消置顶**、**固定排序**（开启后已完成待办不自动沉底）、**拖拽排序**（含待办集内部排序）。
   - **移动到待办集 / 移回待办列表**、**与其他待办合并**（合并时长/记录并重命名）。
   - **已完成待办划线开关**（可关闭黑色删除线）、**待办较多时下拉搜索**、**记住待办集展开状态**。
   - **标记已完成 / 重新标记为未完成**（已完成卡片点击可查看进度详情）。
3. **待办集（Collection）**：
   - 用于聚合子待办，支持**顺序连续执行**（按列表顺序逐个推进，可设每项独立或继承配置）。
   - 支持**独立卡片背景**与**透明度调节**（待办卡片与待办集卡片透明度分别可调），以及按背景自动调整文字深浅色。
   - 支持查看**单个待办集**或**按待办集分类的汇总统计**。
4. **未来倒计时（Future Task）**：
   - 面向重要日期（考研/考试/旅行等），展示「还剩 X 天 / 已过去 X 天 / 已完成」。
   - 支持**挂到专注计时/锁机页面的格言下方**实时展示，也可添加为桌面小组件（单个或列表，可选隐藏已完成项）。
   - 列表支持标记为完成、编辑、删除。

### 3.2 专注计时、时钟样式与小憩

1. **核心计时能力**：
   - **三种模式**：倒计时、正计时、不计时；倒计时支持开启**「倒计时自动转续正计时」**。
   - **单任务循环模式**：工作 + 休息循环（1~50 次或无限循环），循环结束可触发**长休息**（时长自定义，≤100 分钟）。
   - **暂停与中止控制**：
     - 可自定义**单次计时暂停上限时间**（1~300 分钟，仅非严格模式生效），暂停倒计时结束有提醒。
     - 停止时可选：**放弃当前计时**（不计入专注时长，可从分布图快捷选择或填写**放弃/打断原因**）或**提前完成计时**（将已过时间计入统计）。
     - **跨天自动拆分**：跨零点的计时记录会自动拆分为两条历史记录。
     - **午夜模式**：开启后 0:00~4:00 开始的新计时归入前一天统计。
2. **计时页面工具栏与显示**（`activity_count_down.xml`）：
   - **横竖屏切换**（可设开始计时默认自动横屏）、**屏幕常亮**开关、**当前时间**显示、**白名单应用快捷栏**、**悬浮窗开关**（支持默认开启专注悬浮窗）、**小工具**、**分享 / 保存海报**、**循环设置**、**暂停 / 结束计时**。
   - **小工具/内嵌 Web 工具**：APK 内置了完整深色仿 iOS 计算器（`assets/cal_1_0/`，基于 `math.js`，支持括号与四则运算）。
3. **丰富计时器风格**（`strings.xml` + `menu_setting_timing_*.xml`）：
   - **普通**（文字大小可选普通/较大）、**电子时钟**（`DIGI.TTF`）、**翻页时钟**（可设无操作时的翻页频率：每秒 / 每 5 秒 / 每 30 秒 / 每分钟）
   - **极简表盘**、**极简圆点**、**拟真时钟**（支持自定义表壳与秒针颜色）
   - **流光海报**（可选显示格言）、**字符雨**（可选背景下落字符与字符主色调）、**涂鸦风**、**果冻气泡**、**绚丽烟花**（对应 `assets/firework/` Shader）
4. **自动沉浸防烧屏模式**：
   - 3 秒无操作自动进入全黑沉浸显示；
   - 可选**进入沉浸后计时器放大铺满横屏**；
   - 可选**每隔 35 秒定期移动位置**以优化 OLED 屏幕防烧屏；
   - 可单独定制沉浸后的数字/字符主色调。
5. **锁屏番茄钟与系统实况胶囊**：
   - 锁屏状态下显示当前计划与计时器（`ScreenLockActivity`）；
   - 通知栏支持切换**传统通知**或**原子岛/实况形态**，并分别提供开关：
     - **鸿蒙系统计时实况窗**
     - **小米 HyperOS 超级岛**
     - **荣耀灵动胶囊**
     - **OPPO 流体云胶囊**
6. **小憩（Relax）与深呼吸**：
   - 1 分钟放松模式（`RelaxActivity`），配「跟着花瓣深呼吸」多步引导文案与禅修提示，独立于专注记录。
7. **专注泡泡**：
   - 独立入口页 `BubbleActivity`，可在自定义统计页开关入口（推测为可视化专注泡泡展示/互动模块，因加固无法验证具体动态逻辑）。

### 3.3 学霸模式、锁机与防沉迷系统

1. **学霸模式（计时联动）**：
   - 专注开始时禁止打开非白名单应用（通过 `PACKAGE_USAGE_STATS` 检测前台应用并覆盖拦截）。
   - **严格模式**：计时期间禁止暂停、取消、提前完成或全部跳过；限制循环次数（禁无限循环、≤10 次）。
   - **每月主动退出次数上限**：可自定义 **0~10 次**（默认提示 3 次），中途退出不计入专注时长。
   - **关闭时隐藏**：可设置在未开启学霸模式时隐藏主界面入口。
2. **白名单机制**：
   - **全局白名单** 与 **待办/锁机独立白名单**（可随时删除独立白名单恢复跟随全局）。
   - 列表区分**第三方 App** 与 **系统 App**（相机、相册、桌面等），支持搜索筛选；锁机期间可临时移除某白名单应用。
   - 单次计时至少保留一个白名单应用作应急。
3. **通知拦截**（`BlockNotifyService`）：
   - 专注或锁机期间屏蔽非白名单 App 的通知消息，计时结束后恢复显示，避免打扰。
4. **锁机（比学霸模式更严格）**：
   - **快速锁机**：预设 **2 / 5 / 10 / 25 / 60 分钟**（支持长按修改常用预设，范围 **2~720 分钟**），一键立即开始。
   - **定时锁机**：可添加多条自定义时间段 + 星期周期，支持**跨天锁机**（开始时间 > 结束时间时弹窗确认）；单次锁机可设为临时关闭；开始前支持震动/响铃提醒，开始时可暂停其他音乐播放。
   - **自控等待防冲动**：支持设置「距锁机 1 小时内 / 自控等待时长（如 1 分钟）」限制临阵取消。
   - **锁机时长统计策略**：可开关「锁机时长是否计入统计数据」；单次锁机最大可记录 5 小时；支持将某条锁机记录的时长**转移到指定待办**。
5. **定时提醒与定时学霸**：
   - 每个待办可挂**多个定时提醒**（指定时间 + 星期周期，支持通知栏提醒开关及开始前震动/响铃）。
   - 可选**「定时开始学霸严格专注」**：到点后自动开始计时并强制开启学霸模式 + 严格模式。
6. **提升强制性（防绕过/防卸载）**：
   - 锁机中禁止打开番茄主界面、禁止访问桌面和多任务、禁止重启 App；
   - **在多任务列表中隐藏**；
   - **自动防关闭（无障碍服务）**：自动屏蔽关闭/卸载软件的系统操作；
   - **隐藏桌面图标防卸载**：配合桌面「防卸载图标」小组件及备用网址（Scheme）启动；
   - **设备管理器防卸载**；
   - **桌面壁纸加固**（`KeepRunningWallpaperService`）；
   - 反向的**降低计时稳定性选项**：不唤醒设备省电模式、降低拦截桌面频率、后台不自动弹出计时页。
7. **多厂商保活权限指引**：
   - 内置针对 **华为（含平板平行视界）、小米/MIUI（含后台弹出界面/小爱防关）、OPPO、vivo（含老机型说明）、魅族** 的专属权限检查弹窗与 GIF 教学图（如 `huawei_permission_gif_tips_5.gif`）。

### 3.4 数据统计、历史记录、打卡与成就

1. **统计卡片与图表**（均可在 `CustomStatisticsPageActivity` 中自定义显隐）：
   - **累计专注**（总时长、总次数、日均时长）
   - **当日专注** & **专注时长分布饼图**（可自定义扇形图配色，支持按待办 / 按待办集切换）
   - **本月专注时段分布** & **月度专注统计**（支持 **7 天 / 整月** 范围切换，**曲线 / 折线** 样式切换，**小时 / 分钟** 单位切换）
   - **年度专注统计** & **年度回顾**（`YearReviewActivity`）
   - **本月打断/放弃原因分布**
   - **起床打卡分布** & **睡眠打卡分布**（均带平均时间）
   - **App 前台运行时间统计**（依赖使用情况权限，受 Android 限制仅近 8 天；点击单个 App 可查看一周趋势图）
   - **热力图与像素风皮肤**：支持多种月度热力图皮肤（`乐园`、`时筑`、`雪境`、`梦幻`、`魔法`等），将专注时长可视化为像素场景元素。
   - **一周专注纵览 & 一周总结**（`WeekViewActivity`）：支持缩放纵览时间块并自定义记录块配色。
   - **单个待办 / 单个待办集详情统计**：含周热力图、连续坚持天数、总坚持天数、创建日期、习惯/目标完成度。
2. **历史记录时间轴与补录/导出**：
   - 按日历浏览过去每一天的专注时间轴、起床/睡眠打卡记录。
   - 支持**正序 / 倒序切换**、**一键跳转至今日**。
   - **补记专注记录**：仅支持近 30 天内补录，单条 0~480 分钟，当日手动补录总计 ≤24 小时，关联具体待办。
   - **编辑单条记录**：查看起止时间、状态（已完成/中途放弃）、完成度；支持**修改专注时长**（仅可改短）、**转移时长到其他待办**、**删除记录**。
   - **专注心得**：每条记录/完成后可撰写与查看心得，归档于时间轴。
   - **导出 Excel**：按「本周 / 本月 / 全部 / 自定义日期区间」导出历史专注记录为 Excel 文件（含时间、待办名、时长、心得、状态、完成度）。
3. **起床与睡眠打卡**：
   - **起床打卡**（时间窗 2:00~14:00，自动判定「早起 / 晚起」）；
   - **睡眠打卡**（时间窗 18:00~8:00，自动判定「早睡 / 晚睡」）；
   - **今日专注时长打卡**（晚间专注完成后可自动弹出打卡提示）；
   - 支持**补记打卡记录**，记录同步至历史时间轴并生成分享卡片。
4. **成就系统**：
   - 列表式旧版成就页（`AchieveActivity`）+ 新版 **3D 成就徽章墙**（`NewAchieveActivity`，基于 `assets/index.html` + `three.min.js` + `script.js` 实现，支持拖拽旋转、点击查看徽章、分页浏览）。

### 3.5 个性化、主题、白噪音与媒体资产

1. **主题色与外观**：
   - 内置多套主题色：天空蓝、清新粉、浅蓝紫、养眼绿、浪漫紫、活力橙、悠然棕，以及**自定义主题色**与**专注扇形图配色**。
   - 支持**深色模式**、**主界面自定义背景图**、**待办卡片背景**（简约无图 / 纯色 / 随机纯色 / 多彩背景图 / 相册自定义）、**卡片与待办集透明度调节**。
   - 支持主题场景皮肤选择：`梦幻`（永时屿境，童梦城堡）、`雪境`（心流凝霜，时光覆雪）、`星辰魔法城`（群星为盏 · 照破永夜）、`乐园`（时光唤灵，萌物共聚）、`时筑`（分秒流光，广厦摩云）、`仙境`（专注奇屿，悬岛织仙）。
2. **专注海报与动态氛围背景（含 WebGL 3D 场景）**：
   - **静态海报**：内置多套分类（简约、可爱、合作插画师作品、漫·人生、笔触书香、四季如歌），支持本地相册添加、裁剪（`CropImageActivity`）、保存到本地；随机策略可选「关闭 / 在线随机 / 本地随机 / 混合随机」，并支持**专注期间自动轮换海报**。
   - **动态氛围背景**（支持在更多设置中清理缓存）：`assets/` 中内置多套完整 GLSL Shader / 模型场景，且 `drawable` 中有 27 套对应封面：
     - `assets/cosmos/`（宇宙星空、地球、火星、海王星、银河、彗星、旅行者号 Shader）
     - `assets/garden/`（庭院与锦鲤 3D 模型及 Shader）
     - `assets/cottage/`（雪中小屋场景 Shader）
     - `assets/firework/`（绚丽烟花粒子 Shader）
     - 其他动态背景封面：雨天、森林、沙滩、银杏天空、荷塘、城市（洛杉矶/深圳/雪镇）、流动渐变、轻柔涟漪等。
3. **格言（Motto）系统**：
   - 展示在专注计时页与锁机页上方，也可通过桌面小组件展示。
   - 支持**添加自定义本地格言**（≤150 字），随机方式可选「在线 / 本地 / 混合」。
4. **白噪音与铃声/震动**：
   - **本地内置音频（`res/raw/`，22 个文件）**：
     - 氛围/白噪音：`bonfire_pure.mp3`（河边篝火）、`wind_leaf.mp3`（秋风落叶）、`muyu.mp3`（木鱼）、`piano.mp3`（钢琴）、`skin_shizhu_music.mp3`（时筑主题音乐）、`ticking.ogg` / `ticking3.mp3` / `ticking_new.mp3`（时钟滴答）
     - 结束铃声/提示音：`kanoon.mp3`（优美卡农）、`music_box.mp3`（八音盒）、`class_ring_1.mp3`（下课电铃）、`class_ring_2.mp3`（下课报时钟声）、`ring_complete.mp3`、`clear.mp3`、`ding.mp3`、`short1.mp3`、`mute.ogg`
     - 其他：`card_anime_active.mp4`（季度卡激活动画）、`mq_new_message.ogg` / `mq_send_message.ogg`（美洽客服音效）、`illegal_word.txt` / `stopwd.txt`（敏感词与停用词库）
   - **在线白噪音资源（包内含 51 张 `ic_bgm_*` 封面，音频按需联网下载）**：雨声（普通/高清/细雨）、夏日海滩、夏夜蝉鸣、小河流水、热带雨林、课后教室、咖啡馆（早/休闲/夜/暖）、火车、翻书、风铃、竹林、极光、沙漠、雪屋、雪舟、冥想钢琴、Lo-Fi、Chill Jazz、魔法学院等；支持在设置中清除白噪音缓存。
   - **铃声与震动设置**：可选提示音量跟随媒体、完成震动与震动长度、支持自定义铃声、定时提醒/锁机开始前响铃与震动、完成 ToDo 提示音开关、实验室小米机型震动适配。
5. **内置字体（`assets/fonts/`）**：
   - `DIGI.TTF`（电子时钟数字）、`Itim-Regular.ttf`、`Nunito-Bold.ttf`、`PTM55FT.ttf`、`Roboto-Bold.ttf`、`Roboto-Medium.ttf`、`WisdomType.ttf`（格言/文艺字体）。

### 3.6 社交、自习室、许愿墙与排行榜

1. **番茄自习室**：
   - **创建自习室**：名称（≤20 字）、简介（≤50 字）、是否公开、加入密码（≤15 字）、人数上限（默认 50，范围 **2~300 人**）、**22 点前每日专注时长要求**（1~480 分钟，可一键移除不达标成员，增加要求后需等待 6 小时方可移除）、是否排除锁机时长。
   - **加入与浏览**：通过加入码加入，或浏览/搜索随机展示的公开自习室；支持分享加入码给好友、退出或解散自习室。
   - **成员互动与隐私**：展示当前专注人数、排名及成员专注分布图；可开关「专注内容对自习室成员可见」「起床打卡对自习室成员可见」。
2. **许愿墙**：
   - 写下愿望经审核后随机展示，支持「我要许愿 | 还愿」，也可在设置中关闭许愿墙功能。
3. **全球番茄排行榜**：
   - 支持按「今日 / 本周 / 本月」查看排名；
   - 可自由开启/关闭排行榜、退出全球排行参与、或**屏蔽专注时长超过 X 小时（0~24h）的异常用户**。
4. **微信读书联动**：
   - `fragment_study_room.xml` 中包含「微信读书」入口（因加固无法查看其具体跳转或统计细节）。

### 3.7 桌面小组件、跨端互联与系统扩展

#### A. 全部 17 个桌面/锁屏小组件清单

| 小组件名称 | Receiver 类名 | 默认尺寸 / 网格 | 特性与配置 |
| --- | --- | --- | --- |
| **待办列表** | `ToDoListWidget` | 286×120 dp | 列表型（`RemoteViews`），支持直接查看待办 |
| **单个待办集** | `CollectionWidget` | 286×120 dp | 独立配置页选择展示哪个待办集 |
| **未来倒计时-单个** | `FutureTaskWidget` | 110×110 dp | 独立配置页选择单项，可选隐藏已完成 |
| **未来倒计时-列表** | `FutureTaskListWidget` | 286×150 dp / 4×2 | 列表展示多项倒计时 |
| **本月热力图** | `HeatMapAppWidget` | 110×110 dp | 支持桌面与锁屏（`widgetCategory=3`），5 分钟刷新 |
| **月度热力图皮肤** | `HeatSkinWidget` | 110×110 dp / 2×2 | 支持切换 `乐园 / 时筑 / 雪境 / 梦幻` 皮肤 |
| **一周总结** | `WeekSummaryWidget` | 300×280 dp | 展示本周专注时长与每日完成情况 |
| **点阵时间轴** | `DotTimelineWidget` | 300×280 dp | 日期变更自动刷新，含平板适配布局 |
| **一周习惯看板** | `HabitWidgets$Board` | 250×110 dp / 4×2 | 展示多习惯一周打卡情况 |
| **单个习惯** | `HabitWidgets$Single` | 110×110 dp / 2×2 | 聚焦单个习惯进度 |
| **习惯打卡** | `HabitWidgets$Check` | 250×110 dp / 4×2 | 桌面快捷打卡 |
| **起床睡眠打卡** | `ClockOnWidget` | 110×110 dp | 桌面一键起床/睡眠打卡（支持锁屏） |
| **桌面一句格言** | `WisdomWidget` | 110×110 dp | 独立配置页可修改格言/外观/点击动作 |
| **快速锁机** | `LockWidget` | 180×110 dp | 一键触发常用锁机时长（2/5/10/25/60m） |
| **防卸载图标** | `IconWidget` | 40×40 dp | 隐藏桌面图标后的启动入口 |
| **荣耀锁屏-今日专注** | `HonorLockScreenWidgetProvider$TodayFocus*` | 1×1 / 2×1 | 荣耀 `keyguard_panel` 锁屏卡片 |
| **荣耀锁屏-未来倒计时** | `HonorLockScreenWidgetProvider$FutureTask*` | 1×1 / 2×1 | 荣耀 `keyguard_panel` 锁屏卡片 |

> 通用小组件外观配置（`WidgetSettingsActivity`、`HabitWidgetActivity`）支持：**组件背景图 / 纯色、不透明度、文字颜色、点击组件后动作、显示内容/配色自定义**。

#### B. 跨端与系统入口
- **PC 桌面端互联**：通过输入电脑端「连接码」完成配对与解绑（新版无需同一 Wi-Fi），支持下载安装引导。
- **智能手表互联**：支持 **OPPO / 一加**（WearEngine）与 **小米穿戴** 手表配对、取消配对、计时结束后在手环/手表发通知。
- **DeepLink / URL Scheme**：
  - `tomatodo://`（`SplashWithURLStartedActivity`，也用作隐藏图标后的备用启动入口）
  - `tomatodojump://`（`OpenWithBreeno`，OPPO Breeno 语音直达）

### 3.8 账号、云同步、商业化与隐私合规

1. **账号系统**：邮箱注册/登录、微信一键登录与绑定、忘记密码（邮件重置）、修改昵称/签名/头像、**下载个人数据信息副本**、**注销账号**（校验会员有效期与自习室状态）。
2. **备份、恢复与云同步**：
   - 分三档粒度：**今日记录**（约 3 秒）、**近一个月记录和待办**（约 10 秒）、**全部记录和待办**（防刷间隔 2~5 分钟）。
   - 恢复模式可选：**和本地数据合并（推荐）** 或 **覆盖本地数据**。
   - **自动同步近期数据**开关（支持多设备短期同步）。
3. **季度卡会员（商业化）**：
   - 价格参考（布局硬编码）：`￥9.99 / 季度`（支持 1~4 季度、3 年档位及旧版激活码兑换）。
   - 会员权益（`tips303~356` 与布局限制）：
     - 无限次目标截止日期（免费限 3 次）
     - 无限次添加习惯（免费限 3 个）
     - 无限次添加正向计时待办（免费限 3 个）
     - 无限次单个待办数据分析 / 打断分布查看（免费限 3 次）
     - 无限次填写心得（免费限 10 个）
     - 解锁全部高清番茄海报、白噪音、结束铃声、自定义名言（免费限 4 个）、热力图皮肤与习惯小组件
     - 季度卡背面「季度愿望 / 小目标」
     - 移除应用内广告
   - 支付通道：微信支付、支付宝（Ping++）、Google Play（兼容提示）。
4. **隐私与合规**：
   - 首次启动隐私弹窗、**仅使用基本功能只读模式**（`OnlyReadActivity`）、个人信息收集清单、第三方共享清单、系统权限管理。

### 3.9 设置项汇总清单

| 分组 | 主要设置项 |
| --- | --- |
| **专注计时核心** | 默认休息时长、循环结束长休息时长、计时结束后提示音/铃声/震动/震动长度、提示音量跟随媒体、休息结束弹回主界面、默认开启屏幕常亮、自定义暂停上限时间（1~300m）、每月主动退出严格模式上限（0~10次）、午夜模式（0~4点归入前一天）、倒计时自动转续正计时、默认开始后横屏、默认开启专注悬浮窗、晚间专注完成后弹出打卡提示、锁机时长是否计入统计、通知栏传统/原子岛模式、鸿蒙实况窗/小米超级岛/荣耀灵动胶囊/OPPO 流体云开关 |
| **计时器外观与沉浸** | 计时器风格（10+种）、文字大小（普通/较大）、翻页频率（1s/5s/30s/1m）、自动沉浸（3秒全黑）、沉浸后变大、沉浸后每35秒防烧屏移动、字符下落效果、沉浸数字/字符/表壳颜色、流光海报格言显示 |
| **待办与列表** | 默认勾选「完成后第二天不显示」、固定排序（已完成不沉底）、不在待办名称上划完成线、记住待办集展开状态、下拉搜索、卡片/待办集背景与透明度、根据背景自动调整文字颜色 |
| **学霸与锁机** | 学霸模式总开关、严格模式、全局/独立白名单、通知拦截、锁机中禁开主界面、禁桌面和多任务、在多任务隐藏、防卸载/自动防关闭（无障碍）、隐藏桌面图标、设备管理器防卸载、桌面壁纸加固、自控等待时间、开始时暂停其他音乐 |
| **数据统计与界面** | 自定义底栏模块、自定义统计页图表模块（各图表显隐）、趋势图范围（7天/整月）、趋势图样式（曲线/折线）、时长单位（小时/分钟）、专注扇形图配色、跟随主界面背景图、专注泡泡入口、排行榜与许愿墙开关、屏蔽高时长排行用户 |
| **个性化与资源** | 主题色、深色模式、主界面背景图、番茄钟海报及轮换/随机策略、默认白噪音、格言随机方式、应用内语言 |
| **稳定与实验室** | 降低计时稳定性（不唤醒设备/降低拦截频率）、调整小米震动方式、调整循环方式、习惯/目标分钟转小时显示、不再于后台弹出计时页面 |
| **数据与系统** | 备份/恢复/自动同步、导出 Excel、清除背景音乐缓存、清除动态氛围背景缓存、清除统计数据、检查权限、PC 互联、智能手表互联 |

---

## 四、面向 **Glaze**（自用版）的功能取舍与落地建议

既然 **Glaze** 是**自用软件**且技术栈已确定为 **NexioUI + SoftGlass（方案 A）**，建议做清晰的「留核心、去臃肿、重质感」取舍：

### 4.1 建议保留/强化的功能（按优先级）

- **P0（最小可用闭环 MVP）**
  - **待办 + 待办集**：普通待办（倒计时 / 正计时 / 不计时）、置顶、完成状态、备注、拖拽排序、待办集分组与顺序执行。
  - **核心专注计时**：倒计时/正计时/自动转续正计时、单任务循环（工作 + 休息 + 长休息）、暂停控制、放弃/打断原因记录、提前完成、午夜模式（0~4 点归前一天）、跨天自动拆分。
  - **沉浸计时体验**：横竖屏切换、屏幕常亮、防烧屏定时微移、极简/电子/翻页时钟风格、本地白噪音与结束提示音/震动。
  - **历史时间轴与基础统计**：日历时间轴、单条记录编辑/心得/补录、今日分布环图/饼图、月度趋势折线/曲线图（7天/整月、小时/分钟切换）、月度热力图。
  - **完全本地化 + 备份导出**：本地数据库持久化、一键 JSON/ZIP 备份恢复、按日期范围导出 CSV/Excel。
- **P1（高频加分体验）**
  - **目标（Plan）与习惯（Habit）**：截止日期 + 量化目标 + 周期习惯打卡。
  - **未来倒计时（Future Task）**：重要日子倒数，并可挂载在计时页下方。
  - **起床/睡眠打卡** + 统计分布。
  - **轻度专注保护**：学霸模式（严格模式 + 白名单 + 通知拦截）、快速锁机与定时锁机（按需决定是否上无障碍）。
  - **桌面小组件**：待办列表、本月热力图、一周总结、未来倒计时、习惯打卡。
  - **系统级实时胶囊**：Android 16/17 实况通知（`POST_PROMOTED_NOTIFICATIONS`）及通知栏控制。
- **P2（锦上添花）**
  - 动态氛围背景（用 Compose / AGSL 着色器轻量复刻，取代沉重 WebView）。
  - 一周时间轴纵览（可缩放时间块）、年度回顾。
  - 专注悬浮窗、小憩呼吸引导、自定义格言、内置简易计算器。

### 4.2 建议直接裁剪的商业化与冗余模块

因为是自用版，以下模块会带来大量无意义复杂度、权限侵入与包体积膨胀，**建议全部砍掉**：
- 季度卡会员体系、激活码、Ping++ / 支付宝 / 微信支付 / Google Play 支付与所有免费数量限制（无限目标/习惯/心得/白噪音直接全开）。
- 广告 SDK、`AD_ID` / MSA OAID、友盟 spy / UMonitor 等三方埋点统计。
- 360 加固壳、防破解/Root 检测、`OnlyReadActivity` 隐私合规弹窗墙、美洽在线客服、意见反馈 SDK。
- 番茄自习室、许愿墙、全球排行榜、敏感词过滤库（`illegal_word.txt`）、微信登录/分享。
- 过度侵入系统的「隐藏桌面图标防卸载」「设备管理器防卸载」「桌面壁纸加固」及多厂商老旧权限教学 GIF。
- 庞大的内置静态图片包（可只留极简精选预设 + 支持用户选本地相册图，APK 体积可从 80MB 级降到 **10MB 以内**）。

### 4.3 与 **NexioUI + SoftGlass** 的视觉融合切入点

- **四档全局材质（`NexioMaterial.level`）**：直接放在 Glaze 的「外观设置」页里，用户可在 `Soft`（柔光）/ `Liquid`（液态）/ `Frosted`（磨砂）/ `None`（纯色省电）间一键切换，完整替代番茄ToDo 里繁杂的透明度和图片底色拼凑。
- **G2 连续圆角 + 分层玻璃架构**：
  - 页面内容/动态背景放在 `Modifier.layerBackdrop(pageBackdrop)` 录制层；
  - 底部浮动导航栏（`BottomBar`）、顶栏玻璃操作按钮（`IconButton` / `TextButton`）、分段选择器（`SegmentedControl`）、下拉菜单（`MorphDropdownMenu`）全部挂在录制层之外，自动获得液态折射、融球与按压高光。
- **核心场景组件映射**：
  - 主界面骨架：`Scaffold` + `CollapsibleTopAppBar` + `scrollEdge` + `BottomBar` / 平板 `TabletNavigation`
  - 待办/待办集卡片：`Card` + `CardExpand` + `PressFeedbackType.Sink`
  - 新建/编辑表单 & 锁机时长选择：`BlurBottomSheet`（平板自动切 `BlurBottomSheetTablet`）+ `NumberPicker` + `DateRangeCalendar` + `OptionDropdownMenu`
  - 放弃原因/删除确认/补录记录：`OverlayDialog`（复用 `overlayDialogBackdrop`）
  - 计时页卡片→全屏转场：`MorphTransition` / `NexioNavStack`
  - 设置页：`SmallTitle` + `SwitchPreference` + `ArrowPreference` + `Slider`（关键点吸附休息/番茄时长）+ `HorizontalDivider`
  - 动态背景：直接用 NexioUI 内置的 `BgEffectBackground`（或基于 SoftGlass 的自定义 Shader），无需引入 WebView + 数 MB 的 3D `.bin` 文件。
