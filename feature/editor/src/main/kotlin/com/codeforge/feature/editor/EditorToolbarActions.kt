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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
    /** Höchstzahl selbst angehefteter Aktionen in der Werkzeugleiste. */
    const val MAX_PINNED = 4

    /** Neue Menge nach Umschalten von [id]; `null`, wenn schon [MAX_PINNED] angeheftet sind. */
    fun togglePin(pinned: Set<String>, id: String): Set<String>? = when {
        id in pinned -> pinned - id
        pinned.size >= MAX_PINNED -> null
        else -> pinned + id
    }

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
    val onCallHierarchy: () -> Unit,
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
    EditorAction("save", stringRes(R.string.common_speichern), Icons.Filled.Save, enabled = !i.isImage, onClick = i.onSave),
    EditorAction("search", stringRes(R.string.editor_suchen_ersetzen), Icons.Filled.Search, onClick = i.onToggleSearch),
    EditorAction("goto-line", stringRes(R.string.editor_gehe_zu_zeile), Icons.Filled.Numbers, onClick = i.onGoToLine),
    EditorAction("share", stringRes(R.string.editor_teilen), Icons.Filled.Share, onClick = i.onShare),
)

@Composable
private fun editActions(i: EditorActionInputs): List<EditorAction> {
    val c = i.controller
    val enabled = !i.isImage
    val format = if (c?.hasSelection() == true) R.string.editor_format_selection else R.string.editor_format_document
    val commentStyle = if (i.isImage) null else i.activePath?.let(LineEdits::commentStyleFor)
    return listOf(
        EditorAction("format", stringRes(format), Icons.Filled.AutoFixHigh, enabled = enabled, onClick = i.onFormat),
        EditorAction("comment", stringRes(R.string.editor_kommentar_umschalten), Icons.AutoMirrored.Filled.Comment, enabled = commentStyle != null) {
            commentStyle?.let { style -> c?.runLineCommand { t, a, b -> LineEdits.toggleComment(t, a, b, style) } }
        },
        EditorAction("select-all", stringRes(R.string.editor_alles_auswaehlen), Icons.Filled.SelectAll, enabled = enabled) { c?.selectAll() },
        EditorAction("cut", stringRes(R.string.editor_ausschneiden), Icons.Filled.ContentCut, enabled = enabled) { c?.cut() },
        EditorAction("copy", stringRes(R.string.editor_kopieren), Icons.Filled.ContentCopy, enabled = enabled) { c?.copy() },
        EditorAction("paste", stringRes(R.string.editor_einfuegen), Icons.Filled.ContentPaste, enabled = enabled) { c?.paste() },
    ) + importActions(i)
}

@Composable
private fun importActions(i: EditorActionInputs): List<EditorAction> {
    val kotlin = i.activePath?.let { it.endsWith(".kt") || it.endsWith(".kts") } == true
    if (!kotlin || i.isImage) return emptyList()
    return listOf(
        EditorAction("organize-imports", stringRes(R.string.editor_organize_imports), Icons.AutoMirrored.Filled.Sort) {
            i.controller?.organizeImports(removeUnused = false)
        },
        EditorAction("remove-unused-imports", stringRes(R.string.editor_remove_unused_imports), Icons.AutoMirrored.Filled.Sort) {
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
        EditorAction("indent", stringRes(R.string.editor_einruecken), Icons.AutoMirrored.Filled.FormatIndentIncrease) {
            c?.runLineCommand { t, a, b -> LineEdits.indent(t, a, b, unit) }
        },
        EditorAction("dedent", stringRes(R.string.editor_ausruecken), Icons.AutoMirrored.Filled.FormatIndentDecrease) {
            c?.runLineCommand { t, a, b -> LineEdits.dedent(t, a, b, unit) }
        },
        EditorAction("duplicate-line", stringRes(R.string.editor_zeile_duplizieren), Icons.Filled.ControlPointDuplicate) {
            c?.runLineCommand { t, a, b -> LineEdits.duplicateLines(t, a, b) }
        },
        EditorAction("delete-line", stringRes(R.string.editor_zeile_loeschen), Icons.Filled.DeleteSweep) {
            c?.runLineCommand { t, a, b -> LineEdits.deleteLines(t, a, b) }
        },
        EditorAction("move-line-up", stringRes(R.string.editor_zeile_nach_oben), Icons.Filled.KeyboardArrowUp) {
            c?.runLineCommand { t, a, b -> LineEdits.moveLines(t, a, b, up = true) }
        },
        EditorAction("move-line-down", stringRes(R.string.editor_zeile_nach_unten), Icons.Filled.KeyboardArrowDown) {
            c?.runLineCommand { t, a, b -> LineEdits.moveLines(t, a, b, up = false) }
        },
    )
}

@Composable
private fun navigateActions(i: EditorActionInputs): List<EditorAction> {
    val open = Icons.AutoMirrored.Filled.OpenInNew
    // Reihenfolge = Anzeige; nur Einträge, deren Fähigkeit der Server meldet.
    val candidates = listOf(
        !i.isImage to EditorAction("outline", stringRes(R.string.lsp_outline), Icons.Filled.AccountTree, onClick = i.onOutline),
        i.lsp { it.definitionProvider } to EditorAction("definition", stringRes(R.string.lsp_definition), open, onClick = i.onDefinition),
        i.lsp { it.referencesProvider } to EditorAction("references", stringRes(R.string.lsp_references), Icons.Filled.FindInPage, onClick = i.onReferences),
        i.lsp { it.typeDefinitionProvider } to
            EditorAction("type-definition", stringRes(R.string.lsp_type_definition), open, onClick = i.onTypeDefinition),
        i.lsp { it.implementationProvider } to
            EditorAction("implementation", stringRes(R.string.lsp_implementation), open, onClick = i.onImplementation),
        i.lsp { it.callHierarchyProvider } to
            EditorAction("callHierarchy", stringRes(R.string.lsp_call_hierarchy), Icons.Filled.AccountTree, onClick = i.onCallHierarchy),
        i.lsp { it.hoverProvider } to EditorAction("hover", stringRes(R.string.lsp_hover), Icons.Filled.Info, onClick = i.onHover),
        i.lsp { it.signatureHelpProvider } to
            EditorAction("signature-help", stringRes(R.string.lsp_signature_help), Icons.Filled.Info, onClick = i.onSignatureHelp),
    )
    return candidates.filter { it.first }.map { it.second }
}

@Composable
private fun changeActions(i: EditorActionInputs): List<EditorAction> = buildList {
    if (i.lsp { it.renameProvider }) add(EditorAction("rename", stringRes(R.string.lsp_rename), Icons.Filled.DriveFileRenameOutline, onClick = i.onRename))
    if (!i.isImage && i.activePath != null) add(EditorAction("refactor", stringRes(R.string.refactor_title), Icons.Filled.Handyman, onClick = i.onRefactor))
    if (i.lsp { it.codeActionProvider }) add(EditorAction("quick-fix", stringRes(R.string.lsp_quick_fix), Icons.Filled.Lightbulb, tint = CfColors.blueprint, onClick = i.onQuickFix))
}

@Composable
private fun extraActions(i: EditorActionInputs): List<EditorAction> = buildList {
    add(EditorAction("ai-quick-actions", stringRes(R.string.ai_quick_actions), Icons.Filled.Psychology, onClick = i.onOpenAiQuickActions))
    val breakpoints = i.onBreakpoints
    if (breakpoints != null && !i.isImage) {
        add(
            EditorAction(
                "breakpoints",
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
    if (i.isImage) emptyList() else i.pluginItems.map { item -> EditorAction("plugin:${item.pluginId}/${item.commandId}", item.title, Icons.Filled.Extension) { i.onPluginCommand(item) } }

private const val MAX_INDENT = 8

/** An die Werkzeugleiste angeheftete Aktionen (App-Einstellungen, gelten für alle Projekte). */
@androidx.compose.runtime.Stable
internal class ToolbarPins(context: android.content.Context) {
    private val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)

    /** Aktuelle Menge der Aktions-IDs. */
    var pinned: Set<String> by androidx.compose.runtime.mutableStateOf(prefs.getStringSet(KEY, emptySet()).orEmpty().toSet())
        private set

    /** Heftet [id] an oder löst sie; `false`, wenn schon [EditorToolbarPolicy.MAX_PINNED] angeheftet sind. */
    fun toggle(id: String): Boolean {
        val next = EditorToolbarPolicy.togglePin(pinned, id) ?: return false
        prefs.edit().putStringSet(KEY, next).apply()
        pinned = next
        return true
    }

    private companion object {
        const val PREFS = "editor_toolbar"
        const val KEY = "pinned"
    }
}

/** [ToolbarPins] für die aktuelle Komposition. */
@Composable
internal fun rememberToolbarPins(): ToolbarPins {
    val context = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember { ToolbarPins(context.applicationContext) }
}
