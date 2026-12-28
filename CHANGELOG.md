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
