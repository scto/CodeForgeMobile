// Modul: :app
package com.codeforge.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.config.WorkspaceProfiles
import com.codeforge.core.domain.extension.ide.IdeCommandRegistry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Profile des Projekts für das Menü im Kopf des Arbeitsbereichs. */
@Immutable
data class WorkspaceProfileMenuState(val names: List<String> = emptyList(), val active: String? = null)

/** Liest `.codeforge/profiles.json` und führt die Befehle `cfm.workspace.profile.*` aus. */
@HiltViewModel
class WorkspaceProfileMenuViewModel @Inject constructor(private val commands: IdeCommandRegistry) : ViewModel() {
    private val _state = MutableStateFlow(WorkspaceProfileMenuState())

    /** Profile und aktives Profil. */
    val state: StateFlow<WorkspaceProfileMenuState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Ergebnis- oder Fehlermeldungen der Befehle (Snackbar). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Liest die Profile von [rootPath] neu. */
    fun load(rootPath: String) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                WorkspaceProfiles.parse(File(rootPath, "${WorkspaceFolders.DIR}/${WorkspaceProfiles.FILE}").takeIf { it.isFile }?.readText())
            }
            _state.value = WorkspaceProfileMenuState(file.profiles.keys.sortedBy { it.lowercase() }, file.active)
        }
    }

    /** Profil [name] wechseln, speichern oder löschen ([command] = `switch`, `save`, `delete`). */
    fun run(rootPath: String, command: String, name: String) {
        viewModelScope.launch {
            commands.execute("cfm.workspace.profile.$command", mapOf("name" to name))
                .onSuccess { msg -> msg?.let(_messages::tryEmit) }
                .onFailure { e -> _messages.tryEmit(e.message ?: e.javaClass.simpleName) }
            load(rootPath)
        }
    }
}

/**
 * Projekttitel im Kopf des Arbeitsbereichs mit Profilmenü (▾): Profil wechseln, aktuellen Stand als Profil speichern,
 * Profil löschen. Meldungen gehen an [onMessage].
 */
@Composable
fun WorkspaceProfileTitle(
    rootPath: String,
    title: String,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: WorkspaceProfileMenuViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    var saveDialog by rememberSaveable { mutableStateOf(false) }
    var deleteName by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(rootPath) { viewModel.load(rootPath) }
    LaunchedEffect(viewModel) { viewModel.messages.collect(onMessage) }

    Box(modifier) {
        Row(
            Modifier.clickable(role = Role.DropdownList) {
                viewModel.load(rootPath)
                expanded = true
            }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = CfColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            state.active?.let {
                Spacer(Modifier.width(6.dp))
                Text(it, style = MaterialTheme.typography.labelSmall, color = CfColors.brand, maxLines = 1)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = stringRes(R.string.ws_profile_menu), tint = CfColors.textSecondary)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.names.isEmpty()) {
                DropdownMenuItem(text = { Text(stringRes(R.string.ws_profile_none), color = CfColors.textSecondary) }, onClick = {}, enabled = false)
            }
            state.names.forEach { name ->
                ProfileItem(
                    name = name,
                    active = name == state.active,
                    onSelect = {
                        expanded = false
                        viewModel.run(rootPath, "switch", name)
                    },
                    onDelete = {
                        expanded = false
                        deleteName = name
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringRes(R.string.ws_profile_save)) },
                leadingIcon = { Icon(Icons.Filled.Save, contentDescription = null) },
                onClick = {
                    expanded = false
                    saveDialog = true
                },
            )
        }
    }
    if (saveDialog) {
        SaveProfileDialog(
            initial = state.active.orEmpty(),
            onSave = { name ->
                saveDialog = false
                viewModel.run(rootPath, "save", name)
            },
            onDismiss = { saveDialog = false },
        )
    }
    deleteName?.let { name ->
        CfDialog(
            title = stringRes(R.string.ws_profile_delete_title, name),
            confirmLabel = stringRes(R.string.ws_profile_delete),
            onConfirm = {
                deleteName = null
                viewModel.run(rootPath, "delete", name)
            },
            onDismiss = { deleteName = null },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        )
    }
}

@Composable
private fun ProfileItem(name: String, active: Boolean, onSelect: () -> Unit, onDelete: () -> Unit) {
    DropdownMenuItem(
        text = { Text(name, color = if (active) CfColors.brand else CfColors.text) },
        leadingIcon = {
            if (active) Icon(Icons.Filled.Check, contentDescription = null, tint = CfColors.brand) else Spacer(Modifier.size(24.dp))
        },
        trailingIcon = {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringRes(R.string.ws_profile_delete), tint = CfColors.textSecondary)
            }
        },
        onClick = onSelect,
    )
}

@Composable
private fun SaveProfileDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val valid = WorkspaceProfiles.cleanName(name) != null
    CfDialog(
        title = stringRes(R.string.ws_profile_save),
        confirmLabel = stringRes(R.string.ws_profile_save_confirm),
        onConfirm = { if (valid) onSave(name.trim()) },
        onDismiss = onDismiss,
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        CfField(label = stringRes(R.string.ws_profile_name), supporting = stringRes(R.string.ws_profile_save_hint)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                isError = name.isNotEmpty() && !valid,
                shape = MaterialTheme.shapes.small,
            )
        }
    }
}
