// Modul: :feature:signing
package com.codeforge.feature.signing

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.model.GradleSigningSnippet
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs

/** Route des Signing-Bildschirms. */
@Composable
fun SigningRoute(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {},
    viewModel: SigningViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    SigningScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}

/** Signing-Bildschirm mit Reitern für Keystores, Zuordnung und Signieren. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SigningScreen(
    state: SigningUiState,
    onIntent: (SigningUiIntent) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onIntent(SigningUiIntent.DismissUserMessage)
        }
    }

    SettingsScaffold(
        title = stringRes(R.string.settings_keystore_manager_title),
        onBack = onNavigateBack,
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            CfIconButton(Icons.Default.Refresh, stringRes(R.string.common_aktualisieren), { onIntent(SigningUiIntent.RefreshKeystores) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Warnung bei fehlenden Tools
            if (!state.isJdkAvailable) {
                SigningBanner(Icons.Default.Warning, stringRes(R.string.signing_jdk_nicht_installiert), CfColors.error)
            }
            if (!state.isApksignerAvailable) {
                SigningBanner(Icons.Default.Warning, stringRes(R.string.signing_apksigner_nicht_installiert), CfColors.error)
            }

            // Aktive Build-Signatur-Banner
            if (state.activeBuildSigning.isNotEmpty()) {
                val activeKsPath = state.activeBuildSigning[GradleSigningSnippet.ENV_KEYSTORE_PATH].orEmpty()
                val activeAlias = state.activeBuildSigning[GradleSigningSnippet.ENV_KEYSTORE_ALIAS].orEmpty()
                SigningBanner(
                    Icons.Default.Security,
                    stringRes(R.string.signing_gradle_active_banner, activeKsPath.substringAfterLast("/"), activeAlias),
                    CfColors.brand,
                    actionLabel = stringRes(R.string.signing_gradle_deactivate_btn),
                    onAction = { onIntent(SigningUiIntent.DeactivateBuildSigning) },
                )
            }

            CfTabs(
                tabs = listOf(
                    CfTab(stringRes(R.string.signing_tab_keystores), state.keystores.size.takeIf { it > 0 }),
                    CfTab(stringRes(R.string.signing_tab_sign_apk)),
                    CfTab(stringRes(R.string.signing_tab_gradle_config)),
                ),
                selected = state.activeTab.ordinal,
                onSelect = { onIntent(SigningUiIntent.SelectTab(SigningTab.entries[it])) },
            )

            when (state.activeTab) {
                SigningTab.KEYSTORES -> KeystoresTabContent(state = state, onIntent = onIntent)
                SigningTab.SIGN_APK -> SignApkTabContent(state = state, onIntent = onIntent)
                SigningTab.GRADLE_CONFIG -> GradleConfigTabContent(state = state, onIntent = onIntent)
            }
        }
    }

    // Dialoge
    if (state.isCreateDialogVisible) {
        CreateKeystoreDialog(state = state.createForm, onIntent = onIntent)
    }

    if (state.isImportDialogVisible) {
        ImportKeystoreDialog(state = state.importForm, onIntent = onIntent)
    }

    if (state.isDetailsDialogVisible && state.selectedKeystore != null) {
        val ks = state.selectedKeystore
        val assignments = state.projectAssignments.filter { it.keystoreId == ks.id }
        KeystoreDetailsDialog(
            keystore = ks,
            assignments = assignments,
            onAssignClick = { onIntent(SigningUiIntent.OpenAssignProjectDialog(ks)) },
            onRemoveAssignment = { path -> onIntent(SigningUiIntent.RemoveProjectAssignment(path)) },
            onDismiss = { onIntent(SigningUiIntent.DismissDetails) }
        )
    }

    if (state.isAssignProjectDialogVisible && state.assignProjectKeystore != null) {
        AssignProjectDialog(
            keystore = state.assignProjectKeystore,
            recentProjects = state.recentProjects,
            selectedProjectPath = state.assignSelectedProjectPath,
            selectedAlias = state.assignSelectedAlias,
            onProjectChange = { onIntent(SigningUiIntent.SelectAssignProject(it)) },
            onAliasChange = { onIntent(SigningUiIntent.SelectAssignAlias(it)) },
            onConfirm = { onIntent(SigningUiIntent.SubmitAssignProject) },
            onDismiss = { onIntent(SigningUiIntent.DismissAssignProjectDialog) }
        )
    }

    if (state.isExportConfirmDialogVisible && state.keystoreToExport != null) {
        ExportConfirmDialog(
            keystore = state.keystoreToExport,
            targetPath = state.exportTargetPath,
            onTargetPathChange = { onIntent(SigningUiIntent.UpdateExportTargetPath(it)) },
            onConfirm = { onIntent(SigningUiIntent.ConfirmExport) },
            onDismiss = { onIntent(SigningUiIntent.DismissExportConfirm) }
        )
    }

    if (state.isDeleteConfirmDialogVisible && state.keystoreToDelete != null) {
        DeleteConfirmDialog(
            keystore = state.keystoreToDelete,
            warningProjects = state.deleteWarningProjects,
            onConfirm = { onIntent(SigningUiIntent.ConfirmDelete) },
            onDismiss = { onIntent(SigningUiIntent.DismissDeleteConfirm) }
        )
    }
}
