// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import kotlinx.coroutines.flow.collectLatest

/** Route des Klon-Bildschirms: verbindet das ViewModel mit der UI und navigiert nach erfolgreichem Klonen. */
@Composable
fun GitCloneRoute(
    modifier: Modifier = Modifier,
    onCloned: (rootPath: String) -> Unit,
    viewModel: GitCloneViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(GitCloneUiEvent.ScreenResumed)
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is GitCloneUiEffect.NavigateToFileTree -> onCloned(effect.rootPath)
            }
        }
    }

    GitCloneScreen(modifier = modifier, uiState = uiState, onEvent = viewModel::onEvent)
}

@Composable
private fun GitCloneScreen(
    modifier: Modifier = Modifier,
    uiState: GitCloneUiState,
    onEvent: (GitCloneUiEvent) -> Unit
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = CfColors.canvas,
        contentColor = CfColors.text
    ) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
            Text(stringRes(R.string.git_repository_klonen), style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(16.dp))

            val fieldsEnabled = uiState.phase != GitClonePhase.CLONING

            OutlinedTextField(
                value = uiState.repositoryUrl,
                onValueChange = { onEvent(GitCloneUiEvent.UrlChanged(it)) },
                label = { Text(stringRes(R.string.git_repository_url)) },
                enabled = fieldsEnabled,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.targetDirectory,
                onValueChange = { onEvent(GitCloneUiEvent.TargetDirChanged(it)) },
                label = { Text(stringRes(R.string.git_zielverzeichnis)) },
                enabled = fieldsEnabled,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            CloneBranchField(uiState = uiState, enabled = fieldsEnabled, onEvent = onEvent)

            Spacer(modifier = Modifier.height(8.dp))

            CloneSwitchRow(
                title = stringRes(R.string.git_clone_submodules),
                hint = stringRes(R.string.git_clone_submodules_hint),
                checked = uiState.submodules,
                enabled = fieldsEnabled,
                onChange = { onEvent(GitCloneUiEvent.SubmodulesChanged(it)) },
            )
            CloneSwitchRow(
                title = stringRes(R.string.git_clone_flach),
                hint = stringRes(R.string.git_clone_flach_hinweis),
                checked = uiState.shallow,
                enabled = fieldsEnabled,
                onChange = { onEvent(GitCloneUiEvent.ShallowChanged(it)) },
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (uiState.phase) {
                GitClonePhase.IDLE -> {
                    Button(onClick = { onEvent(GitCloneUiEvent.CloneClicked) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringRes(R.string.git_klonen))
                    }
                }

                GitClonePhase.CLONING -> {
                    Text(uiState.currentTask.ifBlank { Res.string(R.string.git_klonen_laeuft) }, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { uiState.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GitClonePhase.DONE -> {
                    Text(stringRes(R.string.git_repository_geklont), style = MaterialTheme.typography.bodyMedium)
                }

                GitClonePhase.FAILED -> {
                    Text(
                        uiState.errorMessage ?: stringRes(R.string.common_klonen_fehlgeschlagen),
                        color = CfColors.error
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = { onEvent(GitCloneUiEvent.RetryClicked) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringRes(R.string.common_erneut_versuchen))
                    }
                }
            }
        }
    }
}

// Branch-Feld: freie Eingabe oder Auswahl aus den geladenen Branches des Remotes; leer = Standard-Branch.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloneBranchField(
    uiState: GitCloneUiState,
    enabled: Boolean,
    onEvent: (GitCloneUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val open = expanded && uiState.remoteBranches.isNotEmpty()
    Column(modifier = modifier.fillMaxWidth()) {
        ExposedDropdownMenuBox(expanded = open, onExpandedChange = { expanded = it && enabled }) {
            OutlinedTextField(
                value = uiState.branch,
                onValueChange = { onEvent(GitCloneUiEvent.BranchChanged(it)) },
                label = { Text(stringRes(R.string.git_clone_branch)) },
                placeholder = uiState.defaultBranch?.let { default -> { Text(default) } },
                singleLine = true,
                enabled = enabled,
                trailingIcon = { LoadBranchesButton(uiState, enabled, onEvent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled),
            )
            ExposedDropdownMenu(expanded = open, onDismissRequest = { expanded = false }) {
                BranchMenuItems(uiState) { picked ->
                    onEvent(GitCloneUiEvent.BranchChanged(picked))
                    expanded = false
                }
            }
        }
        BranchInfo(uiState)
    }
}

// Standard-Branch wird als leeres Feld übernommen (git clone ohne -b).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BranchMenuItems(uiState: GitCloneUiState, onPick: (String) -> Unit) {
    uiState.remoteBranches.forEach { name ->
        val isDefault = name == uiState.defaultBranch
        DropdownMenuItem(
            text = { Text(if (isDefault) stringRes(R.string.git_clone_default_branch, name) else name) },
            onClick = { onPick(if (isDefault) "" else name) },
            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
        )
    }
}

@Composable
private fun LoadBranchesButton(uiState: GitCloneUiState, enabled: Boolean, onEvent: (GitCloneUiEvent) -> Unit) {
    if (uiState.branchesLoading) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        return
    }
    IconButton(onClick = { onEvent(GitCloneUiEvent.LoadBranches) }, enabled = enabled && uiState.repositoryUrl.isNotBlank()) {
        Icon(Icons.Default.Refresh, contentDescription = stringRes(R.string.git_clone_load_branches))
    }
}

@Composable
private fun BranchInfo(uiState: GitCloneUiState) {
    val error = uiState.branchesError
    val text = error ?: uiState.remoteBranches.size.takeIf { it > 0 }?.let { stringRes(R.string.git_clone_branches_count, it) }
    if (text != null) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) CfColors.error else CfColors.textSecondary,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp),
        )
    }
}

@Composable
private fun CloneSwitchRow(title: String, hint: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
