/**
 * Plugin: Conventional Commits – Formular, Vorschau und Commit.
 */
package com.codeforge.plugin.conventionalcommits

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

class CommitScreen(private val state: CommitState) : PluginScreen {
    override val id = ID
    override val title = "Conventional Commit"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val f = ui.form
        val clipboard = LocalClipboardManager.current
        LaunchedEffect(Unit) { state.refreshStatus() }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text(
                ui.status,
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            )
            CfField("Typ") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CommitMessage.TYPES.forEach { (t, _) -> CfChip(t, selected = f.type == t, onClick = { state.edit { it.copy(type = t) } }) }
                }
            }
            Text(
                CommitMessage.TYPES.first { it.first == f.type }.second,
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L),
            )
            Input("Bereich (optional)", f.scope) { v -> state.edit { it.copy(scope = v) } }
            Input("Zusammenfassung", f.summary) { v -> state.edit { it.copy(summary = v) } }
            Input("Text (optional)", f.body, singleLine = false) { v -> state.edit { it.copy(body = v) } }
            CfSwitchRow(title = "Breaking Change (!)", checked = f.breaking, onCheckedChange = { v -> state.edit { it.copy(breaking = v) } })
            if (f.breaking) Input("Was bricht?", f.breakingText) { v -> state.edit { it.copy(breakingText = v) } }
            Input("Fußzeilen (z. B. Closes #12, Refs: #3)", f.footer, singleLine = false) { v -> state.edit { it.copy(footer = v) } }
            CfSwitchRow(title = "Alle geänderten Dateien vormerken (-a)", checked = ui.all, onCheckedChange = state::setAll)
            Text(
                CommitMessage.build(f),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(CfSpace.L).background(CfColors.canvas).padding(CfSpace.M),
            )
            CommitMessage.problems(f).forEach {
                Text(
                    "• $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (it.startsWith("Hinweis")) CfColors.textSecondary else CfColors.error,
                    modifier = Modifier.padding(horizontal = CfSpace.L),
                )
            }
            ui.result?.let { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(CfSpace.L)) }
            Row(Modifier.padding(CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Committen", onClick = state::commit, enabled = CommitMessage.blocking(f).isEmpty() && !ui.busy)
                CfSecondaryButton("Kopieren", onClick = { clipboard.setText(AnnotatedString(CommitMessage.build(f))) })
                CfSecondaryButton("Zurück", onClick = { scope.close() })
            }
        }
    }

    companion object {
        const val ID = "commit"
    }
}

@Composable
private fun Input(label: String, value: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    CfField(label) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
