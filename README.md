# ZenKit 时钟（ZenKit Clock）

面向国内使用习惯的 Android 原生时钟应用，全简体中文界面，无 GMS、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP 已可构建运行**（debug APK 可产出，JVM 单元测试全部通过）。仓库内 `.cnb.yml` 仍只做骨架检查（CI 沙箱无 Android SDK）。

## 功能

- **时钟**：大字号当前时间（时:分 + 秒）、中文日期与星期、本地时区与 UTC 偏移、下一条已开启闹钟的响铃提示（今天 / 明天 / 星期几）。
- **世界时钟**：默认展示纽约、伦敦、东京、悉尼，可添加 / 移除城市；内置 29 个常用城市（支持中文名、时区 ID、拼音搜索）；显示当地时间、相对本地时差（如「慢 13 小时」）、夏令时标记与日期差（昨天 / 今天 / 明天）。
- **闹钟**：添加 / 编辑 / 删除、开关、重复（一次性、每天、工作日、周末或任选星期）、备注标签；首页显示下一次响铃；通过 `AlarmManager` 精确调度（无精确闹钟权限时自动降级），响铃发系统通知（闹钟铃声 + 振动，点击通知直接跳到闹钟页）；一次性闹钟响后自动关闭；开机、修改时间 / 时区后自动重新调度。
- **秒表**：单调时钟计时（`elapsedRealtime`），支持开始 / 暂停 / 继续 / 计次 / 重置；计次列表最新在上，并标出最快 / 最慢圈。
- **倒计时**：可同时添加多个计时器；支持自定义时 / 分 / 秒与快捷预设（1、3、5、10、15、30、60 分钟）；开始 / 暂停 / 继续 / 重置 / 重新开始 / 删除；进度条与剩余时间；到点后应用内振动 + 提示音；基于墙上时钟截止时间（`endAtMillis`），切到后台或重启应用后仍按真实时间推进。

所有页面状态（世界时钟列表、秒表、倒计时、闹钟）都会持久化，退出重开应用后保持。

## 截图

暂未附带截图（本机无可用 Android 模拟器 / 真机）。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- 共享设计系统：`com.zenkit:common`（本仓库不修改，通过 `-PzenkitCommonPath` 引用本地源码）
- 持久化：`SharedPreferences` + 纯 Kotlin 编解码（`StateCodec`，带版本号的文本格式，损坏数据可降级恢复）
- 依赖原则：除 Compose / AndroidX / `zenkit-common` 外不引入额外三方库；未使用 GMS、Firebase、广告或统计 SDK

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/clock/
  clock/       当前时间首页（ClockScreen）
  worldclock/  世界时钟界面、ViewModel、内置城市目录 CityCatalog
  alarm/       闹钟界面、ViewModel、AlarmManager 调度、通知、广播接收器
  timer/       倒计时界面与 ViewModel
  stopwatch/   秒表界面与 ViewModel
  data/        KeyValueStore / SharedPreferencesStore / StateCodec / ClockRepository / TimeSource 实现
  domain/time/ 纯 Kotlin 业务逻辑：WorldClock、Countdown、Stopwatch、Alarms、TimeFormat、TimeSource
  ui/          通用组件（ZenCard、按钮、Canvas 导航图标、计时 Ticker、TimerAlert、格式化）
  navigation/  ClockTab 与 ClockApp（Scaffold + TopBar + 底部 NavigationBar）
  MainActivity.kt / ClockApplication.kt / AppContainer.kt
app/src/test/java/com/zenkit/clock/
  domain/time/ 时区、倒计时、秒表、闹钟、格式化单测
  data/        StateCodec、ClockRepository 单测（内存 KeyValueStore）
  worldclock/stopwatch/timer/alarm/  ViewModel 单测（FakeTimeSource、FakeAlarmScheduler）
```

设计要点：

- `domain/` 不依赖 Android，ViewModel 只依赖 `ClockRepository`、`TimeSource`、`AlarmScheduler` 抽象，全部可在 JVM 上单测。
- 秒表用单调时钟 `SystemClock.elapsedRealtime()`，倒计时用墙上时钟截止时间 `endAtMillis`，避免休眠 / 改时间导致漂移。
- 未引入 `navigation-compose` 与 Room：当前使用轻量 Tab 状态导航和 `SharedPreferences` 快照存储，减少离线依赖与版本冲突；后续可按需替换为 Room（见「未完成项」）。
- 共享主题 `ZenKitTheme` 目前只覆盖了部分 Material 3 颜色槽位，因此界面中对导航栏、开关、筛选标签等组件显式指定了颜色，避免落回默认紫色。

## 构建与测试

环境要求：JDK 17、Android SDK（compileSdk 36）。本机为离线环境，需搭配本地 `zenkit-common` 源码：

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --offline

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --offline
```

联网环境下可去掉 `--offline`。

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `POST_NOTIFICATIONS` | Android 13+ 闹钟通知（首次进入闹钟页时请求） |
| `VIBRATE` | 倒计时结束振动、闹钟振动 |
| `SCHEDULE_EXACT_ALARM` | 精确闹钟调度；未授权时自动降级为普通闹钟 |
| `RECEIVE_BOOT_COMPLETED` | 开机后恢复已开启的闹钟 |

## 已知限制与未完成项

- 闹钟目前为「通知响铃」形态：没有全屏响铃页、持续响铃 / 稍后提醒（Snooze）、渐强铃声或前台服务；删除通知即结束。
- 闹钟重复只按星期，不含法定节假日 / 调休逻辑。
- 未向用户展示精确闹钟授权引导页（仅自动降级）；不同国产 ROM 的后台限制可能影响提醒，需要用户自行允许自启动 / 通知权限。
- 未实现桌面小组件（P4 剩余项）、英文界面与多语言（P5）、F-Droid / 应用商店元数据。
- 未在真机 / 模拟器上进行交互与视觉验收（本机无设备），已通过编译、APK 打包与 70 个 JVM 单测验证。

## 相关文档

- 决策记录：`docs/DECISION.md`
- 执行计划：`docs/EXECUTION_PLAN.md`
- 共享库边界：`docs/ZENKIT_COMMON_BOUNDARY.md`
- 变更记录：`CHANGELOG.md`
- 历史技术路线讨论：https://cnb.cool/h1s97x/calculator/-/issues/18
