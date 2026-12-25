// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

// ---------- Berechtigungen ----------

/** Berechtigungen als Karten (Status „Erteilt“ bzw. Knopf „Erlauben“). */
@Composable
internal fun PermissionsStep(
    state: OnboardingUiState,
    onEvent: (OnboardingUiEvent) -> Unit,
    onRequestStorage: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StepScaffold(
        icon = Icons.Filled.Lock,
        title = stringRes(R.string.ob_perm_title),
        subtitle = stringRes(R.string.ob_perm_text),
        modifier = modifier,
        bottom = {
            if (!state.requiredPermissionsGranted) {
                Text(stringRes(R.string.ob_perm_required_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.rating)
            } else {
                Text(stringRes(R.string.ob_perm_later), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            CfPrimaryButton(
                stringRes(R.string.ob_continue),
                { onEvent(OnboardingUiEvent.PermissionsContinueClicked) },
                Modifier.fillMaxWidth(),
                enabled = state.requiredPermissionsGranted,
            )
        },
    ) {
        item(key = "storage") {
            PermissionCard(Icons.Filled.Folder, R.string.ob_perm_storage, R.string.ob_perm_storage_text, true, state.storagePermissionGranted, onRequestStorage)
        }
        item(key = "notify") {
            PermissionCard(Icons.Filled.Notifications, R.string.ob_perm_notify, R.string.ob_perm_notify_text, true, state.notificationPermissionGranted, onRequestNotification)
        }
        item(key = "install") {
            PermissionCard(Icons.Filled.InstallMobile, R.string.ob_perm_install, R.string.ob_perm_install_text, false, state.installPackagesGranted, onRequestInstall)
        }
    }
}

@Composable
private fun PermissionCard(icon: ImageVector, title: Int, text: Int, required: Boolean, granted: Boolean, onRequest: () -> Unit) {
    CfCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            CfIconTile(icon, tint = if (granted) CfColors.success else CfColors.brand)
            Spacer(Modifier.size(CfSpace.M))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringRes(title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (required && !granted) CfBadge(stringRes(R.string.ob_required), CfColors.rating)
                }
                Text(stringRes(text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                if (granted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, null, Modifier.size(14.dp), tint = CfColors.success)
                        Spacer(Modifier.size(CfSpace.Xs))
                        Text(stringRes(R.string.ob_granted), style = MaterialTheme.typography.labelSmall, color = CfColors.success)
                    }
                } else {
                    CfPrimaryButton(stringRes(R.string.ob_allow), onRequest)
                }
            }
        }
    }
}

// ---------- Umgebung ----------

/**
 * Gewählte Umgebung einrichten: Termux (Entpacken → `codeforge-env` → Versionen) oder Ubuntu per PRoot
 * (Download → Entpacken → Einrichten → Versionen, mit Prozent, Geschwindigkeit und Restzeit).
 */
@Composable
internal fun BootstrapStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val ubuntu = state.linux == LinuxEnvironment.UBUNTU
    val labels = if (ubuntu) {
        listOf(R.string.ob_boot_download, R.string.ob_boot_extract, R.string.ob_boot_script, R.string.ob_boot_catalog)
    } else {
        listOf(R.string.ob_boot_extract, R.string.ob_boot_script, R.string.ob_boot_catalog)
    }
    val active = activeSegment(state.bootstrapPhase, ubuntu, labels.size)
    StepScaffold(
        icon = Icons.Filled.Terminal,
        title = stringRes(if (ubuntu) R.string.ob_boot_title_ubuntu else R.string.ob_boot_title),
        subtitle = stringRes(if (ubuntu) R.string.ob_boot_text_ubuntu else R.string.ob_boot_text),
        modifier = modifier,
        bottom = {
            if (state.bootstrapPhase == BootstrapPhase.FAILED) {
                CfPrimaryButton(stringRes(R.string.ob_retry), { onEvent(OnboardingUiEvent.RetryBootstrap) }, Modifier.fillMaxWidth())
            }
        },
    ) {
        item(key = "segments") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                labels.forEachIndexed { i, label ->
                    Segment(i + 1, stringRes(label), done = i < active, current = i == active, Modifier.weight(1f))
                }
            }
        }
        item(key = "progress") { BootstrapProgress(state, ubuntu) }
    }
}

// Aktiver Abschnitt (−1 = Fehler, Anzahl = alle fertig).
private fun activeSegment(phase: BootstrapPhase, ubuntu: Boolean, count: Int): Int {
    val offset = if (ubuntu) 1 else 0
    return when (phase) {
        BootstrapPhase.IDLE, BootstrapPhase.DOWNLOADING -> 0
        BootstrapPhase.EXTRACTING -> offset
        BootstrapPhase.SCRIPT -> 1 + offset
        BootstrapPhase.CATALOG -> 2 + offset
        BootstrapPhase.DONE -> count
        BootstrapPhase.FAILED -> -1
    }
}

@Composable
private fun BootstrapProgress(state: OnboardingUiState, ubuntu: Boolean) {
    if (state.bootstrapPhase == BootstrapPhase.FAILED) {
        ErrorLine(state.bootstrapError.orEmpty())
        return
    }
    val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        if (ubuntu && state.bootstrapPhase.ordinal < BootstrapPhase.CATALOG.ordinal) {
            LinearProgressIndicator(progress = { state.bootstrapPercent / FULL_PERCENT }, modifier = Modifier.fillMaxWidth())
            Text("${state.bootstrapPercent} %", style = MaterialTheme.typography.labelSmall, color = CfColors.blueprint)
            state.bootstrapDownload?.let { DownloadLine(it) }
            if (state.bootstrapMessage.isNotBlank()) {
                Text(state.bootstrapMessage, style = mono, color = CfColors.textSecondary, maxLines = 2)
            }
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            val text = when (state.bootstrapPhase) {
                BootstrapPhase.SCRIPT -> R.string.ob_boot_script_text
                BootstrapPhase.CATALOG -> R.string.ob_boot_catalog_text
                else -> R.string.ob_boot_extract_text
            }
            Text(stringRes(text), style = mono, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun Segment(number: Int, label: String, done: Boolean, current: Boolean, modifier: Modifier = Modifier) {
    val bg = when {
        current -> CfColors.brand
        done -> CfColors.brand.copy(alpha = DONE_ALPHA)
        else -> CfColors.elevated
    }
    val fg = if (current) MaterialTheme.colorScheme.onPrimary else CfColors.text
    Column(
        modifier.clip(RoundedCornerShape(SEGMENT_RADIUS)).background(bg).padding(vertical = CfSpace.S),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (done) "✓" else "$number", style = MaterialTheme.typography.labelMedium, color = fg)
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

// ---------- Profile ----------

/** Erkannte Umgebung und Wahl der Profile (Kotlin + Java, Flutter, Native C/C++). */
@Composable
internal fun ProfilesStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    StepScaffold(
        icon = Icons.Filled.Android,
        title = stringRes(R.string.ob_profiles_title),
        subtitle = stringRes(R.string.ob_profiles_text),
        modifier = modifier,
        bottom = {
            CfPrimaryButton(
                stringRes(R.string.ob_continue),
                { onEvent(OnboardingUiEvent.ProfilesConfirmed) },
                Modifier.fillMaxWidth(),
                enabled = state.profiles.isNotEmpty(),
            )
            TextButton(onClick = { onEvent(OnboardingUiEvent.SetupLater) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringRes(R.string.ob_setup_later))
            }
        },
    ) {
        item(key = "env") {
            CfCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.CheckCircle, null, Modifier.size(20.dp), tint = CfColors.success)
                    Spacer(Modifier.size(CfSpace.M))
                    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                        val envTitle = if (state.linux == LinuxEnvironment.UBUNTU) R.string.ob_env_detected_ubuntu else R.string.ob_env_detected
                        Text(stringRes(envTitle), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringRes(R.string.ob_env_detail, state.architecture, formatMb(state.storage.freeMb)),
                            style = MaterialTheme.typography.bodySmall,
                            color = CfColors.textSecondary,
                        )
                        Text(
                            stringRes(R.string.ob_env_sdk, state.sdkRoot),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = CfColors.textSecondary,
                        )
                    }
                }
            }
        }
        SetupProfile.entries.forEachIndexed { i, profile ->
            item(key = profile.name) {
                ProfileCard(i + 1, profile, profile in state.profiles) { onEvent(OnboardingUiEvent.ProfileToggled(profile)) }
            }
        }
    }
}

@Composable
private fun ProfileCard(number: Int, profile: SetupProfile, selected: Boolean, onToggle: () -> Unit) {
    val icon = when (profile) {
        SetupProfile.KOTLIN_JAVA -> Icons.Filled.Android
        SetupProfile.FLUTTER -> Icons.Filled.PhoneAndroid
        SetupProfile.NATIVE -> Icons.Filled.Memory
    }
    CfCard(Modifier.fillMaxWidth(), onClick = onToggle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = selected, onCheckedChange = null)
            Spacer(Modifier.size(CfSpace.S))
            CfIconTile(icon, tint = if (selected) CfColors.brand else CfColors.textSecondary)
            Spacer(Modifier.size(CfSpace.M))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("$number  ${stringRes(profile.title)}", style = MaterialTheme.typography.titleSmall)
                Text(stringRes(profile.subtitle), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                Text(stringRes(profile.tools), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
            }
        }
    }
}

// ---------- Speicher ----------

/** Freier Speicher gegen den Bedarf der Auswahl. */
@Composable
internal fun StorageStep(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val est = state.estimate
    StepScaffold(
        icon = Icons.Filled.Storage,
        title = stringRes(R.string.ob_storage_title),
        subtitle = stringRes(R.string.ob_storage_text),
        modifier = modifier,
        bottom = {
            CfPrimaryButton(
                stringRes(R.string.ob_install_size, formatMb(est.downloadMb.toLong())),
                { onEvent(OnboardingUiEvent.InstallClicked) },
                Modifier.fillMaxWidth(),
                enabled = state.components.isNotEmpty() && !state.catalogLoading,
            )
            CfSecondaryButton(stringRes(R.string.ob_customize), { onEvent(OnboardingUiEvent.CustomizeClicked) }, Modifier.fillMaxWidth())
            TextButton(onClick = { onEvent(OnboardingUiEvent.BackClicked) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringRes(R.string.ob_back))
            }
        },
    ) {
        item(key = "device") { DeviceStorageCard(state.storage) }
        item(key = "plan") { PlanCard(state) }
        item(key = "verdict") { StorageVerdict(state.enoughStorage) }
        catalogStatus(state, onEvent)
    }
}

@Composable
private fun DeviceStorageCard(storage: StorageInfo) {
    CfCard(Modifier.fillMaxWidth()) {
        Text(stringRes(R.string.ob_storage_internal), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.size(CfSpace.S))
        val used = if (storage.totalMb > 0) storage.usedMb.toFloat() / storage.totalMb else 0f
        LinearProgressIndicator(progress = { used }, modifier = Modifier.fillMaxWidth().height(6.dp))
        Spacer(Modifier.size(CfSpace.S))
        ValueRow(stringRes(R.string.ob_storage_used), formatMb(storage.usedMb))
        ValueRow(stringRes(R.string.ob_storage_free), formatMb(storage.freeMb))
    }
}

@Composable
private fun PlanCard(state: OnboardingUiState) {
    val est = state.estimate
    CfCard(Modifier.fillMaxWidth()) {
        Text(stringRes(R.string.ob_storage_selected), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        val names = state.profiles.sortedBy { it.ordinal }.map { stringRes(it.title) }
        Text(names.joinToString(" · "), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.size(CfSpace.S))
        ValueRow(stringRes(R.string.ob_storage_download), formatMb(est.downloadMb.toLong()))
        ValueRow(stringRes(R.string.ob_storage_installed), formatMb(est.installedMb.toLong()))
        ValueRow(
            stringRes(R.string.ob_storage_after),
            formatMb((state.storage.freeMb - est.installedMb).coerceAtLeast(0)),
            color = if (state.enoughStorage) CfColors.success else CfColors.error,
        )
    }
}

@Composable
private fun StorageVerdict(ok: Boolean) {
    val tint = if (ok) CfColors.success else CfColors.error
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(CARD_RADIUS)).background(tint.copy(alpha = TINT_ALPHA)).padding(CfSpace.M),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.CheckCircle, null, Modifier.size(18.dp), tint = tint)
            Spacer(Modifier.size(CfSpace.S))
            Column {
                Text(
                    stringRes(if (ok) R.string.ob_storage_ok else R.string.ob_storage_low),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringRes(if (ok) R.string.ob_storage_ok_text else R.string.ob_storage_low_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                )
            }
        }
    }
}

/** Zeile „Bezeichnung … Wert“. */
@Composable
internal fun ValueRow(label: String, value: String, color: androidx.compose.ui.graphics.Color = CfColors.text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = color, fontWeight = FontWeight.Medium)
    }
}

/** Ladezustand bzw. Fehler der Versionsliste. */
internal fun androidx.compose.foundation.lazy.LazyListScope.catalogStatus(state: OnboardingUiState, onEvent: (OnboardingUiEvent) -> Unit) {
    if (state.catalogLoading && state.components.isEmpty()) {
        item(key = "catalog-loading") { LinearProgressIndicator(Modifier.fillMaxWidth()) }
    }
    state.catalogError?.let { error ->
        item(key = "catalog-error") {
            Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                ErrorLine(stringRes(R.string.ob_catalog_error, error))
                Text(
                    stringRes(R.string.ob_retry),
                    style = MaterialTheme.typography.labelLarge,
                    color = CfColors.brand,
                    modifier = Modifier.clickable(role = Role.Button) { onEvent(OnboardingUiEvent.ReloadCatalog) }.padding(vertical = CfSpace.S),
                )
            }
        }
    }
}

private const val FULL_PERCENT = 100f
private const val DONE_ALPHA = 0.35f
private const val TINT_ALPHA = 0.12f
private val SEGMENT_RADIUS = 8.dp
private val CARD_RADIUS = 12.dp
