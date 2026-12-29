# ZenKit Clock 执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线
- [x] 建立单模块 Android app 骨架
- [x] 增加决策、执行与共享边界文档
- [x] 等待 `zenkit-common` 仓库创建并发布首个版本
- [x] 等待 `zenkit-infra` 仓库创建并接入流水线模板

## P1 — Core time

- [x] `domain/time`：IANA 时区、相对时差、DST 边界
- [x] `domain/timer`：deadline 反推倒计时、暂停/恢复
- [x] `domain/stopwatch`：单调时间、暂停/恢复、分段
- [x] 纯 Kotlin 单元测试

## P2 — Design system & shell

- [x] 接入 `zenkit-common:designsystem`（`ZenKitTheme`、`ZenKitShapes`、`ZenKitTopBar`）
- [ ] 统一 TopBar / Card / SettingRow / Dialog（TopBar 与 Card 已统一为 `ZenKitTopBar` / `ZenCard`；SettingRow 暂未涉及）
- [x] 实现单 Activity + Compose 壳（使用轻量 `ClockTab` + `NavigationBar`，未引入 `navigation-compose`）

## P3 — Features

- [x] Clock
- [x] World Clock
- [x] Timer（多计时器、预设、进度、到点振动 + 提示音）
- [x] Stopwatch（计次、最快 / 最慢标记）

## P4 — Native capabilities

- [x] AlarmManager
- [x] Notification channel
- [x] Boot / timezone changed receiver
- [ ] Desktop widget

## P5 — Release

- [ ] zh/en i18n
- [ ] F-Droid / Google Play metadata
- [ ] Versioning and changelog automation
- [ ] 真机 / 模拟器交互与视觉验收

## v2 — 0.2.0（对标 ColorOS 17 系统时钟）

- [x] 底部悬浮胶囊导航：闹钟 / 世界时钟 / 秒表 / 计时器（原首页时钟并入世界时钟大表盘）
- [x] 世界时钟：大表盘 + 说明行 + 城市卡片（昨天 / 今天 / 明天、时差、24 小时制、夏令时）
- [x] 闹钟列表（距离下次响铃、卡片开关、悬浮 +）
- [x] 闹钟编辑：时间滚轮、重复（响一次 / 工作日 / 每天 / 自定义）、法定节假日、名称、铃声、振动、稍后提醒
- [x] 法定节假日与调休补班（离线内置 2024–2027）
- [x] 全屏响铃页：稍后提醒 / 关闭、音量键关闭、响铃时长、铃声渐响
- [x] 闹钟设置页：响铃时长、关闭方式、默认铃声、即将响铃通知、铃声渐响、关于 / 隐私 / 版本号
- [x] 秒表：圆形大表盘（0–60 刻度、蓝色指针、内圈分钟盘）、计次列表
- [x] 计时器：时 / 分 / 秒滚轮、常用预设（增删改）、多计时器并行、到点通知
- [x] 单元测试 127 个全部通过；模拟器逐屏核验关键界面
- [ ] 桌面小组件（未在 v2 要求内）
- [ ] 2028 年及以后的节假日数据更新机制
- [ ] 真机验证（本次仅模拟器）

## v2.1 — 视觉与动效精修（0.2.0 未发版）

- [x] 设计令牌 `ClockPalette` 深浅色板与字阶 / 圆角，`values-night` 夜间启动窗口
- [x] 动效与触感基础 `ClockMotion.kt`（时长 / 弹簧、按压缩放、触感、`clickableWithFeedback`）
- [x] `Ticker.kt`：帧同步时钟状态、可暂停单调时钟、整秒对齐墙上时钟
- [x] 底部胶囊导航动效、页签切换横向滑入 + 淡入、页签状态保留、详情页隐藏导航
- [x] 四个页面 + 全屏响铃页视觉重绘与动效；空状态插图 `EmptyState`
- [x] 无障碍语义补齐（图标按钮 / 开关 / 选择控件 / 滚轮 / 秒表控件 / 大表盘说明行）
- [x] 走时刷新与重组范围优化（秒表帧同步、计时器按需走时、世界时钟整秒刷新）
- [x] 计时器预设删除二次确认、空态文案修正、秒表指针位置修正
- [x] 单元测试 127 个全部通过；`assembleDebug` 构建成功
- [ ] 模拟器逐项补验：仅完成浅色闹钟空态、新建闹钟编辑页与选项对话框，其余待补验（见 `TODO.md`）
- [ ] 真机验证（仅模拟器）
