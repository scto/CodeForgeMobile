/**
 * Plugin: JSON → Code – Bildschirm zum Einfügen von JSON, Wahl der Zielsprache und Vorschau des erzeugten Codes.
 */
package com.codeforge.plugin.jsontocode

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.launch

class JsonScreen(private val ide: IdeApi, private val defaultTarget: () -> Target) : PluginScreen {
    override val id = ID
    override val title = "JSON → Code"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val snapshot = remember { ide.editor.snapshot() }
        val initialJson = remember {
            snapshot.text.substring(snapshot.selectionStart.coerceIn(0, snapshot.text.length), snapshot.selectionEnd.coerceIn(0, snapshot.text.length))
                .takeIf { it.trimStart().startsWith("{") || it.trimStart().startsWith("[") }.orEmpty()
        }
        var json by rememberSaveable { mutableStateOf(initialJson) }
        var root by rememberSaveable { mutableStateOf("Root") }
        var target by rememberSaveable { mutableStateOf(Generators.targetFor(snapshot.path.orEmpty(), defaultTarget())) }
        var message by remember { mutableStateOf<String?>(null) }
        val result = remember(json, root, target) {
            if (json.isBlank()) Result.success("") else runCatching { Generators.generate(json, root, target) }
        }
        val clipboard = LocalClipboardManager.current
        val coroutines = rememberCoroutineScope()
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = "JSON → Code")
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                CfField(label = "JSON") {
                    OutlinedTextField(
                        value = json,
                        onValueChange = { json = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp, max = 260.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        shape = MaterialTheme.shapes.small,
                        placeholder = { Text("{ \"id\": 1, \"name\": \"…\" }") },
                    )
                }
                CfField(label = "Name der Wurzelklasse") {
                    OutlinedTextField(value = root, onValueChange = { root = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    Target.entries.forEach { t -> CfChip(t.label, t == target, { target = t }) }
                }
                result.exceptionOrNull()?.let { Text("Ungültiges JSON: ${it.message}", color = CfColors.error, style = MaterialTheme.typography.bodySmall) }
                val code = result.getOrNull().orEmpty()
                if (code.isNotEmpty()) {
                    CfCard(Modifier.fillMaxWidth()) {
                        SelectionContainer {
                            Text(
                                code,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                        CfPrimaryButton("In Datei einfügen", onClick = {
                            coroutines.launch {
                                val s = ide.editor.snapshot()
                                val ok = s.path != null && ide.editor.applyEdits(s.path, listOf(IdeTextEdit(s.caret, s.caret, code)))
                                message = if (ok) "Eingefügt in ${s.path?.substringAfterLast('/')}" else "Keine Datei geöffnet"
                            }
                        })
                        CfSecondaryButton("Kopieren", onClick = {
                            clipboard.setText(AnnotatedString(code))
                            message = "Kopiert"
                        })
                    }
                }
                message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary) }
            }
        }
    }

    companion object {
        const val ID = "convert"
    }
}
