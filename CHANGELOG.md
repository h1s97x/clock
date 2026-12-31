# Changelog

All notable changes to Clock will be documented in this file.

The format is based on Keep a Changelog.

## [0.0.7] - 2027-01-01

本版本为 CI 与覆盖率工程铺设：补齐 PR 检查流水线并启用 Kover 覆盖率门槛；不改变业务功能、不新增运行时依赖；版本号由 0.0.6 升至 0.0.7（`VERSION_CODE=7`）。

### 新增

- CNB `.cnb.yml` 新增 `main.pull_request` 的 `pull-request-check` 流水线：PR 创建、重新打开或源分支推送时，与 `main.push` 的 `build-and-test` 一样运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；`sync-to-github` 仍仅在 `main.push` 执行，PR 作业不引用密钥；移除遗留的骨架检查作业。
- `app/build.gradle.kts` 新增 Kover debug 变体验证规则：行覆盖率最低 18%（`minBound(18)`），低于门槛时 `:app:koverVerifyDebug` 失败并阻断流水线；Kover 插件保持 `0.9.11`，未新增运行时依赖。
- `README.md` 新增「CI 与覆盖率」章节；`docs/ENGINEERING.md` 更新为当前 61 个测试类 / 382 项单测与最新覆盖率基线；`TODO.md` 同步 0.0.7 工程记录与未验证项。

### 变更

- 覆盖率基线（2027-01-01，`:app` debug 变体，仅 JVM 单测）：行 22.72%（1919 / 8448）、指令 18.36%（14932 / 81349）、分支 27.10%（1069 / 3945）、方法 30.78%（377 / 1225）、类 42.72%（88 / 206）。门槛 18% 按当前行覆盖率留约 5 个百分点余量，用于防止覆盖率回退；统计范围包含 Compose UI、`BuildConfig` 等，不含 `androidTest` / 真机插桩。
- 版本号 `0.0.6` → `0.0.7`（`VERSION_CODE=7`）；未申请 `INTERNET` 权限，未引入第三方 SDK。

### 验证

- `:app:testDebugUnitTest`：382 项测试全部通过（61 个测试类）。
- `:app:assembleDebug`：构建成功，`app/build/outputs/apk/debug/app-debug.apk`，12,249,040 字节（约 11.68 MB）。
- `:app:ktlintCheck`：通过（0 项告警）。
- `:app:koverXmlReportDebug` 与 `:app:koverVerifyDebug`：通过；已临时将门槛提高到 99 验证 `koverVerifyDebug` 会因行覆盖率不足报 `Rule violated` 并失败，随后恢复 18。
- 未启动模拟器 / 真机；CNB 远端 `main.push`、`pull_request` 触发、Docker 构建 / Gradle 缓存与 GitHub 同步未在本机实测，仅验证 `.cnb.yml` 结构与本地等效 Gradle 命令。

## [0.0.6] - 2027-01-01

### 新增

- 桌面时钟小组件配置：放置或重新配置时钟小组件时可选择数字时钟（可显示秒）或模拟指针钟，主题可选跟随系统 / 跟随应用主题 / 浅色 / 深色；模拟表盘用 Canvas 绘制并随配置与昼夜变化重绘，主题按解析结果显式设置背景与文字颜色，不新增第三方依赖。
- 下一闹钟桌面小组件：独立的 4×2 小组件，显示下一条开启闹钟的时间、今天 / 明天 / 星期与闹钟名称，以及「还有 X 小时 X 分钟」倒计时；无已开启闹钟时显示空态提示；点按直达闹钟页，时钟小组件点按仍直达世界时钟页。
- 小组件自动刷新：闹钟到点 / 跳过、闹钟编辑与开关、节假日数据、设置（含主题 / 字体大小）、备份恢复、开机与系统时间 / 时区变化后同步刷新两个小组件；下一闹钟小组件按分钟刷新倒计时，模拟指针钟按分钟刷新，无模拟小组件时时钟小组件仅在午夜刷新日期。

### 变更

- 版本号升级：`VERSION_NAME=0.0.6`、`VERSION_CODE=6`，包名 / `applicationId` 未改动。
- 新增 `WidgetConfigTest`（配置编解码与回退、主题解析、指针角度）与 `NextAlarmWidgetTextTest`（下一闹钟筛选、日期行与倒计时文案）单测；全部 JVM 单测、debug 构建与 `ktlintCheck` 通过。
- 已知限制：模拟指针钟保持分钟精度、不绘制秒针（「显示秒」仅数字样式生效）；分钟级刷新使用非精确系统闹钟，Doze 或桌面启动器限制下可能延迟；世界时钟小组件仍未提供。

## [0.0.5] - 2026-12-31

### 新增

- 起床任务新增「记忆数字」：响铃页先展示 6 位数字，倒计时 6 秒后自动隐藏并切换为输入框，需输入正确数字才能关闭闹钟（输入允许带空格，内容完全离线生成）；闹钟编辑页的起床任务选项同步增加「记忆数字」。相机 / 扫码类任务仍未实现。
- 闹钟编辑页新增「单日覆盖」管理入口：可在重复卡片中为指定日期设置「强制响铃」或「强制不响」（优先于排班与节假日，最多 64 天），支持查看列表与移除，并参与未来三次响铃预览；切换为「响一次」时自动清空覆盖。
- 外观新增「字体大小」设置：可选跟随系统 / 标准（100%）/ 大（115%）/ 特大（130%），主界面与全屏响铃页即时生效，随设置持久化并随备份导出导入；兼容读取不含该字段的旧设置行。

### 变更

- 版本号升级：`VERSION_NAME=0.0.5`、`VERSION_CODE=5`，包名 / `applicationId` 未改动。
- 新增单测：`WakeMissionTest` 覆盖记忆数字生成与校验、`ScheduleRuleTest` 覆盖单日覆盖添加 / 切换 / 移除与预览联动、`ThemeSettingsTest` 覆盖字体档位解析与旧设置行兼容；全部 JVM 单测、debug 构建与 `ktlintCheck` 通过。

## [0.0.4] - 2026-12-31

### 新增

- 计时器可靠发声：到点由 `TimerRingService` 前台服务在后台循环播放闹钟铃声并振动，带唤醒锁与自动停止（时长跟随「响铃时长」设置）；通知权限被拒绝时仍能响铃与振动，通知栏（有权限时）提供「停止 / 再来一次」操作；声音从闹钟音量 50% 起播；到点同时记录完成态并弹出完成通知，返回应用后状态同步刷新。
- 离线起床任务：闹钟新增「起床任务」选项（无 / 数学题 / 高难度数学题 / 打字确认），响铃页需完成对应任务才能关闭（按钮、音量键、摇动、翻转、滑动手势均在任务完成前不生效），任务内容完全离线生成与校验。本次未实现「记忆任务」与相机 / 扫码类任务。
- 多自定义铃声与响铃个性化：自定义铃声从单个升级为可添加多个、可命名、可删除的铃声库（仍保存在本机，不申请存储权限）；默认铃声与单个闹钟均可选择铃声库条目或「随机」；新增渐响时长设置（关闭 / 5 / 10 / 15 / 30 / 60 秒）与「急促振动」模式；旧版单个自定义铃声数据自动兼容迁移。
- 世界时钟会议 / 时差对照：新增会议时间段对照功能，可同时查看多个已添加城市在同一时段的工作时间 / 夜间状态，辅助跨时区约会议时间。
- 本地备份与恢复：闹钟设置页新增「导出备份 / 导入备份」，通过系统文件选择器导出为版本化 UTF-8 文本文件（含闹钟、计时器、预设、世界时钟城市与基准时区、全部设置、自定义铃声库及系统铃声选择），导入前二次确认并覆盖本机数据，导入后立即重算闹钟与计时器调度；非法或损坏的备份文件会被拒绝且不改动现有数据。备份文件只保存在用户选择的位置，应用不联网、不新增网络权限。本次未实现备份的桌面磁贴 / 快捷方式入口。
- 外观设置（部分实现）：新增主题模式（跟随系统 / 浅色 / 深色）、Android 12+ 动态取色（跟随壁纸配色，Material 组件生效）与纯黑主题（深色模式下使用纯黑背景与近黑卡片），设置随备份一起导出导入；兼容读取旧版设置行。字号缩放、平板 / 分屏布局、横屏床头钟与 TalkBack 全量补测尚未实现，留待后续版本。

### 修复

- 计时器响铃停止（手动停止或到时自动停止）时未取消计时器完成通知的问题。
- 闹钟响铃页在启用起床任务前滑动手势与按钮同样可关闭的问题已由起床任务门控覆盖：任务完成前所有关闭方式均被拦截。

### 变更

- 版本号升级：`VERSION_NAME=0.0.4`、`VERSION_CODE=4`，包名 / `applicationId` 未改动。
- 新增备份编解码、仓库备份恢复、主题设置等纯逻辑单测（`BackupCodecTest`、`ClockRepositoryBackupTest`、`ThemeSettingsTest` 等），以及第二批各项功能对应的逻辑单测；全部 JVM 单测通过，`ktlintCheck` 通过。

## [0.0.3] - 2026-12-31

### 变更

- 版本号升级：`VERSION_NAME=0.0.3`、`VERSION_CODE=3`，包名 / `applicationId` 未改动。
- 排班 / 调休规则引擎：闹钟新增大小周（大周 / 小周交替，可设当前周为大周或小周作为起点）、做 N 休 M 轮班（内置 4 休 2、4 休 3、5 休 3、6 休 4 周期选项）、规则引擎支持单日指定响 / 不响覆盖（最多 64 条，暂无编辑页入口）与节假日 / 调休补班适配；编辑页实时预览未来三次响铃时间；新增 `SchedulePattern` / `ScheduleRule` 领域模型与 `Alarms.upcomingTriggers`，闹钟状态编码升级到 v3 并兼容读取 v1 / v2 旧数据。
- 响铃与防误关：全屏响铃页新增左滑稍后提醒、右滑关闭手势（滑过屏宽约 32% 或快速甩动且位移过 12% 屏宽时松手生效，底部显示手势与松手确认提示；稍后提醒用尽时左滑带阻力且不触发）；闹钟列表卡片对已开启的重复闹钟新增「跳过下一次」与「撤销」，跳过后重排到再下一次，响铃 / 编辑后自动清理。
- 新增 4 个测试类 / 33 项纯逻辑单测（`ScheduleRuleTest`、`StateCodecV3Test`、`RingSwipeTest`、`AlarmSkipNextViewModelTest`），合计 50 个测试类 / 334 项，全部通过。

## [0.0.2] - 2026-12-30

### 变更

- 版本号升级：`VERSION_NAME=0.0.2`、`VERSION_CODE=2`，包名 / `applicationId` 未改动。
- 本版包含：秒表跨重启恢复为暂停并保留最后已知读数、忽略更新不存在的闹钟、规范化世界时钟城市与时区输入、修复超大时长格式化与城市移动索引溢出、避免通知点击意图复用、自定义铃声替换失败保留旧文件、统一自定义节假日数据的启动恢复与坏数据清理、应用回到前台时刷新闹钟与计时器状态、世界时钟时区 ID 规范化去重、计时器开始前请求通知权限、修复持久化最大 id 时新建编号回绕、修复计时器回到前台重复播放完成提示、编辑闹钟时清理残留的稍后提醒快照、忽略已禁用闹钟的滞留响铃广播、开机广播可靠暂停跨重启的运行中秒表、通知改用独立 tag 避免 ID 碰撞、拒绝带多余列的节假日数据行、新增 UTC 偏移格式化单测、新增 120 个纯逻辑单测（合计 46 个测试类 / 301 项，全部通过）、新增 `docs/ACCEPTANCE.md` 真机 / 模拟器验收步骤并在 README / TODO 中链接。

## [Unreleased]

### Added

- Repository scaffold for Android-native ZenKit Clock.
- Technical decision and execution plan documents.
- Pure Kotlin time domain: deadline countdown, monotonic stopwatch, IANA world clock helpers.
- Unit tests for DST boundaries, pause/resume, sleep recovery and laps.
- Minimal live Clock screen using ZenKit DS v1 theme.

### MVP — 完整中文界面

- 简体中文界面与 5 个底部 Tab：时钟、世界时钟、闹钟、秒表、倒计时（Material 3，深色 / 浅色跟随系统）。
- 当前时间首页：大字号时:分:秒、中文日期星期、时区偏移、下一条闹钟提示。
- 世界时钟：29 个常用城市目录（中文名 / 时区 ID / 拼音搜索）、时差、夏令时与日期差。
- 闹钟：增删改、开关、一次性 / 每天 / 工作日 / 周末 / 自选星期、备注；`AlarmManager` 精确调度及降级、通知渠道、开机 / 改时间 / 改时区重调度、点击通知跳到闹钟页。
- 秒表：开始 / 暂停 / 继续 / 计次 / 重置，最快 / 最慢圈标记。
- 倒计时：多计时器、自定义与快捷预设、进度条、到点振动 + 提示音。
- 状态持久化：`KeyValueStore` + `StateCodec`（SharedPreferences），重启应用后恢复。
- 新增领域测试（Alarms、TimeFormat、Stopwatch laps、WorldClock 扩展、CityCatalog）以及数据层与 ViewModel 单元测试，共 70 个 JVM 单测。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## v2 — 0.2.0 对标 ColorOS 17 的界面与功能升级

### Added

- 底部悬浮胶囊导航（闹钟 / 世界时钟 / 秒表 / 计时器），OPPO 风格浅色卡片与大号数字；原「首页时钟」并入世界时钟顶部大表盘。
- 世界时钟：顶部模拟表盘（时针、分针、蓝色秒针实时走时）+「中国标准时间 | 12月28日 周一」说明行；城市卡片显示 昨天 / 今天 / 明天、比本地早 / 晚 N 小时、24 小时制时间、夏令时标记。
- 闹钟：列表页显示「距离下次响铃还有 X 小时 Y 分钟」；编辑页改为时间滚轮、重复（响一次 / 工作日 / 每天 / 自定义）、法定节假日开关、名称、铃声（3 个内置 + 跟随默认）、振动（默认 / 强 / 关闭）、稍后提醒（开关、1–30 分钟、1–10 次）。
- 节假日闹钟：离线内置 2024–2027 年中国法定节假日与调休补班数据；开启后法定节假日不响、调休补班日正常响。
- 全屏响铃页（`RingActivity`）：稍后提醒 / 关闭按钮、按音量键关闭、响铃时长自动停止、铃声渐响、稍后提醒重新调度。
- 闹钟设置页：响铃时长（1 / 3 / 5 / 10 分钟）、响铃关闭方式、默认铃声、即将响铃通知（提前 15 分钟）、铃声渐响、关于 / 隐私 / 版本号。
- 秒表：大圆形表盘（0–60 刻度、蓝色指针、内圈分钟盘）、运行时数字变蓝、计次列表（单圈 / 总时间、最快 / 最慢）。
- 计时器：时 / 分 / 秒三列滚轮、常用计时器预设（内置 刷牙 / 蒸蛋 / 面膜 / 午睡，支持添加 / 编辑 / 删除）、悬浮开始按钮、多计时器并行与到点通知（`TimerScheduler`）。
- 状态编码 v2：计时器带名称、闹钟带 v2 新字段、预设列表、设置；兼容读取 MVP 的 v1 数据。
- 新增节假日、节假日闹钟、响铃 / 稍后提醒、v2 编解码、预设与设置 ViewModel 等测试，共 127 个 JVM 单测。

### Changed

- 接入 ZenKit v1 统一应用图标（主色 #5B5FE6 靛蓝表盘）：Adaptive Icon 前景 / 背景层（`mipmap-xxxhdpi/ic_launcher_foreground.png`、`ic_launcher_background.png`）+ `mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml`，并以完整图标生成 mdpi–xxxhdpi 传统 `ic_launcher.png` 兜底；`AndroidManifest` 设置 `android:icon` / `android:roundIcon`。

### Fixed

- 计时器页中运行中的计时器与预设共用 LazyColumn 且 id 起始相同导致 key 冲突崩溃（key 加 `timer-` / `preset-` 前缀）。
- 闹钟编辑页 / 设置页隐藏悬浮导航，避免遮挡「保存」等底部按钮。
- 倒计时 v2 解码时误把名称当作 id 的字段偏移错误；空白预设名解码时丢弃。

### Removed

- 独立的「首页时钟」页签（ClockScreen），功能并入世界时钟。

## v2.1 — ColorOS 17 视觉与动效精修（未发布）

### Added

- 设计令牌：`ClockTheme.kt` 新增 `ClockPalette`（渐变背景、卡片描边、次要文字、分割线、进度轨道、胶囊导航容器/选中底/阴影、表盘边缘与光晕、输入框底色）与浅色 / 深色两套色板，并显式补齐 Material 3 的 `surfaceContainer*`、`surfaceDim/Bright`、`inverse*`、`surfaceTint`、`scrim` 派生色；统一字阶（`ClockTypography`，12.5–30sp）与大圆角（`ClockCardShape` 26dp / `ClockLargeShape` 30dp / `ClockSmallShape` 16dp / `ClockPillShape`）。
- 夜间资源：`values/colors.xml` 与 `values-night/colors.xml`、`values-night/themes.xml` 提供启动窗口背景色（浅色 #F2F3F6 / 深色 #0D0F13）与夜间主题。
- 动效基础 `ui/ClockMotion.kt`：统一时长（150 / 260 / 420 / 520ms）与弹簧参数、按压缩放（`rememberPressedScale`）、触感反馈（`rememberClockHaptics`：CLOCK_TICK / CONTEXT_CLICK / CONFIRM）、`Modifier.clickableWithFeedback`（涟漪 + 缩放 + 触感）。
- `ui/Ticker.kt`：帧同步时钟状态 `rememberFrameClockState`（在 Canvas 绘制阶段读取，走时只重绘不重组）、单调时钟 `rememberElapsedRealtime`（可暂停），以及对齐整秒的 `rememberWallClockMillis`。
- 空状态插图组件 `EmptyState`（双层同心圆 + 图标，首次出现淡入 + 弹簧缩放）与可复用动效容器 `AnimatedExpand`。
- 无障碍语义：`ActionIcon` / `ClockSwitch` 新增 `contentDescription` 参数；返回键、闹钟列表设置齿轮、编辑页删除键、闹钟开关（含具体时间）、法定节假日 / 稍后提醒 / 即将响铃通知 / 铃声渐响开关、计时器预设编辑 / 删除按钮、世界时钟城市移除按钮（含城市名）均带读屏标签；星期圆钮改用 `toggleable(Role.Checkbox)` 并播报「星期一…星期日」；重复选项胶囊与 `ChoiceDialog` 选项改用 `selectable(Role.RadioButton)`；滚轮选择器新增 `contentDescription`、`stateDescription`（当前值）与「增加 / 减小」自定义无障碍操作；秒表三个控件按钮以 `contentDescription` 播报并隐藏重复的文字标签；世界时钟大表盘说明行播报「时区 + 时间 + 日期」。

### Changed

- 底部胶囊导航：悬浮胶囊容器（浅色投影 / 深色描边），选中项底色、文字色与图标缩放（1.08）平滑过渡，按压回弹 0.9 与 CLICK 触感；页签切换为横向滑入 + 淡入（`AnimatedContent`），每个页签用 `rememberSaveableStateHolder` 保留滚动与选中状态；进入详情页时导航下滑淡出。
- 通用组件：`ZenCard`（26dp 圆角、浅色 1dp 阴影 / 深色 1dp 描边无阴影）、`PrimaryActionButton` / `SecondaryActionButton` / `SmallPillButton`（胶囊、按压 0.96 / 0.93、文字切换淡入缩放）、`ClockFab`（按压 0.88、禁用态容器色渐变）、`SettingsRow`、`PageHeader`（返回键按压 0.86）、`ChoiceDialog`（大圆角、选中项底色/文字色渐变 + 对勾缩放进入）、`InfoDialog`、`ClockSwitch`；所有大数字统一 `clockDigitsStyle` / `TabularNumbers`（等宽数字）。
- 世界时钟：262dp 模拟表盘重绘（径向渐变表面 + 光晕、60 刻度与 12 粗刻度、1–12 数字、带投影的时针/分针、蓝色秒针 + 光晕 + 配重 + 三层表轴，60fps 秒针扫描）；城市卡片按新组件重排（大号等宽时间、今天/明天/昨天与夏令时 `TagPill`、移除按钮按压 0.82），列表项 `animateItem()`，空列表改用 `EmptyState` 并新增标题「还没有添加城市」。
- 闹钟：列表卡片与开关、副标题「距离下次响铃还有…」文字淡入切换，列表项增删动画；编辑页时间滚轮（30sp 选中字 + 深色模式适配的选中带）、重复选项胶囊与自定义星期圆形按钮（选中缩放回弹、按压 0.86）、`AnimatedExpand` 展开自定义星期与稍后提醒子项、输入框跟随主题（`editorField` 底色、主色聚焦边框）、保存按钮；设置页统一分组卡片。
- 全屏响铃页：一次性入场（标题淡入、时间缩放 0.84→1 + 淡入、底部卡片上移 64dp + 淡入），持续动效（光晕呼吸 0.10↔0.22 与两层扩散环循环），88sp 细体等宽时间，稍后提醒 / 关闭按钮加高至 60dp。
- 秒表：刻度表盘重绘（径向渐变盘面、外圈进度环、60 刻度、5–60 数字、小分钟盘、蓝色扫描指针 + 脉冲）；运行时数字变蓝并随状态缩放，控件按压 0.92 / 0.90 与彩色圆底切换；计次列表逐行入场（淡入 + 上滑 + 展开），最快 / 最慢 `TagPill` 弹性进入，空计次提示。
- 计时器：滚轮选择器加入选中带、渐隐邻项与逐格 CLOCK_TICK 触感；运行中卡片按状态渐变容器色 / 状态文字 / 数字颜色，进度条平滑推进与暂停降透明，完成后数字呼吸脉冲；预设卡片按压反馈与编辑/删除按钮按压 0.82，列表项 `animateItem()`。
- 深色模式：全部界面改用色板 / ColorScheme 取色，卡片深色下无阴影改描边，导航容器、输入框、对话框、表盘与选区均提供深色配色。
- 走时刷新与重组范围：`ui/Ticker.kt` 新增帧同步的单调时钟状态 `rememberElapsedRealtimeState`（`withFrameMillis`），`rememberWallClockMillis` 新增 `active` 开关；秒表运行态改为帧同步并把时间读取下放到表盘 item，仅表盘随帧重组；计时器页仅在有运行中计时器时才按 100ms 走时（暂停 / 待开始 / 已完成时不再空转）；世界时钟刷新间隔由 200ms 放宽为整秒对齐的 1 秒（卡片只显示 HH:mm 与日期标签）。

### Fixed

- 删除常用计时器无二次确认、易误触：现在弹出确认框（显示预设名称，取消 / 删除）。
- 计时器预设空态文案「点击右上角『添加』创建」与实际按钮位置不符，改为「点击上方『添加』创建」。
- 秒表表盘蓝色扫描指针及光晕压住顶部「60」数字：指针改到数字环与刻度之间的空白带（半径 0.785–0.845），收窄光晕并缩小圆点与脉冲半径。
- 世界时钟「添加城市」搜索框未跟随主题配色：补齐与计时器预设 / 闹钟名称输入框一致的边框色、底色（`editorField`）与光标色。
- 深色模式下 Material 组件可能露出的默认紫灰派生色：`lightColorScheme` / `darkColorScheme` 显式补齐全部 surface 容器与反色令牌。

## 纯代码功能补齐（未发布）

### Added

- 世界时钟：城市卡片左侧新增拖动把手，长按后上下拖动可调整城市顺序，重排结果持久化保存；读屏用户可通过「上移 / 下移」自定义无障碍操作排序；新增 `WorldClockViewModel.moveCity` / `moveCityBy` 与 3 个对应单测。
- 闹钟：响铃关闭方式新增「摇动手机关闭」「翻转手机关闭」两个选项（设置页自动出现），响铃页底部显示对应提示文案；新增纯 Kotlin 的 `ShakeDetector` / `FlipDetector` 与 7 个单测（触发、误触抑制、状态复位），`RingActivity` 仅在对应模式下注册加速度传感器并在关闭响铃时释放。
- 世界时钟：表盘下方新增基准时区按钮，可在「跟随系统」与 29 个常用城市时区之间切换；表盘走时、日期、各城市时差与昨天 / 今天 / 明天标签均按所选基准时区计算并持久化保存；新增 `WorldClockViewModel.baseZoneId` / `setBaseZoneId` 与 3 个对应单测。
- 节假日数据：闹钟设置页新增「节假日数据」入口与对话框，可查看当前数据覆盖年份、休息日与补班日数量，支持通过系统文件选择器导入离线 UTF-8 文本文件（每行 `YYYY-MM-DD 休` 或 `YYYY-MM-DD 班`，`off` / `work` 为别名，`#` 为注释）扩展或替换内置 2024–2027 年数据，并可一键恢复内置数据；新增 `HolidayDataFormat` / `HolidayDataInfo`、`ChinaHolidays` 可切换的自定义日历覆盖、`ClockRepository` 持久化与 `AlarmViewModel.importCustomHolidays` / `removeCustomHolidays`，导入或恢复后自动重新调度所有闹钟并刷新桌面小组件；`InfoDialog` 支持底部扩展内容；新增 4 个节假日数据格式与导入持久化单测。
- 桌面小组件：新增 4×2 数字时钟小组件（`widget/ClockWidgetProvider`、`ClockWidgetText`、`res/layout/widget_clock.xml`、`res/xml/clock_widget_info.xml` 与深浅色配色），显示当前时间（24 小时制 `TextClock`）、日期星期与下一条开启的闹钟；点击打开应用并跳到世界时钟页；支持列表 / 时间 / 时区 / 日期变化刷新与午夜自动刷新日期；新增 4 个小组件文案与下一条闹钟计算单测。
- 闹钟：支持导入本地音频作为自定义铃声（闹钟编辑页与设置页的铃声对话框底部「导入本地音频」），通过系统文件选择器选取后复制到应用私有目录并持久化显示名称，无需存储权限；新增 `AlarmRingtone.CUSTOM`、`CustomRingtoneStore`、`ClockRepository` 自定义铃声名称读写、`AlarmViewModel.customRingtoneName` / `importCustomRingtone` / `removeCustomRingtone`，响铃页优先播放导入的音频并在文件缺失或无法解码时回退内置提示音；删除自定义铃声或文件丢失时自动将相关设置与闹钟回退到内置铃声；新增 7 个自定义铃声单测。
- 后台响铃：闹钟调度改用 `AlarmManager.setAlarmClock()`（未授予精确闹钟权限时降级为 `setAndAllowWhileIdle`），到点由 `AlarmReceiver` 启动前台服务 `AlarmRingService`（`mediaPlayback` 类型 + 唤醒锁）在后台直接播铃、渐响与震动，同时发出高优先级通知（含「稍后提醒 / 关闭」操作）并附带 full-screen intent 拉起 `RingActivity`（锁屏也能弹出）；Android 14+ 未授予全屏通知权限或未授予通知权限时自动降级为前台服务 + 高优先级通知；`BootReceiver` 补充 `MY_PACKAGE_REPLACED`，开机、应用更新、系统时间 / 时区变化后统一由 `AlarmPlanner` 重排闹钟与即将响铃通知；清单权限新增 `USE_EXACT_ALARM`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`；闹钟设置页新增「权限与后台运行」入口与引导对话框，展示通知、精确闹钟、全屏通知、忽略电池优化状态并跳转对应系统设置（可请求通知权限），附国产 ROM 自启动设置路径说明，返回页面自动刷新状态；新增 8 个 `AlarmPlanner` 调度单测。
- 系统铃声：新增 `SystemRingtoneCatalog`，通过 `RingtoneManager` 枚举系统闹钟 / 来电 / 通知铃声并按标题排序去重；新增 `AlarmRingtone.SYSTEM`、`ClockRepository` 系统铃声 URI 与名称持久化、`AlarmViewModel.selectSystemRingtone` / `removeSystemRingtone`；闹钟编辑页与设置页的铃声对话框新增「选择系统铃声」入口（可搜索、选中高亮、可清除），选中后响铃及前台服务统一经 `AlarmRingtonePlayer` 播放，铃声不可用时自动回退内置「晨光」；新增 3 个系统铃声目录与 7 个铃声选择 / URI 持久化单测。
- 自定义铃声：导入本地音频改为优先通过系统文件选择器 `OpenDocument` 并 `takePersistableUriPermission` 持久化只读 URI 权限（重启应用 / 设备后仍可播放），不可持久化时回退为复制到私有目录；`ClockRepository` 与 `AlarmViewModel` 新增自定义铃声 URI 读写与 `setCustomRingtoneUri`，不可读的 URI 在启动时自动清理并回退内置铃声，删除时释放持久化权限。
- 世界时钟：`CityCatalog` 改为从系统 tzdb 读取全部时区（约 600 个），叠加中文城市 / 时区名映射，其余回退为时区尾段名称，按拼音 A–Z（含 `#`）分组并支持中文、英文、拼音、首字母与时区 ID 搜索；UTC 偏移随夏令时实时计算；基准时区与添加城市对话框均支持全量时区；新增 `WorldClockFold` 与顶部折叠头部，列表上滑时 Canvas 模拟表盘平滑折叠为数字时钟、说明行淡出，回滑还原；新增 4 个城市目录单测与 `WorldClockFold` 单测。

- 测试覆盖补强：围绕纯逻辑层新增 15 个测试类，覆盖日历归一 / 跨年 / 闰日 / 夏令时与全假日无解、计时器与秒表异常状态恢复、渐响曲线、时间与节假日文本格式、状态编码容错（重复 id、缺字段、越界值、转义往返）、仓储空白与非法值过滤（时区列表、基准时区、铃声引用、节假日数据）、全量城市目录搜索与分组、世界时钟折叠动画刻度、城市增删移与基准时区持久化、闹钟调度、桌面小组件文案与持久化 id 分配、UTC 偏移标签格式化，共新增 120 个 JVM 单测（当前合计 46 个测试类 / 301 项，全部通过）。

### Fixed

- 底部胶囊导航与页面内容未适配三键导航底部系统栏：根页面容器与胶囊导航补充 `navigationBarsPadding()`，避免与系统导航栏重叠（视觉回归待模拟器 / 真机补验）。
- 秒表跨设备重启恢复异常：重启后 `elapsedRealtime` 归零，之前保存的运行中秒表启动时间戳大于当前值，读数会被压成累计时间后继续以错误基准计时；现在 `StopwatchViewModel` 恢复时若运行中状态的启动时间戳晚于当前 `elapsedRealtime`，自动转为暂停并保留最后一次已知读数（已累计时间与最后一圈取较大值）、持久化归一后的状态，用户可手动继续计时；新增 2 个对应单测。
- 更新已不存在的闹钟会产生幽灵调度：`AlarmViewModel.saveAlarm` 传入非 0 且列表中不存在的 id 时，原先列表不变但仍会调度该闹钟；现在直接忽略，不写库、不调度；新增 1 个对应单测。
- 闹钟开关切换会覆盖库内字段：`AlarmViewModel.toggle` 改为按 id 取当前已保存闹钟，仅修改启用状态并写回，避免调用方持有的旧快照覆盖之后编辑的名称、时间、铃声等字段；新增 1 个单测。
- 启动时自定义节假日数据无效会反复残留：若已持久化的节假日文本无法解析，启动恢复时清理该失效记录并回退内置 2024–2027 日历，避免每次启动重复解析坏数据；新增 `ClockRepository.loadCustomHolidayCalendar()` 统一解析、清理与返回节假日日历，`ClockApplication` 启动恢复与 `AlarmViewModel` 恢复共用同一入口；新增超长文件（64,000 字符边界）、输入流读取异常、损坏持久化数据回退以及仓储解析有效数据 / 清理坏记录 4 个单测。
- 计时器超大时长溢出：`Countdown.start` / `resume` 计算截止时间改为饱和加法，避免接近 `Long.MAX_VALUE` 的时长溢出成负数导致计时器立即结束；新增 1 个单测。
- 世界时钟城市与基准时区输入未规范化：`addCity` / `removeCity` / `moveCityBy` 与 `setBaseZoneId` 改为先去首尾空白，空串或重复城市直接忽略，`setBaseZoneId` 用 `ZoneId.of(...).id` 规范形式保存、非法时区返回 false 且不改动当前值；新增 1 个单测。
- 超大时长格式化溢出：`TimeFormat.formatCountdown` / `formatDistanceToAlarm` 的向上取整改为 `(total - 1) / unit + 1`，`splitDuration` 小时数钳制到 `Int.MAX_VALUE`，避免接近 `Long.MAX_VALUE` 的时长取整溢出成负数或小时回绕；新增 1 个单测。
- 世界时钟城市上下移动索引溢出：`moveCityBy` 用 `Long` 计算目标下标后再钳制到列表范围，避免极端 `delta` 与 `index` 相加溢出成负值把城市误移到列表首部；新增 1 个单测。
- 通知点击意图可能互相覆盖：`AlarmNotifier` 的即将响铃通知与 `TimerNotifier` 的计时器完成通知都指向 `MainActivity` 且原先未设置 data URI，闹钟与计时器 id 相同时会复用同一 `PendingIntent` 并互相覆盖 extras；现在分别带上 `zenkitclock://upcoming-alarm/{id}` 与 `zenkitclock://finished-timer/{id}` 唯一 data URI（待真机点击确认）。
- 自定义铃声替换失败可能丢失旧文件：`CustomRingtoneStore.save` 改为先把旧文件改名为 `.bak` 再替换，任一步失败时恢复旧文件并清理 `.tmp` / `.bak`，`clear` 同步清理备份文件；新增读取流中途抛异常时保留旧文件且无残留临时文件的单测。
- 后台响铃 / 计时结束后界面可能残留旧状态：一次性闹钟到点后由 `AlarmReceiver` 在仓储中禁用、计时器到点后由 `TimerReceiver` 标记完成，但存活的 `AlarmViewModel` / `TimerViewModel` 未重新读取；新增 `reloadFromRepository()`，并在 `ClockApp` 监听 `ON_RESUME` 时刷新闹钟与计时器列表；各新增 1 个单测。
- 桌面时钟小组件下一条闹钟不随一次性闹钟响铃更新：`AlarmReceiver.handleFire` 持久化禁用状态后调用 `ClockWidgetProvider.requestRefresh`，让桌面小组件立即重算下一条闹钟（待真机确认）。
- 世界时钟时区 ID 等价写法可能重复添加：`ClockRepository.loadWorldZoneIds` 改为按 `ZoneId.of(...).id` 规范并去重，`WorldClockViewModel.addCity` / `removeCity` / `moveCityBy` 统一规范化输入（如 `GMT+8` 与 `GMT+08:00` 视为同一时区）；新增 1 个单测并扩充仓储加载断言。
- 计时器首装启动时未请求通知权限：Android 13+ 用户首次开始 / 继续 / 重启 / 新建计时器或从预设开始时，`TimerScreen` 会像闹钟页一样请求 `POST_NOTIFICATIONS`，避免未授权时后台到点通知与提示音被静默跳过；用户拒绝时仍会把计时器标记为完成，但无通知（待真机确认）。
- 秒表持久化负启动时间戳：`StateCodec.decodeStopwatch` 丢弃负的 `startedAt`，`RUNNING` 记录按缺失启动时间归一为暂停状态，避免异常数据导致读数计算错误；新增 1 个单测。
- 异常持久化数据下新建编号溢出：`AlarmViewModel` / `TimerViewModel` 原先用 `maxId + 1` 维护 `nextId` / `nextPresetId`，若存储中已存在 `Long.MAX_VALUE` 的 id 会回绕成负数；现统一改由纯逻辑 `StoredIds.nextAvailable` 按现有 id 计算下一个未占用正整数（最大值时回绕到最小空闲正整数），并在每次新增时动态计算，移除三个易失计数器；新增 2 个 `StoredIds` 单测与 2 个 ViewModel 最大 id 回归单测。
- 计时器回到前台会重复播放完成提示：`TimerScreen` 原先通过对比 `timers` 状态变化在 `RUNNING → FINISHED` 时触发 `TimerAlert`，后台到点时 `TimerReceiver` 已发通知，回到前台 `reloadFromRepository()` 造成的同一状态迁移又会震动并响一声；现在 `TimerViewModel.tick` 返回本次由 `RUNNING → FINISHED` 的计时器 id，界面只对前台走时完成的计时器触发一次提示，仓储重新加载不会触发；新增 1 个对应单测。
- 编辑闹钟后残留稍后提醒快照：闹钟处于稍后提醒等待期间被编辑（改时间 / 改铃声 / 关闭）时，之前调度的稍后提醒快照仍会按旧设置响铃；现在 `AlarmViewModel.saveAlarm` 在更新已有闹钟时先调用 `scheduler.cancelSnooze` 再按新设置重排；新增 1 个对应单测。
- 已禁用闹钟的滞留响铃广播仍会响铃：`AlarmReceiver.handleFire` 加载闹钟后未检查启用状态，若响铃广播在用户关闭闹钟前已入队仍会启动响铃服务；现在与「即将响铃」处理一致，遇到已禁用闹钟直接返回。
- 秒表跨重启恢复依赖时间戳比较不可靠：`elapsedRealtime` 重启后归零，若新一次开机的运行时间已超过旧启动时间戳，原 `startedAt > 当前值` 判定会失效并把运行中秒表当作仍在计时；新增纯逻辑 `Stopwatch.pausedAfterReboot`，`BootReceiver` 收到 `BOOT_COMPLETED` 时先把运行中的秒表暂停并保留最后已知读数，`StopwatchViewModel` 恢复逻辑复用同一函数作为进程被杀场景的兜底；新增 2 个单测。
- 通知 ID 计算可能碰撞：`AlarmNotifier` 即将响铃通知与 `TimerNotifier` 计时器完成通知原先用 `String.hashCode()` 作为通知 id，理论上可能彼此碰撞或与响铃通知固定 id `0x0A1B` 冲突导致通知互相覆盖或取消错条；现在改为按类型与条目 id 使用独立通知 tag + 固定 id（`zenkit.clock.upcoming.{alarmId}`、`zenkit.clock.finished_timer.{timerId}`），`cancelUpcoming` 同步按 tag 取消，彻底避免跨命名空间碰撞（待真机确认通知展示与取消正常）。
- 节假日数据导入会静默忽略多余列：`HolidayDataFormat.parse` 原先只要求每行至少两列，像 `2028-01-01 休 班` 这样的错误行会被截断接受为「休」；现在严格要求恰好两列（日期 + 休/班），多余内容整行拒绝并返回 `null`，避免导入文件中笔误被静默当成另一类日期；新增 1 个对应单测。

### Docs

- CHANGELOG 开头的项目名去掉 ZenKit 前缀，统一为「Clock」。README、TODO 已同步上述功能与剩余限制。
- README、TODO 同步本轮后台响铃、权限引导、系统 / 自定义铃声、全量时区与世界时钟折叠动画的功能说明、权限表、待真机验证清单与已知限制。
- 新增 `docs/ACCEPTANCE.md`，把需真机 / 模拟器验证的安装准备、后台响铃与权限引导、系统 / 自定义铃声、世界时钟、桌面小组件、节假日导入、状态恢复与无障碍补验整理为逐条操作步骤与预期结果；README 安装与构建段、TODO 真机验证章节已链接。
