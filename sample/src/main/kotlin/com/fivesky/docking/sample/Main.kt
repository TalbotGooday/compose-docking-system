package com.fivesky.docking.sample

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.fivesky.docking.CornerOwner
import com.fivesky.docking.DockBarAction
import com.fivesky.docking.DockCornerOwnership
import com.fivesky.docking.DockHost
import com.fivesky.docking.DockHostState
import com.fivesky.docking.DockPanelId
import com.fivesky.docking.DockPanelPolicy
import com.fivesky.docking.DockPanelSpec
import com.fivesky.docking.DockPlacement
import com.fivesky.docking.DockSide
import com.fivesky.docking.DockWorkspaceLayout
import com.fivesky.docking.FileDockLayoutStore
import com.fivesky.docking.rememberDockHostState
import com.fivesky.docking.toJson
import java.io.File

/** Persisted ids: never rename a value that has shipped. */
enum class Panel(override val value: String) : DockPanelId {
    EXPLORER("explorer"), STRUCTURE("structure"), LAYOUT("layout"), CHANGES("changes"),
    TERMINAL("terminal"), PROBLEMS("problems"), FIND("find"), HELP("help"),
}

/** First run: explorer and the right column span the full height, the terminal sits under the editor. */
val defaultLayout = DockWorkspaceLayout(
    sizes = mapOf(DockSide.LEFT to .17f, DockSide.RIGHT to .23f, DockSide.BOTTOM to .27f),
    cornerOwnership = DockCornerOwnership(
        topLeft = CornerOwner.VERTICAL, bottomLeft = CornerOwner.VERTICAL,
        topRight = CornerOwner.VERTICAL, bottomRight = CornerOwner.VERTICAL,
    ),
    // Find starts closed but keeps its button in the left rail.
    railButtons = setOf(Panel.FIND.value),
)

/** Default layout with Find floating over the editor: the README screenshot. */
val showcaseLayout = defaultLayout.with(
    Panel.FIND.value,
    DockPlacement(DockSide.RIGHT, floating = true, x = 640f, y = 290f, width = 400f, height = 210f),
)

@Composable
fun Workspace(ide: IdeState, dock: DockHostState) {
    val clipboard = LocalClipboardManager.current
    val panels = listOf(
        DockPanelSpec(Panel.EXPLORER, "Explorer", DockSide.LEFT, Icons.Outlined.FolderOpen, weight = 1.4f) { ExplorerPanel(ide) },
        DockPanelSpec(Panel.STRUCTURE, "Structure", DockSide.LEFT, Icons.Outlined.AccountTree) { StructurePanel(ide) },
        DockPanelSpec(
            Panel.LAYOUT, "Layout JSON", DockSide.RIGHT, Icons.Outlined.DataObject, weight = 1.5f,
            toolbar = {
                DockBarAction(Icons.Outlined.ContentCopy, "Copy JSON") { clipboard.setText(AnnotatedString(dock.layout.toJson())) }
                DockBarAction(Icons.Outlined.RestartAlt, "Reset layout") { dock.reset() }
            },
        ) { LayoutPanel(dock.layout) },
        DockPanelSpec(Panel.CHANGES, "Changes", DockSide.RIGHT, Icons.Outlined.Difference) { ChangesPanel(ide) },
        DockPanelSpec(
            Panel.TERMINAL, "Terminal", DockSide.BOTTOM, Icons.Outlined.Terminal, weight = 1.6f,
            // The terminal stays a strip: bottom or top only, and it can't be closed.
            policy = DockPanelPolicy(allowedSides = setOf(DockSide.BOTTOM, DockSide.TOP), closable = false),
            toolbar = {
                DockBarAction(Icons.Outlined.PlayArrow, "Run build") { ide.log.clear(); ide.log.addAll(sampleLog) }
                DockBarAction(Icons.Outlined.DeleteSweep, "Clear output", enabled = ide.log.isNotEmpty()) { ide.log.clear() }
            },
        ) { TerminalPanel(ide) },
        DockPanelSpec(Panel.PROBLEMS, "Problems", DockSide.BOTTOM, Icons.Outlined.ReportProblem) { ProblemsPanel(ide) },
        DockPanelSpec(Panel.FIND, "Find in files", DockSide.RIGHT, Icons.Outlined.Search, opened = false) { FindPanel(ide) },
        DockPanelSpec(Panel.HELP, "How it works", DockSide.RIGHT, Icons.AutoMirrored.Outlined.HelpOutline, sheet = true) { HelpPanel() },
    )
    DockHost("ide", panels, Modifier.fillMaxSize(), dock) { Editor(ide) }
}

@Composable
fun DemoApp(ide: IdeState, dock: DockHostState) = SampleTheme(ide.dark) {
    Surface(Modifier.fillMaxSize()) { Workspace(ide, dock) }
}

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Compose Docking System",
        state = rememberWindowState(width = 1440.dp, height = 900.dp),
    ) {
        val ide = remember { IdeState() }
        val store = remember { FileDockLayoutStore(File(System.getProperty("user.home"), ".compose-docking-sample")) }
        DemoApp(ide, rememberDockHostState("ide", defaultLayout, store))
    }
}
