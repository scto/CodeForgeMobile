// Modul: :feature:editor
package com.codeforge.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.editor.OpenFile

/** Dialog mit Speichern/Verwerfen beim Schließen. */
@Composable
fun SaveOnCloseDialog(
    modifier: Modifier = Modifier,
    dirtyFiles: List<OpenFile>,
    saveErrors: Map<String, String>,
    onSaveAll: () -> Unit,
    onDiscardAll: () -> Unit,
    onCancel: () -> Unit
) {
    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = CfColors.panel,
        modifier = modifier,
        title = {
            Text(
                text = stringRes(R.string.save_on_close_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringRes(R.string.save_on_close_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (file in dirtyFiles) {
                        val error = saveErrors[file.path]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = if (error != null) CfColors.error else CfColors.brand,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = file.path.substringAfterLast('/'),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (error != null) CfColors.error else CfColors.text
                                )
                            }
                            Text(
                                text = file.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = CfColors.textSecondary,
                                modifier = Modifier.padding(start = 32.dp)
                            )
                            if (error != null) {
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CfColors.error,
                                    modifier = Modifier.padding(start = 32.dp, top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSaveAll) {
                Text(stringRes(R.string.save_on_close_save))
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDiscardAll,
                    colors = ButtonDefaults.textButtonColors(contentColor = CfColors.error)
                ) {
                    Text(stringRes(R.string.save_on_close_discard))
                }
                TextButton(onClick = onCancel) {
                    Text(stringRes(R.string.save_on_close_cancel))
                }
            }
        }
    )
}
