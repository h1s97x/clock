# ZenKit Clock 执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线
- [x] 建立单模块 Android app 骨架
- [x] 增加决策、执行与共享边界文档
- [ ] 等待 `zenkit-common` 仓库创建并发布首个版本
- [ ] 等待 `zenkit-infra` 仓库创建并接入流水线模板

## P1 — Core time

- [ ] `domain/time`：时间格式化、IANA 时区、日期边界
- [ ] `domain/timer`：deadline 反推倒计时
- [ ] `domain/stopwatch`：基于 `SystemClock.elapsedRealtime()`
- [ ] 纯 Kotlin 单元测试

## P2 — Design system & shell

- [ ] 接入 `zenkit-common:designsystem`
- [ ] 统一 TopBar / Card / SettingRow / Dialog
- [ ] 实现单 Activity + Compose Navigation

## P3 — Features

- [ ] Clock
- [ ] World Clock
- [ ] Timer
- [ ] Stopwatch

## P4 — Native capabilities

- [ ] AlarmManager
- [ ] Notification channel
- [ ] Boot / timezone changed receiver
- [ ] Desktop widget

## P5 — Release

- [ ] zh/en i18n
- [ ] F-Droid / Google Play metadata
- [ ] Versioning and changelog automation
