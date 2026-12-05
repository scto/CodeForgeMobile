// Modul: :feature:editor
package com.codeforge.feature.editor.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontFamily
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.RenameDialogState

/** Dialog zum Umbenennen eines Symbols. */
@Composable
fun RenameDialog(
    modifier: Modifier = Modifier,
    state: RenameDialogState,
    onNameChanged: (String) -> Unit,
    onRequestPreview: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.isPreview) {
        AlertDialog(
            onDismissRequest = onDismiss,
            modifier = modifier,
            containerColor = CfColors.panel,
            shape = MaterialTheme.shapes.large,
            title = {
                Text(text = stringRes(R.string.lsp_rename_title), style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(stringRes(R.string.lsp_rename_new_name), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                    Spacer(modifier = Modifier.height(CfSpace.Xs))
                    OutlinedTextField(
                        value = state.newName,
                        onValueChange = onNameChanged,
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onRequestPreview,
                    enabled = state.newName.isNotBlank() && state.newName != state.currentName
                ) {
                    Text(text = stringRes(R.string.common_preview))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(text = stringRes(R.string.common_abbrechen))
                }
            }
        )
    } else {
        CfDialog(
            title = stringRes(R.string.lsp_rename_preview_title),
            confirmLabel = stringRes(R.string.common_umbenennen),
            onConfirm = onConfirm,
            onDismiss = onDismiss,
            modifier = modifier,
            dismissLabel = stringRes(R.string.common_abbrechen),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringRes(R.string.lsp_rename_preview_summary, state.pendingEditCount, state.pendingFileCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.text
                )
                Spacer(modifier = Modifier.height(CfSpace.S))
                Text(
                    text = "${state.currentName} → ${state.newName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = CfColors.brand
                )
            }
        }
    }
}
