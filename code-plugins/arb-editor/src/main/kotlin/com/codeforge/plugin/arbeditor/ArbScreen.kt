/**
 * Plugin: ARB-Editor – Tabelle Schlüssel × Sprache, Bearbeiten, Hinzufügen, Umbenennen, Speichern.
 */
package com.codeforge.plugin.arbeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSpace

class ArbScreen(private val state: ArbState) : PluginScreen {
    override val id = ID
    override val title = "ARB-Editor"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        var editing by remember { mutableStateOf<ArbRow?>(null) }
        var adding by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { state.load() }
        val template = ui.templateLocale
        val rows = remember(ui.files, ui.onlyProblems) {
            ui.rows.filter { !ui.onlyProblems || (template != null && Arb.problems(it, template).isNotEmpty()) }
        }
        editing?.let { row -> EditDialog(row, ui.files.map { it.locale }, state) { editing = null } }
        if (adding) AddDialog(template.orEmpty(), state) { adding = false }
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = "ARB (${ui.files.joinToString { it.locale }})") {
                CfIconButton(Icons.Filled.FilterList, "Nur Probleme", { state.toggleProblems() }, active = ui.onlyProblems)
                CfIconButton(Icons.Filled.Add, "Schlüssel hinzufügen", { adding = true }, enabled = ui.files.isNotEmpty())
                CfIconButton(Icons.Filled.Save, "Speichern", { state.save() }, enabled = ui.dirty.isNotEmpty())
            }
            ui.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.L)) }
            if (ui.files.isEmpty()) {
                CfEmptyState("Keine Übersetzungen", message = "lib/l10n/app_en.arb anlegen oder arb-dir in l10n.yaml setzen.", icon = Icons.Filled.Translate)
                return@Column
            }
            LazyColumn {
                items(rows, key = { it.key }) { row ->
                    val problems = template?.let { Arb.problems(row, it) }.orEmpty()
                    CfListRow(
                        title = row.key,
                        subtitle = row.values.entries.joinToString("\n") { (l, v) -> "$l: ${v ?: "—"}" + (problems[l]?.let { " ⚠ $it" } ?: "") },
                        problem = problems.isNotEmpty(),
                        onClick = { editing = row },
                    )
                }
            }
        }
    }

    companion object {
        const val ID = "arb"
    }
}

@Composable
private fun EditDialog(row: ArbRow, locales: List<String>, state: ArbState, onClose: () -> Unit) {
    val values = remember(row) { mutableStateMapOf<String, String>().apply { locales.forEach { put(it, row.values[it].orEmpty()) } } }
    var key by remember(row) { mutableStateOf(row.key) }
    CfDialog(
        title = row.key,
        confirmLabel = "Übernehmen",
        onConfirm = {
            state.update(row.key, values.toMap())
            if (key != row.key) state.rename(row.key, key)
            onClose()
        },
        onDismiss = onClose,
        dismissLabel = "Abbrechen",
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            row.description?.let { Text(it, fontSize = 12.sp, color = CfColors.textSecondary) }
            OutlinedTextField(key, { key = it }, label = { Text("Schlüssel") }, singleLine = true, isError = !Arb.validKey(key),
                shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            locales.forEach { l ->
                OutlinedTextField(values[l].orEmpty(), { values[l] = it }, label = { Text(l) }, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AddDialog(templateLocale: String, state: ArbState, onClose: () -> Unit) {
    var key by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    CfDialog(
        title = "Schlüssel hinzufügen",
        confirmLabel = "Hinzufügen",
        onConfirm = { if (state.add(key.trim(), text)) onClose() },
        onDismiss = onClose,
        dismissLabel = "Abbrechen",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(key, { key = it }, label = { Text("Schlüssel (z. B. loginTitle)") }, singleLine = true,
                isError = key.isNotBlank() && !Arb.validKey(key.trim()), shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(text, { text = it }, label = { Text("Text ($templateLocale)") }, shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth())
        }
    }
}
