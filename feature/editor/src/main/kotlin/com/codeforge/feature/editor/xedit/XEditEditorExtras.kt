/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspSemanticToken
import com.codeforge.feature.editor.EditorTextAction
import com.codeforge.feature.editor.overlay.ConflictBlock
import com.codeforge.feature.editor.overlay.LspExtrasState
import com.codeforge.feature.editor.overlay.PreviewGutterTarget
import com.codeforge.feature.editor.overlay.TestTarget
import com.codeforge.libs.dependency_updater_api.DependencyUpdate
import com.codeforge.libs.dependency_updater_api.FileUpdateAnnotation
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.TextDecoration

/**
 * Was xedit zusätzlich zeigt, damit es wie Sora alle Fähigkeiten nutzt: Semantic Tokens, Vorkommen, Code-Lens, Links,
 * verknüpftes Bearbeiten, Tests, Compose-Vorschau, Updates, Plugin-Hinweise, Konflikte und Textaktionen.
 */
@Immutable
data class XEditEditorExtras(
    val semanticTokens: List<LspSemanticToken> = emptyList(),
    /** Faltungsbereiche des Sprachservers (leer = nach Einrückung). */
    val foldingRanges: List<com.codeforge.core.domain.model.LspFoldingRange> = emptyList(),
    val lspExtras: LspExtrasState = LspExtrasState(),
    val lineAnnotations: List<LineAnnotation> = emptyList(),
    val textDecorations: List<TextDecoration> = emptyList(),
    val updateAnnotations: List<FileUpdateAnnotation> = emptyList(),
    val conflicts: List<ConflictBlock> = emptyList(),
    val pluginTests: List<TestTarget> = emptyList(),
    val previewTargets: List<PreviewGutterTarget> = emptyList(),
    val textActions: List<EditorTextAction> = emptyList(),
    val onCodeLensClick: (LspCodeLens) -> Unit = {},
    val onTestTargetClick: (TestTarget) -> Unit = {},
    val onPreviewGutterClick: (String) -> Unit = {},
    val onUpdateChipClick: (DependencyUpdate) -> Unit = {},
    val onTextAction: (String) -> Unit = {},
)
