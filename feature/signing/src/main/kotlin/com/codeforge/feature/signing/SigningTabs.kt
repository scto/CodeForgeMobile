// Modul: :feature:signing
package com.codeforge.feature.signing

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import com.codeforge.core.domain.model.GradleSigningSnippet
import com.codeforge.core.domain.model.KeystoreInfo
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

// Inhalte der Tabs Keystores, APK signieren und Gradle-Konfiguration (aus SigningScreen).

@Composable
internal fun KeystoresTabContent(
    state: SigningUiState,
    onIntent: (SigningUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        SettingsGroup(Modifier.padding(vertical = 12.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringRes(R.string.signing_keystores_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onIntent(SigningUiIntent.OpenCreateDialog) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringRes(R.string.signing_new_keystore))
                    }
                    OutlinedButton(
                        onClick = { onIntent(SigningUiIntent.OpenImportDialog) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringRes(R.string.signing_import_keystore))
                    }
                }
                // Debug-Key ohne Passworteingabe (Android-Standardwerte), z. B. nach dem Löschen des Standard-Keys.
                OutlinedButton(
                    onClick = { onIntent(SigningUiIntent.CreateDebugKey) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringRes(R.string.signing_create_debug_key))
                }
                Text(
                    stringRes(R.string.signing_debug_key_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary
                )
            }
        }

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.keystores.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Key,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = CfColors.textSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringRes(R.string.signing_keystores_empty),
                        style = MaterialTheme.typography.titleMedium,
                        color = CfColors.text
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringRes(R.string.signing_keystores_empty_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CfColors.textSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.keystores, key = { it.id }) { ks ->
                    KeystoreCard(
                        keystore = ks,
                        isActiveForBuild = state.activeBuildSigning[GradleSigningSnippet.ENV_KEYSTORE_PATH] == ks.filePath,
                        onDetails = { onIntent(SigningUiIntent.OpenDetails(ks)) },
                        onExport = { onIntent(SigningUiIntent.OpenExportConfirm(ks)) },
                        onDelete = { onIntent(SigningUiIntent.OpenDeleteConfirm(ks)) },
                        onActivateBuild = {
                            ks.primaryAlias?.let { alias ->
                                onIntent(SigningUiIntent.ActivateBuildSigning(ks.id, alias))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun KeystoreCard(
    keystore: KeystoreInfo,
    isActiveForBuild: Boolean,
    onDetails: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    onActivateBuild: () -> Unit,
    modifier: Modifier = Modifier
) {
    CfCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            CfIconTile(Icons.Default.Key, tint = if (keystore.isDebugKeystore) CfColors.rating else CfColors.brand)
            Column(Modifier.weight(1f)) {
                Text(keystore.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${stringRes(R.string.signing_aliases)}: ${keystore.entries.joinToString { it.alias }.ifEmpty { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            CfBadge("${keystore.fileSizeBytes / BYTES_PER_KB} KB", CfColors.textSecondary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), modifier = Modifier.padding(top = CfSpace.S)) {
            if (isActiveForBuild) CfBadge(stringRes(R.string.signing_gradle_active_badge), CfColors.success)
            if (keystore.isDebugKeystore) CfBadge(stringRes(R.string.signing_debug_key_badge), CfColors.rating)
        }
        if (keystore.isDebugKeystore) {
            Text(
                stringRes(R.string.signing_debug_key_warning),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.rating,
                modifier = Modifier.padding(top = CfSpace.Xs),
            )
        }
        keystore.entries.firstOrNull()?.primaryCertificate?.sha256Fingerprint?.takeIf { it.isNotBlank() }?.let { sha ->
            Text(
                "SHA-256: $sha",
                fontFamily = FontFamily.Monospace,
                fontSize = MONO_SP.sp,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = CfSpace.Xs),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = CfSpace.M),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CfSecondaryButton(stringRes(R.string.signing_details_title), onDetails)
            CfIconButton(Icons.Default.Share, stringRes(R.string.signing_export_keystore), onExport)
            CfIconButton(Icons.Default.Delete, stringRes(R.string.signing_delete_keystore), onDelete)
            Spacer(Modifier.weight(1f))
            if (!isActiveForBuild && keystore.primaryAlias != null) {
                CfPrimaryButton(stringRes(R.string.signing_gradle_activate_btn), onActivateBuild)
            }
        }
    }
}

// Hinweisleiste unter dem Kopf (fehlende Werkzeuge, aktive Build-Signatur): getönte Fläche, Rand, optional Aktion.
@Composable
internal fun SigningBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CfSpace.L, vertical = CfSpace.Xs)
            .background(color.copy(alpha = BANNER_ALPHA), RoundedCornerShape(CfRadius.Control))
            .border(CfSize.Hairline, color.copy(alpha = BANNER_BORDER_ALPHA), RoundedCornerShape(CfRadius.Control))
            .padding(horizontal = CfSpace.M, vertical = CfSpace.S),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = CfColors.text, modifier = Modifier.weight(1f))
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = color) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignApkTabContent(
    state: SigningUiState,
    onIntent: (SigningUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val form = state.signForm
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            shape = MaterialTheme.shapes.small,
            value = form.inputApkPath,
            onValueChange = { onIntent(SigningUiIntent.UpdateSignInputPath(it)) },
            label = { Text(stringRes(R.string.signing_input_apk)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(

            shape = MaterialTheme.shapes.small,
            value = form.outputApkPath,
            onValueChange = { onIntent(SigningUiIntent.UpdateSignOutputPath(it)) },
            label = { Text(stringRes(R.string.signing_output_apk)) },
            placeholder = { Text("app-release-signed.apk") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        // Keystore Auswahl
        if (state.keystores.isNotEmpty()) {
            Text(stringRes(R.string.signing_select_keystore), style = MaterialTheme.typography.titleSmall)
            var expandedKs by remember { mutableStateOf(false) }
            val selectedKs = state.keystores.firstOrNull { it.id == form.selectedKeystoreId }

            ExposedDropdownMenuBox(
                expanded = expandedKs,
                onExpandedChange = { expandedKs = !expandedKs }
            ) {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.small,
                    value = selectedKs?.name.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringRes(R.string.signing_select_keystore)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedKs) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = expandedKs,
                    onDismissRequest = { expandedKs = false }
                ) {
                    state.keystores.forEach { ks ->
                        DropdownMenuItem(
                            text = { Text(ks.name) },
                            onClick = {
                                onIntent(SigningUiIntent.SelectSignKeystore(ks.id))
                                expandedKs = false
                            }
                        )
                    }
                }
            }

            // Alias Auswahl
            val aliases = selectedKs?.entries?.map { it.alias }.orEmpty()
            if (aliases.isNotEmpty()) {
                var expandedAlias by remember { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expandedAlias,
                    onExpandedChange = { expandedAlias = !expandedAlias }
                ) {
                    OutlinedTextField(
                        shape = MaterialTheme.shapes.small,
                        value = form.selectedAlias,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringRes(R.string.signing_select_alias)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedAlias) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedAlias,
                        onDismissRequest = { expandedAlias = false }
                    ) {
                        aliases.forEach { alias ->
                            DropdownMenuItem(
                                text = { Text(alias) },
                                onClick = {
                                    onIntent(SigningUiIntent.SelectSignAlias(alias))
                                    expandedAlias = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Schema-Optionen
        Column {
            Text("Signature Schemes", style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.v1SigningEnabled, onCheckedChange = { onIntent(SigningUiIntent.SetV1Signing(it)) })
                Text(stringRes(R.string.signing_scheme_v1), style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.v2SigningEnabled, onCheckedChange = { onIntent(SigningUiIntent.SetV2Signing(it)) })
                Text(stringRes(R.string.signing_scheme_v2), style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.v3SigningEnabled, onCheckedChange = { onIntent(SigningUiIntent.SetV3Signing(it)) })
                Text(stringRes(R.string.signing_scheme_v3), style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.v4SigningEnabled, onCheckedChange = { onIntent(SigningUiIntent.SetV4Signing(it)) })
                Text(stringRes(R.string.signing_scheme_v4), style = MaterialTheme.typography.bodyMedium)
            }
        }

        form.errorMessage?.let { err ->
            Text(err, color = CfColors.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { onIntent(SigningUiIntent.SubmitSignApk) },
            enabled = form.canSubmit,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (form.isSigning) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(8.dp))
            }
            Text(stringRes(R.string.signing_btn_sign))
        }

        // Ergebnis
        form.signResult?.let { res ->
            if (res.success) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CfColors.brand)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringRes(R.string.signing_verified_success),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = CfColors.text
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringRes(
                                R.string.signing_signed_apk_created,
                                res.outputApkPath.orEmpty(),
                                "${(res.outputApkSizeBytes ?: 0L) / 1024} KB"
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CfColors.text
                        )

                        res.verificationResult?.let { vRes ->
                            Spacer(Modifier.height(12.dp))
                            Text("Verifikation:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                if (vRes.v1SchemeVerified) Text("V1 ✓", style = MaterialTheme.typography.bodySmall)
                                if (vRes.v2SchemeVerified) Text("V2 ✓", style = MaterialTheme.typography.bodySmall)
                                if (vRes.v3SchemeVerified) Text("V3 ✓", style = MaterialTheme.typography.bodySmall)
                                if (vRes.v4SchemeVerified) Text("V4 ✓", style = MaterialTheme.typography.bodySmall)
                            }
                            vRes.certificates.firstOrNull()?.let { cert ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Zertifikat: ${cert.owner}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "SHA-256: ${cert.sha256Fingerprint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GradleConfigTabContent(
    state: SigningUiState,
    onIntent: (SigningUiIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringRes(R.string.signing_gradle_snippet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringRes(R.string.signing_gradle_snippet_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CfColors.textSecondary
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CfColors.elevated),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("app/build.gradle.kts", style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("signingConfigs", state.gradleSnippet))
                        copied = true
                    }) {
                        Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, contentDescription = null)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = state.gradleSnippet,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
