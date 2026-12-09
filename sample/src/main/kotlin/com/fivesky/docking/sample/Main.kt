package com.fivesky.docking.sample

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.fivesky.docking.DockBarAction
import com.fivesky.docking.DockHost
import com.fivesky.docking.DockPanelId
import com.fivesky.docking.DockPanelPolicy
import com.fivesky.docking.DockPanelSpec
import com.fivesky.docking.DockSide
import com.fivesky.docking.DockWorkspaceLayout
import com.fivesky.docking.FileDockLayoutStore
import com.fivesky.docking.LocalDockPanelActions
import com.fivesky.docking.rememberDockHostState
import java.io.File

/** Persisted ids: never rename a value that has shipped. */
enum class Panel(override val value: String) : DockPanelId {
    FILES("files"), SETTINGS("settings"), LOG("log"), HELP("help"),
}

private val defaultLayout = DockWorkspaceLayout(
    sizes = mapOf(DockSide.LEFT to .2f, DockSide.RIGHT to .25f, DockSide.BOTTOM to .3f),
)

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Compose Docking System — sample") {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface {
                val store = remember { FileDockLayoutStore(File(System.getProperty("user.home"), ".compose-docking-sample")) }
                val dock = rememberDockHostState("main", defaultLayout, store)
                var refreshes by remember { mutableStateOf(0) }

                val panels = listOf(
                    DockPanelSpec(Panel.FILES, "Files", DockSide.LEFT, Icons.Default.FolderOpen) {
                        Text("Drag my header to another edge, or drop it outside the zones to float.")
                    },
                    DockPanelSpec(
                        Panel.SETTINGS, "Settings", DockSide.RIGHT, Icons.Default.Settings,
                        toolbar = { DockBarAction(Icons.Default.Refresh, "Refresh") { refreshes++ } },
                    ) { Text("Refreshed $refreshes times") },
                    DockPanelSpec(
                        Panel.LOG, "Log", DockSide.BOTTOM, Icons.Default.Terminal,
                        // The log may only live at the bottom or the top and can't be closed.
                        policy = DockPanelPolicy(allowedSides = setOf(DockSide.BOTTOM, DockSide.TOP), closable = false),
                    ) {
                        val actions = LocalDockPanelActions.current
                        Column {
                            Text("Panels can control the workspace from inside:")
                            Button({ actions?.toggle(Panel.HELP) }) { Text("Toggle help") }
                        }
                    },
                    DockPanelSpec(Panel.HELP, "Help", DockSide.RIGHT, Icons.Default.Info, sheet = true) {
                        Text("I live in the slide-out sheet. Open my menu (⋮) to dock me instead.")
                    },
                )

                DockHost("main", panels, Modifier.fillMaxSize(), dock) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Main work area", style = MaterialTheme.typography.headlineSmall)
                            Button({ dock.show(Panel.HELP) }) { Text("Open help") }
                        }
                    }
                }
            }
        }
    }
}
