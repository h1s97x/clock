# ZenKit Clock

Android-native clock, world clock, alarm, timer and stopwatch app for the ZenKit suite.

> Status: repository scaffold. Android SDK is not available in the current sandbox, so CI currently runs a skeleton check only.

## Products

- Clock
- World Clock
- Alarm
- Timer
- Stopwatch

## Stack

- Kotlin
- Jetpack Compose
- AndroidX
- Gradle Kotlin DSL
- ZenKit DS v1 — Warm Gray / Orange

## Architecture

This repository follows the Fossify-style app layout: one thin Android app module, package-level layering, shared runtime code published from `zenkit-common`.

```text
app/src/main/kotlin/com/zenkit/clock/
  clock/        digital clock
  worldclock/   IANA time zones
  alarm/        AlarmManager + notification
  timer/        deadline-based countdown
  stopwatch/    elapsedRealtime-based stopwatch
  data/         local storage
  domain/       pure Kotlin logic
  ui/           shared screen components
  navigation/   app navigation
```

## Related

- Decision record: `docs/DECISION.md`
- Execution plan: `docs/EXECUTION_PLAN.md`
- Common module boundary: `docs/ZENKIT_COMMON_BOUNDARY.md`
- Previous technical-route conversation: https://cnb.cool/h1s97x/calculator/-/issues/18
