package com.fivesky.docking

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DockModelTest {
    private enum class P(override val value: String) : DockPanelId { A("a"), B("b"), C("c"), FIXED("fixed") }

    private val specs = listOf(
        DockPanelSpec(P.A, "A", DockSide.LEFT) {},
        DockPanelSpec(P.B, "B", DockSide.LEFT) {},
        DockPanelSpec(P.C, "C", DockSide.RIGHT, opened = false) {},
        DockPanelSpec(P.FIXED, "Fixed", DockSide.BOTTOM, policy = DockPanelPolicy(setOf(DockSide.BOTTOM), movable = false, closable = false)) {},
    )

    private fun DockWorkspaceLayout.resolved() = specs.resolveDock(this)

    @Test
    fun defaultsComeFromSpecs() {
        val panels = DockWorkspaceLayout().resolved()
        assertEquals(listOf("a", "b"), panels.stackOn(DockSide.LEFT).map { it.id })
        assertTrue(panels.single { it.id == "c" }.placement.hidden)
    }

    @Test
    fun dockingInsertsAtIndexAndRenumbers() {
        val layout = DockWorkspaceLayout()
        val moved = layout.docked(layout.resolved(), "c", DockSide.LEFT, index = 1)
        assertEquals(listOf("a", "c", "b"), moved.resolved().stackOn(DockSide.LEFT).map { it.id })
    }

    @Test
    fun policyIsEnforced() {
        val layout = DockWorkspaceLayout()
        assertEquals(layout, layout.docked(layout.resolved(), "fixed", DockSide.LEFT))
        assertEquals(layout, layout.visibilityToggled(layout.resolved(), "fixed"))
        assertEquals(layout, layout.floated(layout.resolved(), "fixed", 0f, 0f))
    }

    @Test
    fun hidingKeepsRailButton() {
        val layout = DockWorkspaceLayout()
        val hidden = layout.visibilityToggled(layout.resolved(), "a")
        assertTrue(hidden.panels.getValue("a").hidden)
        assertTrue("a" in hidden.railButtons)
    }

    @Test
    fun stackResizeKeepsTotalWeight() {
        val layout = DockWorkspaceLayout()
        val resized = layout.stackResized(layout.resolved(), DockSide.LEFT, 0, 10f)
        val a = resized.panels.getValue("a").weight
        val b = resized.panels.getValue("b").weight
        assertEquals(2f, a + b, 1e-4f)
        assertTrue(b >= 2f * 0.12f - 1e-4f)
    }

    @Test
    fun sharesAreClamped() {
        assertEquals(.6f, DockWorkspaceLayout().resized(DockSide.LEFT, 5f).shareOf(DockSide.LEFT))
        assertEquals(DockSide.LEFT.defaultShare, DockWorkspaceLayout().shareOf(DockSide.LEFT))
    }

    @Test
    fun cornerOwnershipDecidesWhoReachesTheCorner() {
        val container = Rect(0f, 0f, 1000f, 800f)
        val extents = mapOf(DockSide.LEFT to 200f, DockSide.TOP to 100f)
        val horizontal = dockZoneRects(container, extents, DockCornerOwnership())
        assertEquals(Rect(0f, 0f, 1000f, 100f), horizontal[DockSide.TOP])
        assertEquals(Rect(0f, 100f, 200f, 800f), horizontal[DockSide.LEFT])
        val vertical = dockZoneRects(container, extents, DockCornerOwnership(topLeft = CornerOwner.VERTICAL))
        assertEquals(Rect(200f, 0f, 1000f, 100f), vertical[DockSide.TOP])
        assertEquals(Rect(0f, 0f, 200f, 800f), vertical[DockSide.LEFT])
        assertEquals(Rect(200f, 100f, 1000f, 800f), vertical[DockSide.CENTER])
    }

    @Test
    fun jsonRoundTripAndSchemaGuard() {
        val layout = DockWorkspaceLayout().let { it.docked(it.resolved(), "c", DockSide.TOP) }.resized(DockSide.TOP, .3f)
        assertEquals(layout, dockWorkspaceLayoutFromJson(layout.toJson()))
        assertNull(dockWorkspaceLayoutFromJson("""{"schemaVersion": 999}"""))
        assertNull(dockWorkspaceLayoutFromJson("not json"))
    }

    @Test
    fun fileStoreDropsUntouchedLayout() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val store = FileDockLayoutStore(dir)
        val layout = DockWorkspaceLayout().collapseToggled(DockSide.LEFT)
        store.save("main", layout)
        assertEquals(layout, store.load("main"))
        store.save("main", DockWorkspaceLayout())
        assertNull(store.load("main"))
        dir.deleteRecursively()
    }
}
