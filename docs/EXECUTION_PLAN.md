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
