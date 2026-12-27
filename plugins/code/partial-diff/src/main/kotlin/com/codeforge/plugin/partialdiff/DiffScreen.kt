/**
 * Plugin: Teilvergleich – zwei Textfelder und der zeilenweise Diff darunter.
 */
package com.codeforge.plugin.partialdiff

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

/** Bildschirm „Teilvergleich“. */
class DiffScreen(private val slots: DiffSlots, private val ide: IdeApi) : PluginScreen {
    override val id = ID
    override val title = "Teilvergleich"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val clipboard = LocalClipboardManager.current
        var left by rememberSaveable { mutableStateOf(slots.left) }
        var right by rememberSaveable { mutableStateOf(slots.right) }
        var leftLabel by rememberSaveable { mutableStateOf(slots.leftLabel.ifEmpty { "Links" }) }
        var rightLabel by rememberSaveable { mutableStateOf(slots.rightLabel.ifEmpty { "Rechts" }) }
        var ignoreWs by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (slots.rightFromClipboard) {
                right = clipboard.getText()?.text.orEmpty()
                slots.rightFromClipboard = false
            }
        }
        val rows = remember(left, right, ignoreWs) { LineDiff.diff(left, right, ignoreWs) }
        val (added, removed) = remember(rows) { LineDiff.stats(rows) }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = "Teilvergleich") {
                CfIconButton(Icons.Filled.SwapVert, "Seiten tauschen", {
                    left = right.also { right = left }
                    leftLabel = rightLabel.also { rightLabel = leftLabel }
                })
            }
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                TextSide(leftLabel, left, { left = it }) {
                    CfSecondaryButton("Auswahl", { left = selection(); leftLabel = "Auswahl" })
                    CfSecondaryButton("Zwischenablage", { left = clipboard.getText()?.text.orEmpty(); leftLabel = "Zwischenablage" })
                }
                TextSide(rightLabel, right, { right = it }) {
                    CfSecondaryButton("Auswahl", { right = selection(); rightLabel = "Auswahl" })
                    CfSecondaryButton("Zwischenablage", { right = clipboard.getText()?.text.orEmpty(); rightLabel = "Zwischenablage" })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfChip("Leerzeichen ignorieren", ignoreWs, { ignoreWs = !ignoreWs })
                    CfBadge("+$added", CfColors.success)
                    CfBadge("−$removed", CfColors.error)
                }
            }
            when {
                left.isEmpty() && right.isEmpty() -> CfEmptyState(
                    title = "Nichts zu vergleichen",
                    message = "Text einfügen oder im Editor eine Auswahl merken (Befehl „Auswahl für Vergleich merken“).",
                )
                added == 0 && removed == 0 -> CfEmptyState(title = "Beide Seiten sind gleich")
                else -> DiffRows(rows)
            }
        }
    }

    private fun selection(): String {
        val s = ide.editor.snapshot()
        val a = minOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
        val b = maxOf(s.selectionStart, s.selectionEnd).coerceIn(0, s.text.length)
        return if (a == b) s.text else s.text.substring(a, b)
    }

    /** Konstanten. */
    companion object {
        /** Bildschirm-ID. */
        const val ID = "partial-diff"
    }
}

@Composable
private fun TextSide(label: String, value: String, onChange: (String) -> Unit, actions: @Composable () -> Unit) {
    CfField(label = label) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 220.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                shape = MaterialTheme.shapes.small,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) { actions() }
        }
    }
}

@Composable
private fun DiffRows(rows: List<DiffRow>) {
    val added = CfColors.success.copy(alpha = DIFF_ALPHA)
    val removed = CfColors.error.copy(alpha = DIFF_ALPHA)
    val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    Column(Modifier.fillMaxWidth().background(CfColors.canvas).horizontalScroll(rememberScrollState()).padding(vertical = CfSpace.Xs)) {
        rows.take(MAX_ROWS).forEach { r ->
            val (bg, sign) = when (r.kind) {
                DiffRow.Kind.ADDED -> added to "+"
                DiffRow.Kind.REMOVED -> removed to "−"
                DiffRow.Kind.SAME -> Color.Transparent to " "
            }
            Row(Modifier.background(bg).padding(horizontal = CfSpace.M)) {
                Text(r.left?.toString().orEmpty(), style = mono, color = CfColors.textSecondary, modifier = Modifier.width(NUM_WIDTH))
                Text(r.right?.toString().orEmpty(), style = mono, color = CfColors.textSecondary, modifier = Modifier.width(NUM_WIDTH))
                Text("$sign ${r.text}", style = mono, color = CfColors.text, softWrap = false)
            }
        }
        if (rows.size > MAX_ROWS) {
            Text("… ${rows.size - MAX_ROWS} weitere Zeilen", style = mono, color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.M))
        }
    }
}

private const val DIFF_ALPHA = 0.14f
private const val MAX_ROWS = 3_000
private val NUM_WIDTH = 36.dp
