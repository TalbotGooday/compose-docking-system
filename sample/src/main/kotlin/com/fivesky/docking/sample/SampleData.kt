package com.fivesky.docking.sample

/** Files of the demo "project". Contents are the real usage of the library. */
data class SourceFile(val path: String, val text: String) {
    val name get() = path.substringAfterLast('/')
}

val sampleFiles = listOf(
    SourceFile(
        "sample/src/main/kotlin/Workspace.kt",
        """
        package com.example.ide

        import com.fivesky.docking.*

        // Persisted ids: never rename a value that has shipped.
        enum class Panel(override val value: String) : DockPanelId {
            EXPLORER("explorer"), TERMINAL("terminal"), CHANGES("changes"),
        }

        private val defaultLayout = DockWorkspaceLayout(
            sizes = mapOf(DockSide.LEFT to 0.18f, DockSide.BOTTOM to 0.28f),
        )

        @Composable
        fun Workspace(store: DockLayoutStore) {
            val dock = rememberDockHostState("ide", defaultLayout, store)
            val panels = listOf(
                DockPanelSpec(Panel.EXPLORER, "Explorer", DockSide.LEFT, Icons.Outlined.Folder) {
                    FileTree()
                },
                DockPanelSpec(
                    Panel.TERMINAL, "Terminal", DockSide.BOTTOM, Icons.Outlined.Terminal,
                    policy = DockPanelPolicy(allowedSides = setOf(DockSide.BOTTOM, DockSide.TOP)),
                ) { Terminal() },
                DockPanelSpec(Panel.CHANGES, "Changes", DockSide.RIGHT, sheet = true) {
                    ChangeList()
                },
            )
            DockHost("ide", panels, Modifier.fillMaxSize(), dock) {
                Editor()
            }
        }
        """.trimIndent(),
    ),
    SourceFile(
        "sample/src/main/kotlin/LayoutStore.kt",
        """
        package com.example.ide

        import com.fivesky.docking.*
        import java.util.prefs.Preferences

        // Keeps every host layout in Java preferences instead of files.
        class PrefsLayoutStore(private val prefs: Preferences) : DockLayoutStore {
            override fun load(hostId: String): DockWorkspaceLayout? =
                prefs.get("dock-${'$'}hostId", null)?.let(::dockWorkspaceLayoutFromJson)

            override fun save(hostId: String, layout: DockWorkspaceLayout) {
                prefs.put("dock-${'$'}hostId", layout.toJson())
                prefs.flush()
            }
        }

        fun resetAll(state: DockHostState) {
            state.reset()
            state.show(Panel.EXPLORER)
            val retries = 3
        }
        """.trimIndent(),
    ),
    SourceFile(
        "sample/build.gradle.kts",
        """
        plugins {
            kotlin("jvm")
            id("org.jetbrains.kotlin.plugin.compose")
            id("org.jetbrains.compose")
        }

        dependencies {
            implementation("com.github.TalbotGooday:compose-docking-system:1.0.0")
            implementation(compose.desktop.currentOs)
        }

        compose.desktop {
            application {
                mainClass = "com.example.ide.MainKt"
            }
        }
        """.trimIndent(),
    ),
)

/** Explorer rows: depth, label, and the file it opens (folders open nothing). */
data class TreeRow(val depth: Int, val label: String, val file: SourceFile? = null)

val sampleTree = listOf(
    TreeRow(0, "compose-docking-system"),
    TreeRow(1, "docking"),
    TreeRow(2, "DockHost.kt"),
    TreeRow(2, "DockModel.kt"),
    TreeRow(2, "DockPersistence.kt"),
    TreeRow(1, "sample"),
    TreeRow(2, "src/main/kotlin"),
    TreeRow(3, "Workspace.kt", sampleFiles[0]),
    TreeRow(3, "LayoutStore.kt", sampleFiles[1]),
    TreeRow(2, "build.gradle.kts", sampleFiles[2]),
    TreeRow(1, "README.md"),
    TreeRow(1, "settings.gradle.kts"),
)

data class Change(val file: String, val folder: String, val added: Int, val removed: Int)

val sampleChanges = listOf(
    Change("Workspace.kt", "sample/src/main/kotlin", 38, 6),
    Change("LayoutStore.kt", "sample/src/main/kotlin", 21, 0),
    Change("DockHost.kt", "docking/src/main/kotlin", 14, 9),
    Change("build.gradle.kts", "sample", 3, 1),
)

enum class LogKind { TASK, INFO, SUCCESS }

data class LogLine(val time: String, val text: String, val kind: LogKind)

val sampleLog = listOf(
    LogLine("14:02:11", "> Task :docking:compileKotlin", LogKind.TASK),
    LogLine("14:02:13", "> Task :docking:test", LogKind.TASK),
    LogLine("14:02:14", "DockModelTest > dockingInsertsAtIndexAndRenumbers PASSED", LogKind.INFO),
    LogLine("14:02:14", "DockModelTest > cornerOwnershipDecidesWhoReachesTheCorner PASSED", LogKind.INFO),
    LogLine("14:02:14", "DockModelTest > jsonRoundTripAndSchemaGuard PASSED", LogKind.INFO),
    LogLine("14:02:15", "> Task :sample:compileKotlin", LogKind.TASK),
    LogLine("14:02:17", "> Task :sample:run", LogKind.TASK),
    LogLine("14:02:17", "BUILD SUCCESSFUL in 6s", LogKind.SUCCESS),
)

data class Problem(val message: String, val file: String, val line: Int)

val sampleProblems = listOf(
    Problem("Variable 'retries' is never used", "LayoutStore.kt", 20),
    Problem("Parameter 'store' could be private", "Workspace.kt", 15),
)
