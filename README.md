# Glaze

通透、专注、克制的个人时间与待办管理 Android 应用，基于 **Jetpack Compose + NexioUI + SoftGlass** 构建。

[![Release](https://img.shields.io/badge/release-re--0.3.0%20(vc50)-3478F6)](https://github.com/AwakeningIce/Glaze/releases/tag/re-0.3.0)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84)](https://developer.android.com)
[![Tech](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF)](https://kotlinlang.org)
[![License](https://img.shields.io/badge/License-AGPL--3.0-blue)](LICENSE)
[![Website](https://img.shields.io/badge/Website-Glaze%20Pages-0A84FF)](https://awakeningice.github.io/Glaze/)

---

## 核心特性

### 1. 待办、目标、习惯与倒数日
- 支持 **普通待办 / 目标 / 习惯 / 待办集 / 未来倒数日** 完整管理，配备置顶、搜索、多维度筛选与顺序执行；
- 支持 **待办子步骤清单（Checklist）**（卡片原地展开勾选、详情页管理、专注计时页快捷勾选）、**自定义彩色标签**；
- 支持 **左滑快捷操作**（编辑 / 置顶 / 删除，可自定义左/右滑动作）与 **长按液态玻璃快捷菜单**；
- 轻量 **定时提醒**（多时间 + 星期周期，`AlarmManager` 触发通知，点击直达对应待办专注）。

### 2. 高定玻璃时钟与沉浸专注
- 内置 **10 套玻璃预设时钟**（现代数字、翻页时钟、极简表盘、电子数码管、星轨日晷、大字极简、胶囊流体、双行堆叠、点阵像素、分体晶块）；
- 提供 **6 维自由 DIY 时钟工坊**（底层容器 × 数字排版 × 进度指示 × 字体气质 × 色彩光泽 × 细节开关）；
- 倒计时（1–180 分钟，支持自动转续正计时）/ 正计时 / 不计时、循环工作与短/长休、暂停上限、午夜模式与跨天拆分；
- 全屏横竖屏自适应、系统级沉浸模式（真隐藏状态栏与导航栏）、8 点平滑 OLED 防烧屏、小憩 1 分钟花瓣呼吸引导与桌面迷你悬浮窗；
- 内置离线白噪音/提示音与本地音频导入，前台专注使用系统原生 `Chronometer` 实况通知（`PROMOTED_ONGOING`）。

### 3. 四维度界面与交互自定义
- **导航与启动**：自定义冷启动默认 Tab、4 个 Tab 显示顺序与可选隐藏（保留 `待办` 与 `我的`）；
- **统计模块**：10 大统计图表自由勾选显隐与 **零闪烁拖拽排序**（`GlazeReorderableList`）；
- **待办卡片**：紧凑 / 标准 / 宽松三档密度，自由控制备注、标签、子步骤进度与快捷按钮显隐；
- **专注交互**：顶栏快捷工具显隐与单击/双击屏幕手势自定义。

### 4. 通透材质、主题色与平板宽屏
- 四档实时玻璃材质（**柔光 / 液态 / 磨砂 / 无**），统一 SoftGlass G2 连续圆角；
- 深浅色模式、6 套柔和预设色 + 自定义取色器，通透极光背景随配色自动平滑过渡；
- **全 4 Tab 平板宽屏双栏适配**（`>= 840dp`），支持配置侧栏默认展开或收起为图标轨。

### 5. 多端云同步、桌面小组件与备份
- **免费多账号云同步**：支持 **GitHub 私有仓库 / Gitee 私有仓库 / WebDAV** 三渠道双向合并，内置 **偏好分层同步**（跨端通用配置同步，本机材质与动态背景独立保留）；
- **3 款通透风桌面小组件**：今日待办清单（4×2）、今日专注概览与快捷启动（4×2）、未来倒数日（2×2），适配 Android 原生与 HyperOS 小部件堆叠；
- **本地全量备份与维护**：10 张业务表（`DB_VERSION = 3`）2×2 紧凑概览与可折叠明细、JSON 备份/恢复（可选含偏好快照，覆盖恢复二次确认）、UTF-8 BOM CSV 导出（内嵌预估条数）与缓存/墓碑清理。

### 6. 多维时间轴与统计复盘
- 折叠月历时间轴、近 30 天补录、记录编辑/转移/心得、早晚起床/睡眠作息打卡；
- 10 大纯 Compose Canvas 异步统计模块：概览、分布环图、月度趋势、紧凑热力图、年度 52 周热力图与连胜、周/月环比、24 小时高效时段、打断原因、作息趋势、待办/待办集深度排行及心得下钻，以及 7×24 一周纵览。

---

## 性能与省电实测

在保持四档玻璃、极光背景与全部动效开启的前提下，于 **小米 17 Ultra（120Hz，HyperOS）** 上实测 V3-M4 优化前后对比：

| 指标 | 优化前（`beta-0.38`） | 优化后（`beta-0.39`） | 变化 |
| --- | :---: | :---: | :---: |
| 4 Tab 切换 + 统计快滑 Jank（16ms） | `27.28%` (`454/1664`) | **`6.71%` (`112/1668`)** | **-75.4%** |
| 帧耗时 `P90 / P95` | `17ms / 18ms` | **`13ms / 16ms`** | 显著降低 |
| GPU 耗时 `P50 / P90 / P95` | `10ms / 16ms / 16ms` | **`9ms / 10ms / 12ms`** | **P90 -37.5%** |
| `Dalvik Heap` 堆内存 | `17.6 MB` | **`10.2 MB`** | **-42.0%** |
| 退后台专注 15s 通知刷屏次数 | `15 次`（60 次/分） | **`0 次`（≤1 次/分）** | **-98.3%** |
| 纯静止 5s 待办页渲染 | — | **`0 帧`（0.0 FPS）** | 零空转 |

---

## 下载与更新

- **GitHub Releases**：https://github.com/AwakeningIce/Glaze/releases/latest
- **Gitee Releases（国内镜像）**：https://gitee.com/AwakeningIce/Glaze/releases
- **官网展示页**：https://awakeningice.github.io/Glaze/
- 应用内置 **「关于应用 → 检查更新」**，支持 **GitHub / Gitee 双渠道一键切换**，按 `versionCode` 精确检测并应用内直接下载覆盖安装。
- **公开包安全说明**：Releases 发布的 `Glaze-re-0.3.0-vc50.apk` 来自公开 `release` 变体，**严格不包含任何私有仓库令牌**，并已内置 `baseline.prof` AOT 预编译配置。

---

## 仓库结构

```text
Glaze/
├── README.md                  # 项目说明文档
├── LICENSE                    # AGPL-3.0 开源协议
├── glaze/                     # Android 主工程（com.snuff.glaze）
│   ├── app/                   # 应用源码、Baseline/Startup Profiles 与资源
│   └── settings.gradle.kts    # 本地源码复合构建配置
├── third_party/               # 本地依赖源码（零改动上游仓库）
│   ├── NexioUI-main/          # UI 组件库（Apache-2.0）
│   └── SoftGlass-main/        # 玻璃材质与 G2 连续圆角库（Apache-2.0）
├── docs/                      # GitHub Pages 官网静态站
├── planning/
│   └── ROADMAP.md             # 完整设计共识、版本历史与 V4/V5 规划路线
└── .github/workflows/         # 官网自动部署工作流
```

---

## 本地构建与签名

### 环境要求
- **JDK**：21（项目 `source/targetCompatibility = 17`）
- **Android SDK**：`compileSdk 37.2`（`release(37) { minorApiLevel = 2 }`）、`targetSdk 36`、`minSdk 26`
- **构建方式**：通过 `glaze/settings.gradle.kts` 使用 `includeBuild` 直连 `third_party/` 下本地源码，无需联网拉取 JitPack 即可离线构建

### 编译公开 Release 包
1. 在 `glaze/` 目录准备你的签名密钥并在 `glaze/keystore.properties` 配置（已在 `.gitignore` 中排除）：
   ```properties
   storeFile=keystore/release.jks
   storePassword=你的库口令
   keyAlias=你的别名
   keyPassword=你的密钥口令
   ```
2. 执行编译：
   ```bash
   cd glaze
   ./gradlew :app:assembleRelease
   ```
   （Windows 使用 `gradlew.bat :app:assembleRelease`）
3. 公开产物位于 `glaze/app/build/outputs/apk/release/app-release.apk`，内置令牌字段显式置空，可安全分发。

> 若需要仅限个人自用、预置私有云同步配置，可参考 [glaze/sync.properties.example](glaze/sync.properties.example) 创建 `glaze/sync.properties`（已被 `.gitignore` 排除，切勿提交或上传 `personalRelease` 产物）。

---

## 版本路线图

完整设计决策与里程碑记录见 [planning/ROADMAP.md](planning/ROADMAP.md)：

- **V1（`re-0.1.0` ~ `re-0.1.03`）**：核心待办/目标/习惯/倒数日/时间轴/统计、10 套玻璃时钟与 6 维 DIY 工坊、应用内更新（已发布）
- **V2（`re-0.2.0`）**：多端云同步（GitHub/Gitee/WebDAV）、3 款桌面小组件、统计增强 3 件套、全 4 Tab 平板宽屏双栏（已发布）
- **V3（`re-0.3.0`）**：子步骤/标签/快捷手势、4 维度界面自定义与零闪烁拖拽排序、偏好分层云同步、全特效流畅省电总攻、数据备份重构（**当前最新正式版**）
- **V4（规划中 · `re-0.4.0`）**：方向 A 极简小升级 —— 「今天 / 聚焦」视图与小组件联动
- **V5（规划中 · `re-0.5.0`）**：独立本机哈希链自律/戒断模块（`abstain.db` 隐私孤岛，零侵入主流程）

---

## 开源协议与致谢

- 本项目遵循 **[GNU Affero General Public License v3.0 (AGPL-3.0)](LICENSE)** 协议开源。
- 界面设计系统与玻璃渲染能力基于以下优秀开源项目（均按 Apache-2.0 协议使用，源码原样保留于 `third_party/`）：
  - [NexioUI](https://github.com/HaoZai000/NexioUI)（派生自 compose-miuix-ui）
  - [SoftGlass](https://github.com/HaoZai000/SoftGlass)
- 作者：**Awakening_Ice**
