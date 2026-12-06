// Modul: :feature:agent
package com.codeforge.feature.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.ai.AiProviderType
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/**
 * Einrichtung der API-Schlüssel direkt im Agenten-Panel: aktiver Anbieter, je Anbieter ein Schlüssel und die
 * Basis-URL für OpenAI-kompatible (eigene) Anbieter. Gespeichert wird beim „Weiter“ über das `AiRepository`.
 *
 * @property active Anbieter, den Chat und Agent nutzen.
 * @property keys Schlüssel je Anbieter (bearbeiteter Stand).
 * @property visible Anbieter, deren Schlüssel im Klartext angezeigt werden.
 * @property customBaseUrl Basis-URL des OpenAI-kompatiblen Anbieters.
 * @property saving Speichern läuft.
 */
@Immutable
data class AgentKeySetupState(
    val active: AiProviderType = AiProviderType.GEMINI,
    val keys: Map<AiProviderType, String> = emptyMap(),
    val visible: Set<AiProviderType> = emptySet(),
    val customBaseUrl: String = AiProviderType.OPENAI.defaultBaseUrl,
    val saving: Boolean = false,
) {
    /** Ob der aktive Anbieter einen Schlüssel hat (Voraussetzung für „Weiter“). */
    val canContinue: Boolean get() = !keys[active].isNullOrBlank() && !saving
}

/** Reihenfolge der Schlüsselfelder (eigener OpenAI-kompatibler Anbieter zuletzt, mit Basis-URL). */
internal val KEY_SETUP_ORDER = listOf(
    AiProviderType.GEMINI,
    AiProviderType.ANTHROPIC,
    AiProviderType.GROK,
    AiProviderType.OPENROUTER,
    AiProviderType.OPENCODE,
    AiProviderType.OPENAI,
)

/** Aktionen der Schlüssel-Einrichtung. */
sealed interface AgentKeySetupEvent : AgentUiEvent {
    /** Einrichtung öffnen (Kopfzeile) bzw. schließen, wenn schon ein Schlüssel vorhanden ist. */
    data class Show(val show: Boolean) : AgentKeySetupEvent

    /** Aktiven Anbieter wählen. */
    data class ProviderSelected(val provider: AiProviderType) : AgentKeySetupEvent

    /** Schlüssel eines Anbieters geändert. */
    data class KeyChanged(val provider: AiProviderType, val value: String) : AgentKeySetupEvent

    /** Klartext-Anzeige eines Schlüssels umschalten. */
    data class ToggleVisible(val provider: AiProviderType) : AgentKeySetupEvent

    /** Basis-URL des eigenen Anbieters geändert. */
    data class BaseUrlChanged(val value: String) : AgentKeySetupEvent

    /** Speichern und zum Chat. */
    data object Continue : AgentKeySetupEvent
}

/** Bildschirm „API-Schlüssel“ im Agenten-Panel. */
@Composable
fun AgentKeySetupView(
    state: AgentKeySetupState,
    onEvent: (AgentUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CfColors.panel)
            .verticalScroll(rememberScrollState())
            .padding(CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        CfIconTile(Icons.Filled.VpnKey, size = TILE_SIZE.dp, tint = CfColors.brand)
        Text(stringRes(R.string.agent_keys_title), style = MaterialTheme.typography.titleLarge, color = CfColors.text)
        Text(stringRes(R.string.agent_keys_text), style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
        ProviderPicker(state.active) { onEvent(AgentKeySetupEvent.ProviderSelected(it)) }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
        KEY_SETUP_ORDER.forEach { provider ->
            KeyField(
                provider = provider,
                value = state.keys[provider].orEmpty(),
                visible = provider in state.visible,
                active = provider == state.active,
                onEvent = onEvent,
            )
        }
        OutlinedTextField(
            value = state.customBaseUrl,
            onValueChange = { onEvent(AgentKeySetupEvent.BaseUrlChanged(it)) },
            label = { Text(stringRes(R.string.agent_keys_base_url)) },
            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )
        CfPrimaryButton(
            text = stringRes(R.string.agent_keys_continue),
            onClick = { onEvent(AgentKeySetupEvent.Continue) },
            enabled = state.canContinue,
            modifier = Modifier.fillMaxWidth(),
        )
        KeyHint(state.active)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderPicker(active: AiProviderType, onSelect: (AiProviderType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = active.displayName,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringRes(R.string.agent_keys_provider)) },
            leadingIcon = { Icon(providerIcon(active), contentDescription = null, tint = CfColors.brand) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CfColors.panel) {
            KEY_SETUP_ORDER.forEach { provider ->
                DropdownMenuItem(
                    text = { Text(provider.displayName) },
                    leadingIcon = { Icon(providerIcon(provider), contentDescription = null) },
                    onClick = {
                        expanded = false
                        onSelect(provider)
                    },
                )
            }
        }
    }
}

@Composable
private fun KeyField(
    provider: AiProviderType,
    value: String,
    visible: Boolean,
    active: Boolean,
    onEvent: (AgentUiEvent) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onEvent(AgentKeySetupEvent.KeyChanged(provider, it)) },
        label = { Text(stringRes(R.string.agent_keys_key, provider.displayName)) },
        leadingIcon = { Icon(providerIcon(provider), contentDescription = null, tint = if (active) CfColors.brand else CfColors.textSecondary) },
        trailingIcon = {
            IconButton(onClick = { onEvent(AgentKeySetupEvent.ToggleVisible(provider)) }) {
                Icon(
                    if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringRes(R.string.agent_keys_toggle),
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    )
}

// Hinweis, wo es einen Schlüssel gibt (öffnet die Seite des Anbieters).
@Composable
private fun KeyHint(provider: AiProviderType) {
    val url = keyUrl(provider)
    val uri = LocalUriHandler.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = { runCatching { uri.openUri("https://$url") } }) {
            Text(stringRes(R.string.agent_keys_hint, url), style = MaterialTheme.typography.labelLarge, color = CfColors.brand)
        }
    }
}

/** Symbol je Anbieter. */
internal fun providerIcon(provider: AiProviderType): ImageVector = when (provider) {
    AiProviderType.GEMINI -> Icons.Filled.AutoAwesome
    AiProviderType.ANTHROPIC -> Icons.Filled.Lock
    AiProviderType.GROK -> Icons.Filled.SmartToy
    AiProviderType.OPENROUTER -> Icons.Filled.Hub
    AiProviderType.OPENCODE -> Icons.Filled.Code
    else -> Icons.Filled.Key
}

/** Seite, auf der man einen Schlüssel des Anbieters erhält (ohne Schema). */
internal fun keyUrl(provider: AiProviderType): String = when (provider) {
    AiProviderType.GEMINI -> "aistudio.google.com/apikey"
    AiProviderType.ANTHROPIC -> "console.anthropic.com"
    AiProviderType.GROK -> "console.x.ai"
    AiProviderType.OPENROUTER -> "openrouter.ai/keys"
    AiProviderType.OPENCODE -> "opencode.ai/auth"
    else -> "platform.openai.com/api-keys"
}

private const val TILE_SIZE = 48
