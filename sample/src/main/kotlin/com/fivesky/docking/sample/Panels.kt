package com.fivesky.docking.sample

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fivesky.docking.DockBarAction
import com.fivesky.docking.DockWorkspaceLayout
import kotlinx.serialization.json.Json

/** Everything the demo panels share: open file, caret, search query, log, theme. */
@Stable
class IdeState {
    var current by mutableStateOf(sampleFiles[0])
        private set
    var caretLine by mutableStateOf(24)
        private set
    var query by mutableStateOf("DockPanelSpec")
    var dark by mutableStateOf(true)
    val log = mutableStateListOf<LogLine>().apply { addAll(sampleLog) }

    fun open(file: SourceFile, line: Int = 1) {
        current = file
        caretLine = line
    }
}

// ---------------------------------------------------------------- shared rows

/** One row of any demo list: tree, outline, changes, problems, results. Selected rows get the accent container. */
@Composable
fun ListRow(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    indent: Dp = 0.dp,
    icon: ImageVector? = null,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 8.dp + indent, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, null, Modifier.size(16.dp), tint = if (selected) colors.onPrimaryContainer else iconTint) }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
        trailing?.invoke(this)
    }
}

@Composable
private fun RowText(text: String, modifier: Modifier = Modifier, secondary: Boolean = false, selected: Boolean = false) = Text(
    text,
    modifier,
    style = if (secondary) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
    color = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        secondary -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    },
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

private val keywords = setOf(
    "package", "import", "enum", "class", "interface", "override", "val", "var", "fun", "private",
    "return", "if", "else", "when", "object", "data", "null", "true", "false", "plugins", "dependencies",
)
private val token = Regex("""//.*|"(?:\\.|[^"\\])*"|\b\d+(?:\.\d+)?f?\b|[A-Za-z_][A-Za-z0-9_]*""")

/** Tiny Kotlin/JSON highlighter: enough for a demo, not a lexer. */
private fun highlight(line: String, c: CodeColors): AnnotatedString = buildAnnotatedString {
    var last = 0
    token.findAll(line).forEach { match ->
        append(line.substring(last, match.range.first))
        val text = match.value
        val color = when {
            text.startsWith("//") -> c.comment
            text.startsWith("\"") -> c.string
            text[0].isDigit() -> c.number
            text in keywords -> c.keyword
            text[0].isUpperCase() -> c.type
            else -> null
        }
        if (color != null) withStyle(SpanStyle(color = color)) { append(text) } else append(text)
        last = match.range.last + 1
    }
    append(line.substring(last))
}

// ---------------------------------------------------------------- editor (host center)

@Composable
fun Editor(ide: IdeState) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.surfaceContainerLowest)) {
        Row(
            Modifier.fillMaxWidth().height(36.dp).background(colors.surfaceContainerLow),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f).fillMaxHeight()) {
                sampleFiles.forEach { file -> EditorTab(file, selected = file == ide.current) { ide.open(file) } }
            }
            DockBarAction(
                if (ide.dark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                if (ide.dark) "Light theme" else "Dark theme",
            ) { ide.dark = !ide.dark }
            Box(Modifier.width(8.dp))
        }
        HorizontalDivider(color = colors.outlineVariant)
        Text(
            ide.current.path.replace("/", "  ›  "),
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
        CodeView(ide.current.text, ide.caretLine, Modifier.weight(1f))
    }
}

@Composable
private fun EditorTab(file: SourceFile, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.width(IntrinsicSize.Max).fillMaxHeight().clickable(onClick = onClick).background(if (selected) colors.surfaceContainerLowest else colors.surfaceContainerLow)) {
        Row(
            Modifier.weight(1f).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (file.name.endsWith(".kts")) Icons.Outlined.Description else Icons.Outlined.Code, null, Modifier.size(14.dp), tint = if (selected) colors.primary else colors.onSurfaceVariant)
            Text(file.name, style = MaterialTheme.typography.labelMedium, color = if (selected) colors.onSurface else colors.onSurfaceVariant)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) colors.primary else colors.surfaceContainerLow))
    }
}

@Composable
private fun CodeView(text: String, caretLine: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val code = LocalCodeColors.current
    val lines = remember(text, code) { text.lines().map { highlight(it, code) } }
    val vertical = rememberLazyListState()
    LaunchedEffect(text, caretLine) { vertical.animateScrollToItem((caretLine - 6).coerceAtLeast(0)) }
    Box(modifier.fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), state = vertical) {
            itemsIndexed(lines, key = { index, _ -> index }) { index, line ->
                val current = index + 1 == caretLine
                Row(
                    Modifier.fillMaxWidth().background(if (current) colors.surfaceContainerHigh else colors.surfaceContainerLowest),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}",
                        Modifier.width(52.dp).padding(end = 16.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
                        color = if (current) colors.onSurface else colors.outline,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    )
                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily, lineHeight = MaterialTheme.typography.bodyMedium.lineHeight), color = colors.onSurface, softWrap = false)
                }
            }
        }
        VerticalScrollbar(rememberScrollbarAdapter(vertical), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

// ---------------------------------------------------------------- panels

@Composable
fun ExplorerPanel(ide: IdeState) = LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp)) {
    items(sampleTree, key = { it.depth.toString() + it.label }) { row ->
        val folder = row.file == null && !row.label.contains('.')
        val selected = row.file == ide.current
        ListRow(
            onClick = row.file?.let { { ide.open(it) } },
            selected = selected,
            indent = 14.dp * row.depth,
            icon = when {
                folder -> Icons.Outlined.Folder
                row.label.endsWith(".kt") -> Icons.Outlined.Code
                else -> Icons.Outlined.Description
            },
            iconTint = if (folder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        ) { RowText(row.label, selected = selected) }
    }
}

private val declaration = Regex("""^\s*(?:private |override )*(enum class|class|interface|fun|val)\s+([A-Za-z_]\w*)""")

@Composable
fun StructurePanel(ide: IdeState) {
    val items = remember(ide.current) {
        ide.current.text.lines().mapIndexedNotNull { index, line ->
            declaration.find(line)?.let { Triple(it.groupValues[1], it.groupValues[2], index + 1) }
        }
    }
    if (items.isEmpty()) {
        RowText("No declarations in ${ide.current.name}", Modifier.padding(8.dp), secondary = true)
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        items(items, key = { it.third }) { (kind, name, line) ->
            ListRow(
                onClick = { ide.open(ide.current, line) },
                selected = line == ide.caretLine,
                icon = when (kind) {
                    "fun" -> Icons.Outlined.Functions
                    "val" -> Icons.Outlined.DataObject
                    else -> Icons.Outlined.Category
                },
                trailing = { RowText(":$line", secondary = true) },
            ) { RowText(name, selected = line == ide.caretLine) }
        }
    }
}

@Composable
fun ChangesPanel(ide: IdeState) {
    val code = LocalCodeColors.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        items(sampleChanges, key = { it.folder + it.file }) { change ->
            val file = sampleFiles.firstOrNull { it.name == change.file }
            ListRow(
                onClick = file?.let { { ide.open(it) } },
                icon = Icons.Outlined.Code,
                trailing = {
                    Text("+${change.added}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = code.added)
                    Text("-${change.removed}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily), color = code.removed)
                },
            ) {
                RowText(change.file)
                RowText(change.folder, Modifier.weight(1f, fill = false), secondary = true)
            }
        }
    }
}

@Composable
fun TerminalPanel(ide: IdeState) {
    val colors = MaterialTheme.colorScheme
    if (ide.log.isEmpty()) {
        RowText("Output cleared. Run the build again from the toolbar.", Modifier.padding(8.dp), secondary = true)
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
        itemsIndexed(ide.log, key = { index, _ -> index }) { _, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(line.time, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = colors.outline)
                Text(
                    line.text,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = MonoFamily,
                        fontWeight = if (line.kind == LogKind.SUCCESS) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = when (line.kind) {
                        LogKind.TASK -> colors.onSurface
                        LogKind.INFO -> colors.onSurfaceVariant
                        LogKind.SUCCESS -> colors.primary
                    },
                    softWrap = false,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ProblemsPanel(ide: IdeState) {
    val code = LocalCodeColors.current
    LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        items(sampleProblems, key = { it.file + it.line }) { problem ->
            val file = sampleFiles.first { it.name == problem.file }
            ListRow(
                onClick = { ide.open(file, problem.line) },
                icon = Icons.Outlined.WarningAmber,
                iconTint = code.warning,
                trailing = { RowText("${problem.file}:${problem.line}", secondary = true) },
            ) { RowText(problem.message) }
        }
    }
}

private val prettyJson = Json { prettyPrint = true }

/** The live, persisted layout: watch it change while you drag panels around. */
@Composable
fun LayoutPanel(layout: DockWorkspaceLayout) {
    val code = LocalCodeColors.current
    val text = remember(layout, code) {
        prettyJson.encodeToString(DockWorkspaceLayout.serializer(), layout).lines().map { highlight(it, code) }
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 4.dp, end = 12.dp)) {
            text.forEach { Text(it, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily), color = MaterialTheme.colorScheme.onSurface, softWrap = false) }
        }
        VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

@Composable
fun FindPanel(ide: IdeState) {
    val colors = MaterialTheme.colorScheme
    val query = ide.query.trim()
    val results = remember(query) {
        if (query.isEmpty()) emptyList()
        else sampleFiles.flatMap { file ->
            file.text.lines().mapIndexedNotNull { index, line -> if (line.contains(query, ignoreCase = true)) Triple(file, index + 1, line.trim()) else null }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            ide.query,
            { ide.query = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface, fontFamily = MonoFamily),
            cursorBrush = SolidColor(colors.primary),
        ) { field ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 32.dp).border(1.dp, colors.primary, MaterialTheme.shapes.extraSmall).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, "Search", Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                Box(Modifier.weight(1f)) { field() }
                Text("${results.size} matches", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            items(results, key = { it.first.path + it.second }) { (file, line, text) ->
                ListRow(
                    onClick = { ide.open(file, line) },
                    selected = file == ide.current && line == ide.caretLine,
                    trailing = { RowText("${file.name}:$line", secondary = true) },
                ) {
                    Text(
                        matchHighlight(text, query, colors.primary),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFamily),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun matchHighlight(text: String, query: String, accent: androidx.compose.ui.graphics.Color) = buildAnnotatedString {
    val start = text.indexOf(query, ignoreCase = true)
    if (start < 0) { append(text); return@buildAnnotatedString }
    append(text.substring(0, start))
    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(text.substring(start, start + query.length)) }
    append(text.substring(start + query.length))
}

private val gestures = listOf(
    Icons.Outlined.OpenWith to "Drag a panel header onto another edge. The highlighted zone shows where it lands.",
    Icons.Outlined.PictureInPicture to "Drop it outside every zone to float it as a window. Its corner resizes it.",
    Icons.Outlined.Mouse to "Right-click a header or a rail button for the panel menu.",
    Icons.Outlined.SwapHoriz to "Drag the border of an edge, or the line between two panels, to resize.",
    Icons.Outlined.PushPin to "Pin all from the left rail. Rails then slide out when the mouse reaches the window edge.",
)

@Composable
fun HelpPanel() = Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(4.dp)) {
    Text("Every change is saved and restored on the next launch.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    gestures.forEach { (icon, text) ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
