# Changelog

All notable changes to ZenKit Clock will be documented in this file.

The format is based on Keep a Changelog.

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
