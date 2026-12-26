// Modul: :feature:agent
package com.codeforge.feature.agent

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSpace
import com.codeforge.libs.agent.AgentSkill
import com.codeforge.libs.agent.ProjectContext
import com.codeforge.libs.agent.SkillInstallResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Herkunft eines Skills – bestimmt Badge und ob er entfernt werden kann. */
enum class SkillSource { PROJECT, INSTALLED, BUILT_IN }

/** Ein Skill in der Liste. */
@Immutable
data class AgentSkillUi(val name: String, val description: String, val source: SkillSource)

/** Zustand der Skills-Ansicht (null in [AgentUiState.skills] = geschlossen). */
@Immutable
data class AgentSkillsState(
    val items: List<AgentSkillUi> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
)

/** Aktionen der Skills-Ansicht. */
sealed interface AgentSkillsEvent : AgentUiEvent {
    /** Ansicht öffnen bzw. schließen. */
    data class Show(val show: Boolean) : AgentSkillsEvent

    /** Datei (ZIP, `.skill`, `SKILL.md`) aus dem Dateiwähler installieren. */
    data class InstallFile(val uri: String) : AgentSkillsEvent

    /** Von einer HTTPS-Adresse installieren. */
    data class InstallUrl(val url: String) : AgentSkillsEvent

    /** Installierten Skill entfernen. */
    data class Remove(val name: String) : AgentSkillsEvent

    /** Skill im nächsten Auftrag verwenden (füllt das Eingabefeld). */
    data class Use(val name: String) : AgentSkillsEvent
}

/**
 * Logik der Skills-Ansicht (aus dem ViewModel ausgelagert): listet Projekt-, installierte und mitgelieferte Skills,
 * installiert aus Datei oder Adresse, entfernt installierte und füllt beim Verwenden das Eingabefeld.
 */
internal class AgentSkillsController(
    private val scope: CoroutineScope,
    private val source: BuiltInAgentSkills?,
    private val state: MutableStateFlow<AgentUiState>,
) {
    fun onEvent(event: AgentSkillsEvent) {
        when (event) {
            is AgentSkillsEvent.Show -> if (event.show) refresh(AgentSkillsState()) else state.update { it.copy(skills = null) }
            is AgentSkillsEvent.InstallFile -> install { it.installFromUri(Uri.parse(event.uri)) }
            is AgentSkillsEvent.InstallUrl -> install { it.installFromUrl(event.url) }
            is AgentSkillsEvent.Remove -> scope.launch(Dispatchers.IO) {
                source?.remove(event.name)
                refresh(AgentSkillsState(message = "„${event.name}“ entfernt."))
            }
            is AgentSkillsEvent.Use -> state.update {
                it.copy(skills = null, input = "Nutze den Skill `${event.name}`: ${it.input}".trimEnd() + " ")
            }
        }
    }

    private fun install(action: (BuiltInAgentSkills) -> SkillInstallResult) {
        val skills = source ?: return
        state.update { st -> st.copy(skills = (st.skills ?: AgentSkillsState()).copy(busy = true, message = null)) }
        scope.launch(Dispatchers.IO) {
            val next = when (val result = action(skills)) {
                is SkillInstallResult.Installed ->
                    AgentSkillsState(message = (if (result.replaced) "Aktualisiert: " else "Installiert: ") + result.skill.name)
                is SkillInstallResult.Failed -> AgentSkillsState(message = result.reason, messageIsError = true)
                is SkillInstallResult.Batch -> AgentSkillsState(
                    message = "Installiert: ${result.installed.size} Skills (" + result.installed.joinToString { it.skill.name } + ")" +
                        if (result.failed.isEmpty()) "" else "\nNicht installiert: " + result.failed.joinToString("; "),
                    messageIsError = result.failed.isNotEmpty() && result.installed.isEmpty(),
                )
            }
            refresh(next)
        }
    }

    private fun refresh(base: AgentSkillsState) {
        scope.launch(Dispatchers.IO) {
            val root = state.value.rootPath.takeIf { it.isNotEmpty() }?.let(::File)
            val seen = HashSet<String>()
            val items = buildList {
                fun addAll(list: List<AgentSkill>, src: SkillSource) =
                    list.forEach { if (seen.add(it.name)) add(AgentSkillUi(it.name, it.description, src)) }
                addAll(root?.let { ProjectContext.load(it).skills }.orEmpty(), SkillSource.PROJECT)
                addAll(source?.userSkills().orEmpty(), SkillSource.INSTALLED)
                addAll(source?.builtIn().orEmpty(), SkillSource.BUILT_IN)
            }
            state.update { it.copy(skills = base.copy(items = items, busy = false)) }
        }
    }
}

@Composable
internal fun AgentSkillsDialog(state: AgentSkillsState, onEvent: (AgentUiEvent) -> Unit) {
    var url by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onEvent(AgentSkillsEvent.InstallFile(uri.toString()))
    }
    CfDialog(
        title = stringRes(R.string.agent_skills_title),
        confirmLabel = stringRes(R.string.agent_close),
        onConfirm = { onEvent(AgentSkillsEvent.Show(false)) },
        onDismiss = { onEvent(AgentSkillsEvent.Show(false)) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Text(stringRes(R.string.agent_skills_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
                CfPrimaryButton(
                    stringRes(R.string.agent_skills_install_file),
                    { picker.launch(arrayOf("application/zip", "application/octet-stream", "text/markdown", "text/plain", "application/json")) },
                    enabled = !state.busy,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    placeholder = { Text(stringRes(R.string.agent_skills_url_hint), style = MaterialTheme.typography.bodySmall) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                )
                CfIconButton(
                    Icons.Filled.Link,
                    stringRes(R.string.agent_skills_install_url),
                    {
                        onEvent(AgentSkillsEvent.InstallUrl(url))
                        url = ""
                    },
                    enabled = !state.busy && url.trim().startsWith("https://"),
                )
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = if (state.messageIsError) CfColors.error else CfColors.success)
            }
            if (state.items.isEmpty()) {
                CfEmptyState(
                    title = stringRes(R.string.agent_skills_empty),
                    message = stringRes(R.string.agent_skills_empty_hint),
                    icon = Icons.Filled.AutoAwesome,
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(state.items, key = { it.source.name + it.name }) { skill -> SkillRow(skill, onEvent) }
                }
            }
        }
    }
}

@Composable
private fun SkillRow(skill: AgentSkillUi, onEvent: (AgentUiEvent) -> Unit) {
    val (label, color) = when (skill.source) {
        SkillSource.PROJECT -> stringRes(R.string.agent_skills_source_project) to CfColors.blueprint
        SkillSource.INSTALLED -> stringRes(R.string.agent_skills_source_installed) to CfColors.success
        SkillSource.BUILT_IN -> stringRes(R.string.agent_skills_source_builtin) to CfColors.textSecondary
    }
    CfListRow(
        title = skill.name,
        subtitle = skill.description,
        onClick = { onEvent(AgentSkillsEvent.Use(skill.name)) },
        modifier = Modifier.padding(vertical = 2.dp),
    ) {
        CfBadge(label, color)
        if (skill.source == SkillSource.INSTALLED) {
            CfIconButton(Icons.Filled.Delete, stringRes(R.string.agent_skills_remove), { onEvent(AgentSkillsEvent.Remove(skill.name)) })
        }
    }
}
