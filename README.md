# ZenKit 时钟（ZenKit Clock）

面向国内使用习惯的 Android 原生时钟应用，全简体中文界面，无 GMS、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**v2 已完成**（版本 0.2.0；debug APK 可产出，JVM 单元测试 127 个全部通过，已在 Android 16 模拟器上逐屏核验关键界面）。仓库内 `.cnb.yml` 仍只做骨架检查（CI 沙箱无 Android SDK）。

## 功能（v2，对标 ColorOS 17 系统时钟）

整体为 OPPO 风格的浅色卡片式界面：大圆角卡片、大号时间数字、蓝色主色；底部为悬浮胶囊导航，共 4 个页签：**闹钟 / 世界时钟 / 秒表 / 计时器**。MVP 的「首页时钟」已并入世界时钟顶部的大表盘，不再单独占一个页签。

- **世界时钟**：顶部大号模拟表盘（时针、分针、蓝色秒针，实时走时）；下方说明行如「中国标准时间 | 12月28日 周一」；城市卡片显示城市名、昨天 / 今天 / 明天、时差（比本地早 / 晚 N 小时）、24 小时制时间、夏令时标记；保留 29 个常用城市目录（中文名、时区 ID、拼音搜索）添加 / 移除；右下角悬浮 + 按钮。
- **闹钟**：
  - 列表页：大标题「闹钟」+「距离下次响铃还有 X 小时 Y 分钟」；卡片显示大号时间、重复规则（或「响一次」）、可选名称、右侧开关；右下角悬浮 + 按钮。
  - 新建 / 编辑页：可滚动的时间滚轮（时 / 分）与「距离下次响铃还有…」；重复选项：响一次 / 工作日 / 每天 / 自定义（自选周几）；「法定节假日」开关；闹钟名称；铃声（跟随默认 / 晨光 / 微风 / 铃音，共 3 个内置铃声 + 跟随默认）；振动（默认 / 强 / 关闭）；稍后提醒（开关、间隔 1–30 分钟、次数 1–10，默认 5 分钟 / 3 次）。
  - 节假日智能跳过：工作日闹钟开启「法定节假日」后，法定节假日不响、调休补班的周末正常响；离线内置 2024–2027 年中国法定节假日与调休补班数据。
  - 响铃：全屏响铃页（时间、名称、稍后提醒 / 关闭按钮，显示剩余稍后次数与响铃时长进度）；铃声渐响、按设置时长自动停止；稍后提醒重新调度；一次性闹钟响后自动关闭。
  - 设置页：响铃时长（1 / 3 / 5 / 10 分钟）、响铃关闭方式（按钮关闭 / 按音量键关闭）、默认铃声、即将响铃通知（响铃前 15 分钟通知栏提醒，可关闭）、铃声渐响；其他：关于、隐私、版本号。
- **秒表**：大圆形表盘（0–60 刻度、每 5 秒数字、蓝色指针、内圈小分钟盘），中心大号数字 `00:00.00`（运行时变蓝）；底部左「计次」、中「开始 / 暂停」、右「重置」；计次列表显示单圈 / 总时间并标出最快 / 最慢。
- **计时器**：时 / 分 / 秒三列滚轮；「常用计时器」预设列表（内置：刷牙 2 分钟、蒸蛋 10 分钟、面膜 15 分钟、午睡 30 分钟；支持添加 / 编辑 / 删除自定义预设，名称 + 时长）；右下角悬浮开始按钮。支持多个倒计时并行：运行中的卡片显示剩余时间、进度条、暂停 / 继续 / 删除，到点响铃 + 通知栏提醒；也支持从预设一键开始并记下预设名称。

所有页面状态（闹钟、设置、世界时钟列表、秒表、计时器、预设）都会持久化，退出重开应用后保持。

## 截图

模拟器核验时截取的关键界面（本仓库不提交截图文件）：

- 闹钟列表（空状态 / 有闹钟 / 距离下次响铃）
- 新建闹钟（顶部滚轮、重复选项、法定节假日开关、底部保存）
- 闹钟设置
- 世界时钟（大表盘 + 说明行 + 城市卡片）
- 秒表（待机 / 运行中 + 计次）
- 计时器（滚轮 + 预设 / 多计时器并行）

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 36
- 共享设计系统：`com.zenkit:common`（本仓库不修改，通过 `-PzenkitCommonPath` 引用本地源码）
- 持久化：`SharedPreferences` + 纯 Kotlin 编解码（`StateCodec`，带版本号的文本格式，旧版 v1 数据可读取并自动升级，损坏数据可降级恢复）
- 依赖原则：除 Compose / AndroidX / `zenkit-common` 外不引入额外三方库；未使用 GMS、Firebase、广告或统计 SDK

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/clock/
  worldclock/  世界时钟界面（大表盘 + 城市卡片）、ViewModel、内置城市目录 CityCatalog
  alarm/       闹钟列表 / 编辑 / 设置界面、全屏响铃页 RingActivity、ViewModel、
               AlarmManager 调度、响铃与即将响铃通知、广播接收器
  timer/       计时器界面（滚轮 + 预设 + 并行计时卡片）、ViewModel、TimerScheduler / 通知 / 接收器
  stopwatch/   秒表界面与 ViewModel
  data/        KeyValueStore / SharedPreferencesStore / StateCodec / ClockRepository / TimeSource 实现
  domain/time/ 纯 Kotlin 业务逻辑：WorldClock、Countdown、Stopwatch、Alarms、Holidays（2024–2027 节假日）、
               RingAlert（响铃 / 稍后 / 渐响）、AppSettings、TimerPresets、TimeFormat、TimeSource
  ui/          通用组件（ZenCard、按钮、Canvas 导航图标、WheelPicker 滚轮、Ticker、主题、格式化）
  navigation/  ClockTab（4 个页签）与 ClockApp（Scaffold + 悬浮胶囊导航）
  MainActivity.kt / ClockApplication.kt / AppContainer.kt
app/src/main/res/raw/  内置铃声（由代码合成生成的提示音，离线、无版权素材）
app/src/test/java/com/zenkit/clock/
  domain/time/ 时区、倒计时、秒表、闹钟、节假日、响铃 / 稍后提醒、格式化单测
  data/        StateCodec（v1 / v2）、ClockRepository 单测（内存 KeyValueStore）
  worldclock/stopwatch/timer/alarm/  ViewModel 单测（FakeTimeSource、FakeAlarmScheduler）
```

设计要点：

- `domain/` 不依赖 Android，ViewModel 只依赖 `ClockRepository`、`TimeSource`、`AlarmScheduler` / `TimerScheduler` 抽象，全部可在 JVM 上单测。
- 秒表用单调时钟 `SystemClock.elapsedRealtime()`，计时器用墙上时钟截止时间 `endAtMillis`，避免休眠 / 改时间导致漂移。
- 闹钟调度：`AlarmScheduler` 负责普通响铃、即将响铃提醒、稍后提醒三条调度线；节假日判断由纯 Kotlin 的 `ChinaHolidays` 提供（2024–2027 法定节假日 + 调休补班日），与 `Alarms.nextTriggerMillis` 结合后，「下一次响铃」可直接跳过整段假期。
- 状态编码 `StateCodec` 带版本号：计时器 `v2`（新增名称）、闹钟 `v2`（新增节假日、铃声、振动、稍后提醒字段）、预设 `v1`、设置 `v1`；旧版 MVP 的 v1 数据仍可读取。
- 未引入 `navigation-compose` 与 Room：当前使用轻量 Tab 状态导航和 `SharedPreferences` 快照存储，减少离线依赖与版本冲突。
- 共享主题 `ZenKitTheme` 只覆盖了部分 Material 3 颜色槽位，因此 v2 在 `ui/theme/` 内提供 `ClockTheme`（OPPO 风格的浅色配色 + 蓝色主色），并显式给导航、开关等组件指定颜色。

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
| `POST_NOTIFICATIONS` | Android 13+ 响铃、即将响铃、计时器到点通知 |
| `VIBRATE` | 闹钟振动、计时器到点振动 |
| `SCHEDULE_EXACT_ALARM` | 精确闹钟 / 计时器调度；未授权时自动降级为普通闹钟 |
| `RECEIVE_BOOT_COMPLETED` | 开机后恢复已开启的闹钟与计时器 |
| `USE_FULL_SCREEN_INTENT` | 闹钟到点时弹出全屏响铃页 |
| `WAKE_LOCK` | 响铃页亮屏、提醒音播放期间保持唤醒 |

## 已知限制与未完成项

- 节假日数据离线内置 2024–2027 年；2028 年及以后需要随版本更新数据（或等待后续接入可更新的数据源）。
- 响铃关闭方式仅提供「按钮关闭」「按音量键关闭」，未做翻转 / 摇动关闭；响铃页未做锁屏上方的特殊适配与无障碍服务。
- 内置 3 种铃声为代码合成的 WAV 提示音（离线、无版权素材），未读取系统铃声库、不支持导入自定义音频文件。
- 世界时钟与秒表沿用系统默认时区；未做时区切换、城市拖拽排序。
- 未实现桌面小组件、英文界面与多语言、F-Droid / 应用商店元数据；按要求未做晨间播报、天气闹钟、小布相关功能。
- 模拟器核验在共享模拟器上完成（多任务并行占用，个别截图受前台切换影响重拍）；未在真机上验证不同国产 ROM 的后台限制。
- 「关于 / 隐私」为应用内静态说明页，未接入任何统计或联网上报。

## 相关文档

- 决策记录：`docs/DECISION.md`
- 执行计划：`docs/EXECUTION_PLAN.md`
- 共享库边界：`docs/ZENKIT_COMMON_BOUNDARY.md`
- 变更记录：`CHANGELOG.md`
- 历史技术路线讨论：https://cnb.cool/h1s97x/calculator/-/issues/18
