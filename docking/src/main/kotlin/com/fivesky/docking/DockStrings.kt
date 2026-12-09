package com.fivesky.docking

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Every text the dock host shows. English by default; provide your own through [LocalDockStrings]:
 * `CompositionLocalProvider(LocalDockStrings provides DockStrings.Ukrainian) { DockHost(...) }`.
 */
@Immutable
data class DockStrings(
    val left: String = "Left",
    val right: String = "Right",
    val top: String = "Top",
    val bottom: String = "Bottom",
    val center: String = "Center",
    val horizontal: String = "horizontal",
    val vertical: String = "vertical",
    val topLeft: String = "Top-left",
    val topRight: String = "Top-right",
    val bottomLeft: String = "Bottom-left",
    val bottomRight: String = "Bottom-right",
    val expand: (edge: String) -> String = { "Expand $it" },
    val collapse: (edge: String) -> String = { "Collapse $it" },
    val unpinBlocks: String = "Unpin blocks",
    val pinAll: String = "Pin all blocks",
    val available: String = "Available blocks",
    val search: (found: Int) -> String = { "Search: $it" },
    val inRail: String = "Button in rail",
    val resizeArea: (edge: String) -> String = { "Resize $it area" },
    val resizeNeighbours: String = "Resize neighbouring blocks",
    val hide: String = "Hide to rail",
    val close: String = "Close",
    val corners: (leftCorner: String, leftOwner: String, rightCorner: String, rightOwner: String) -> String =
        { lc, lo, rc, ro -> "Edge corners: $lc — $lo zone, $rc — $ro zone" },
    val actions: String = "Block actions",
    val enlarge: String = "Enlarge block",
    val shrink: String = "Shrink block",
    val unpin: String = "Unpin block",
    val pin: String = "Pin block",
    val unpinAll: String = "Unpin all blocks",
    val inSheet: String = "In slide-out panel",
    val dockBack: String = "Dock back",
    val slideIn: String = "Slide in",
    val slideOut: String = "Slide out",
    val show: String = "Show block",
    val detach: String = "Detach to window",
    val expandEdge: String = "Expand edge",
    val collapseEdge: String = "Collapse edge",
    val reset: String = "Reset layout",
    val resizeWindow: String = "Resize window",
) {
    fun side(side: DockSide) = when (side) {
        DockSide.LEFT -> left
        DockSide.RIGHT -> right
        DockSide.TOP -> top
        DockSide.BOTTOM -> bottom
        DockSide.CENTER -> center
    }

    internal fun owner(owner: CornerOwner) = if (owner == CornerOwner.HORIZONTAL) horizontal else vertical

    internal fun corner(corner: DockCorner) = when (corner) {
        DockCorner.TOP_LEFT -> topLeft
        DockCorner.TOP_RIGHT -> topRight
        DockCorner.BOTTOM_LEFT -> bottomLeft
        DockCorner.BOTTOM_RIGHT -> bottomRight
    }

    companion object {
        val English = DockStrings()

        val Ukrainian = DockStrings(
            left = "Ліворуч",
            right = "Праворуч",
            top = "Вгорі",
            bottom = "Внизу",
            center = "У центрі",
            horizontal = "горизонтальна",
            vertical = "вертикальна",
            topLeft = "Вгорі ліворуч",
            topRight = "Вгорі праворуч",
            bottomLeft = "Внизу ліворуч",
            bottomRight = "Внизу праворуч",
            expand = { "Розгорнути край: $it" },
            collapse = { "Згорнути край: $it" },
            unpinBlocks = "Відкріпити блоки",
            pinAll = "Закріпити всі блоки",
            available = "Доступні блоки",
            search = { "Пошук: $it" },
            inRail = "Кнопка на панелі",
            resizeArea = { "Змінити розмір зони: $it" },
            resizeNeighbours = "Змінити розмір сусідніх блоків",
            hide = "Сховати на панель",
            close = "Закрити",
            corners = { lc, lo, rc, ro -> "Кути краю: $lc — $lo зона, $rc — $ro зона" },
            actions = "Дії з блоком",
            enlarge = "Збільшити блок",
            shrink = "Зменшити блок",
            unpin = "Відкріпити блок",
            pin = "Закріпити блок",
            unpinAll = "Відкріпити всі блоки",
            inSheet = "У висувній панелі",
            dockBack = "Повернути на місце",
            slideIn = "Засунути",
            slideOut = "Висунути",
            show = "Показати блок",
            detach = "Відкріпити в окреме вікно",
            expandEdge = "Розгорнути край",
            collapseEdge = "Згорнути край",
            reset = "Скинути розташування",
            resizeWindow = "Змінити розмір вікна",
        )
    }
}

val LocalDockStrings = staticCompositionLocalOf { DockStrings.English }
