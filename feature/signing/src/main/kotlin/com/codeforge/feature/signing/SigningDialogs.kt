// Modul: :feature:signing
package com.codeforge.feature.signing

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.content.ClipData
import com.codeforge.ui3.CfChip
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.domain.model.KeyAlgorithm
import com.codeforge.core.domain.model.KeystoreInfo
import com.codeforge.core.domain.model.PasswordStrength
import com.codeforge.core.domain.model.ProjectSigningAssignment
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import java.io.File

// Dialoge der Signatur-Verwaltung: Erstellen, Importieren, Details, Zuordnen, Export, Löschen.

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateKeystoreDialog(
    state: CreateKeystoreFormState,
    onIntent: (SigningUiIntent) -> Unit
) {
    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = { onIntent(SigningUiIntent.DismissCreateDialog) },
        title = { Text(stringRes(R.string.signing_new_keystore)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = state.fileName,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateFileName(it)) },
                    label = { Text(stringRes(R.string.signing_file_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.alias,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateAlias(it)) },
                    label = { Text(stringRes(R.string.signing_alias)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.validityYears.toString(),
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateValidityYears(it.toIntOrNull() ?: 25)) },
                    label = { Text(stringRes(R.string.signing_validity_years)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.commonName,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateCommonName(it)) },
                    label = { Text(stringRes(R.string.signing_common_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.organization,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateOrganization(it)) },
                    label = { Text(stringRes(R.string.signing_organization)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.country,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateCountry(it)) },
                    label = { Text(stringRes(R.string.signing_country)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Algorithmus Auswahl
                Text(stringRes(R.string.signing_algorithm), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyAlgorithm.entries.forEach { alg ->
                        CfChip(
                            label = alg.name.replace("_", " "),
                            selected = state.algorithm == alg,
                            onClick = { onIntent(SigningUiIntent.UpdateCreateAlgorithm(alg)) },
                        )
                    }
                }

                // Passwort
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = state.storePassword,
                    onValueChange = { onIntent(SigningUiIntent.UpdateCreateStorePassword(it)) },
                    label = { Text(stringRes(R.string.signing_store_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Stärkeanzeige
                if (state.storePassword.isNotEmpty()) {
                    val strengthText = when (state.passwordStrength) {
                        PasswordStrength.VERY_WEAK -> stringRes(R.string.signing_strength_very_weak)
                        PasswordStrength.WEAK -> stringRes(R.string.signing_strength_weak)
                        PasswordStrength.MEDIUM -> stringRes(R.string.signing_strength_medium)
                        PasswordStrength.STRONG -> stringRes(R.string.signing_strength_strong)
                        PasswordStrength.VERY_STRONG -> stringRes(R.string.signing_strength_very_strong)
                    }
                    val progress = state.passwordStrength.score / 5f
                    val color = when (state.passwordStrength) {
                        PasswordStrength.VERY_WEAK, PasswordStrength.WEAK -> CfColors.error
                        PasswordStrength.MEDIUM -> CfColors.rating
                        PasswordStrength.STRONG, PasswordStrength.VERY_STRONG -> CfColors.success
                    }
                    Column {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = color,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringRes(R.string.signing_password_strength, strengthText),
                            style = MaterialTheme.typography.bodySmall,
                            color = color
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.useSamePassword,
                        onCheckedChange = { onIntent(SigningUiIntent.SetCreateUseSamePassword(it)) }
                    )
                    Text(stringRes(R.string.signing_same_password), style = MaterialTheme.typography.bodySmall)
                }

                if (!state.useSamePassword) {
                    OutlinedTextField(
                        shape = MaterialTheme.shapes.small,
                        value = state.keyPassword,
                        onValueChange = { onIntent(SigningUiIntent.UpdateCreateKeyPassword(it)) },
                        label = { Text(stringRes(R.string.signing_key_password)) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                state.errorMessage?.let { err ->
                    Text(err, color = CfColors.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onIntent(SigningUiIntent.SubmitCreateKeystore) },
                enabled = state.canSubmit
            ) {
                if (state.isCreating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                }
                Text(stringRes(R.string.signing_btn_create))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(SigningUiIntent.DismissCreateDialog) }) {
                Text(stringRes(R.string.common_abbrechen))
            }
        }
    )
}

@Composable
internal fun ImportKeystoreDialog(
    state: ImportKeystoreFormState,
    onIntent: (SigningUiIntent) -> Unit
) {
    val context = LocalContext.current
    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            var fileName = "imported.keystore"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIndex) ?: fileName
                    }
                }
                val cacheFile = File(context.cacheDir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    cacheFile.outputStream().use { output -> input.copyTo(output) }
                }
                onIntent(SigningUiIntent.UpdateImportFilePath(cacheFile.absolutePath))
                if (state.customName.isBlank()) {
                    onIntent(SigningUiIntent.UpdateImportCustomName(fileName))
                }
            } catch (_: Exception) {}
        }
    }

    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = { onIntent(SigningUiIntent.DismissImportDialog) },
        title = { Text(stringRes(R.string.signing_import_keystore)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalButton(
                    onClick = { openDocLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringRes(R.string.signing_saf_pick_file))
                }

                Text(
                    text = stringRes(R.string.signing_supported_formats),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.filePath,
                    onValueChange = { onIntent(SigningUiIntent.UpdateImportFilePath(it)) },
                    label = { Text(stringRes(R.string.signing_file_name)) },
                    placeholder = { Text("/sdcard/Download/my-key.keystore") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.storePassword,
                    onValueChange = { onIntent(SigningUiIntent.UpdateImportPassword(it)) },
                    label = { Text(stringRes(R.string.signing_store_password)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(

                    shape = MaterialTheme.shapes.small,
                    value = state.customName,
                    onValueChange = { onIntent(SigningUiIntent.UpdateImportCustomName(it)) },
                    label = { Text("Neuer Name (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                state.errorMessage?.let { err ->
                    Text(err, color = CfColors.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onIntent(SigningUiIntent.SubmitImportKeystore) },
                enabled = state.canSubmit
            ) {
                if (state.isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(6.dp))
                }
                Text(stringRes(R.string.signing_btn_import))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(SigningUiIntent.DismissImportDialog) }) {
                Text(stringRes(R.string.common_abbrechen))
            }
        }
    )
}

@Composable
internal fun KeystoreDetailsDialog(
    keystore: KeystoreInfo,
    assignments: List<ProjectSigningAssignment>,
    onAssignClick: () -> Unit,
    onRemoveAssignment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = { Text(keystore.name) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Format: ${keystore.type}", style = MaterialTheme.typography.bodySmall)
                Text("Pfad: ${keystore.filePath}", style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)

                // 47.5: Verwendet in Projekten
                Card(
                    colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringRes(R.string.signing_used_in_projects),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FilledTonalButton(
                                onClick = onAssignClick,
                                contentPadding = ButtonDefaults.TextButtonContentPadding
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringRes(R.string.signing_assign_project_btn), fontSize = 12.sp)
                            }
                        }

                        if (assignments.isEmpty()) {
                            Text(
                                text = stringRes(R.string.signing_no_projects_assigned),
                                style = MaterialTheme.typography.bodySmall,
                                color = CfColors.textSecondary
                            )
                        } else {
                            assignments.forEach { a ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = a.projectPath.substringAfterLast('/'),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${a.projectPath} (Alias: ${a.alias})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CfColors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveAssignment(a.projectPath) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringRes(R.string.signing_remove_assignment),
                                            tint = CfColors.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                keystore.entries.forEach { entry ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Alias: ${entry.alias}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (entry.creationDate.isNotBlank()) {
                                Text("Erstellt: ${entry.creationDate}", style = MaterialTheme.typography.bodySmall)
                            }

                            entry.primaryCertificate?.let { cert ->
                                if (cert.owner.isNotBlank()) {
                                    Text("Inhaber: ${cert.owner}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (cert.validFrom.isNotBlank()) {
                                    Text("Gültig: ${cert.validFrom} bis ${cert.validUntil}", style = MaterialTheme.typography.bodySmall)
                                }
                                if (cert.publicKeyAlgorithm.isNotBlank()) {
                                    Text("Algorithmus: ${cert.publicKeyAlgorithm}", style = MaterialTheme.typography.bodySmall)
                                }

                                if (cert.sha256Fingerprint.isNotBlank()) {
                                    FingerprintRow(label = "SHA-256", fingerprint = cert.sha256Fingerprint, context = context)
                                }
                                if (cert.sha1Fingerprint.isNotBlank()) {
                                    FingerprintRow(label = "SHA-1", fingerprint = cert.sha1Fingerprint, context = context)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.pw_ok))
            }
        }
    )
}

@Composable
internal fun FingerprintRow(
    label: String,
    fingerprint: String,
    context: Context
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Text(
                text = fingerprint,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary
            )
        }
        IconButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, fingerprint))
        }) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssignProjectDialog(
    keystore: KeystoreInfo,
    recentProjects: List<RecentProject>,
    selectedProjectPath: String,
    selectedAlias: String,
    onProjectChange: (String) -> Unit,
    onAliasChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandedProject by remember { mutableStateOf(false) }
    var expandedAlias by remember { mutableStateOf(false) }
    val availableAliases = remember(keystore) { keystore.entries.map { it.alias }.ifEmpty { listOf(keystore.primaryAlias.orEmpty()).filter { it.isNotBlank() } } }

    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = { Text(stringRes(R.string.signing_assign_project_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Projekt-Auswahl
                if (recentProjects.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = expandedProject,
                        onExpandedChange = { expandedProject = it }
                    ) {
                        OutlinedTextField(
                            shape = MaterialTheme.shapes.small,
                            value = selectedProjectPath,
                            onValueChange = onProjectChange,
                            label = { Text(stringRes(R.string.signing_select_project)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedProject) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = expandedProject,
                            onDismissRequest = { expandedProject = false }
                        ) {
                            recentProjects.forEach { project ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(project.name, fontWeight = FontWeight.Bold)
                                            Text(project.path, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                                        }
                                    },
                                    onClick = {
                                        onProjectChange(project.path)
                                        expandedProject = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        shape = MaterialTheme.shapes.small,
                        value = selectedProjectPath,
                        onValueChange = onProjectChange,
                        label = { Text(stringRes(R.string.signing_select_project)) },
                        placeholder = { Text("/data/data/com.termux/files/home/MyProject") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // Alias-Auswahl
                if (availableAliases.size > 1) {
                    ExposedDropdownMenuBox(
                        expanded = expandedAlias,
                        onExpandedChange = { expandedAlias = it }
                    ) {
                        OutlinedTextField(
                            shape = MaterialTheme.shapes.small,
                            value = selectedAlias,
                            onValueChange = onAliasChange,
                            label = { Text(stringRes(R.string.signing_select_alias)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedAlias) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                            readOnly = true
                        )
                        ExposedDropdownMenu(
                            expanded = expandedAlias,
                            onDismissRequest = { expandedAlias = false }
                        ) {
                            availableAliases.forEach { alias ->
                                DropdownMenuItem(
                                    text = { Text(alias) },
                                    onClick = {
                                        onAliasChange(alias)
                                        expandedAlias = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        shape = MaterialTheme.shapes.small,
                        value = selectedAlias,
                        onValueChange = onAliasChange,
                        label = { Text(stringRes(R.string.signing_alias)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = selectedProjectPath.isNotBlank() && selectedAlias.isNotBlank()
            ) {
                Text(stringRes(R.string.pw_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.common_abbrechen))
            }
        }
    )
}

@Composable
internal fun ExportConfirmDialog(
    keystore: KeystoreInfo,
    targetPath: String,
    onTargetPathChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = CfColors.error)
                Spacer(Modifier.width(8.dp))
                Text(stringRes(R.string.signing_export_warning_title))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringRes(R.string.signing_export_warning_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.error
                )
                Text(
                    text = stringRes(R.string.signing_export_contains_private_key),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary
                )
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = targetPath,
                    onValueChange = onTargetPathChange,
                    label = { Text("Zielpfad") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CfColors.error)
            ) {
                Text(stringRes(R.string.signing_export_keystore))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.common_abbrechen))
            }
        }
    )
}

@Composable
internal fun DeleteConfirmDialog(
    keystore: KeystoreInfo,
    warningProjects: List<String> = emptyList(),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        containerColor = CfColors.panel,
        onDismissRequest = onDismiss,
        title = { Text(stringRes(R.string.signing_delete_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringRes(R.string.signing_delete_confirm_text, keystore.name))

                if (warningProjects.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringRes(
                                R.string.signing_delete_warning_projects,
                                warningProjects.joinToString(", ") { it.substringAfterLast('/') }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = CfColors.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = CfColors.error)
            ) {
                Text(stringRes(R.string.signing_delete_keystore))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.common_abbrechen))
            }
        }
    )
}

internal const val BYTES_PER_KB = 1024
internal const val MONO_SP = 11
internal const val BANNER_ALPHA = 0.10f
internal const val BANNER_BORDER_ALPHA = 0.35f
