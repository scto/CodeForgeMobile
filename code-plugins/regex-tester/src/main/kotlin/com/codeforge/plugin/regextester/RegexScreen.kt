/**
 * Plugin: Regex-Tester – Eingaben, hervorgehobene Treffer, Gruppen, Ersetzen und Code.
 */
package com.codeforge.plugin.regextester

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bildschirm „Regex-Tester“. */
class RegexScreen(private val ide: IdeApi) : PluginScreen {
    override val id = ID
    override val title = "Regex-Tester"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val initialText = remember {
            val s = ide.editor.snapshot()
            val a = minOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
            val b = maxOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
            if (a < b) s.text.substring(a, b) else ""
        }
        var pattern by rememberSaveable { mutableStateOf("") }
        var text by rememberSaveable { mutableStateOf(initialText) }
        var replacement by rememberSaveable { mutableStateOf("") }
        var flagNames by rememberSaveable { mutableStateOf(listOf<String>()) }
        var lang by rememberSaveable { mutableStateOf(0) }
        var result by remember { mutableStateOf(Evaluation()) }
        val flags = remember(flagNames) { flagNames.map(Flag::valueOf).toSet() }
        LaunchedEffect(pattern, text, replacement, flags) {
            delay(DEBOUNCE_MS)
            result = withContext(Dispatchers.Default) { RegexEval.evaluate(pattern, flags, text, replacement.takeIf { it.isNotEmpty() }) }
        }
        val clipboard = LocalClipboardManager.current
        val coroutines = rememberCoroutineScope()
        val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = "Regex-Tester")
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                CfField(label = "Ausdruck", error = result.error) {
                    OutlinedTextField(pattern, { pattern = it }, Modifier.fillMaxWidth(), textStyle = mono, singleLine = true,
                        shape = MaterialTheme.shapes.small, placeholder = { Text("""(?<key>\w+)=(\d+)""") })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    Flag.entries.forEach { f ->
                        CfChip(f.label, f in flags, { flagNames = if (f in flags) flagNames - f.name else flagNames + f.name })
                    }
                }
                CfField(label = "Text") {
                    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 220.dp),
                        textStyle = mono, shape = MaterialTheme.shapes.small)
                }
                CfField(label = "Ersetzen durch (optional, \$1 oder \${name})") {
                    OutlinedTextField(replacement, { replacement = it }, Modifier.fillMaxWidth(), textStyle = mono, singleLine = true,
                        shape = MaterialTheme.shapes.small)
                }
                Results(result, text)
                result.replaced?.let { r ->
                    CfField(label = "Ergebnis der Ersetzung") {
                        CfCard { SelectionContainer { Text(r, style = mono, color = CfColors.text) } }
                    }
                }
                if (pattern.isNotEmpty() && result.error == null) {
                    val code = CodeSnippets.code(pattern, flags, Lang.entries[lang])
                    CfSegmentedControl(Lang.entries.map { it.label }, lang, { lang = it })
                    CfCard { SelectionContainer { Text(code, style = mono, color = CfColors.text) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                        CfSecondaryButton("Kopieren", { clipboard.setText(AnnotatedString(code)) })
                        CfPrimaryButton("An Cursor einfügen", {
                            coroutines.launch {
                                val s = ide.editor.snapshot()
                                ide.editor.applyEdits(s.path, listOf(IdeTextEdit(s.caret, s.caret, code)))
                            }
                        })
                    }
                }
            }
        }
    }

    /** Konstanten. */
    companion object {
        /** Bildschirm-ID. */
        const val ID = "regex-tester"
        private const val DEBOUNCE_MS = 200L
    }
}

@Composable
private fun Results(result: Evaluation, text: String) {
    if (result.error != null) return
    val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    val hl = CfColors.brand.copy(alpha = HIGHLIGHT_ALPHA)
    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfBadge("${result.hits.size}${if (result.truncated) "+" else ""} Treffer", if (result.hits.isEmpty()) CfColors.textSecondary else CfColors.success)
    }
    if (result.hits.isEmpty() || text.isEmpty()) return
    val marked = remember(result, text) {
        buildAnnotatedString {
            append(text)
            result.hits.forEach { h -> if (h.end > h.start) addStyle(SpanStyle(background = hl), h.start, h.end.coerceAtMost(text.length)) }
        }
    }
    CfCard { SelectionContainer { Text(marked, style = mono, color = CfColors.text) } }
    result.hits.take(MAX_LISTED).forEachIndexed { i, h ->
        CfCard {
            Text("Treffer ${i + 1} · ${h.start}–${h.end}", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
            h.groups.forEach { g ->
                val name = g.name?.let { " ($it)" }.orEmpty()
                Text("${g.index}$name: ${g.value ?: "—"}", style = mono, color = if (g.index == 0) CfColors.text else CfColors.brand)
            }
        }
    }
    if (result.hits.size > MAX_LISTED) {
        Text("… und ${result.hits.size - MAX_LISTED} weitere", style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
    }
}

private const val HIGHLIGHT_ALPHA = 0.25f
private const val MAX_LISTED = 50
