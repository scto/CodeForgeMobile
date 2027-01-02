// Modul: :app
package com.codeforge.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.core.domain.workspace.WorkspaceTasks
import com.codeforge.core.domain.workspace.WorkspaceTrustPolicy
import com.codeforge.core.domain.workspace.WorkspaceTrustRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSpace
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Vertrauensstatus des geöffneten Workspace. */
@Immutable
data class WorkspaceTrustState(
    val name: String = "",
    /** Workspace nutzt Ausführbares und ist nicht vertraut → eingeschränkter Modus. */
    val restricted: Boolean = false,
    /** Noch nicht entschieden → beim Öffnen fragen. */
    val needsDecision: Boolean = false,
    /** Was eingeschränkt ist (`tools`, `lsp`, `tasks`, `launch`). */
    val reasons: List<String> = emptyList(),
)

/** Prüft, ob der Workspace Ausführbares enthält, und speichert die Entscheidung des Nutzers. */
@HiltViewModel
class WorkspaceTrustViewModel @Inject constructor(
    private val sessions: WorkspaceSessionRepository,
    private val trust: WorkspaceTrustRepository,
    private val config: IdeConfigRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(WorkspaceTrustState())

    /** Aktueller Status. */
    val state: StateFlow<WorkspaceTrustState> = _state.asStateFlow()

    /** Status für den Hauptordner [rootPath] neu bestimmen. */
    fun load(rootPath: String) {
        viewModelScope.launch {
            _state.value = withContext(Dispatchers.IO) {
                val session = sessions.sessionFor(rootPath) ?: return@withContext WorkspaceTrustState()
                val texts = listOf(config.workspaceFile()) + session.folders.flatMap { f ->
                    listOf(".codeforge/settings.json", ".codeforge/workspace.json", WorkspaceTasks.TASKS_FILE, WorkspaceTasks.LAUNCH_FILE).map { File(f.path, it).path }
                }
                val reasons = WorkspaceTrustPolicy.restrictedContent(texts.distinct().map { p -> p?.let(::File)?.takeIf { it.isFile }?.readText() })
                val trusted = trust.isTrusted(session)
                WorkspaceTrustState(
                    name = session.name,
                    restricted = reasons.isNotEmpty() && !trusted,
                    needsDecision = reasons.isNotEmpty() && !trust.isDecided(session),
                    reasons = reasons,
                )
            }
        }
    }

    /** Entscheidung für [rootPath] speichern. */
    fun decide(rootPath: String, trusted: Boolean) {
        sessions.sessionFor(rootPath)?.let { trust.setTrusted(it, trusted) }
        load(rootPath)
    }
}

/**
 * Hinweis „Eingeschränkt“ im Kopf des Arbeitsbereichs und Rückfrage beim ersten Öffnen eines Workspace, der Programme
 * starten könnte (Werkzeugpfade, Sprachserver-Kommandos, Aufgaben).
 */
@Composable
fun WorkspaceTrustBadge(rootPath: String, modifier: Modifier = Modifier) {
    val viewModel: WorkspaceTrustViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var dialog by rememberSaveable(rootPath) { mutableStateOf(false) }
    LaunchedEffect(rootPath) { viewModel.load(rootPath) }
    LaunchedEffect(state.needsDecision) { if (state.needsDecision) dialog = true }
    if (state.restricted) {
        CfBadge(
            stringRes(R.string.ws_trust_badge),
            CfColors.rating,
            modifier = modifier.padding(start = CfSpace.S).clickable(role = Role.Button) { dialog = true },
        )
    }
    if (dialog) {
        CfDialog(
            title = stringRes(R.string.ws_trust_title, state.name),
            confirmLabel = stringRes(R.string.ws_trust_yes),
            onConfirm = {
                dialog = false
                viewModel.decide(rootPath, true)
            },
            onDismiss = {
                dialog = false
                viewModel.decide(rootPath, false)
            },
            dismissLabel = stringRes(R.string.ws_trust_no),
        ) {
            Column {
                Text(stringRes(R.string.ws_trust_text), style = MaterialTheme.typography.bodyMedium)
                Text(
                    state.reasons.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(top = CfSpace.S),
                )
            }
        }
    }
}
