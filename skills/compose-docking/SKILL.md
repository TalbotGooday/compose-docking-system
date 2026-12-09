---
name: compose-docking
description: Add or change an IDE-style docking workspace (dockable, floating, slide-out, pinnable panels with a saved layout) in a Compose Desktop app using the com.fivesky.docking library. Use when the user wants dockable panels, a multi-panel workspace, movable/resizable side panels, or asks to integrate compose-docking-system.
---

# Compose Docking System — usage guide for agents

Library: `com.fivesky.docking:docking` (Compose Desktop, JVM only). Package: `com.fivesky.docking`.
Full reference: the repository README.

## Integration steps

1. **Dependency.** Add the library (JitPack: repository `maven { url = uri("https://jitpack.io") }` in `settings.gradle.kts`, dependency
   `com.github.TalbotGooday:compose-docking-system:<tag>`; or
   `mavenLocal()` + `com.fivesky.docking:docking:<version>`). The app must already use
   `compose.desktop.currentOs` and Material 3. Requires Kotlin 2.1+, Compose 1.7+, JDK 17.

2. **Panel ids** — one enum per workspace:
   ```kotlin
   enum class Panel(override val value: String) : DockPanelId { PROJECTS("projects"), LOG("log") }
   ```
   `value` is the persisted key. Use short kebab-case. **Never rename a shipped value** — it silently
   resets that panel's saved placement. Adding new values is always safe.

3. **State**:
   ```kotlin
   val dock = rememberDockHostState("main", defaultLayout, FileDockLayoutStore(appDataDir))
   ```
   - `hostId` must be unique per host and stable (it names the file `dock-<hostId>.json`).
   - `defaultLayout` must be a top-level `val` (it's a `remember` key; a new instance each recomposition recreates the state).
   - Omit the store for an in-memory layout. Custom storage: implement `DockLayoutStore` with
     `layout.toJson()` / `dockWorkspaceLayoutFromJson(json)`.

4. **Panels** — `DockPanelSpec(id, title, side, icon, ...) { content }`. List order = default stack order.
   Useful params: `toolbar` (use `DockBarAction`), `menu` (use `DockMenuItem`, call `dismiss()`),
   `headerCenter = DockPanelHeaderSlot { }`, `weight` (share inside the stack), `opened = false`
   (starts hidden in the rail), `sheet = true` (right slide-out), `policy = DockPanelPolicy(allowedSides, movable, closable, floatable)`.

5. **Host**:
   ```kotlin
   DockHost("main", panels, Modifier.fillMaxSize(), dock) { MainContent() }
   ```
   The modifier must give a bounded size (not inside a vertical scroll). The `center` lambda is shown
   only while no panel is docked in `DockSide.CENTER`. Pass the same `hostId` as the state.

6. **Open/close from code**: `dock.show(Panel.X)`, `dock.hide(Panel.X)`, `dock.toggle(Panel.X)`,
   `dock.isShown(Panel.X)`, `dock.reset()`. Inside panel content: `LocalDockPanelActions.current?.open(Panel.X)`
   / `hide()` / `toggle(...)`. Adapt content to its zone with `LocalDockSide.current`.

7. **Texts**: `CompositionLocalProvider(LocalDockStrings provides DockStrings.Ukrainian)`, or
   `DockStrings.English.copy(...)` for single overrides. Don't hardcode English in a localised app.

## Default layout recipe

```kotlin
private val defaultLayout = DockWorkspaceLayout(
    sizes = mapOf(DockSide.LEFT to .2f, DockSide.RIGHT to .25f, DockSide.BOTTOM to .3f), // shares 0.06..0.6
    cornerOwnership = DockCornerOwnership(topLeft = CornerOwner.VERTICAL), // left edge spans the top-left corner
)
```
Sides, order, visibility and sheet mode come from the specs, not from `defaultLayout`.

## Rules and pitfalls

- Up to **6 visible panels per side**; extra drops are refused.
- `DockPanelPolicy(movable = false, floatable = true)` throws — fixed panels can't float.
  `allowedSides` must not be empty.
- Panel `content` must not assume it is always composed: a hidden panel leaves composition. Keep
  important state hoisted above `DockHost` (or check `dock.layout.isPanelOpen(id, openedByDefault)`).
- `show()` needs the host to have been composed once.
- Build specs inside the composable each time (they capture state); that is expected and cheap.
- Don't wrap `DockHost` in its own `MaterialTheme` per panel — it uses the ambient color scheme.
- Not available: Android/iOS/Web, OS-level separate windows, keyboard shortcuts.

## Verify

Build the app and open the workspace: drag a panel header to another edge (blue zone highlights),
drop outside zones to float, right-click a header for the menu, restart and check the layout persisted.
