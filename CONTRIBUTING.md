# Contributing

Before opening an issue or pull request, read the ZenKit decision record in `docs/DECISION.md`.

## Rules

- Keep the app repository thin; shared code belongs in `zenkit-common`.
- Use issue-first workflow for non-trivial changes.
- Update `CHANGELOG.md` under `Unreleased` for user-visible changes.
- Use Android Studio or CI with Android SDK for real builds; the current sandbox only performs a skeleton check.

## Build

```bash
./gradlew check
./gradlew assembleDebug
```
