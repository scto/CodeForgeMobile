/**
 * Plugin: Flutter-Generatoren – Formular (Art, Name, Ordner, Optionen), Vorschau und Schreiben.
 */
package com.codeforge.plugin.fluttergen

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

class GeneratorScreen(private val state: GeneratorState) : PluginScreen {
    override val id = ID
    override val title = "Flutter-Generator"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val o = ui.options
        val files = remember(o) { if (Templates.valid(o.name)) Templates.files(o) else emptyList() }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfField("Art") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    GenKind.entries.forEach { k -> CfChip(k.label, selected = o.kind == k, onClick = { state.setKind(k) }) }
                }
            }
            CfField("Name", error = if (o.name.isNotBlank() && !Templates.valid(o.name)) "Ungültiger Name" else null) {
                OutlinedTextField(o.name, state::setName, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            }
            CfField("Ordner (relativ zum Projekt)") {
                OutlinedTextField(
                    o.folder,
                    { v -> state.edit { it.copy(folder = v) } },
                    singleLine = true,
                    placeholder = { Text(Templates.defaultFolder(o.kind, o.name.ifBlank { "name" })) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (o.kind == GenKind.BLOC || o.kind == GenKind.CUBIT) {
                CfSwitchRow(title = "Equatable verwenden", checked = o.equatable, onCheckedChange = { v -> state.edit { it.copy(equatable = v) } })
            }
            if (o.kind in setOf(GenKind.NOTIFIER, GenKind.ASYNC_NOTIFIER, GenKind.PROVIDER)) {
                CfSwitchRow(title = "riverpod_generator (@riverpod)", checked = o.codegen, onCheckedChange = { v -> state.edit { it.copy(codegen = v) } })
            }
            Templates.packages(o).takeIf { it.isNotEmpty() }?.let {
                Text("Pakete: ${it.joinToString()}", style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
            }
            files.forEach { f -> CfListRow(title = f.path.substringAfterLast('/'), subtitle = f.path, problem = f.path in ui.existing) }
            files.firstOrNull()?.let {
                Text(
                    it.content,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    softWrap = false,
                    modifier = Modifier.fillMaxWidth().padding(CfSpace.L).background(CfColors.canvas).horizontalScroll(rememberScrollState()).padding(CfSpace.M),
                )
            }
            ui.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = CfSpace.L)) }
            Row(Modifier.padding(CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Erzeugen", onClick = { state.generate(files) }, enabled = files.isNotEmpty())
                CfSecondaryButton("Zurück", onClick = { scope.close() })
            }
        }
    }

    companion object {
        const val ID = "generator"
    }
}
