/**
 * Plugin: SVG-Studio – Reiter Farben (alle Farben, überall ersetzen) und Struktur (Elementbaum, Attribute bearbeiten,
 * Elemente löschen) sowie die XML-Hervorhebung des Code-Reiters.
 */
package com.codeforge.plugin.svgtools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Farben der XML-Hervorhebung. */
@Immutable
data class XmlColors(val tag: Color, val attr: Color, val value: Color, val comment: Color, val text: Color)

/** XML-Hervorhebung (Tags, Attribute, Werte, Kommentare); sehr große Texte bleiben ungefärbt. */
class XmlHighlight(private val colors: XmlColors) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.length > MAX_HIGHLIGHT) return TransformedText(text, OffsetMapping.Identity)
        val source = text.text
        val styled = buildAnnotatedString {
            append(source)
            TOKEN.findAll(source).forEach { m ->
                val style = when {
                    m.groups[COMMENT] != null -> colors.comment
                    m.groups[TAG] != null -> colors.tag
                    m.groups[ATTR] != null -> colors.attr
                    else -> colors.value
                }
                addStyle(SpanStyle(color = style), m.range.first, m.range.last + 1)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean = other is XmlHighlight && other.colors == colors

    override fun hashCode(): Int = colors.hashCode()

    private companion object {
        val TOKEN = Regex("""(<!--.*?-->)|(</?[\w:.-]+|/?>|<\?[\w-]+|\?>)|([\w:.-]+)(?=\s*=)|("[^"]*"|'[^']*')""", RegexOption.DOT_MATCHES_ALL)
        const val COMMENT = 1
        const val TAG = 2
        const val ATTR = 3
        const val MAX_HIGHLIGHT = 60_000
    }
}

/** Alle Farben der Grafik; Antippen ersetzt eine Farbe überall. */
@Composable
fun SvgColorsPane(text: String, session: SvgSession, modifier: Modifier = Modifier) {
    val uses = remember(text) { SvgColors.list(text) }
    var editing by remember { mutableStateOf<ColorUse?>(null) }
    if (uses.isEmpty()) {
        CfEmptyState(title = "Keine Farben gefunden", message = "fill, stroke und stop-color mit festen Farben erscheinen hier.", icon = Icons.Filled.Palette, modifier = modifier)
        return
    }
    LazyColumn(modifier.fillMaxSize()) {
        item { CfSectionHeader("${uses.size} Farben · Antippen zum Ersetzen") }
        items(uses, key = { it.argb }) { use ->
            CfListRow(
                title = SvgColors.toHex(use.argb),
                subtitle = "${use.count}× · ${use.sample}",
                leading = { Swatch(Color(use.argb), 32) },
                onClick = { editing = use },
            )
        }
    }
    editing?.let { use ->
        ColorDialog(initial = use.argb, onDismiss = { editing = null }) { replacement ->
            editing = null
            session.transform({ _, _ -> "${SvgColors.toHex(use.argb)} → ${SvgColors.toHex(replacement)} (${use.count}×)" }) {
                SvgColors.replace(it, use.argb, replacement)
            }
        }
    }
}

@Composable
private fun Swatch(color: Color, sizeDp: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(sizeDp.dp).background(color, RoundedCornerShape(8.dp)).border(1.dp, CfColors.border, RoundedCornerShape(8.dp)),
    )
}

/** Farbwähler: Hex-Feld, RGB-Regler und Palette. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorDialog(
    initial: Int,
    onDismiss: () -> Unit,
    title: String = "Farbe ersetzen",
    confirmLabel: String = "Ersetzen",
    onNone: (() -> Unit)? = null,
    onApply: (Int) -> Unit,
) {
    var argb by remember { mutableStateOf(initial) }
    var hex by remember { mutableStateOf(SvgColors.toHex(initial)) }
    fun set(value: Int) {
        argb = value
        hex = SvgColors.toHex(value)
    }
    CfDialog(title = title, confirmLabel = confirmLabel, onConfirm = { onApply(argb) }, onDismiss = onDismiss, dismissLabel = "Abbrechen") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                Swatch(Color(initial), 40)
                Text("→", color = CfColors.textSecondary)
                Swatch(Color(argb), 40)
            }
            OutlinedTextField(
                value = hex,
                onValueChange = { v ->
                    hex = v
                    SvgColors.parse(v)?.let { argb = it }
                },
                singleLine = true,
                label = { Text("Hex oder rgb()") },
                shape = MaterialTheme.shapes.small,
            )
            listOf("R" to RED, "G" to GREEN, "B" to BLUE).forEach { (label, shift) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary, modifier = Modifier.padding(end = CfSpace.S))
                    Slider(
                        value = ((argb shr shift) and BYTE).toFloat(),
                        onValueChange = { v -> set((argb and (BYTE shl shift).inv()) or (v.toInt().coerceIn(0, BYTE) shl shift)) },
                        valueRange = 0f..BYTE.toFloat(),
                    )
                }
            }
            onNone?.let { none -> TextButton(onClick = none) { Text("Keine (none)") } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PALETTE.forEach { c ->
                    val value = OPAQUE or c
                    Swatch(Color(value), 28, Modifier.clickable { set((argb and ALPHA_MASK) or (value and RGB_MASK)) })
                }
            }
        }
    }
}

/** Elementbaum; Antippen öffnet die Attribute. */
@Composable
fun SvgStructurePane(text: String, nodes: List<SvgNode>, session: SvgSession, modifier: Modifier = Modifier) {
    var selected by remember { mutableStateOf<Int?>(null) }
    if (nodes.isEmpty()) {
        CfEmptyState(title = "Kein <svg>-Element", message = "Der Quelltext enthält kein lesbares SVG.", modifier = modifier)
        return
    }
    LazyColumn(modifier.fillMaxSize()) {
        itemsIndexed(nodes, key = { _, n -> n.start }) { index, node ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { selected = index }
                    .padding(start = CfSpace.M + (node.depth * INDENT_DP).dp, end = CfSpace.M),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            ) {
                CfBadge(node.tag, if (node.children.isEmpty()) CfColors.blueprint else CfColors.brand)
                Text(
                    summary(node),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    selected?.let { nodes.getOrNull(it) }?.let { node ->
        AttributeDialog(
            node = node,
            onDismiss = { selected = null },
            onApply = { values ->
                selected = null
                session.transform { SvgEdits.setAttributes(it, node, values) }
            },
            onDelete = if (node.depth == 0) null else {
                {
                    selected = null
                    session.transform({ _, _ -> "<${node.tag}> gelöscht" }) { SvgEdits.delete(it, node) }
                }
            },
        )
    }
}

@Composable
private fun AttributeDialog(node: SvgNode, onDismiss: () -> Unit, onApply: (Map<String, String>) -> Unit, onDelete: (() -> Unit)?) {
    val values = remember(node) { mutableStateListOf(*node.attrs.map { it.name to it.value }.toTypedArray()) }
    var newName by remember { mutableStateOf("") }
    var newValue by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    CfDialog(
        title = "<${node.tag}>",
        confirmLabel = "Übernehmen",
        onConfirm = {
            val map = values.toMap().toMutableMap()
            if (newName.isNotBlank() && newValue.isNotEmpty()) map[newName.trim()] = newValue
            onApply(map)
        },
        onDismiss = onDismiss,
        dismissLabel = "Abbrechen",
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            values.forEachIndexed { i, (name, value) ->
                OutlinedTextField(
                    value = value,
                    onValueChange = { values[i] = name to it },
                    label = { Text(name) },
                    shape = MaterialTheme.shapes.small,
                    maxLines = if (name == "d" || name == "style" || name == "points") MULTI_LINES else 1,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text("Leerer Wert entfernt das Attribut.", style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                OutlinedTextField(newName, { newName = it }, label = { Text("Neues Attribut") }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f))
                OutlinedTextField(newValue, { newValue = it }, label = { Text("Wert") }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f))
            }
            onDelete?.let {
                TextButton(onClick = { confirmDelete = true }) {
                    androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = null, tint = CfColors.error)
                    Text("Element löschen", color = CfColors.error, modifier = Modifier.padding(start = CfSpace.S))
                }
            }
        }
    }
    if (confirmDelete && onDelete != null) {
        CfDialog(
            title = "<${node.tag}> löschen?",
            confirmLabel = "Löschen",
            onConfirm = onDelete,
            onDismiss = { confirmDelete = false },
            dismissLabel = "Abbrechen",
            destructive = true,
        ) { Text("Das Element und alles darin wird entfernt. Rückgängig ist möglich.") }
    }
}

private fun summary(node: SvgNode): String {
    val keys = listOf("id", "class", "d", "fill", "stroke", "transform", "x", "y", "width", "height", "cx", "cy", "r", "points")
    return keys.mapNotNull { k -> node[k]?.let { "$k=${it.take(SUMMARY_VALUE)}" } }.joinToString(" ")
}

private val PALETTE = listOf(
    0x000000, 0x424242, 0x9E9E9E, 0xFFFFFF, 0xF44336, 0xE91E63, 0x9C27B0, 0x673AB7, 0x3F51B5, 0x2196F3,
    0x03A9F4, 0x00BCD4, 0x009688, 0x4CAF50, 0x8BC34A, 0xCDDC39, 0xFFEB3B, 0xFFC107, 0xFF9800, 0xFF5722, 0x795548, 0x3DDC84,
)
private const val OPAQUE = -0x1000000
private const val ALPHA_MASK = -0x1000000
private const val RGB_MASK = 0xFFFFFF
private const val BYTE = 0xFF
private const val RED = 16
private const val GREEN = 8
private const val BLUE = 0
private const val INDENT_DP = 14
private const val SUMMARY_VALUE = 24
private const val MULTI_LINES = 4
