# ZenKit Clock 技术决策

状态：2026-11-23 定稿  
关联：[技术路线完整对话记录](https://cnb.cool/h1s97x/calculator/-/issues/18)

## 决策

ZenKit Clock 采用 Android-only 原生路线：

```text
Kotlin + Jetpack Compose + AndroidX + Gradle
```

不采用 React / TypeScript / Tauri 作为运行时主线。

## 原因

Calculator、Clock、Weather 都接近 Android 系统原生工具，会涉及：

- 世界时钟与 IANA 时区
- 精确闹钟与通知
- 桌面小组件
- 系统主题与深色模式
- 权限与本地存储
- 原生返回手势与无障碍

这些能力在 Android 原生中是一等公民；在 Web/Tauri 中需要桥接，且难以获得完整系统效果。

## 仓库形态

采用 Fossify 式多仓：

- `h1s97x/clock`：本仓库，单模块 Android App
- `h1s97x/calculator`：Android Calculator App（后续）
- `h1s97x/weather`：Android Weather App（后续）
- `h1s97x/zenkit-common`：共享 Android 库
- `h1s97x/zenkit-infra`：CI / release / 版本 / 模板

ZenKit 作为品牌和命名空间：

```text
App name: ZenKit Clock
Package:  com.zenkit.clock
Theme:    ZenKit DS v1 — Warm Gray / Orange
```
