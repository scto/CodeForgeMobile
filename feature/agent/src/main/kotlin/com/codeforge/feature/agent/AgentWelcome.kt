/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 *
 * Leerer Chat mit Vorschlägen, Fußzeile unter der Eingabe und Bereichs-Karten (Vertrauen, Dateisystem) im
 * Werkzeug-Dialog.
 */
package com.codeforge.feature.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.agent.PermissionMode
import com.codeforge.libs.agent.ToolKind
import com.codeforge.libs.agent.ToolRule
import com.codeforge.libs.agent.effectiveToolRule
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace

/** Leerer Chat: Projekt, Modell und Vorschläge zum Einstieg. */
@Composable
internal fun AgentWelcome(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            Box(
                Modifier.size(40.dp).background(CfColors.brand.copy(alpha = TILE_ALPHA), MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CfColors.brand)
            }
            Column {
                Text(stringRes(R.string.agent_title), style = MaterialTheme.typography.titleMedium, color = CfColors.text)
                Text(
                    listOf(projectName(state.rootPath), state.modelLabel).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(stringRes(R.string.agent_welcome_title), style = MaterialTheme.typography.headlineSmall, color = CfColors.text)
        Text(stringRes(R.string.agent_welcome_hint), style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
        STARTERS.forEach { (starter, label) ->
            CfCard(
                Modifier.fillMaxWidth(),
                onClick = { onEvent(AgentUiEvent.UseStarter(starter)) }.takeIf { !state.running },
                contentPadding = PaddingValues(CfSpace.M),
            ) {
                Text(stringRes(label), style = MaterialTheme.typography.titleSmall, color = CfColors.text)
            }
        }
    }
}

/** Zeile unter der Eingabe: Projekt und Modell links, „Einstellungen“ (Werkzeuge & Berechtigungen) rechts. */
@Composable
internal fun AgentInputFooter(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(start = CfSpace.M, end = CfSpace.Xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            listOf(projectName(state.rootPath), state.modelLabel).filter { it.isNotEmpty() }.joinToString(" · "),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = { onEvent(AgentUiEvent.ShowTools(true)) }) {
            Text(stringRes(R.string.agent_footer_settings), style = MaterialTheme.typography.labelMedium, color = CfColors.brand)
        }
    }
}

/** Karten oben im Werkzeug-Dialog: Vertrauen in die Projektregeln und Ordner, auf den der Agent beschränkt ist. */
@Composable
internal fun AgentScopeCards(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        val trusted = state.untrustedContext == null
        ScopeCard(
            icon = if (trusted) Icons.Filled.Lock else Icons.Filled.LockOpen,
            tint = if (trusted) CfColors.success else CfColors.rating,
            title = stringRes(if (trusted) R.string.agent_scope_trusted_title else R.string.agent_scope_untrusted_title),
            text = stringRes(if (trusted) R.string.agent_scope_trusted_text else R.string.agent_scope_untrusted_text),
        ) {
            if (!trusted) CfSecondaryButton(stringRes(R.string.agent_context_trust), { onEvent(AgentUiEvent.TrustContext) })
        }
        ScopeCard(
            icon = Icons.Filled.Folder,
            tint = CfColors.brand,
            title = stringRes(R.string.agent_scope_fs_title),
            text = stringRes(R.string.agent_scope_fs_text),
        ) {
            Text(projectName(state.rootPath), style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace, color = CfColors.text)
            Text(state.rootPath, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun ScopeCard(icon: ImageVector, tint: Color, title: String, text: String, extra: @Composable () -> Unit) {
    CfCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(CfSpace.M)) {
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
                extra()
                Text(text, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
        }
    }
}

/** Abzeichen mit der Wirkung eines Werkzeugs im aktuellen Modus (Erlaubt / Fragt / Gesperrt). */
@Composable
internal fun EffectiveRuleBadge(tool: AgentToolUi, mode: PermissionMode, rule: ToolRule?) {
    val effective = effectiveToolRule(if (tool.changes) ToolKind.WRITE else ToolKind.READ, mode, rule)
    val (label, color) = when (effective) {
        ToolRule.ALLOW -> R.string.agent_tool_effective_allow to CfColors.success
        ToolRule.ASK -> R.string.agent_tool_effective_ask to CfColors.rating
        ToolRule.DENY -> R.string.agent_tool_effective_deny to CfColors.error
    }
    CfBadge(stringRes(label), color)
}

private fun projectName(rootPath: String): String = rootPath.trimEnd('/').substringAfterLast('/')

private const val TILE_ALPHA = 0.16f

private val STARTERS: List<Pair<AgentStarter, Int>> = listOf(
    AgentStarter.STRUCTURE to R.string.agent_starter_structure,
    AgentStarter.REVIEW_FILE to R.string.agent_starter_review,
    AgentStarter.BUILD_FAILED to R.string.agent_starter_build,
    AgentStarter.FIND_HANDLING to R.string.agent_starter_find,
)

