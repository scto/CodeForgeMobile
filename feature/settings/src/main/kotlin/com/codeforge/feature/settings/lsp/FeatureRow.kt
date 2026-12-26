// Modul: :feature:settings
package com.codeforge.feature.settings.lsp

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.core.domain.model.LspFeature
import com.codeforge.core.resources.R

/** Fähigkeit eines Sprachservers mit Titel, Erklärung und Symbol. */
internal data class FeatureRow(val feature: LspFeature, @StringRes val title: Int, @StringRes val summary: Int, val icon: ImageVector)

/** Fähigkeiten mit Titel, Erklärung und Symbol (auch in den Suite-Einstellungen). */
internal val FEATURE_ROWS = listOf(
    FeatureRow(LspFeature.COMPLETION, R.string.lspfeat_completion, R.string.lspfeat_completion_sum, Icons.Filled.Code),
    FeatureRow(LspFeature.DIAGNOSTICS, R.string.lspfeat_diagnostics, R.string.lspfeat_diagnostics_sum, Icons.Filled.BugReport),
    FeatureRow(LspFeature.HOVER, R.string.lspfeat_hover, R.string.lspfeat_hover_sum, Icons.Filled.Info),
    FeatureRow(LspFeature.SIGNATURE_HELP, R.string.lspfeat_signature, R.string.lspfeat_signature_sum, Icons.Filled.Functions),
    FeatureRow(LspFeature.CODE_ACTIONS, R.string.lspfeat_actions, R.string.lspfeat_actions_sum, Icons.Filled.Lightbulb),
    FeatureRow(LspFeature.FORMATTING, R.string.lspfeat_formatting, R.string.lspfeat_formatting_sum, Icons.AutoMirrored.Filled.FormatIndentIncrease),
    FeatureRow(LspFeature.INLAY_HINTS, R.string.lspfeat_inlay, R.string.lspfeat_inlay_sum, Icons.Filled.Visibility),
    FeatureRow(LspFeature.NAVIGATION, R.string.lspfeat_navigation, R.string.lspfeat_navigation_sum, Icons.Filled.Explore),
    FeatureRow(LspFeature.RENAME, R.string.lspfeat_rename, R.string.lspfeat_rename_sum, Icons.Filled.DriveFileRenameOutline),
    FeatureRow(LspFeature.HIGHLIGHTS, R.string.lspfeat_highlights, R.string.lspfeat_highlights_sum, Icons.Filled.Highlight),
    FeatureRow(LspFeature.LINKED_EDITING, R.string.lspfeat_linked, R.string.lspfeat_linked_sum, Icons.Filled.Link),
    FeatureRow(LspFeature.CODE_LENS, R.string.lspfeat_codelens, R.string.lspfeat_codelens_sum, Icons.Filled.Insights),
    FeatureRow(LspFeature.DOCUMENT_LINKS, R.string.lspfeat_links, R.string.lspfeat_links_sum, Icons.AutoMirrored.Filled.OpenInNew),
    FeatureRow(LspFeature.SEMANTIC_TOKENS, R.string.lspfeat_semantic, R.string.lspfeat_semantic_sum, Icons.Filled.Palette),
)
