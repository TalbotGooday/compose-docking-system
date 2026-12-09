@file:OptIn(ExperimentalFoundationApi::class)

package com.fivesky.docking

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import java.awt.Cursor
import kotlin.math.roundToInt

private val dockControlHeight = 32.dp
private val dockBarSize = 48.dp
internal val dockHeaderSize = 36.dp
internal val dockBarIcon = 20.dp
internal val dockBarButton = 36.dp
internal val dockToolbarControlMax = 24.dp
internal val dockToolbarGap = 4.dp
internal val dockButtonShape = RoundedCornerShape(10.dp)
private val dockPanelShape = RectangleShape
private val dockRailSize = 32.dp
private val dockEdgeHotZone = 16.dp
private val dockRailIcon = 16.dp
internal val dockRailGap = 8.dp
private val dockSplitterHitSize = 9.dp
private val dockStackSplitterHitSize = 9.dp
private val dockSheetWidth = 420.dp
private const val dockResizeStep = 64f
private const val dockFloatingWidthMin = 200f
private const val dockFloatingWidthMax = 900f
private const val dockFloatingHeightMin = 140f
private const val dockFloatingHeightMax = 700f

internal enum class DockResizeAxis { HORIZONTAL, VERTICAL, DIAGONAL }

private fun dockResizePointer(axis: DockResizeAxis) = PointerIcon(
    Cursor.getPredefinedCursor(
        when (axis) {
            DockResizeAxis.HORIZONTAL -> Cursor.E_RESIZE_CURSOR
            DockResizeAxis.VERTICAL -> Cursor.N_RESIZE_CURSOR
            DockResizeAxis.DIAGONAL -> Cursor.SE_RESIZE_CURSOR
        },
    ),
)

/** Where the panel will land: edge, slot in the stack and the marker strip between neighbours. */
private data class DockTarget(val side: DockSide, val index: Int, val marker: Rect? = null)

/** What is being dragged: panel id, pointer position in host coordinates and the target. */
private data class DockDrag(
    val id: String,
    val title: String,
    val pointer: Offset,
    val target: DockTarget?,
    val hoveredSide: DockSide?,
    val availableSides: Set<DockSide>,
)

/** Edge the panel is currently drawn in; `null` means the panel is outside the frame. */
val LocalDockSide = staticCompositionLocalOf<DockSide?> { null }

/** Pinned frame (all blocks pinned): flat blocks without gutters. */
private val LocalDockFlat = staticCompositionLocalOf { false }

/** Controls the frame from inside a panel: close itself or reveal a neighbouring panel. */
@Stable
class DockPanelActions(
    val hide: () -> Unit,
    val open: (DockPanelId) -> Unit,
    val isOpen: (DockPanelId) -> Boolean,
    val toggle: (DockPanelId) -> Unit,
    val inSheet: Boolean = false,
)

val LocalDockPanelActions = compositionLocalOf<DockPanelActions?> { null }

@Composable
fun DockTooltip(text: String, content: @Composable () -> Unit) = TooltipArea(
    tooltip = {
        Surface(
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 4.dp,
        ) { Text(text, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium) }
    },
    delayMillis = 500,
    tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 16.dp)),
    content = content,
)

/** Compact panel toolbar button. */
@Composable
fun DockBarAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    DockTooltip(label) {
        IconButton(onClick, Modifier.size(dockToolbarControlMax), enabled = enabled) {
            Icon(icon, label, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DockMenuItem(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    selected: Boolean? = null,
) = DropdownMenuItem(
    modifier = Modifier.height(dockControlHeight),
    text = { Text(text) },
    onClick = onClick,
    enabled = enabled,
    leadingIcon = when {
        selected != null -> ({ Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent) })
        leadingIcon != null -> ({ Icon(leadingIcon, null, Modifier.size(18.dp)) })
        else -> null
    },
)

/**
 * Docking host: [center] is the main work area shown while no panel is docked in the center zone,
 * [panels] are arranged around it. The layout (side, stack order, sizes, hidden, floating and sheet
 * panels) is kept by [state] under [hostId]. [modifier] must give the host a bounded size.
 */
@Composable
fun DockHost(
    hostId: String,
    panels: List<DockPanelSpec>,
    modifier: Modifier = Modifier,
    state: DockHostState = rememberDockHostState(hostId),
    center: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val layout = state.layout
    val resolved = panels.resolveDock(layout)
    state.panels = resolved
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var workspaceBounds by remember { mutableStateOf<Rect?>(null) }
    var drag by remember { mutableStateOf<DockDrag?>(null) }
    val zoneBounds = remember { mutableStateMapOf<DockSide, Rect>() }
    val panelBounds = remember { mutableStateMapOf<String, Rect>() }

    fun toDp(px: Float) = with(density) { px.toDp().value }
    fun dropAreas(): List<DockDropArea> {
        val container = workspaceBounds ?: Rect(0f, 0f, hostSize.width.toFloat(), hostSize.height.toFloat())
        val sizes = DockSide.entries.associateWith { side ->
            layout.sizeOf(side, toDp(if (side.isVerticalStrip) container.width else container.height)) * density.density
        }
        return dockDropAreas(container, zoneBounds, sizes, dockMinSize * density.density, layout.cornerOwnership)
    }

    /** One of five zones picks the edge; geometry of existing panels refines the slot in the stack. */
    fun targetAt(spec: DockPanelSpec, pointer: Offset): DockTarget? {
        val id = spec.id.value
        if (!spec.policy.movable) return null
        val side = dockDropTarget(pointer, dropAreas()) ?: return null
        if (side !in spec.policy.allowedSides || !resolved.hasRoomOn(side, id)) return null
        zoneBounds[side]?.let { zone ->
            val stack = resolved.stackOn(side).filter { it.id != id }.mapNotNull { panelBounds[it.id] }
            val along = if (side.isVerticalStrip) pointer.y else pointer.x
            fun start(rect: Rect) = if (side.isVerticalStrip) rect.top else rect.left
            fun end(rect: Rect) = if (side.isVerticalStrip) rect.bottom else rect.right
            val index = stack.count { along > (start(it) + end(it)) / 2f }
            val edgeAlong = when {
                stack.isEmpty() -> start(zone)
                index == 0 -> start(stack.first())
                else -> end(stack[index - 1])
            }
            val marker = if (side.isVerticalStrip) Rect(zone.left, edgeAlong - 2f, zone.right, edgeAlong + 2f)
            else Rect(edgeAlong - 2f, zone.top, edgeAlong + 2f, zone.bottom)
            return DockTarget(side, index, marker)
        }
        return DockTarget(side, 0)
    }

    fun onDragMove(id: String, title: String, pointer: Offset) {
        val spec = resolved.firstOrNull { it.id == id }?.spec ?: return
        drag = DockDrag(
            id = id,
            title = title,
            pointer = pointer,
            target = targetAt(spec, pointer),
            hoveredSide = dockDropTarget(pointer, dropAreas()),
            availableSides = spec.policy.allowedSides.filterTo(mutableSetOf()) { spec.policy.movable && resolved.hasRoomOn(it, id) },
        )
    }

    fun finishDrop(id: String, pointer: Offset, allowFloat: Boolean) {
        val overDropArea = dockDropTarget(pointer, dropAreas()) != null
        val target = resolved.firstOrNull { it.id == id }?.spec?.let { targetAt(it, pointer) }
        drag = null
        state.update {
            when {
                target != null -> it.docked(resolved, id, target.side, target.index)
                // An unavailable or full zone promises no move: the panel stays put.
                overDropArea -> it
                // Dropped outside the zones: the panel detaches into a floating window under the pointer.
                allowFloat -> it.floated(resolved, id, (toDp(pointer.x) - 60f).coerceAtLeast(0f), (toDp(pointer.y) - 24f).coerceAtLeast(0f))
                else -> it
            }
        }
    }
    fun onDrop(id: String, pointer: Offset) = finishDrop(id, pointer, allowFloat = true)
    fun onRailDrop(id: String, pointer: Offset) = finishDrop(id, pointer, allowFloat = false)
    fun reportZone(side: DockSide, coords: LayoutCoordinates) { rootCoords?.let { zoneBounds[side] = it.localBoundingBoxOf(coords) } }
    fun forgetZone(side: DockSide) { zoneBounds.remove(side) }
    fun reportPanel(id: String, coords: LayoutCoordinates) { rootCoords?.let { panelBounds[id] = it.localBoundingBoxOf(coords) } }

    val flat = resolved.allPinned()
    val edgeReveal = remember { DockEdgeRevealState() }
    LaunchedEffect(flat) { if (!flat) edgeReveal.hide() }
    Box(
        modifier
            .onGloballyPositioned { rootCoords = it; hostSize = it.size }
            .dockEdgeHover(flat, edgeReveal),
    ) {
        val leftRail = @Composable {
            DockRail(DockSide.LEFT, resolved, state, catalog = true, rootCoords = rootCoords, onDragMove = ::onDragMove, onDrop = ::onRailDrop)
        }
        val rightRail = @Composable {
            DockRail(DockSide.RIGHT, resolved, state, rootCoords = rootCoords, onDragMove = ::onDragMove, onDrop = ::onRailDrop)
        }
        val zone = @Composable { side: DockSide, zoneModifier: Modifier ->
            DockZone(side, resolved, state, rootCoords, ::onDragMove, ::onDrop, ::reportZone, ::forgetZone, ::reportPanel, zoneModifier)
        }
        Row(Modifier.fillMaxSize()) {
            if (!flat) leftRail()
            val rightEdgeGap = if (!flat && resolved.stackOn(DockSide.RIGHT).isEmpty()) dockRailGap else 0.dp
            CompositionLocalProvider(LocalDockFlat provides flat) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(end = rightEdgeGap)
                        .onGloballyPositioned { coords -> rootCoords?.let { workspaceBounds = it.localBoundingBoxOf(coords) } },
                ) {
                    DockRail(DockSide.TOP, resolved, state, rootCoords = rootCoords, onDragMove = ::onDragMove, onDrop = ::onRailDrop)
                    val visibleSides = DockSide.entries.filterTo(mutableSetOf()) { side ->
                        side == DockSide.CENTER || resolved.stackOn(side).isNotEmpty() && !layout.isCollapsed(side)
                    }
                    DockCornerLayout(
                        layout = layout,
                        visibleSides = visibleSides,
                        modifier = Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { coords ->
                            state.frame = with(density) { Size(coords.size.width.toDp().value, coords.size.height.toDp().value) }
                        },
                        top = { zone(DockSide.TOP, Modifier) },
                        bottom = { zone(DockSide.BOTTOM, Modifier) },
                        left = { zone(DockSide.LEFT, Modifier) },
                        right = { zone(DockSide.RIGHT, Modifier) },
                        center = {
                            Column(Modifier.fillMaxSize()) {
                                if (resolved.stackOn(DockSide.CENTER).isNotEmpty()) zone(DockSide.CENTER, Modifier.fillMaxWidth().weight(1f))
                                else Box(Modifier.fillMaxWidth().weight(1f)) { center() }
                                DockRail(DockSide.CENTER, resolved, state, rootCoords = rootCoords, onDragMove = ::onDragMove, onDrop = ::onRailDrop)
                            }
                        },
                    )
                    DockRail(DockSide.BOTTOM, resolved, state, rootCoords = rootCoords, onDragMove = ::onDragMove, onDrop = ::onRailDrop)
                }
            }
            if (!flat) rightRail()
        }
        if (flat) {
            DockEdgeReveal(start = true, edgeReveal) { leftRail() }
            if (resolved.any { it.placement.sheet }) DockEdgeReveal(start = false, edgeReveal) { rightRail() }
        }

        resolved.filter { it.placement.floating }.forEach { panel ->
            DockFloatingWindow(panel, resolved, state, hostSize, density.density, rootCoords, ::onDragMove, ::onDrop)
        }
        DockSheet(resolved, state)

        drag?.let { active ->
            Box(Modifier.fillMaxSize().zIndex(20f)) {
                val areas = dropAreas()
                // The hovered zone is drawn last so its border sits on top of its neighbours.
                areas.sortedBy { it.side == active.hoveredSide }.forEach { DockDropAreaOverlay(it, active, ::toDp) }
                active.target?.marker?.let { marker ->
                    Box(
                        Modifier
                            .offset(toDp(marker.left).dp, toDp(marker.top).dp)
                            .size(toDp(marker.width).dp.coerceAtLeast(3.dp), toDp(marker.height).dp.coerceAtLeast(3.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                Surface(
                    Modifier.offset(toDp(active.pointer.x).dp - 60.dp, toDp(active.pointer.y).dp - 24.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 8.dp,
                ) {
                    Text(active.title, Modifier.padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

/** Which side strips of the pinned frame are currently slid out. */
@Stable
private class DockEdgeRevealState {
    var left by mutableStateOf(false)
    var right by mutableStateOf(false)
    fun hide() { left = false; right = false }
}

/** Mouse near a host edge slides out that edge's strip; moving farther than the strip width hides it. */
private fun Modifier.dockEdgeHover(enabled: Boolean, reveal: DockEdgeRevealState) =
    if (!enabled) this else pointerInput(reveal) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                if (change.type != PointerType.Mouse) continue
                if (event.type == PointerEventType.Exit) { reveal.hide(); continue }
                val x = change.position.x
                val width = size.width
                val edge = dockEdgeHotZone.toPx()
                val keep = (dockBarSize + dockRailGap).toPx()
                when {
                    x <= edge -> reveal.left = true
                    x >= width - edge -> reveal.right = true
                    else -> {
                        if (x > keep) reveal.left = false
                        if (x < width - keep) reveal.right = false
                    }
                }
            }
        }
    }

@Composable
private fun BoxScope.DockEdgeReveal(start: Boolean, reveal: DockEdgeRevealState, rail: @Composable () -> Unit) {
    val alignment = if (start) Alignment.CenterStart else Alignment.CenterEnd
    AnimatedVisibility(
        if (start) reveal.left else reveal.right,
        Modifier.align(alignment).fillMaxHeight().zIndex(16f),
        enter = slideInHorizontally { if (start) -it else it },
        exit = slideOutHorizontally { if (start) -it else it },
    ) {
        Surface(Modifier.fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) { rail() }
    }
}

@Composable
private fun DockDropAreaOverlay(area: DockDropArea, drag: DockDrag, toDp: (Float) -> Float) {
    val hovered = drag.hoveredSide == area.side
    val available = area.side in drag.availableSides
    val accent = if (hovered && !available) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val fillAlpha = when {
        hovered && available -> 0.28f
        hovered -> 0.22f
        available -> 0.07f
        else -> 0.04f
    }
    val borderAlpha = when {
        hovered -> 1f
        available -> 0.55f
        else -> 0.25f
    }
    Box(
        Modifier
            .offset(toDp(area.bounds.left).dp, toDp(area.bounds.top).dp)
            .size(toDp(area.bounds.width).dp, toDp(area.bounds.height).dp)
            .background(accent.copy(alpha = fillAlpha), dockButtonShape)
            .border(if (hovered) 2.dp else 1.dp, accent.copy(alpha = borderAlpha), dockButtonShape),
    )
}

/** "Collapse / expand edge": the chevron points where the edge will move. */
@Composable
private fun DockCollapseButton(side: DockSide, collapsed: Boolean, onClick: () -> Unit) {
    val away = when (side) {
        DockSide.LEFT -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
        DockSide.RIGHT -> Icons.AutoMirrored.Filled.KeyboardArrowRight
        DockSide.TOP -> Icons.Filled.KeyboardArrowUp
        DockSide.BOTTOM, DockSide.CENTER -> Icons.Filled.KeyboardArrowDown
    }
    val back = when (side) {
        DockSide.LEFT -> Icons.AutoMirrored.Filled.KeyboardArrowRight
        DockSide.RIGHT -> Icons.AutoMirrored.Filled.KeyboardArrowLeft
        DockSide.TOP -> Icons.Filled.KeyboardArrowDown
        DockSide.BOTTOM, DockSide.CENTER -> Icons.Filled.KeyboardArrowUp
    }
    val label = if (collapsed) LocalDockStrings.current.expand(LocalDockStrings.current.side(side).lowercase()) else LocalDockStrings.current.collapse(LocalDockStrings.current.side(side).lowercase())
    DockTooltip(label) {
        Box(
            Modifier
                .then(if (side.isVerticalStrip) Modifier.size(dockBarButton) else Modifier.height(dockRailSize).width(dockBarButton))
                .clip(dockButtonShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (collapsed) back else away,
                label,
                Modifier.size(if (side.isVerticalStrip) dockBarIcon else dockRailIcon),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Edge strip with buttons for this edge's panels. The left strip is also the host-wide catalog ([catalog]):
 * pin for the whole frame, hidden panels with a button, and "…" with the full list.
 */
@Composable
private fun DockRail(
    side: DockSide,
    resolved: List<DockedPanel>,
    state: DockHostState,
    catalog: Boolean = false,
    rootCoords: LayoutCoordinates? = null,
    onDragMove: ((String, String, Offset) -> Unit)? = null,
    onDrop: ((String, Offset) -> Unit)? = null,
) {
    val pinnedAway = resolved.allPinned()
    val open = if (pinnedAway) emptyList() else resolved.assignedTo(side).filter { !it.placement.hidden }
    val openIds = open.mapTo(mutableSetOf()) { it.id }
    val closed = if (!catalog) emptyList() else resolved.filter {
        !it.placement.floating && !it.placement.sheet && it.id !in openIds &&
            (if (pinnedAway) it.placement.hidden && it.id in state.layout.railButtons
            else !it.placement.hidden || it.id in state.layout.railButtons)
    }
    // A block in the slide-out panel gets a button in the right strip, otherwise there is no way to slide it out.
    val sheeted = if (side != DockSide.RIGHT) emptyList() else resolved.filter { it.placement.sheet }
    if (!catalog && open.isEmpty() && closed.isEmpty() && sheeted.isEmpty()) return
    val collapsed = state.layout.isCollapsed(side)

    val button: @Composable (DockedPanel, Boolean) -> Unit = { panel, shown ->
        val tint = if (shown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        val dragModifier = if (panel.spec.policy.movable && onDragMove != null && onDrop != null) {
            Modifier.dockPanelDragSource(
                panel = panel,
                rootCoords = rootCoords,
                onDragMove = { pointer -> onDragMove(panel.id, panel.spec.title, pointer) },
                onDrop = { pointer -> onDrop(panel.id, pointer) },
            )
        } else Modifier
        DockTooltip(panel.spec.title) {
            DockPanelAnchor(panel, resolved, state, onClick = { state.toggleFromRail(panel, resolved, side, shown) }, modifier = dragModifier) { anchor ->
                if (side.isVerticalStrip) Box(
                    Modifier.size(dockBarButton).clip(dockButtonShape).then(anchor),
                    contentAlignment = Alignment.Center,
                ) {
                    if (panel.spec.icon != null) Icon(panel.spec.icon, panel.spec.title, Modifier.size(dockBarIcon), tint = tint)
                    else Text(panel.spec.title.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = tint)
                } else Row(
                    Modifier.height(dockRailSize).clip(dockButtonShape).then(anchor).padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    panel.spec.icon?.let { Icon(it, null, Modifier.size(dockRailIcon), tint = tint) }
                    Text(panel.spec.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, color = tint)
                }
            }
        }
    }

    val divider = @Composable { HorizontalDivider(Modifier.width(dockBarSize), color = MaterialTheme.colorScheme.outlineVariant) }
    val buttons: @Composable () -> Unit = {
        if (catalog) {
            DockPinAllButton(resolved, state)
            divider()
        }
        if (open.isNotEmpty()) DockCollapseButton(side, collapsed) { state.update { it.collapseToggled(side) } }
        open.forEach { button(it, true) }
        if (sheeted.isNotEmpty() && open.isNotEmpty()) divider()
        sheeted.forEach { button(it, state.sheetPanel == it.id) }
        val catalogPanels = if (catalog && !pinnedAway) resolved.filter { !it.placement.floating } else emptyList()
        if (catalogPanels.isNotEmpty() || closed.isNotEmpty()) {
            if (open.isNotEmpty()) divider()
            closed.forEach { button(it, state.isShown(resolved, it.id)) }
            if (catalogPanels.isNotEmpty()) DockCatalogButton(catalogPanels, state)
        }
    }

    if (side.isVerticalStrip) Column(
        Modifier.width(dockBarSize).fillMaxHeight().padding(vertical = dockRailGap),
        verticalArrangement = Arrangement.spacedBy(dockRailGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { buttons() } else Row(
        Modifier.fillMaxWidth().height(dockRailSize).padding(horizontal = dockRailGap),
        horizontalArrangement = Arrangement.spacedBy(dockRailGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        buttons()
        side.corners()?.let { (left, right) ->
            Spacer(Modifier.weight(1f))
            DockEdgeCornersToggle(side, left, right, state)
        }
    }
}

/** Pin or unpin the whole frame in one click. */
@Composable
private fun DockPinAllButton(resolved: List<DockedPanel>, state: DockHostState) {
    val pinned = resolved.allPinned()
    val label = if (pinned) LocalDockStrings.current.unpinBlocks else LocalDockStrings.current.pinAll
    DockTooltip(label) {
        Box(
            Modifier.size(dockBarButton).clip(dockButtonShape).clickable { state.update { it.pinnedAll(resolved, !pinned) } },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                label,
                Modifier.size(dockBarIcon),
                tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Panel catalog under "…": the check shows whether the panel's button is in the strip. */
@Composable
private fun DockCatalogButton(catalog: List<DockedPanel>, state: DockHostState) {
    var open by remember { mutableStateOf(false) }
    var query by remember(open) { mutableStateOf("") }
    Box {
        DockTooltip(LocalDockStrings.current.available) {
            Box(Modifier.size(dockBarButton).clip(dockButtonShape).clickable { open = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.MoreHoriz, LocalDockStrings.current.available, Modifier.size(dockBarIcon), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(open, { open = false }) {
            val found = catalog.filter { it.spec.title.contains(query.trim(), ignoreCase = true) }
            DockSearchField(LocalDockStrings.current.search(found.size), query, Modifier.padding(horizontal = 12.dp, vertical = 4.dp).width(240.dp)) { query = it }
            found.forEach { panel ->
                val onScreen = !panel.placement.hidden
                val inRail = onScreen || panel.id in state.layout.railButtons
                DropdownMenuItem(
                    modifier = Modifier.height(dockControlHeight),
                    text = { Text(panel.spec.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { state.update { it.railButtonToggled(panel.id) } },
                    enabled = !onScreen,
                    leadingIcon = panel.spec.icon?.let { { Icon(it, null, Modifier.size(dockBarIcon)) } },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Check,
                            if (inRail) LocalDockStrings.current.inRail else null,
                            Modifier.size(dockBarIcon),
                            tint = if (inRail) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        )
                    },
                )
            }
        }
    }
}

/** Five non-overlapping zones; corner owners decide which zone reaches into the corner. */
@Composable
private fun DockCornerLayout(
    layout: DockWorkspaceLayout,
    visibleSides: Set<DockSide>,
    modifier: Modifier,
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
    center: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.zIndex(1f)) { top() }
            Box(Modifier.zIndex(1f)) { bottom() }
            Box(Modifier.zIndex(1f)) { left() }
            Box(Modifier.zIndex(1f)) { right() }
            Box { center() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val extents = DockSide.entries.associateWith { side ->
            if (side !in visibleSides || side == DockSide.CENTER) 0f
            else with(density) {
                val extent = (if (side.isVerticalStrip) width else height).toDp().value
                layout.sizeOf(side, extent).dp.roundToPx()
            }.toFloat()
        }
        val rects = dockZoneRects(Rect(0f, 0f, width.toFloat(), height.toFloat()), extents, layout.cornerOwnership)
        val sides = listOf(DockSide.TOP, DockSide.BOTTOM, DockSide.LEFT, DockSide.RIGHT, DockSide.CENTER)
        val placeables = measurables.mapIndexed { index, measurable ->
            val rect = rects.getValue(sides[index])
            measurable.measure(Constraints.fixed(rect.width.roundToInt(), rect.height.roundToInt()))
        }
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val rect = rects.getValue(sides[index])
                placeable.place(rect.left.roundToInt(), rect.top.roundToInt())
            }
        }
    }
}

/** Edge zone: a stack of panels, the dividers between them and the outer divider that resizes the zone. */
@Composable
private fun DockZone(
    side: DockSide,
    resolved: List<DockedPanel>,
    state: DockHostState,
    rootCoords: LayoutCoordinates?,
    onDragMove: (String, String, Offset) -> Unit,
    onDrop: (String, Offset) -> Unit,
    onZoneBounds: (DockSide, LayoutCoordinates) -> Unit,
    onZoneRemoved: (DockSide) -> Unit,
    onPanelBounds: (String, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stack = resolved.stackOn(side)
    if (stack.isEmpty() || state.layout.isCollapsed(side)) return
    DisposableEffect(side) { onDispose { onZoneRemoved(side) } }
    var alongPx by remember(side) { mutableStateOf(0) }

    fun onStackDrag(index: Int, deltaPx: Float) {
        val along = alongPx
        if (along <= 0) return
        state.update(save = false) { layout ->
            val total = stack.fold(0f) { sum, panel -> sum + (layout.panels[panel.id] ?: panel.placement).weight }
            if (total <= 0f) layout else layout.stackResized(resolved, side, index, deltaPx / along * total)
        }
    }

    val zone = @Composable {
        if (side.isVerticalStrip) Column(Modifier.fillMaxSize().onGloballyPositioned { alongPx = it.size.height; onZoneBounds(side, it) }) {
            stack.forEachIndexed { index, panel ->
                DockPanelFrame(panel, resolved, state, rootCoords, onDragMove, onDrop, onPanelBounds, Modifier.fillMaxWidth().weight(panel.placement.weight.coerceAtLeast(0.05f)))
                if (index < stack.lastIndex) DockStackSplitter(side, state, index) { onStackDrag(index, it) }
            }
        } else Row(Modifier.fillMaxSize().onGloballyPositioned { alongPx = it.size.width; onZoneBounds(side, it) }) {
            stack.forEachIndexed { index, panel ->
                DockPanelFrame(panel, resolved, state, rootCoords, onDragMove, onDrop, onPanelBounds, Modifier.fillMaxHeight().weight(panel.placement.weight.coerceAtLeast(0.05f)))
                if (index < stack.lastIndex) DockStackSplitter(side, state, index) { onStackDrag(index, it) }
            }
        }
    }
    val splitter = @Composable { DockSplitter(side, state) }

    CompositionLocalProvider(LocalDockSide provides side) {
        when {
            side == DockSide.CENTER -> Box(modifier.fillMaxSize()) { zone() }
            side.isVerticalStrip -> Row(modifier.fillMaxSize()) {
                if (side == DockSide.RIGHT) splitter()
                Box(Modifier.weight(1f).fillMaxHeight()) { zone() }
                if (side == DockSide.LEFT) splitter()
            }
            else -> Column(modifier.fillMaxSize()) {
                if (side != DockSide.TOP) splitter()
                Box(Modifier.weight(1f).fillMaxWidth()) { zone() }
                if (side == DockSide.TOP) splitter()
            }
        }
    }
}

/** Outer zone divider: dragged with the mouse; the size is written to storage once, at the end of the gesture. */
@Composable
private fun DockSplitter(side: DockSide, state: DockHostState) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val description = LocalDockStrings.current.let { it.resizeArea(it.side(side).lowercase()) }
    val base = Modifier
        .hoverable(interaction)
        .pointerHoverIcon(dockResizePointer(if (side.isVerticalStrip) DockResizeAxis.HORIZONTAL else DockResizeAxis.VERTICAL))
        .semantics { contentDescription = description }
        .pointerInput(side) {
            detectDragGestures(
                onDragStart = { dragging = true },
                onDragCancel = { dragging = false; state.commit() },
                onDragEnd = { dragging = false; state.commit() },
                onDrag = { change, amount ->
                    change.consume()
                    val extent = state.extentOf(side)
                    if (extent != null) {
                        val delta = with(density) { (if (side.isVerticalStrip) amount.x else amount.y).toDp().value }
                        val signed = if (side == DockSide.LEFT || side == DockSide.TOP) delta else -delta
                        state.update(save = false) { it.resized(side, it.shareOf(side) + signed / extent) }
                    }
                },
            )
        }
    Box(
        Modifier.dockZeroFootprint(acrossX = side.isVerticalStrip).then(
            if (side.isVerticalStrip) base.width(dockSplitterHitSize).fillMaxHeight()
            else base.height(dockSplitterHitSize).fillMaxWidth(),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            (if (side.isVerticalStrip) Modifier.width(1.dp).fillMaxHeight() else Modifier.height(1.dp).fillMaxWidth())
                .background(if (hovered || dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/** Divider between adjacent stack panels: gives share to one neighbour without touching the rest of the stack. */
@Composable
private fun DockStackSplitter(side: DockSide, state: DockHostState, index: Int, onDrag: (Float) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var dragging by remember { mutableStateOf(false) }
    // The gesture keeps the lambda it started with; after a card moves, the stale one would compute weights for the wrong neighbours.
    val current by rememberUpdatedState(onDrag)
    val description = LocalDockStrings.current.resizeNeighbours
    val base = Modifier
        .hoverable(interaction)
        .pointerHoverIcon(dockResizePointer(if (side.isVerticalStrip) DockResizeAxis.VERTICAL else DockResizeAxis.HORIZONTAL))
        .semantics { contentDescription = description }
        .pointerInput(side, index) {
            detectDragGestures(
                onDragStart = { dragging = true },
                onDragCancel = { dragging = false; state.commit() },
                onDragEnd = { dragging = false; state.commit() },
                onDrag = { change, amount ->
                    change.consume()
                    current(if (side.isVerticalStrip) amount.y else amount.x)
                },
            )
        }
    Box(
        Modifier.dockZeroFootprint(acrossX = !side.isVerticalStrip).then(
            if (side.isVerticalStrip) base.fillMaxWidth().height(dockStackSplitterHitSize)
            else base.fillMaxHeight().width(dockStackSplitterHitSize),
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            (if (side.isVerticalStrip) Modifier.height(1.dp).fillMaxWidth() else Modifier.width(1.dp).fillMaxHeight())
                .background(if (hovered || dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/** The divider takes 0dp in layout, while its grab area overhangs both neighbours equally. */
private fun Modifier.dockZeroFootprint(acrossX: Boolean) = zIndex(1f).layout { measurable, constraints ->
    val placeable = measurable.measure(
        if (acrossX) constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        else constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
    )
    if (acrossX) layout(0, placeable.height) { placeable.place(-placeable.width / 2, 0) }
    else layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
}

private val dockHeaderGap = 8.dp

/**
 * Distributes header width among three slots by priority: leading/center first, title last, so in a
 * cramped header it is the title that shrinks, not the buttons. Result is `(title, center, actions)`.
 */
internal fun dockHeaderSlotWidths(
    total: Int,
    centerLeading: Boolean,
    gap: Int,
    measureCenter: (Int) -> Int,
    measureActions: (Int) -> Int,
    measureTitle: (Int) -> Int,
): Triple<Int, Int, Int> {
    var free = total.coerceAtLeast(0)
    fun take(width: Int) = width.coerceIn(0, free).also { free -= it }
    val leadingCenter = if (centerLeading) take(measureCenter(free)) else -1
    val actions = take(measureActions(free))
    val center = if (leadingCenter >= 0) leadingCenter else take(measureCenter(free))
    if (center > 0) free = (free - gap * 2).coerceAtLeast(0)
    return Triple(take(measureTitle(free)), center, actions)
}

/** Panel header: title on the left, optional center, actions on the right. */
@Composable
private fun DockPanelHeaderBar(
    title: String,
    center: DockPanelHeaderSlot?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Layout(
        contents = listOf(
            { Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            { center?.let { slot -> Row(verticalAlignment = Alignment.CenterVertically, content = slot.content) } },
            {
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                    Row(Modifier.heightIn(max = dockToolbarControlMax), horizontalArrangement = Arrangement.spacedBy(dockToolbarGap), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            },
        ),
        modifier = modifier.height(dockHeaderSize).padding(start = 14.dp, end = 4.dp),
    ) { (titleParts, centerParts, actionParts), constraints ->
        val width = constraints.maxWidth
        val gap = if (centerParts.isEmpty()) 0 else dockHeaderGap.roundToPx()
        var titlePlaceables = emptyList<Placeable>()
        var centerPlaceables = emptyList<Placeable>()
        var actionPlaceables = emptyList<Placeable>()
        fun measureSlot(parts: List<Measurable>, limit: Int) = parts.map {
            it.measure(Constraints(maxWidth = limit.coerceAtLeast(0), maxHeight = constraints.maxHeight))
        }
        dockHeaderSlotWidths(
            total = width,
            centerLeading = center?.leading == true,
            gap = gap,
            measureCenter = { limit -> measureSlot(centerParts, limit).also { centerPlaceables = it }.sumOf(Placeable::width) },
            measureActions = { limit -> measureSlot(actionParts, limit).also { actionPlaceables = it }.sumOf(Placeable::width) },
            measureTitle = { limit -> measureSlot(titleParts, limit).also { titlePlaceables = it }.sumOf(Placeable::width) },
        )
        val height = constraints.constrainHeight((titlePlaceables + centerPlaceables + actionPlaceables).maxOfOrNull(Placeable::height) ?: 0)
        layout(width, height) {
            fun place(placeables: List<Placeable>, startX: Int) {
                var x = startX
                placeables.forEach { it.placeRelative(x, (height - it.height) / 2); x += it.width }
            }
            val titleWidth = titlePlaceables.sumOf(Placeable::width)
            val centerWidth = centerPlaceables.sumOf(Placeable::width)
            val actionWidth = actionPlaceables.sumOf(Placeable::width)
            val centerLimit = (width - actionWidth - centerWidth).coerceAtLeast(0)
            place(titlePlaceables, 0)
            place(actionPlaceables, width - actionWidth)
            place(centerPlaceables, ((width - centerWidth) / 2).coerceIn(minOf(titleWidth + gap, centerLimit), centerLimit))
        }
    }
}

/** A single panel in the stack: header (drag handle and menu anchor) and content below it. */
@Composable
private fun DockPanelFrame(
    panel: DockedPanel,
    resolved: List<DockedPanel>,
    state: DockHostState,
    rootCoords: LayoutCoordinates?,
    onDragMove: (String, String, Offset) -> Unit,
    onDrop: (String, Offset) -> Unit,
    onPanelBounds: (String, LayoutCoordinates) -> Unit,
    modifier: Modifier,
) {
    Surface(modifier.onGloballyPositioned { onPanelBounds(panel.id, it) }, shape = dockPanelShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxSize()) {
            val dragModifier = Modifier.fillMaxWidth().then(
                if (panel.spec.policy.movable) Modifier.dockPanelDragSource(
                    panel = panel,
                    rootCoords = rootCoords,
                    onDragMove = { onDragMove(panel.id, panel.spec.title, it) },
                    onDrop = { onDrop(panel.id, it) },
                ) else Modifier,
            )
            val header: @Composable (Modifier) -> Unit = { anchor ->
                DockPanelHeaderBar(title = panel.spec.title, center = panel.spec.headerCenter, modifier = anchor) {
                    panel.spec.toolbar?.let { bar ->
                        CompositionLocalProvider(LocalDockPanelActions provides dockPanelActions(panel, resolved, state)) { bar() }
                    }
                    DockPanelMenu(panel, resolved, state, floating = false)
                    if (panel.spec.policy.closable && !panel.placement.pinned) {
                        DockBarAction(Icons.Filled.Close, LocalDockStrings.current.hide) { state.update { it.visibilityToggled(resolved, panel.id) } }
                    }
                }
            }
            if (panel.placement.pinned) header(dragModifier)
            else DockPanelAnchor(panel, resolved, state, onClick = {}, modifier = dragModifier, content = header)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.fillMaxSize().padding(panel.spec.contentPadding)) { DockPanelContent(panel, resolved, state) }
        }
    }
}

@Composable
internal fun DockPanelContent(
    panel: DockedPanel,
    resolved: List<DockedPanel>,
    state: DockHostState,
    actions: DockPanelActions = dockPanelActions(panel, resolved, state),
) {
    CompositionLocalProvider(LocalDockPanelActions provides actions) { panel.spec.content() }
}

private fun dockPanelActions(panel: DockedPanel, resolved: List<DockedPanel>, state: DockHostState) = DockPanelActions(
    hide = { if (panel.placement.sheet) state.sheetPanel = null else state.update { it.visibilityToggled(resolved, panel.id) } },
    open = { id -> state.show(resolved, id.value) },
    isOpen = { id -> state.isShown(resolved, id.value) },
    toggle = { id ->
        val key = id.value
        val target = resolved.firstOrNull { it.id == key }
        when {
            target?.placement?.sheet == true -> state.sheetPanel = key.takeUnless { state.sheetPanel == it }
            else -> state.update { if (target != null && !target.placement.hidden) it.visibilityToggled(resolved, key) else it.opened(resolved, key) }
        }
    },
    inSheet = panel.placement.sheet,
)

internal fun DockHostState.show(resolved: List<DockedPanel>, id: String) {
    val target = resolved.firstOrNull { it.id == id } ?: return
    if (target.placement.sheet) sheetPanel = id else update { it.opened(resolved, id) }
}

/** Action of a panel button in the [side] strip. In a collapsed edge the button expands the edge. */
internal fun DockHostState.toggleFromRail(panel: DockedPanel, resolved: List<DockedPanel>, side: DockSide, shown: Boolean) {
    if (panel.placement.sheet) sheetPanel = panel.id.takeUnless { it == sheetPanel }
    else update {
        when {
            it.isCollapsed(side) -> it.collapseToggled(side)
            shown -> it.visibilityToggled(resolved, panel.id).railButtonPinned(panel.id)
            else -> it.opened(resolved, panel.id)
        }
    }
}

internal fun DockHostState.isShown(resolved: List<DockedPanel>, id: String) =
    resolved.firstOrNull { it.id == id }?.placement?.let { if (it.sheet) sheetPanel == id else !it.hidden } == true

/** Slide-out panel on the right: the same block with the same menu, just above the whole host. */
@Composable
private fun BoxScope.DockSheet(resolved: List<DockedPanel>, state: DockHostState) {
    val shown = resolved.firstOrNull { it.id == state.sheetPanel && it.placement.sheet }
    if (shown != null) Box(Modifier.matchParentSize().zIndex(17f).background(Color.Black.copy(alpha = .25f)).pointerInput(Unit) {
        detectTapGestures { state.sheetPanel = null }
    })
    AnimatedVisibility(
        shown != null,
        Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = dockBarSize).zIndex(18f),
        enter = slideInHorizontally { it },
        exit = slideOutHorizontally { it },
    ) {
        val panel = remember(shown) { shown } ?: return@AnimatedVisibility
        Surface(Modifier.width(dockSheetWidth).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 12.dp) {
            Column {
                DockPanelHeaderBar(panel.spec.title, panel.spec.headerCenter, Modifier.fillMaxWidth()) {
                    panel.spec.toolbar?.let { bar ->
                        CompositionLocalProvider(LocalDockPanelActions provides dockPanelActions(panel, resolved, state)) { bar() }
                    }
                    DockPanelMenu(panel, resolved, state, floating = false)
                    DockBarAction(Icons.Filled.Close, LocalDockStrings.current.close) { state.sheetPanel = null }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CompositionLocalProvider(LocalDockSide provides DockSide.RIGHT) {
                    Box(Modifier.fillMaxSize().padding(panel.spec.contentPadding)) { DockPanelContent(panel, resolved, state) }
                }
            }
        }
    }
}

/** Pair of outer corners of a horizontal edge; vertical edges have no corners of their own. */
private fun DockSide.corners() = when (this) {
    DockSide.TOP -> DockCorner.TOP_LEFT to DockCorner.TOP_RIGHT
    DockSide.BOTTOM -> DockCorner.BOTTOM_LEFT to DockCorner.BOTTOM_RIGHT
    else -> null
}

/** Both corners of an edge in one control: tapping cycles through the four owner combinations. */
@Composable
private fun DockEdgeCornersToggle(side: DockSide, left: DockCorner, right: DockCorner, state: DockHostState) {
    val ownership = state.layout.cornerOwnership
    val leftOwner = ownership.owner(left)
    val rightOwner = ownership.owner(right)
    val description = LocalDockStrings.current.let { it.corners(it.corner(left).lowercase(), it.owner(leftOwner), it.corner(right).lowercase(), it.owner(rightOwner)) }
    DockTooltip(description) {
        IconButton(onClick = { state.update { it.edgeCornersCycled(left, right) } }, modifier = Modifier.size(dockRailSize)) {
            val outline = MaterialTheme.colorScheme.onSurfaceVariant
            val background = MaterialTheme.colorScheme.surfaceContainerHighest
            val active = MaterialTheme.colorScheme.primary
            Canvas(Modifier.size(dockRailIcon).semantics { contentDescription = description }) {
                val inset = 2.dp.toPx()
                val stroke = 1.5.dp.toPx()
                val origin = Offset(inset, inset)
                val bounds = Size(size.width - inset * 2f, size.height - inset * 2f)
                val far = Offset(origin.x + bounds.width, origin.y + bounds.height)
                val onTop = side == DockSide.TOP
                val bandHeight = bounds.height * .42f
                val bandTop = if (onTop) origin.y else far.y - bandHeight
                val bandBottom = bandTop + bandHeight
                val leftEdge = if (leftOwner == CornerOwner.HORIZONTAL) origin.x else origin.x + bounds.width * .3f
                val rightEdge = if (rightOwner == CornerOwner.HORIZONTAL) far.x else far.x - bounds.width * .3f
                drawRect(background, origin, bounds)
                drawRect(active.copy(alpha = .28f), Offset(leftEdge, bandTop), Size(rightEdge - leftEdge, bandHeight))
                val inner = if (onTop) bandBottom else bandTop
                drawLine(outline, Offset(leftEdge, inner), Offset(rightEdge, inner), stroke)
                if (leftOwner == CornerOwner.VERTICAL) drawLine(outline, Offset(leftEdge, origin.y), Offset(leftEdge, far.y), stroke)
                if (rightOwner == CornerOwner.VERTICAL) drawLine(outline, Offset(rightEdge, origin.y), Offset(rightEdge, far.y), stroke)
                drawRect(outline, origin, bounds, style = Stroke(stroke))
            }
        }
    }
}

/** Owner pair as a two-bit counter: +1 is the "next mode". */
internal fun DockWorkspaceLayout.edgeCornersCycled(left: DockCorner, right: DockCorner): DockWorkspaceLayout {
    fun bit(corner: DockCorner) = if (cornerOwnership.owner(corner) == CornerOwner.VERTICAL) 1 else 0
    val current = bit(left) * 2 + bit(right)
    val next = (current + 1) % 4
    var result = this
    if (next / 2 != current / 2) result = result.cornerToggled(left)
    if (next % 2 != current % 2) result = result.cornerToggled(right)
    return result
}

@Composable
private fun DockPanelMenu(panel: DockedPanel, resolved: List<DockedPanel>, state: DockHostState, floating: Boolean) {
    var open by remember { mutableStateOf(false) }
    Box {
        DockBarAction(Icons.Filled.MoreVert, LocalDockStrings.current.actions) { open = true }
        DockPanelActionsMenu(panel, resolved, state, floating, open) { open = false }
    }
}

/** Panel menu items: the same set of actions as dragging, just by tap. */
@Composable
private fun DockPanelActionsMenu(
    panel: DockedPanel,
    resolved: List<DockedPanel>,
    state: DockHostState,
    floating: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    fun resize(delta: Float) {
        state.update { layout ->
            if (floating) {
                val placement = layout.panels[panel.id] ?: panel.placement
                layout.with(
                    panel.id,
                    placement.copy(
                        width = (placement.width + delta).coerceIn(dockFloatingWidthMin, dockFloatingWidthMax),
                        height = (placement.height + delta).coerceIn(dockFloatingHeightMin, dockFloatingHeightMax),
                    ),
                )
            } else {
                val extent = state.extentOf(panel.placement.side)
                if (extent == null) layout else layout.resized(panel.placement.side, layout.shareOf(panel.placement.side) + delta / extent)
            }
        }
    }
    val currentShare = state.layout.shareOf(panel.placement.side)
    val canGrow = if (floating) panel.placement.width < dockFloatingWidthMax || panel.placement.height < dockFloatingHeightMax else currentShare < dockMaxShare
    val canShrink = if (floating) panel.placement.width > dockFloatingWidthMin || panel.placement.height > dockFloatingHeightMin else currentShare > dockMinShare
    DropdownMenu(expanded, onDismiss) {
        panel.spec.menu?.let {
            it(onDismiss)
            HorizontalDivider()
        }
        val inSheet = panel.placement.sheet
        if (!inSheet) {
            DockMenuItem(LocalDockStrings.current.enlarge, { onDismiss(); resize(dockResizeStep) }, enabled = canGrow)
            DockMenuItem(LocalDockStrings.current.shrink, { onDismiss(); resize(-dockResizeStep) }, enabled = canShrink)
            DockMenuItem(
                if (panel.placement.pinned) LocalDockStrings.current.unpin else LocalDockStrings.current.pin,
                { onDismiss(); state.update { it.panelPinned(resolved, panel.id, !panel.placement.pinned) } },
                leadingIcon = if (panel.placement.pinned) Icons.Outlined.PushPin else Icons.Filled.PushPin,
            )
            if (resolved.allPinned()) DockMenuItem(LocalDockStrings.current.unpinAll, { onDismiss(); state.update { it.pinnedAll(resolved, false) } }, leadingIcon = Icons.Outlined.PushPin)
        }
        HorizontalDivider()
        if (panel.spec.policy.movable) DockSide.entries.filter { it in panel.spec.policy.allowedSides }.forEach { side ->
            DockMenuItem(
                LocalDockStrings.current.side(side),
                { onDismiss(); state.update { it.docked(resolved, panel.id, side) } },
                enabled = resolved.hasRoomOn(side, panel.id),
                selected = !floating && !panel.placement.hidden && side == panel.placement.side,
            )
        }
        if (panel.spec.policy.canSheet) DockMenuItem(
            LocalDockStrings.current.inSheet,
            {
                onDismiss()
                if (!inSheet) {
                    state.update { it.sheetToggled(resolved, panel.id) }
                    state.sheetPanel = panel.id
                }
            },
            selected = inSheet,
        )
        HorizontalDivider()
        when {
            floating -> DockMenuItem(LocalDockStrings.current.dockBack, { onDismiss(); state.update { it.docked(resolved, panel.id, panel.placement.side) } }, enabled = resolved.hasRoomOn(panel.placement.side, panel.id))
            inSheet -> DockMenuItem(
                if (state.sheetPanel == panel.id) LocalDockStrings.current.slideIn else LocalDockStrings.current.slideOut,
                { onDismiss(); state.sheetPanel = panel.id.takeUnless { it == state.sheetPanel } },
            )
            else -> {
                if (panel.spec.policy.closable) DockMenuItem(
                    if (panel.placement.hidden) LocalDockStrings.current.show else LocalDockStrings.current.hide,
                    { onDismiss(); state.update { it.visibilityToggled(resolved, panel.id) } },
                )
                if (panel.spec.policy.movable && panel.spec.policy.floatable) DockMenuItem(
                    LocalDockStrings.current.detach,
                    { onDismiss(); state.update { it.floated(resolved, panel.id, panel.placement.x, panel.placement.y) } },
                    leadingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                )
                DockMenuItem(
                    if (state.layout.isCollapsed(panel.placement.side)) LocalDockStrings.current.expandEdge else LocalDockStrings.current.collapseEdge,
                    { onDismiss(); state.update { it.collapseToggled(panel.placement.side) } },
                )
            }
        }
        DockMenuItem(LocalDockStrings.current.reset, { onDismiss(); state.reset() })
    }
}

/** Header or strip button: tap runs its own action, long press or right click opens the panel menu. */
@Composable
private fun DockPanelAnchor(
    panel: DockedPanel,
    resolved: List<DockedPanel>,
    state: DockHostState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        content(
            modifier
                .combinedClickable(onClick = onClick, onLongClick = { open = true })
                .pointerInput(panel.id) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                event.changes.forEach { it.consume() }
                                open = true
                            }
                        }
                    }
                },
        )
        DockPanelActionsMenu(panel, resolved, state, floating = false, expanded = open) { open = false }
    }
}

/** Floating panel window inside the host: the header drags it, the bottom-right corner resizes it. */
@Composable
private fun DockFloatingWindow(
    panel: DockedPanel,
    resolved: List<DockedPanel>,
    state: DockHostState,
    hostSize: IntSize,
    densityScale: Float,
    rootCoords: LayoutCoordinates?,
    onDragMove: (String, String, Offset) -> Unit,
    onDrop: (String, Offset) -> Unit,
) {
    val density = LocalDensity.current
    val place = panel.placement
    val hostWidthDp = if (hostSize.width > 0) hostSize.width / densityScale else Float.MAX_VALUE
    val hostHeightDp = if (hostSize.height > 0) hostSize.height / densityScale else Float.MAX_VALUE
    val x = place.x.coerceIn(0f, (hostWidthDp - 80f).coerceAtLeast(0f))
    val y = place.y.coerceIn(0f, (hostHeightDp - 40f).coerceAtLeast(0f))
    var dragGrabOffset by remember(panel.id) { mutableStateOf<Offset?>(null) }

    Surface(
        Modifier.offset(x.dp, y.dp).width(place.width.dp).height(place.height.dp).zIndex(10f),
        shape = dockPanelShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 12.dp,
    ) {
        Column(Modifier.fillMaxSize()) {
            DockPanelHeaderBar(
                title = panel.spec.title,
                center = panel.spec.headerCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .dockPanelDragSource(
                        panel = panel,
                        rootCoords = rootCoords,
                        onDragMove = { pointer ->
                            onDragMove(panel.id, panel.spec.title, pointer)
                            val grab = dragGrabOffset ?: Offset(pointer.x - x * densityScale, pointer.y - y * densityScale).also { dragGrabOffset = it }
                            state.update(save = false) {
                                it.with(
                                    panel.id,
                                    place.copy(
                                        x = with(density) { (pointer.x - grab.x).toDp().value },
                                        y = with(density) { (pointer.y - grab.y).toDp().value },
                                    ),
                                )
                            }
                        },
                        onDrop = { pointer ->
                            dragGrabOffset = null
                            onDrop(panel.id, pointer)
                        },
                    ),
            ) {
                panel.spec.toolbar?.let { bar ->
                    CompositionLocalProvider(LocalDockPanelActions provides dockPanelActions(panel, resolved, state)) { bar() }
                }
                DockPanelMenu(panel, resolved, state, floating = true)
                if (!place.pinned) DockBarAction(Icons.Filled.Close, LocalDockStrings.current.dockBack, enabled = resolved.hasRoomOn(place.side, panel.id)) {
                    state.update { it.docked(resolved, panel.id, place.side) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().padding(panel.spec.contentPadding)) {
                    CompositionLocalProvider(LocalDockSide provides place.side) { DockPanelContent(panel, resolved, state) }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .pointerHoverIcon(dockResizePointer(DockResizeAxis.DIAGONAL))
                        .pointerInput(panel.id) {
                            detectDragGestures(
                                onDragEnd = { state.commit() },
                                onDragCancel = { state.commit() },
                                onDrag = { change, amount ->
                                    change.consume()
                                    val dx = with(density) { amount.x.toDp().value }
                                    val dy = with(density) { amount.y.toDp().value }
                                    state.update(save = false) { current ->
                                        val now = current.panels[panel.id] ?: place
                                        current.with(
                                            panel.id,
                                            now.copy(
                                                width = (now.width + dx).coerceIn(dockFloatingWidthMin, dockFloatingWidthMax),
                                                height = (now.height + dy).coerceIn(dockFloatingHeightMin, dockFloatingHeightMax),
                                            ),
                                        )
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.OpenInFull, LocalDockStrings.current.resizeWindow, Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Any element as a panel drag handle. Reports position in host coordinates rather than its own
 * element's: otherwise the target would be computed from the header, which itself moves with the gesture.
 */
@Composable
private fun Modifier.dockPanelDragSource(
    panel: DockedPanel,
    rootCoords: LayoutCoordinates?,
    onDragMove: (Offset) -> Unit,
    onDrop: (Offset) -> Unit,
): Modifier {
    if (panel.placement.pinned) return this
    var self by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pointer by remember { mutableStateOf(Offset.Zero) }
    fun toHost(local: Offset): Offset {
        val root = rootCoords
        val source = self
        return if (root != null && source != null) root.localPositionOf(source, local) else local
    }
    return this
        .onGloballyPositioned { self = it }
        .pointerInput(panel.id, rootCoords) {
            detectDragGestures(
                onDragStart = { local -> pointer = toHost(local); onDragMove(pointer) },
                onDrag = { change, _ ->
                    change.consume()
                    pointer = toHost(change.position)
                    onDragMove(pointer)
                },
                onDragEnd = { onDrop(pointer) },
                onDragCancel = { onDrop(pointer) },
            )
        }
}

/** Compact single-line text field for the catalog search. */
@Composable
private fun DockSearchField(label: String, value: String, modifier: Modifier, onValueChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
        ) { input ->
            Box(
                Modifier.border(1.dp, colors.outline, MaterialTheme.shapes.extraSmall).heightIn(min = dockControlHeight).padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) { input() }
        }
    }
}
