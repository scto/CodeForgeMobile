/**
 * Modul: :feature:editor
 *
 * Aktionen der Editor-Werkzeugleiste. Fest in der Leiste stehen nur Befehlspalette, KI, Glühbirne (nur bei Bedarf),
 * Rückgängig/Wiederholen und „Weitere Aktionen“; alles andere liegt gruppiert im Blatt [EditorActionsSheet].
 */
package com.codeforge.feature.editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ControlPointDuplicate
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import com.codeforge.core.domain.model.LspServerCapabilities
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.ui.EditorAction
import com.codeforge.feature.editor.ui.EditorActionGroup
import com.codeforge.feature.editor.ui.isImageFilePath
import com.codeforge.libs.code_tools.edit.LineEdits
import com.codeforge.ui3.CfColors

/** Regeln, welche Aktionen fest in der Leiste stehen (rein, testbar). */
object EditorToolbarPolicy {
    /** Glühbirne nur mit Sprachserver, der Code-Aktionen kann, und wenn es in der Datei Meldungen gibt. */
    fun showLightbulb(isLspConnected: Boolean, codeActionProvider: Boolean?, hasDiagnostics: Boolean, isImage: Boolean): Boolean =
        isLspConnected && codeActionProvider != false && hasDiagnostics && !isImage

    /** Sprachserver-Aktion erlaubt: verbunden, keine Bilddatei und Fähigkeit gemeldet (unbekannt = erlaubt). */
    fun lspAllows(isLspConnected: Boolean, isImage: Boolean, capability: Boolean?): Boolean =
        isLspConnected && !isImage && capability != false
}

/** Alles, was das Blatt „Weitere Aktionen“ zum Aufbau braucht. */
internal data class EditorActionInputs(
    val controller: EditorController?,
    val activePath: String?,
    val isLspConnected: Boolean,
    val capabilities: LspServerCapabilities?,
    val tabSize: Int,
    val hasBreakpoints: Boolean,
    val pluginItems: List<PluginToolbarItem>,
    val onFormat: () -> Unit,
    val onGoToLine: () -> Unit,
    val onSave: () -> Unit,
    val onToggleSearch: () -> Unit,
    val onShare: () -> Unit,
    val onQuickFix: () -> Unit,
    val onRefactor: () -> Unit,
    val onRename: () -> Unit,
    val onOutline: () -> Unit,
    val onDefinition: () -> Unit,
    val onReferences: () -> Unit,
    val onHover: () -> Unit,
    val onTypeDefinition: () -> Unit,
    val onImplementation: () -> Unit,
    val onSignatureHelp: () -> Unit,
    val onBreakpoints: (() -> Unit)?,
    val onOpenAiQuickActions: () -> Unit,
    val onPluginCommand: (PluginToolbarItem) -> Unit,
)

private val EditorActionInputs.isImage: Boolean get() = activePath?.let { isImageFilePath(it) } == true

private fun EditorActionInputs.lsp(capability: (LspServerCapabilities) -> Boolean): Boolean =
    EditorToolbarPolicy.lspAllows(isLspConnected, isImage, capabilities?.let(capability))

/** Gruppen des Blatts: Datei, Bearbeiten, Zeilen, Navigation, Ändern, KI, Debug, Plugins. */
@Composable
internal fun editorActionGroups(inputs: EditorActionInputs): List<EditorActionGroup> = listOf(
    EditorActionGroup(stringRes(R.string.common_datei), fileActions(inputs)),
    EditorActionGroup(stringRes(R.string.editor_group_edit), editActions(inputs)),
    EditorActionGroup(stringRes(R.string.editor_group_lines), lineActions(inputs)),
    EditorActionGroup(stringRes(R.string.editor_group_navigate), navigateActions(inputs)),
    EditorActionGroup(stringRes(R.string.editor_group_change), changeActions(inputs)),
    EditorActionGroup(stringRes(R.string.editor_group_more), extraActions(inputs)),
    EditorActionGroup(stringRes(R.string.drawer_plugins), pluginActions(inputs)),
)

@Composable
private fun fileActions(i: EditorActionInputs): List<EditorAction> = listOf(
    EditorAction(stringRes(R.string.common_speichern), Icons.Filled.Save, enabled = !i.isImage, onClick = i.onSave),
    EditorAction(stringRes(R.string.editor_suchen_ersetzen), Icons.Filled.Search, onClick = i.onToggleSearch),
    EditorAction(stringRes(R.string.editor_gehe_zu_zeile), Icons.Filled.Numbers, onClick = i.onGoToLine),
    EditorAction(stringRes(R.string.editor_teilen), Icons.Filled.Share, onClick = i.onShare),
)

@Composable
private fun editActions(i: EditorActionInputs): List<EditorAction> {
    val c = i.controller
    val enabled = !i.isImage
    val format = if (c?.hasSelection() == true) R.string.editor_format_selection else R.string.editor_format_document
    val commentStyle = if (i.isImage) null else i.activePath?.let(LineEdits::commentStyleFor)
    return listOf(
        EditorAction(stringRes(format), Icons.Filled.AutoFixHigh, enabled = enabled, onClick = i.onFormat),
        EditorAction(stringRes(R.string.editor_kommentar_umschalten), Icons.AutoMirrored.Filled.Comment, enabled = commentStyle != null) {
            commentStyle?.let { style -> c?.runLineCommand { t, a, b -> LineEdits.toggleComment(t, a, b, style) } }
        },
        EditorAction(stringRes(R.string.editor_alles_auswaehlen), Icons.Filled.SelectAll, enabled = enabled) { c?.selectAll() },
        EditorAction(stringRes(R.string.editor_ausschneiden), Icons.Filled.ContentCut, enabled = enabled) { c?.cut() },
        EditorAction(stringRes(R.string.editor_kopieren), Icons.Filled.ContentCopy, enabled = enabled) { c?.copy() },
        EditorAction(stringRes(R.string.editor_einfuegen), Icons.Filled.ContentPaste, enabled = enabled) { c?.paste() },
    ) + importActions(i)
}

@Composable
private fun importActions(i: EditorActionInputs): List<EditorAction> {
    val kotlin = i.activePath?.let { it.endsWith(".kt") || it.endsWith(".kts") } == true
    if (!kotlin || i.isImage) return emptyList()
    return listOf(
        EditorAction(stringRes(R.string.editor_organize_imports), Icons.AutoMirrored.Filled.Sort) {
            i.controller?.organizeImports(removeUnused = false)
        },
        EditorAction(stringRes(R.string.editor_remove_unused_imports), Icons.AutoMirrored.Filled.Sort) {
            i.controller?.organizeImports(removeUnused = true)
        },
    )
}

@Composable
private fun lineActions(i: EditorActionInputs): List<EditorAction> {
    if (i.isImage) return emptyList()
    val c = i.controller
    val unit = " ".repeat(i.tabSize.coerceIn(1, MAX_INDENT))
    return listOf(
        EditorAction(stringRes(R.string.editor_einruecken), Icons.AutoMirrored.Filled.FormatIndentIncrease) {
            c?.runLineCommand { t, a, b -> LineEdits.indent(t, a, b, unit) }
        },
        EditorAction(stringRes(R.string.editor_ausruecken), Icons.AutoMirrored.Filled.FormatIndentDecrease) {
            c?.runLineCommand { t, a, b -> LineEdits.dedent(t, a, b, unit) }
        },
        EditorAction(stringRes(R.string.editor_zeile_duplizieren), Icons.Filled.ControlPointDuplicate) {
            c?.runLineCommand { t, a, b -> LineEdits.duplicateLines(t, a, b) }
        },
        EditorAction(stringRes(R.string.editor_zeile_loeschen), Icons.Filled.DeleteSweep) {
            c?.runLineCommand { t, a, b -> LineEdits.deleteLines(t, a, b) }
        },
        EditorAction(stringRes(R.string.editor_zeile_nach_oben), Icons.Filled.KeyboardArrowUp) {
            c?.runLineCommand { t, a, b -> LineEdits.moveLines(t, a, b, up = true) }
        },
        EditorAction(stringRes(R.string.editor_zeile_nach_unten), Icons.Filled.KeyboardArrowDown) {
            c?.runLineCommand { t, a, b -> LineEdits.moveLines(t, a, b, up = false) }
        },
    )
}

@Composable
private fun navigateActions(i: EditorActionInputs): List<EditorAction> = buildList {
    if (!i.isImage) add(EditorAction(stringRes(R.string.lsp_outline), Icons.Filled.AccountTree, onClick = i.onOutline))
    if (i.lsp { it.definitionProvider }) add(EditorAction(stringRes(R.string.lsp_definition), Icons.AutoMirrored.Filled.OpenInNew, onClick = i.onDefinition))
    if (i.lsp { it.referencesProvider }) add(EditorAction(stringRes(R.string.lsp_references), Icons.Filled.FindInPage, onClick = i.onReferences))
    if (i.lsp { it.typeDefinitionProvider }) add(EditorAction(stringRes(R.string.lsp_type_definition), Icons.AutoMirrored.Filled.OpenInNew, onClick = i.onTypeDefinition))
    if (i.lsp { it.implementationProvider }) add(EditorAction(stringRes(R.string.lsp_implementation), Icons.AutoMirrored.Filled.OpenInNew, onClick = i.onImplementation))
    if (i.lsp { it.hoverProvider }) add(EditorAction(stringRes(R.string.lsp_hover), Icons.Filled.Info, onClick = i.onHover))
    if (i.lsp { it.signatureHelpProvider }) add(EditorAction(stringRes(R.string.lsp_signature_help), Icons.Filled.Info, onClick = i.onSignatureHelp))
}

@Composable
private fun changeActions(i: EditorActionInputs): List<EditorAction> = buildList {
    if (i.lsp { it.renameProvider }) add(EditorAction(stringRes(R.string.lsp_rename), Icons.Filled.DriveFileRenameOutline, onClick = i.onRename))
    if (!i.isImage && i.activePath != null) add(EditorAction(stringRes(R.string.refactor_title), Icons.Filled.Handyman, onClick = i.onRefactor))
    if (i.lsp { it.codeActionProvider }) add(EditorAction(stringRes(R.string.lsp_quick_fix), Icons.Filled.Lightbulb, tint = CfColors.blueprint, onClick = i.onQuickFix))
}

@Composable
private fun extraActions(i: EditorActionInputs): List<EditorAction> = buildList {
    add(EditorAction(stringRes(R.string.ai_quick_actions), Icons.Filled.Psychology, onClick = i.onOpenAiQuickActions))
    val breakpoints = i.onBreakpoints
    if (breakpoints != null && !i.isImage) {
        add(
            EditorAction(
                stringRes(R.string.debug_tab_breakpoints),
                Icons.Filled.Adjust,
                tint = if (i.hasBreakpoints) CfColors.error else null,
                onClick = breakpoints,
            ),
        )
    }
}

@Composable
private fun pluginActions(i: EditorActionInputs): List<EditorAction> =
    if (i.isImage) emptyList() else i.pluginItems.map { item -> EditorAction(item.title, Icons.Filled.Extension) { i.onPluginCommand(item) } }

private const val MAX_INDENT = 8
