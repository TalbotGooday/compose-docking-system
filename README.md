# Compose Docking System

![Demo workspace: explorer and structure on the left, editor in the center, live layout JSON and changes on the right, terminal and problems below, Find in files floating over the editor](sample/screenshot.png)

IDE-style docking workspace for **Compose Desktop** (Kotlin/JVM). Describe your panels once; users
drag them between five zones, stack them, resize, float, slide them out, pin the whole workspace —
and the layout is saved for them.

- **5 zones**: `LEFT`, `RIGHT`, `TOP`, `BOTTOM`, `CENTER` (around your main content), up to 6 panels each.
- **Drag & drop** by the panel header or its rail button, with drop-zone preview and stack-position marker.
- **Resizable** edges (stored as shares of the window, not dp — layouts survive a screen change) and splitters between stacked panels.
- **Floating** windows inside the host (drop a panel outside the zones), resizable by the corner.
- **Slide-out sheet** on the right for rarely used panels.
- **Rails** with buttons for every panel, collapse/expand per edge, a catalog (`…`) with search.
- **Pinning**: per panel or the whole workspace — rails hide and appear on hover at the window edge.
- **Corner ownership**: choose whether top/bottom or left/right reaches each corner.
- **Per-panel policy**: allowed sides, movable, closable, floatable.
- **Persistence**: pluggable `DockLayoutStore`, a JSON file store included; or save JSON yourself.
- **i18n**: English and Ukrainian built in, every text overridable.

Dragging panels between zones, widening an edge and resetting the layout (the JSON on the right is the saved layout, live):

![Panels dragged between zones: Changes to the bottom, Terminal to the top, Explorer to the right, then the layout is reset](sample/docking.gif)

## Installation

Requirements: Kotlin 2.1+, Compose Multiplatform 1.7+ (desktop), JDK 17.

### Via JitPack

Add the JitPack repository in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Then the dependency in the module's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.TalbotGooday:compose-docking-system:1.0.0")
}
```

For another version use any release tag or commit hash (see [releases](https://github.com/TalbotGooday/compose-docking-system/releases)).
`google()` stays for the Compose/AndroidX artifacts your app already pulls in.

### Locally

```bash
./gradlew :docking:publishToMavenLocal
```

```kotlin
repositories { mavenLocal() }
dependencies { implementation("com.fivesky.docking:docking:1.0.0") }
```

The library brings `material3` and `kotlinx-serialization-json` along; your app supplies
`compose.desktop.currentOs` as usual.

## Quick start

```kotlin
import com.fivesky.docking.*

// 1. Panel ids. `value` is what gets persisted — never rename it after release.
enum class Panel(override val value: String) : DockPanelId {
    FILES("files"), SETTINGS("settings"), LOG("log"),
}

@Composable
fun Workspace() {
    // 2. State: layout + where to store it (omit `store` to keep it in memory only).
    val store = remember { FileDockLayoutStore(File(System.getProperty("user.home"), ".myapp")) }
    val dock = rememberDockHostState("main", store = store)

    // 3. Panels: id, title, default side, icon, content.
    val panels = listOf(
        DockPanelSpec(Panel.FILES, "Files", DockSide.LEFT, Icons.Default.FolderOpen) { FileTree() },
        DockPanelSpec(Panel.SETTINGS, "Settings", DockSide.RIGHT, Icons.Default.Settings) { SettingsForm() },
        DockPanelSpec(Panel.LOG, "Log", DockSide.BOTTOM, Icons.Default.Terminal) { LogView() },
    )

    // 4. Host. It needs a bounded size. `center` shows while no panel is docked in CENTER.
    DockHost("main", panels, Modifier.fillMaxSize(), dock) {
        Editor()
    }
}
```

Run the full demo (a small IDE: explorer, structure, editor, live layout JSON, changes, terminal,
problems, a floating Find window and a slide-out help sheet): `./gradlew :sample:run`.

## Concepts

| Type | What it is |
|---|---|
| `DockHost(hostId, panels, modifier, state, center)` | The composable workspace. |
| `DockPanelId` | Your enum of panel ids; `value` is the persisted key. |
| `DockPanelSpec` | One panel: `id`, `title`, default `side`, `icon`, `toolbar`, `menu`, `headerCenter`, `weight`, `opened`, `sheet`, `policy`, `contentPadding`, `content`. |
| `DockPanelPolicy` | `allowedSides`, `movable`, `closable`, `floatable`. A non-movable panel can't float. |
| `DockHostState` | Owns the layout: `show(id)`, `hide(id)`, `toggle(id)`, `isShown(id)`, `reset()`, `update { }`, `layout`. |
| `DockWorkspaceLayout` | Serializable layout: placements per panel, edge `sizes` (shares 0.06–0.6), `collapsed`, `cornerOwnership`, `railButtons`. |
| `DockLayoutStore` | `load(hostId)` / `save(hostId, layout)`. `FileDockLayoutStore(dir)` writes `dock-<hostId>.json`. |
| `DockStrings` / `LocalDockStrings` | UI texts; `DockStrings.English` (default), `DockStrings.Ukrainian`. |
| `LocalDockPanelActions` | Inside a panel: `hide()`, `open(id)`, `toggle(id)`, `isOpen(id)`, `inSheet`. |
| `LocalDockSide` | The zone the current panel is drawn in (`null` outside the host) — adapt the content to it. |
| `DockBarAction`, `DockMenuItem`, `DockTooltip` | Small controls styled to match panel headers and menus. |

### Default layout

The spec gives each panel its default side, order (list order), `weight` and `opened`. Edge sizes and
corners come from the `defaultLayout` you pass to `rememberDockHostState`; "Reset layout" returns to it.

```kotlin
private val defaultLayout = DockWorkspaceLayout(
    sizes = mapOf(DockSide.LEFT to .17f, DockSide.RIGHT to .24f, DockSide.BOTTOM to .32f),
    cornerOwnership = DockCornerOwnership(topLeft = CornerOwner.VERTICAL, bottomLeft = CornerOwner.VERTICAL),
)
val dock = rememberDockHostState("main", defaultLayout, store)
```

Keep `defaultLayout` a top-level `val`: it is a `remember` key.

### Header toolbar, menu, center

```kotlin
DockPanelSpec(
    Panel.LOG, "Log", DockSide.BOTTOM, Icons.Default.Terminal,
    toolbar = {
        DockBarAction(Icons.Default.ContentCopy, "Copy") { copyLog() }
        DockBarAction(Icons.Default.Delete, "Clear", enabled = log.isNotEmpty()) { log.clear() }
    },
    menu = { dismiss -> DockMenuItem("Export…", { dismiss(); export() }) },
    headerCenter = DockPanelHeaderSlot(leading = true) { FilterChips() },
) { LogView() }
```

### Opening panels from code

```kotlin
Button({ dock.show(Panel.SETTINGS) }) { Text("Settings") }
```

From inside a panel, without passing state around:

```kotlin
val actions = LocalDockPanelActions.current
Button({ actions?.open(Panel.LOG) }) { Text("Show log") }
```

`show` works after the host's first composition (it knows the panels from it).

### Slide-out panels

`sheet = true` puts a panel into the right slide-out sheet: a button in the right rail, full height on
demand, no workspace room. Users can move it into a zone from its menu and back.

### Persistence without files

```kotlin
class PrefsStore(private val prefs: Preferences) : DockLayoutStore {
    override fun load(hostId: String) = prefs.get("dock-$hostId", null)?.let(::dockWorkspaceLayoutFromJson)
    override fun save(hostId: String, layout: DockWorkspaceLayout) = prefs.put("dock-$hostId", layout.toJson())
}
```

Drags and resizes write once, at the end of the gesture. A layout with another `schemaVersion` or broken
JSON loads as `null`, so the default is used.

### Localisation

```kotlin
CompositionLocalProvider(LocalDockStrings provides DockStrings.Ukrainian) { DockHost(...) }
// or override a few:
LocalDockStrings provides DockStrings.English.copy(hide = "Close", reset = "Default layout")
```

### Theming

The host uses `MaterialTheme.colorScheme` (`surfaceContainer*`, `primary`, `outlineVariant`, …) and
typography — wrap it in your `MaterialTheme`.

## Limitations

- Desktop (JVM) only: uses AWT cursors and `TooltipArea`. Android/iOS/Web are not supported yet.
- Floating windows live inside the host, not as separate OS windows.
- No keyboard shortcuts or named layout profiles (the model has `profile` / `asAppliedProfile` as a base).

## For AI agents

- Using the library in an app: [`skills/compose-docking/SKILL.md`](skills/compose-docking/SKILL.md) —
  copy it to `.claude/skills/compose-docking/` (Claude Code) or point your agent's instructions at it.
- Working on the library itself: [`AGENTS.md`](AGENTS.md).

## Development

```bash
./gradlew :docking:test     # model tests
./gradlew :sample:run       # demo app
./gradlew :sample:screenshot  # re-render sample/screenshot.png headlessly
./gradlew :sample:recording   # re-record sample/docking.gif (needs ffmpeg)
```

## License

MIT — see [LICENSE](LICENSE).
