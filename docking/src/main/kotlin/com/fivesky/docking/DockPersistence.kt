package com.fivesky.docking

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import kotlinx.serialization.json.Json
import java.io.File

private val dockJson = Json { ignoreUnknownKeys = true }

/** Layout as JSON — store it wherever you like (preferences, a database, a server). */
fun DockWorkspaceLayout.toJson(): String = dockJson.encodeToString(DockWorkspaceLayout.serializer(), this)

/** Parses [toJson] output; `null` for broken input or a layout from another schema version. */
fun dockWorkspaceLayoutFromJson(json: String): DockWorkspaceLayout? = runCatching {
    dockJson.decodeFromString(DockWorkspaceLayout.serializer(), json)
}.getOrNull()?.takeIf { it.schemaVersion == DOCK_WORKSPACE_SCHEMA_VERSION }

/** Where the layouts of dock hosts are kept, keyed by host id. */
interface DockLayoutStore {
    fun load(hostId: String): DockWorkspaceLayout?
    fun save(hostId: String, layout: DockWorkspaceLayout)
}

/** One `dock-<hostId>.json` per host in [dir]. An untouched (default) layout leaves no file behind. */
class FileDockLayoutStore(private val dir: File) : DockLayoutStore {
    private fun file(hostId: String) = File(dir, "dock-$hostId.json")

    override fun load(hostId: String) =
        runCatching { file(hostId).takeIf { it.exists() }?.readText() }.getOrNull()?.let(::dockWorkspaceLayoutFromJson)

    override fun save(hostId: String, layout: DockWorkspaceLayout) {
        runCatching {
            val file = file(hostId)
            if (layout == DockWorkspaceLayout()) file.delete()
            else file.apply { parentFile.mkdirs() }.writeText(layout.toJson())
        }
    }
}

/**
 * Owns the layout of one host. Intermediate drag/resize frames change memory only; [commit] writes the
 * final state of a gesture to the [store].
 */
@Stable
class DockHostState(
    val hostId: String,
    initial: DockWorkspaceLayout,
    private val defaultLayout: DockWorkspaceLayout = DockWorkspaceLayout(),
    private val store: DockLayoutStore? = null,
) {
    var layout by mutableStateOf(initial)
        private set

    /** Size of the workspace frame in dp. Not persisted: the store keeps shares, not dp. */
    internal var frame by mutableStateOf(Size.Zero)

    /** Panel currently slid out in the sheet. Not persisted: the sheet starts closed. */
    internal var sheetPanel by mutableStateOf<String?>(null)

    /** Panels of the last composition of [DockHost], so the app can show/hide panels by id. */
    internal var panels: List<DockedPanel> = emptyList()

    fun update(save: Boolean = true, block: (DockWorkspaceLayout) -> DockWorkspaceLayout) {
        layout = block(layout)
        if (save) commit()
    }

    fun commit() {
        store?.save(hostId, layout)
    }

    /** Back to the default layout the state was created with. */
    fun reset() = update { defaultLayout }

    /** Show a panel: dock it back into its zone, or slide out the sheet if it lives there. */
    fun show(id: DockPanelId) = show(panels, id.value)

    /** Hide a panel to its rail button (or slide the sheet in). */
    fun hide(id: DockPanelId) {
        if (isShown(id)) toggle(id)
    }

    fun toggle(id: DockPanelId) {
        val key = id.value
        val target = panels.firstOrNull { it.id == key } ?: return
        if (target.placement.sheet) sheetPanel = key.takeUnless { sheetPanel == it }
        else update { if (!target.placement.hidden) it.visibilityToggled(panels, key) else it.opened(panels, key) }
    }

    fun isShown(id: DockPanelId) = isShown(panels, id.value)

    /** Dimension of the frame an edge is measured against: sides by width, top/bottom by height. */
    internal fun extentOf(side: DockSide) =
        (if (side.isVerticalStrip) frame.width else frame.height).takeIf { it > 0f }
}

/**
 * State of the host [hostId]: the stored layout if there is one, otherwise [defaultLayout].
 * Without a [store] the layout lives only in memory.
 */
@Composable
fun rememberDockHostState(
    hostId: String,
    defaultLayout: DockWorkspaceLayout = DockWorkspaceLayout(),
    store: DockLayoutStore? = null,
) = remember(hostId, defaultLayout, store) {
    val stored = store?.load(hostId)
    DockHostState(hostId, stored.takeUnless { it == null || it == DockWorkspaceLayout() } ?: defaultLayout, defaultLayout, store)
}
