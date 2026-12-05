package com.codeforge.feature.projectsettings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.codeforge.core.domain.model.BuildTypeSettings
import com.codeforge.core.domain.model.ProjectBuildSettings
import com.codeforge.core.domain.model.ProjectSigningAssignment
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs

/** Bildschirm der Projekteinstellungen (Build-Typen) im UI3-Stil: Tabs Release/Debug, Optionen und Signatur als Gruppen. */
@Composable
fun ProjectSettingsScreen(
    state: ProjectSettingsUiState,
    onIntent: (ProjectSettingsIntent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsScaffold(
        title = stringRes(R.string.project_settings_title),
        onBack = onNavigateBack,
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(CfColors.panel).navigationBarsPadding()) {
                HorizontalDivider(color = CfColors.border)
                CfPrimaryButton(
                    stringRes(R.string.common_speichern),
                    { onIntent(ProjectSettingsIntent.Save) },
                    Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.S),
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(CfSpace.S),
        ) {
            val tabs = listOf(ProjectBuildTypeTab.RELEASE, ProjectBuildTypeTab.DEBUG)
            CfTabs(
                tabs = listOf(
                    CfTab(stringRes(R.string.project_settings_build_type_release)),
                    CfTab(stringRes(R.string.project_settings_build_type_debug)),
                ),
                selected = tabs.indexOf(state.selectedTab).coerceAtLeast(0),
                onSelect = { onIntent(ProjectSettingsIntent.SelectTab(tabs[it])) },
            )
            BuildOptionsGroup(state.currentTabSettings, onIntent)
            SigningGroup(state, onIntent)
        }
    }
}

@Composable
private fun BuildOptionsGroup(current: BuildTypeSettings, onIntent: (ProjectSettingsIntent) -> Unit) {
    CfGroup(title = stringRes(R.string.project_settings_group_build)) {
        CfSwitchRow(
            title = stringRes(R.string.project_settings_minify),
            subtitle = stringRes(R.string.project_settings_minify_desc),
            checked = current.minifyEnabled,
            onCheckedChange = { onIntent(ProjectSettingsIntent.ToggleMinify(it)) },
        )
        HorizontalDivider(color = CfColors.border)
        // Shrink setzt Minify voraus.
        CfSwitchRow(
            title = stringRes(R.string.project_settings_shrink),
            subtitle = stringRes(R.string.project_settings_shrink_desc),
            checked = current.shrinkResources,
            enabled = current.minifyEnabled,
            onCheckedChange = { onIntent(ProjectSettingsIntent.ToggleShrink(it)) },
        )
        HorizontalDivider(color = CfColors.border)
        CfSwitchRow(
            title = stringRes(R.string.project_settings_crunch),
            subtitle = stringRes(R.string.project_settings_crunch_desc),
            checked = current.crunchPngs,
            onCheckedChange = { onIntent(ProjectSettingsIntent.ToggleCrunch(it)) },
        )
        HorizontalDivider(color = CfColors.border)
        CfSwitchRow(
            title = stringRes(R.string.project_settings_debuggable),
            subtitle = stringRes(R.string.project_settings_debuggable_desc),
            checked = current.debuggable,
            onCheckedChange = { onIntent(ProjectSettingsIntent.ToggleDebuggable(it)) },
        )
    }
}

@Composable
private fun SigningGroup(state: ProjectSettingsUiState, onIntent: (ProjectSettingsIntent) -> Unit) {
    val current = state.currentTabSettings
    CfGroup(title = stringRes(R.string.project_settings_signing)) {
        CfSwitchRow(
            title = stringRes(R.string.project_settings_signing),
            subtitle = stringRes(R.string.project_settings_signing_desc),
            checked = current.signingEnabled,
            onCheckedChange = { onIntent(ProjectSettingsIntent.ToggleSigning(it)) },
        )
        if (current.signingEnabled) {
            HorizontalDivider(color = CfColors.border)
            val assign = state.signingAssignment
            Text(
                text = if (assign != null) {
                    stringRes(R.string.project_settings_signing_assigned, assign.alias, assign.keystoreId)
                } else {
                    stringRes(R.string.project_settings_signing_default)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (assign != null) CfColors.brand else CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.S),
            )
            CfSecondaryButton(
                stringRes(R.string.project_settings_signing_manage),
                { onIntent(ProjectSettingsIntent.OpenSigningManager) },
                Modifier.fillMaxWidth().padding(start = CfSpace.M, end = CfSpace.M, bottom = CfSpace.M),
            )
        }
    }
}

@Preview(name = "ProjectSettingsScreen Preview")
@Composable
private fun ProjectSettingsScreenPreview() {
    MaterialTheme {
        Surface {
            ProjectSettingsScreen(
                state = ProjectSettingsUiState(
                    projectPath = "/sample/project",
                    settings = ProjectBuildSettings(
                        projectPath = "/sample/project",
                        release = BuildTypeSettings(
                            minifyEnabled = true,
                            shrinkResources = true,
                            crunchPngs = true,
                            debuggable = false,
                            signingEnabled = true
                        )
                    ),
                    signingAssignment = ProjectSigningAssignment(
                        projectPath = "/sample/project",
                        keystoreId = "release-keystore",
                        alias = "my-key"
                    )
                ),
                onIntent = {},
                onNavigateBack = {}
            )
        }
    }
}
