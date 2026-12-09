# AGENTS.md — working on compose-docking-system

Instructions for AI agents (and humans) changing **this library**. For using it in an app see
`skills/compose-docking/SKILL.md`.

## Layout

- `docking/` — the library (`com.fivesky.docking`).
  - `DockModel.kt` — pure layout model: `DockSide`, `DockPanelSpec`, `DockPanelPolicy`, `DockPlacement`,
    `DockWorkspaceLayout`, and the layout operations (`docked`, `opened`, `visibilityToggled`,
    `sheetToggled`, `floated`, `stackResized`, `pinnedAll`) plus geometry (`dockZoneRects`, `dockDropAreas`).
    No UI here beyond types; all operations are immutable `DockWorkspaceLayout -> DockWorkspaceLayout`.
  - `DockHost.kt` — Compose UI: host, rails, zones, splitters, header, menus, floating windows, sheet.
  - `DockPersistence.kt` — `DockHostState`, `rememberDockHostState`, `DockLayoutStore`, JSON helpers.
  - `DockStrings.kt` — all user-visible text (English + Ukrainian).
- `docking/src/test` — model tests (`./gradlew :docking:test`).
- `sample/` — demo app (`./gradlew :sample:run`). `sample/screenshot.png` is the README image;
  re-render it with `./gradlew :sample:screenshot` after visible UI changes; `sample/docking.gif` with
  `./gradlew :sample:recording` (needs ffmpeg; the scripted coordinates in `Recording.kt` assume the default layout).

## Rules

- **Layout rules go into the model**, not the UI: every user action is a model function the UI calls
  via `state.update { it.xxx(resolved, id) }`. Policies (`DockPanelPolicy`) must be enforced in the model
  so menus, drags and API calls behave the same. Add a test in `DockModelTest` for any new rule.
- **Persisted format is public contract.** `DockWorkspaceLayout`/`DockPlacement` fields may be added only
  with defaults. Renaming/removing a field or changing its meaning requires bumping
  `DOCK_WORKSPACE_SCHEMA_VERSION` (old layouts then fall back to defaults) — say so in the changelog.
- Edge sizes are **shares** (0.06..0.6) of the host dimension, never dp.
- Gestures: intermediate frames use `state.update(save = false)`, the end of the gesture calls `state.commit()`.
- **No hardcoded text** in `DockHost.kt`: add a field to `DockStrings` with an English default and a
  Ukrainian value in `DockStrings.Ukrainian`.
- Colors only from `MaterialTheme.colorScheme`; no new dependencies.
- Keep public API small: new helpers are `internal` unless an app needs them. Public changes go to README.
- Comments and docs in English.

## Before finishing

```bash
./gradlew :docking:test :sample:compileKotlin
```
If you touched UI, run `./gradlew :sample:run` and try drag, float, sheet, pin-all and reset.
