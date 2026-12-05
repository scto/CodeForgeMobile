/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Symbolleiste über der Bildschirmtastatur zur schnellen Eingabe von Programmiersymbolen
 * (z. B. Klammern, Semikolons, Operatoren, Tabulator), optimiert für mobile Tastaturen.
 */
package com.codeforge.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.domain.editor.SymbolBarAction
import com.codeforge.core.domain.editor.SymbolBarConfig
import com.codeforge.core.domain.editor.SymbolBarEntry
import com.codeforge.core.domain.editor.SymbolEntryKind
import com.codeforge.core.ui.symbolActionIcon
import com.codeforge.core.ui.symbolActionLabelRes

/** Taste der Symbolleiste. */
data class EditorSymbolItem(
    val display: String,
    val insert: String = display,
    val isAction: Boolean = false
)

/** Symbolvorgaben je Sprache. */
object EditorSymbolPresets {

    /** Allgemeine Symbole. */
    val GENERAL_SYMBOLS: List<EditorSymbolItem> = listOf(
        EditorSymbolItem(display = "Tab", insert = "\t", isAction = true),
        EditorSymbolItem(display = "->"),
        EditorSymbolItem(display = "{"),
        EditorSymbolItem(display = "}"),
        EditorSymbolItem(display = "("),
        EditorSymbolItem(display = ")"),
        EditorSymbolItem(display = "["),
        EditorSymbolItem(display = "]"),
        EditorSymbolItem(display = "<"),
        EditorSymbolItem(display = ">"),
        EditorSymbolItem(display = ";"),
        EditorSymbolItem(display = ","),
        EditorSymbolItem(display = "."),
        EditorSymbolItem(display = "\""),
        EditorSymbolItem(display = "'"),
        EditorSymbolItem(display = ":"),
        EditorSymbolItem(display = "="),
        EditorSymbolItem(display = "+"),
        EditorSymbolItem(display = "-"),
        EditorSymbolItem(display = "*"),
        EditorSymbolItem(display = "/"),
        EditorSymbolItem(display = "!"),
        EditorSymbolItem(display = "?"),
        EditorSymbolItem(display = "&"),
        EditorSymbolItem(display = "|"),
        EditorSymbolItem(display = "_")
    )

    /** Symbole für Kotlin/Java. */
    val KOTLIN_JAVA_SYMBOLS: List<EditorSymbolItem> = listOf(
        EditorSymbolItem(display = "Tab", insert = "\t", isAction = true),
        EditorSymbolItem(display = "{"),
        EditorSymbolItem(display = "}"),
        EditorSymbolItem(display = "("),
        EditorSymbolItem(display = ")"),
        EditorSymbolItem(display = ";"),
        EditorSymbolItem(display = "="),
        EditorSymbolItem(display = "->"),
        EditorSymbolItem(display = "=>"),
        EditorSymbolItem(display = "=="),
        EditorSymbolItem(display = "!="),
        EditorSymbolItem(display = ">"),
        EditorSymbolItem(display = "<"),
        EditorSymbolItem(display = "\""),
        EditorSymbolItem(display = "'"),
        EditorSymbolItem(display = ":"),
        EditorSymbolItem(display = "["),
        EditorSymbolItem(display = "]"),
        EditorSymbolItem(display = "+"),
        EditorSymbolItem(display = "-"),
        EditorSymbolItem(display = "*"),
        EditorSymbolItem(display = "/"),
        EditorSymbolItem(display = "\\"),
        EditorSymbolItem(display = "_"),
        EditorSymbolItem(display = "|"),
        EditorSymbolItem(display = "&"),
        EditorSymbolItem(display = "!"),
        EditorSymbolItem(display = "?"),
        EditorSymbolItem(display = "$"),
        EditorSymbolItem(display = "%")
    )

    /** Symbole für Python. */
    val PYTHON_SYMBOLS: List<EditorSymbolItem> = listOf(
        EditorSymbolItem(display = "Tab", insert = "\t", isAction = true),
        EditorSymbolItem(display = ":"),
        EditorSymbolItem(display = "("),
        EditorSymbolItem(display = ")"),
        EditorSymbolItem(display = "["),
        EditorSymbolItem(display = "]"),
        EditorSymbolItem(display = "{"),
        EditorSymbolItem(display = "}"),
        EditorSymbolItem(display = "="),
        EditorSymbolItem(display = "=="),
        EditorSymbolItem(display = "!="),
        EditorSymbolItem(display = "\""),
        EditorSymbolItem(display = "'"),
        EditorSymbolItem(display = "#"),
        EditorSymbolItem(display = "+"),
        EditorSymbolItem(display = "-"),
        EditorSymbolItem(display = "*"),
        EditorSymbolItem(display = "/"),
        EditorSymbolItem(display = "%"),
        EditorSymbolItem(display = ">"),
        EditorSymbolItem(display = "<")
    )

    /** Symbole für XML/HTML. */
    val XML_HTML_SYMBOLS: List<EditorSymbolItem> = listOf(
        EditorSymbolItem(display = "Tab", insert = "\t", isAction = true),
        EditorSymbolItem(display = "<"),
        EditorSymbolItem(display = ">"),
        EditorSymbolItem(display = "</"),
        EditorSymbolItem(display = "/>"),
        EditorSymbolItem(display = "="),
        EditorSymbolItem(display = "\""),
        EditorSymbolItem(display = "'"),
        EditorSymbolItem(display = "!"),
        EditorSymbolItem(display = "-"),
        EditorSymbolItem(display = "/"),
        EditorSymbolItem(display = ":"),
        EditorSymbolItem(display = "["),
        EditorSymbolItem(display = "]"),
        EditorSymbolItem(display = "#")
    )

    /** Symbole für Shell. */
    val BASH_SYMBOLS: List<EditorSymbolItem> = listOf(
        EditorSymbolItem(display = "Tab", insert = "\t", isAction = true),
        EditorSymbolItem(display = "$"),
        EditorSymbolItem(display = "{"),
        EditorSymbolItem(display = "}"),
        EditorSymbolItem(display = "("),
        EditorSymbolItem(display = ")"),
        EditorSymbolItem(display = "["),
        EditorSymbolItem(display = "]"),
        EditorSymbolItem(display = "|"),
        EditorSymbolItem(display = ">"),
        EditorSymbolItem(display = "<"),
        EditorSymbolItem(display = "&"),
        EditorSymbolItem(display = ";"),
        EditorSymbolItem(display = "\""),
        EditorSymbolItem(display = "'"),
        EditorSymbolItem(display = "="),
        EditorSymbolItem(display = "!"),
        EditorSymbolItem(display = "#"),
        EditorSymbolItem(display = "\\"),
        EditorSymbolItem(display = "/")
    )

    /** Symbole passend zum Dateipfad. */
    fun symbolsForPath(path: String?): List<EditorSymbolItem> {
        val ext = path?.substringAfterLast('.', "")?.lowercase() ?: return GENERAL_SYMBOLS
        return when (ext) {
            "kt", "kts", "java", "c", "cpp", "cc", "h", "hpp" -> KOTLIN_JAVA_SYMBOLS
            "py" -> PYTHON_SYMBOLS
            "xml", "html", "htm", "svg" -> XML_HTML_SYMBOLS
            "sh", "bash", "zsh" -> BASH_SYMBOLS
            else -> GENERAL_SYMBOLS
        }
    }
}

/** Sprachspezifische Symbole (ohne Aktionen) für [path]. */
internal fun languageSymbols(path: String?): List<String> =
    EditorSymbolPresets.symbolsForPath(path).filterNot { it.isAction }.map { it.insert }

/**
 * Symbolleiste über der Tastatur aus der konfigurierten Liste (Einstellungen › Symbole & Makros);
 * optional ergänzt um sprachspezifische Symbole.
 */
@Composable
fun EditorSymbolBar(
    entries: List<SymbolBarEntry>,
    onInsertText: (text: String, cursorOffset: Int) -> Unit,
    onAction: (SymbolBarAction) -> Unit,
    modifier: Modifier = Modifier,
    filePath: String? = null,
    languageExtras: Boolean = true
) {
    val visible = remember(entries, filePath, languageExtras) {
        SymbolBarConfig.visible(entries, if (languageExtras) languageSymbols(filePath) else emptyList())
    }
    val barDescription = stringRes(R.string.editor_symbol_bar)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CfColors.panel)
            .semantics { contentDescription = barDescription },
    ) {
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CfSpace.Xs),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (entry in visible) {
                SymbolKey(entry, onInsertText, onAction)
            }
        }
    }
}

// UI3-Taste: 32-dp-Kachel, Radius 8, erhöhte Fläche; Aktionen als Symbol in der Markenfarbe.
@Composable
private fun SymbolKey(
    entry: SymbolBarEntry,
    onInsertText: (String, Int) -> Unit,
    onAction: (SymbolBarAction) -> Unit
) {
    val action = entry.action
    val shape = RoundedCornerShape(KEY_RADIUS.dp)
    val tile = Modifier
        .height(CfSize.Control)
        .widthIn(min = CfSize.Control)
        .clip(shape)
        .background(CfColors.elevated, shape)
    if (action != null) {
        val label = stringRes(symbolActionLabelRes(action.id))
        val icon = symbolActionIcon(action.id)
        Box(
            tile.clickable(role = Role.Button, onClickLabel = label) { onAction(action) }.padding(horizontal = CfSpace.S),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = label, tint = CfColors.brand, modifier = Modifier.size(ICON_SIZE.dp))
            } else {
                Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.text)
            }
        }
        return
    }
    val isMacro = entry.kind == SymbolEntryKind.MACRO
    Box(
        tile
            .clickable(role = Role.Button) {
                val (text, offset) = SymbolBarConfig.expandMacro(entry.text)
                onInsertText(text, offset)
            }
            .padding(horizontal = CfSpace.S),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = entry.label,
            fontFamily = if (isMacro) FontFamily.Default else FontFamily.Monospace,
            fontWeight = if (isMacro) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = if (isMacro) 12.sp else 15.sp,
            color = if (isMacro) CfColors.blueprint else CfColors.text
        )
    }
}

private const val BAR_HEIGHT = 40
private const val KEY_RADIUS = 8
private const val ICON_SIZE = 18
