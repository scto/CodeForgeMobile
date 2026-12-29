// Modul: :feature:plugins
package com.codeforge.feature.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.security.ScanFinding
import com.codeforge.core.domain.extension.security.ScanSeverity
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSpace

/** Ergebnis des Sicherheits-Scans vor einer Installation aus dem Speicher: Funde je Gewicht, Abbrechen oder Installieren. */
@Composable
internal fun SecurityScanDialogView(dialog: SecurityScanDialog, onEvent: (PluginsUiEvent) -> Unit) {
    val danger = dialog.report.maxSeverity == ScanSeverity.DANGER
    CfDialog(
        title = stringRes(R.string.plugin_scan_title),
        confirmLabel = stringRes(R.string.plugin_scan_install),
        onConfirm = { onEvent(PluginsUiEvent.SecurityScanConfirmed) },
        onDismiss = { onEvent(PluginsUiEvent.SecurityScanDismissed) },
        dismissLabel = stringRes(R.string.plugin_scan_cancel),
        destructive = danger,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Text(stringRes(R.string.plugin_scan_intro, dialog.name), style = MaterialTheme.typography.bodyMedium)
            if (danger) {
                Text(stringRes(R.string.plugin_scan_danger), style = MaterialTheme.typography.bodySmall, color = CfColors.error)
            }
            LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                items(dialog.report.findings) { FindingRow(it) }
            }
            if (dialog.report.libraryHits > 0) {
                Text(
                    stringRes(R.string.plugin_scan_library_hits, dialog.report.libraryHits),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun FindingRow(finding: ScanFinding) {
    val color = severityColor(finding.severity)
    Row {
        Spacer(Modifier.padding(top = 6.dp).size(8.dp).background(color, CircleShape))
        Spacer(Modifier.width(CfSpace.S))
        Column {
            Text(finding.message, style = MaterialTheme.typography.titleSmall, color = color)
            Text(
                listOf(finding.location, finding.category.name.lowercase()).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = CfColors.textSecondary,
            )
        }
    }
}

@Composable
@ReadOnlyComposable
private fun severityColor(severity: ScanSeverity): Color = when (severity) {
    ScanSeverity.INFO -> CfColors.text
    ScanSeverity.WARNING -> CfColors.rating
    ScanSeverity.DANGER -> CfColors.error
}
