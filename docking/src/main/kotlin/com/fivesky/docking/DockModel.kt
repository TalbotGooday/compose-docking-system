package com.fivesky.docking

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable

/** One of the five zones of a dock host. */
@Serializable
enum class DockSide {
    LEFT, RIGHT, TOP, BOTTOM, CENTER;

    val isVerticalStrip get() = this == LEFT || this == RIGHT

    /** Share of the host an edge takes until the user drags its border. */
    val defaultShare get() = if (isVerticalStrip) .21f else if (this == CENTER) .36f else .23f
}

/** Which edge reaches an outer corner: the horizontal one (top/bottom) or the vertical one (left/right). */
@Serializable
enum class CornerOwner { HORIZONTAL, VERTICAL }

internal enum class DockCorner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

@Serializable
data class DockCornerOwnership(
    val topLeft: CornerOwner = CornerOwner.HORIZONTAL,
    val topRight: CornerOwner = CornerOwner.HORIZONTAL,
    val bottomLeft: CornerOwner = CornerOwner.HORIZONTAL,
    val bottomRight: CornerOwner = CornerOwner.HORIZONTAL,
) {
    internal fun owner(corner: DockCorner) = when (corner) {
        DockCorner.TOP_LEFT -> topLeft
        DockCorner.TOP_RIGHT -> topRight
        DockCorner.BOTTOM_LEFT -> bottomLeft
        DockCorner.BOTTOM_RIGHT -> bottomRight
    }

    internal fun toggled(corner: DockCorner) = when (corner) {
        DockCorner.TOP_LEFT -> copy(topLeft = topLeft.toggled())
        DockCorner.TOP_RIGHT -> copy(topRight = topRight.toggled())
        DockCorner.BOTTOM_LEFT -> copy(bottomLeft = bottomLeft.toggled())
        DockCorner.BOTTOM_RIGHT -> copy(bottomRight = bottomRight.toggled())
    }
}

private fun CornerOwner.toggled() = when (this) {
    CornerOwner.HORIZONTAL -> CornerOwner.VERTICAL
    CornerOwner.VERTICAL -> CornerOwner.HORIZONTAL
}

/**
 * Compile-time panel id. Implement it with your own enum; the persisted layout stores only the stable
 * [value] — no class lookup, reflection or string registry. Never rename a [value] that has shipped:
 * users' saved layouts are keyed by it.
 */
interface DockPanelId {
    val value: String
}

/** Constraints of a panel, enforced by both the layout model and the UI. */
@Stable
data class DockPanelPolicy(
    val allowedSides: Set<DockSide> = DockSide.entries.toSet(),
    val movable: Boolean = true,
    val closable: Boolean = true,
    val floatable: Boolean = movable,
) {
    /** A slide-out panel is "removed from its zone", so it needs the same rights as moving and closing. */
    val canSheet get() = movable && closable

    init {
        require(allowedSides.isNotEmpty()) { "Dock panel must allow at least one side" }
        require(movable || !floatable) { "A fixed dock panel cannot be floatable" }
    }
}

/** Absolute floor of an edge in dp: a narrower block is unreadable on any screen. */
internal const val dockMinSize = 96f
internal const val dockMinShare = .06f
internal const val dockMaxShare = .6f
internal const val dockSideCapacity = 6
private const val dockMinStackShare = 0.12f

/** Where one panel lives. Floating coordinates and size are in dp relative to the host. */
@Serializable
data class DockPlacement(
    val side: DockSide,
    val order: Int = 0,
    val weight: Float = 1f,
    val hidden: Boolean = false,
    val floating: Boolean = false,
    /** Pinned: position is fixed, no close button, no drag. */
    val pinned: Boolean = false,
    /** Lives in the right slide-out sheet instead of a zone: takes no workspace room. */
    val sheet: Boolean = false,
    val x: Float = 120f,
    val y: Float = 96f,
    val width: Float = 360f,
    val height: Float = 280f,
)

/** Serializable layout of one host. Unknown or new panels need no runtime registration. */
@Serializable
data class DockWorkspaceLayout(
    val panels: Map<String, DockPlacement> = emptyMap(),
    /**
     * Share (0..1) of the matching host dimension per edge, not dp: the same layout must look the same
     * on a 15" and a 17" screen instead of drifting with resolution.
     */
    val sizes: Map<DockSide, Float> = emptyMap(),
    val collapsed: Set<DockSide> = emptySet(),
    val cornerOwnership: DockCornerOwnership = DockCornerOwnership(),
    /** Panels whose button the user keeps in the left catalog rail even while the panel is closed. */
    val railButtons: Set<String> = emptySet(),
    /** Id of the preset this layout came from, if any. */
    val profile: String? = null,
    val schemaVersion: Int = DOCK_WORKSPACE_SCHEMA_VERSION,
) {
    fun shareOf(side: DockSide): Float = (sizes[side] ?: side.defaultShare).coerceIn(dockMinShare, dockMaxShare)

    /** Edge size in dp for a host whose matching dimension is [containerDp]. */
    fun sizeOf(side: DockSide, containerDp: Float) =
        (shareOf(side) * containerDp).coerceIn(dockMinSize.coerceAtMost(containerDp), containerDp.coerceAtLeast(0f))
    fun with(id: String, placement: DockPlacement) = copy(panels = panels + (id to placement))
    fun resized(side: DockSide, share: Float) =
        copy(sizes = sizes + (side to share.coerceIn(dockMinShare, dockMaxShare)))
    fun isCollapsed(side: DockSide) = side in collapsed

    /**
     * Whether the panel is on the workspace (not hidden to the rail). The default must match
     * [resolveDock]: for a panel unknown to the layout, its own `spec.opened` decides. Useful for
     * hoisting heavy state outside the host.
     */
    fun isPanelOpen(id: DockPanelId, openedByDefault: Boolean = false) =
        panels[id.value]?.hidden?.not() ?: openedByDefault
    fun collapseToggled(side: DockSide) =
        copy(collapsed = if (isCollapsed(side)) collapsed - side else collapsed + side)
    fun expanded(side: DockSide) = if (isCollapsed(side)) copy(collapsed = collapsed - side) else this
    internal fun cornerToggled(corner: DockCorner) = copy(cornerOwnership = cornerOwnership.toggled(corner))
    internal fun railButtonToggled(id: String) =
        copy(railButtons = if (id in railButtons) railButtons - id else railButtons + id)

    /** Hiding a panel with its own button must not remove the button: it is the only way back. */
    internal fun railButtonPinned(id: String) = copy(railButtons = railButtons + id)

    /** A preset brings its tool set along: every panel it opens keeps a rail button. */
    fun asAppliedProfile(id: String? = null) =
        copy(railButtons = panels.filterValues { !it.hidden }.keys, profile = id)
}

const val DOCK_WORKSPACE_SCHEMA_VERSION = 1

/**
 * Content placed in the middle of a panel header. [leading] means "these controls get width first":
 * in a cramped header the title shrinks while the center stays whole. A non-leading center is measured
 * last and shrinks itself.
 */
@Stable
class DockPanelHeaderSlot(
    val leading: Boolean = false,
    val content: @Composable RowScope.() -> Unit,
)

/** Typed description of a panel that a workspace hands to [DockHost]. */
@Stable
class DockPanelSpec(
    val id: DockPanelId,
    val title: String,
    /** Default side until the user moves the panel. */
    val side: DockSide = DockSide.LEFT,
    val icon: ImageVector? = null,
    /** Extra items on top of the panel's actions menu. */
    val menu: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    /** Compact actions on the right of the header (see [DockBarAction]). */
    val toolbar: (@Composable RowScope.() -> Unit)? = null,
    /** Controls that belong to this panel, centered in the header. */
    val headerCenter: DockPanelHeaderSlot? = null,
    /** Default share of the panel within its stack. */
    val weight: Float = 1f,
    /** Open by default (otherwise starts hidden in the rail). */
    val opened: Boolean = true,
    /** Starts in the right slide-out sheet instead of a zone. */
    val sheet: Boolean = false,
    val policy: DockPanelPolicy = DockPanelPolicy(),
    val contentPadding: Dp = 8.dp,
    val content: @Composable () -> Unit,
)

internal data class DockedPanel(val spec: DockPanelSpec, val placement: DockPlacement) {
    val id get() = spec.id.value
}

private fun DockPlacement.normalizedFor(spec: DockPanelSpec): DockPlacement {
    val allowedSide = side.takeIf { it in spec.policy.allowedSides }
        ?: spec.side.takeIf { it in spec.policy.allowedSides }
        ?: spec.policy.allowedSides.first()
    val inSheet = sheet && spec.policy.canSheet
    return copy(
        side = allowedSide,
        // A sheet panel is not in any zone: hidden for zones, rails and pinning.
        hidden = inSheet || hidden && spec.policy.closable,
        floating = !inSheet && floating && spec.policy.movable && spec.policy.floatable,
        sheet = inSheet,
    )
}

internal fun List<DockPanelSpec>.resolveDock(layout: DockWorkspaceLayout) =
    mapIndexed { index, spec ->
        DockedPanel(
            spec,
            (layout.panels[spec.id.value]
                ?: DockPlacement(spec.side, index, weight = spec.weight, hidden = !spec.opened, sheet = spec.sheet))
                .normalizedFor(spec),
        )
    }

internal fun List<DockedPanel>.assignedTo(side: DockSide) =
    filter { !it.placement.floating && it.placement.side == side }.sortedBy { it.placement.order }

internal fun List<DockedPanel>.stackOn(side: DockSide) = assignedTo(side).filterNot { it.placement.hidden }

/** Panels pinning applies to: what is actually on screen. Floating and hidden panels pin nothing. */
internal fun List<DockedPanel>.pinnable() = filter { !it.placement.floating && !it.placement.hidden }

/** Whole workspace pinned: state of the "pin all" button and the only case the rails disappear. */
internal fun List<DockedPanel>.allPinned() =
    pinnable().let { shown -> shown.isNotEmpty() && shown.all { it.placement.pinned } }

internal fun DockWorkspaceLayout.panelPinned(
    panels: List<DockedPanel>,
    id: String,
    pinned: Boolean,
): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    return with(id, (this.panels[id] ?: current.placement).copy(pinned = pinned))
}

/** Pin everything at once — hidden panels too, or "unpin all" would leave a pinned one waiting in the rail. */
internal fun DockWorkspaceLayout.pinnedAll(panels: List<DockedPanel>, pinned: Boolean) =
    panels.filterNot { it.placement.floating }
        .fold(this) { layout, panel -> layout.panelPinned(panels, panel.id, pinned) }

/** Same for a layout without panel specs, e.g. a preset. */
fun DockWorkspaceLayout.pinnedAll(pinned: Boolean) =
    copy(panels = panels.mapValues { (_, placement) -> placement.copy(pinned = pinned) })

internal fun List<DockedPanel>.hasRoomOn(side: DockSide, id: String) =
    stackOn(side).count { it.id != id } < dockSideCapacity

internal fun DockWorkspaceLayout.docked(
    panels: List<DockedPanel>,
    id: String,
    side: DockSide,
    index: Int? = null,
): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    val changingSide = current.placement.side != side || current.placement.floating
    if ((changingSide && !current.spec.policy.movable) || side !in current.spec.policy.allowedSides) return this
    if (!panels.hasRoomOn(side, id)) return this

    val others = panels.stackOn(side).filter { it.id != id }
    val position = (index ?: others.size).coerceIn(0, others.size)
    val ordered = others.map { it.id }.toMutableList().also { it.add(position, id) }
    var result = expanded(side).with(
        id,
        current.placement.copy(side = side, floating = false, hidden = false, sheet = false),
    )
    ordered.forEachIndexed { order, panelId ->
        val placement = result.panels[panelId] ?: panels.first { it.id == panelId }.placement
        result = result.with(panelId, placement.copy(order = order))
    }
    return result
}

internal fun DockWorkspaceLayout.opened(panels: List<DockedPanel>, id: String): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    if (!current.placement.hidden && !current.placement.floating) return this
    val allowed = current.spec.policy.allowedSides
    val target = current.placement.side.takeIf { it in allowed && panels.hasRoomOn(it, id) }
        ?: DockSide.entries.firstOrNull { it in allowed && panels.hasRoomOn(it, id) }
        ?: return this
    return docked(panels, id, target)
}

internal fun DockWorkspaceLayout.visibilityToggled(
    panels: List<DockedPanel>,
    id: String,
): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    if (!current.spec.policy.closable && !current.placement.hidden) return this
    // "Hide to rail" literally: the button stays, otherwise a pinned workspace would lose the panel.
    if (!current.placement.hidden) return with(id, current.placement.copy(hidden = true)).railButtonPinned(id)
    if (!panels.hasRoomOn(current.placement.side, id)) return this
    return expanded(current.placement.side).with(id, current.placement.copy(hidden = false, sheet = false))
}

/** Move a panel between the slide-out sheet and its zone. Into the sheet it keeps a rail button. */
internal fun DockWorkspaceLayout.sheetToggled(panels: List<DockedPanel>, id: String): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    if (current.placement.sheet) return with(id, current.placement.copy(sheet = false, hidden = true)).opened(
        panels.map { if (it.id == id) it.copy(placement = it.placement.copy(sheet = false, hidden = true)) else it }, id,
    )
    if (!current.spec.policy.canSheet) return this
    return with(id, current.placement.copy(sheet = true, floating = false, pinned = false)).railButtonPinned(id)
}

internal fun DockWorkspaceLayout.floated(
    panels: List<DockedPanel>,
    id: String,
    x: Float,
    y: Float,
): DockWorkspaceLayout {
    val current = panels.firstOrNull { it.id == id } ?: return this
    if (!current.spec.policy.movable || !current.spec.policy.floatable) return this
    return with(id, current.placement.copy(floating = true, hidden = false, sheet = false, x = x, y = y))
}

internal fun DockWorkspaceLayout.stackResized(
    panels: List<DockedPanel>,
    side: DockSide,
    index: Int,
    delta: Float,
): DockWorkspaceLayout {
    val stack = panels.stackOn(side)
    if (index !in 0 until stack.lastIndex) return this
    val first = stack[index]
    val second = stack[index + 1]
    val firstPlacement = this.panels[first.id] ?: first.placement
    val secondPlacement = this.panels[second.id] ?: second.placement
    val total = firstPlacement.weight + secondPlacement.weight
    val limit = total * dockMinStackShare
    val firstWeight = (firstPlacement.weight + delta).coerceIn(limit, total - limit)
    return with(first.id, firstPlacement.copy(weight = firstWeight))
        .with(second.id, secondPlacement.copy(weight = total - firstWeight))
}

internal data class DockDropArea(val side: DockSide, val bounds: Rect)

/** Five non-overlapping rectangles. Corner ownership decides which edge reaches each outer corner. */
internal fun dockZoneRects(
    container: Rect,
    sideExtents: Map<DockSide, Float>,
    corners: DockCornerOwnership,
): Map<DockSide, Rect> {
    fun extent(side: DockSide) = (sideExtents[side] ?: 0f).coerceAtLeast(0f)
    fun fitted(first: Float, second: Float, available: Float): Pair<Float, Float> {
        val total = first + second
        if (total <= available || total <= 0f) return first to second
        val scale = available / total
        return first * scale to second * scale
    }
    val (leftWidth, rightWidth) = fitted(extent(DockSide.LEFT), extent(DockSide.RIGHT), container.width)
    val (topHeight, bottomHeight) = fitted(extent(DockSide.TOP), extent(DockSide.BOTTOM), container.height)
    val centerLeft = container.left + leftWidth
    val centerRight = container.right - rightWidth
    val centerTop = container.top + topHeight
    val centerBottom = container.bottom - bottomHeight
    return mapOf(
        DockSide.TOP to Rect(
            if (corners.topLeft == CornerOwner.VERTICAL) centerLeft else container.left,
            container.top,
            if (corners.topRight == CornerOwner.VERTICAL) centerRight else container.right,
            centerTop,
        ),
        DockSide.BOTTOM to Rect(
            if (corners.bottomLeft == CornerOwner.VERTICAL) centerLeft else container.left,
            centerBottom,
            if (corners.bottomRight == CornerOwner.VERTICAL) centerRight else container.right,
            container.bottom,
        ),
        DockSide.LEFT to Rect(
            container.left,
            if (corners.topLeft == CornerOwner.HORIZONTAL) centerTop else container.top,
            centerLeft,
            if (corners.bottomLeft == CornerOwner.HORIZONTAL) centerBottom else container.bottom,
        ),
        DockSide.RIGHT to Rect(
            centerRight,
            if (corners.topRight == CornerOwner.HORIZONTAL) centerTop else container.top,
            container.right,
            if (corners.bottomRight == CornerOwner.HORIZONTAL) centerBottom else container.bottom,
        ),
        DockSide.CENTER to Rect(centerLeft, centerTop, centerRight, centerBottom),
    )
}

/** Actual dock rectangles; an empty side previews the space it would occupy after the drop. */
internal fun dockDropAreas(
    container: Rect,
    actual: Map<DockSide, Rect>,
    sideSizes: Map<DockSide, Float>,
    minimumLength: Float,
    cornerOwnership: DockCornerOwnership = DockCornerOwnership(),
): List<DockDropArea> {
    if (container.width <= 0f || container.height <= 0f || minimumLength < 0f) return emptyList()
    fun size(side: DockSide) = (sideSizes[side] ?: dockMinSize).coerceAtLeast(0f)
    fun clamp(rect: Rect) = Rect(
        rect.left.coerceIn(container.left, container.right),
        rect.top.coerceIn(container.top, container.bottom),
        rect.right.coerceIn(container.left, container.right),
        rect.bottom.coerceIn(container.top, container.bottom),
    )
    fun minimum(rect: Rect, side: DockSide): Rect {
        val clamped = clamp(rect)
        if (side.isVerticalStrip && clamped.height < minimumLength) {
            val top = (clamped.center.y - minimumLength / 2f)
                .coerceIn(container.top, (container.bottom - minimumLength).coerceAtLeast(container.top))
            return clamped.copy(top = top, bottom = (top + minimumLength).coerceAtMost(container.bottom))
        }
        if ((side == DockSide.TOP || side == DockSide.BOTTOM) && clamped.width < minimumLength) {
            val left = (clamped.center.x - minimumLength / 2f)
                .coerceIn(container.left, (container.right - minimumLength).coerceAtLeast(container.left))
            return clamped.copy(left = left, right = (left + minimumLength).coerceAtMost(container.right))
        }
        return clamped
    }

    val prospective = dockZoneRects(
        container,
        DockSide.entries.associateWith { side ->
            when (side) {
                DockSide.LEFT, DockSide.RIGHT -> actual[side]?.width ?: size(side)
                DockSide.TOP, DockSide.BOTTOM -> actual[side]?.height ?: size(side)
                DockSide.CENTER -> 0f
            }
        },
        cornerOwnership,
    )
    fun area(side: DockSide) = actual[side] ?: prospective.getValue(side)
    return listOf(
        DockDropArea(DockSide.TOP, minimum(area(DockSide.TOP), DockSide.TOP)),
        DockDropArea(DockSide.BOTTOM, minimum(area(DockSide.BOTTOM), DockSide.BOTTOM)),
        DockDropArea(DockSide.LEFT, minimum(area(DockSide.LEFT), DockSide.LEFT)),
        DockDropArea(DockSide.RIGHT, minimum(area(DockSide.RIGHT), DockSide.RIGHT)),
        DockDropArea(DockSide.CENTER, clamp(area(DockSide.CENTER))),
    )
}

internal fun dockDropTarget(pointer: Offset, areas: List<DockDropArea>): DockSide? = areas
    .firstOrNull { it.bounds.contains(pointer) }
    ?.side
