/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.designsystem.aiProviderIcon
import com.codeforge.core.designsystem.aiProviderKeyPage
import com.codeforge.core.designsystem.aiProviderKeyPlaceholder
import com.codeforge.core.domain.ai.AiPrivacyPolicy
import com.codeforge.core.domain.ai.AiProviderType
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfRadioOption
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Route der KI-Einstellungen. */
@Composable
fun AiSettingsRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: AiSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.openUrl.collect { url -> runCatching { uriHandler.openUri(url) } }
    }
    AiSettingsScreen(modifier = modifier, uiState = uiState, onBack = onBack, onEvent = viewModel::onEvent)
}

/**
 * KI-Einstellungen im Aufbau der Schlüssel-Einrichtung des Agenten: Kopf mit Symbol, Anbieter-Auswahl als Dropdown,
 * Modell als Dropdown mit freier Eingabe, Schlüsselfelder aller Anbieter mit Anbietersymbol, Basis-URL des aktiven
 * Anbieters, einklappbare Agent-Limits und Datenschutz. Änderungen speichert das ViewModel automatisch.
 */
@Composable
internal fun AiSettingsScreen(
    uiState: AiSettingsUiState,
    onEvent: (AiSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {}
) {
    val snackbar = remember { SnackbarHostState() }
    val message = uiState.message?.let {
        when (it) {
            is AiSettingsMessage.Saved -> stringRes(R.string.aiset_saved, it.provider.displayName)
            is AiSettingsMessage.ActiveChanged -> stringRes(R.string.aiset_active_changed, it.provider.displayName)
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            onEvent(AiSettingsUiEvent.MessageShown)
        }
    }
    val active = uiState.providers.first { it.provider == uiState.activeProvider }

    SettingsScaffold(
        title = stringRes(R.string.aiset_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CfSpace.L)
                .padding(bottom = CfSpace.Xl),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M)
        ) {
            Header()
            ProviderPicker(uiState.activeProvider, uiState.providers) { onEvent(AiSettingsUiEvent.SetActive(it)) }
            ModelPicker(active, onEvent)
            ModelActions(active, onEvent)
            Divider()
            uiState.providers.forEach { state ->
                KeyField(state, isActive = state.provider == uiState.activeProvider, onEvent = onEvent)
                if (state.provider == AiProviderType.OPENROUTER && state.provider == uiState.activeProvider) {
                    OpenRouterAccount(state, onEvent)
                }
            }
            EndpointField(active, onEvent)
            Divider()
            AgentLimits(active, onEvent)
            Divider()
            PrivacySection(uiState, onEvent)
            KeyHint(active.provider)
            Text(stringRes(R.string.aiset_keys_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S), modifier = Modifier.padding(top = CfSpace.S)) {
        CfIconTile(Icons.Filled.SmartToy, size = HEADER_TILE.dp, tint = CfColors.brand)
        Text(stringRes(R.string.aiset_header_title), style = MaterialTheme.typography.titleLarge, color = CfColors.text)
        Text(stringRes(R.string.aiset_header_text), style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
    }
}

@Composable
private fun Divider() = HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderPicker(active: AiProviderType, providers: List<AiProviderState>, onSelect: (AiProviderType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = active.displayName,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringRes(R.string.agent_keys_provider)) },
            leadingIcon = { Icon(aiProviderIcon(active), contentDescription = null, tint = CfColors.brand) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CfColors.panel) {
            providers.forEach { p ->
                ProviderItem(p) {
                    expanded = false
                    if (p.provider != active) onSelect(p.provider)
                }
            }
        }
    }
}

@Composable
private fun ProviderItem(p: AiProviderState, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(p.provider.displayName) },
        leadingIcon = { Icon(aiProviderIcon(p.provider), contentDescription = null) },
        trailingIcon = {
            Text(
                stringRes(if (p.hasKey) R.string.aiset_key_set else R.string.aiset_key_missing),
                style = MaterialTheme.typography.labelSmall,
                color = if (p.hasKey) CfColors.brand else CfColors.textSecondary,
            )
        },
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPicker(state: AiProviderState, onEvent: (AiSettingsUiEvent) -> Unit) {
    var expanded by remember(state.provider) { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = state.model,
            onValueChange = { onEvent(AiSettingsUiEvent.ModelChanged(state.provider, it.trim())) },
            label = { Text(stringRes(R.string.aiset_section_model, state.provider.displayName)) },
            placeholder = { Text(state.provider.defaultModel, fontFamily = FontFamily.Monospace) },
            leadingIcon = { Icon(Icons.Filled.Memory, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            supportingText = { Text(stringRes(R.string.aiset_model_hint, state.models.size)) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            shape = MaterialTheme.shapes.small,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CfColors.panel) {
            state.models.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name, fontFamily = FontFamily.Monospace, color = if (name == state.model) CfColors.brand else CfColors.text) },
                    onClick = {
                        expanded = false
                        onEvent(AiSettingsUiEvent.ModelChanged(state.provider, name))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelActions(state: AiProviderState, onEvent: (AiSettingsUiEvent) -> Unit) {
    val provider = state.provider
    FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        CfSecondaryButton(
            text = stringRes(R.string.aiset_fetch_models),
            onClick = { onEvent(AiSettingsUiEvent.FetchModels(provider)) },
            enabled = state.hasKey && state.modelsFetch !is AiCheckState.Running,
        )
        CfSecondaryButton(
            text = stringRes(R.string.ai_test_connection),
            // Ein eigener OpenAI-kompatibler Server (z. B. Ollama) braucht keinen Schlüssel.
            onClick = { onEvent(AiSettingsUiEvent.TestConnection(provider)) },
            enabled = (state.hasKey || provider == AiProviderType.OPENAI) && state.test !is AiCheckState.Running,
        )
        if (state.test is AiCheckState.Running || state.modelsFetch is AiCheckState.Running) {
            CircularProgressIndicator(modifier = Modifier.size(BUSY.dp).align(Alignment.CenterVertically), strokeWidth = 2.dp)
        }
    }
    CheckResult(state.test, success = { stringRes(R.string.ai_connection_success, it) })
    CheckResult(state.modelsFetch, success = { stringRes(R.string.aiset_models_loaded, it) })
}

@Composable
private fun KeyField(state: AiProviderState, isActive: Boolean, onEvent: (AiSettingsUiEvent) -> Unit) {
    val provider = state.provider
    OutlinedTextField(
        value = state.apiKey,
        onValueChange = { onEvent(AiSettingsUiEvent.ApiKeyChanged(provider, it)) },
        label = { Text(stringRes(R.string.agent_keys_key, provider.displayName)) },
        placeholder = { Text(aiProviderKeyPlaceholder(provider), fontFamily = FontFamily.Monospace) },
        leadingIcon = {
            Icon(aiProviderIcon(provider), contentDescription = null, tint = if (isActive) CfColors.brand else CfColors.textSecondary)
        },
        trailingIcon = {
            IconButton(onClick = { onEvent(AiSettingsUiEvent.ToggleKeyVisible(provider)) }) {
                Icon(
                    if (state.keyVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = stringRes(R.string.aiset_toggle_key)
                )
            }
        },
        visualTransformation = if (state.keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        shape = MaterialTheme.shapes.small,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun EndpointField(state: AiProviderState, onEvent: (AiSettingsUiEvent) -> Unit) {
    val provider = state.provider
    OutlinedTextField(
        value = state.baseUrl,
        onValueChange = { onEvent(AiSettingsUiEvent.BaseUrlChanged(provider, it)) },
        label = { Text(stringRes(R.string.aiset_endpoint, provider.displayName)) },
        leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
        trailingIcon = if (state.baseUrlChanged) {
            {
                IconButton(onClick = { onEvent(AiSettingsUiEvent.ResetBaseUrl(provider)) }) {
                    Icon(Icons.Filled.Restore, contentDescription = stringRes(R.string.aiset_endpoint_reset))
                }
            }
        } else {
            null
        },
        supportingText = endpointHint(provider)?.let { hint -> { Text(hint) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        shape = MaterialTheme.shapes.small,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun OpenRouterAccount(state: AiProviderState, onEvent: (AiSettingsUiEvent) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        CfSecondaryButton(
            text = stringRes(R.string.aiset_openrouter_sign_in),
            onClick = { onEvent(AiSettingsUiEvent.SignInOpenRouter) },
            enabled = !state.signingIn,
        )
        Spacer(modifier = Modifier.width(CfSpace.S))
        if (state.hasKey) {
            TextButton(onClick = { onEvent(AiSettingsUiEvent.RefreshOpenRouterUsage) }) {
                Text(stringRes(R.string.aiset_openrouter_usage_refresh))
            }
        }
    }
    if (state.signingIn) OpenRouterPasteFallback(onEvent)
    state.usage?.let { u ->
        val lines = listOfNotNull(
            u.freeRequestsLimit?.let { stringRes(R.string.aiset_openrouter_free, u.freeRequestsUsed ?: 0, it) },
            u.budgetLimitUsd?.let { stringRes(R.string.aiset_openrouter_budget, "%.2f".format(u.budgetUsedUsd ?: 0.0), "%.2f".format(it)) },
            u.spentTodayUsd?.let { stringRes(R.string.aiset_openrouter_today, "%.2f".format(it)) },
            stringRes(R.string.aiset_openrouter_free_tier).takeIf { u.isFreeTier == true },
        )
        Text(lines.joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
    }
    if (state.usageState is AiCheckState.Failure) CheckResult(state.usageState, success = { it })
}

// Rückfall, wenn die Rückleitung die App nicht erreicht (Android friert Apps im Hintergrund ein): Adresse aus der
// Adresszeile des Browsers kopieren und hier einfügen.
@Composable
private fun OpenRouterPasteFallback(onEvent: (AiSettingsUiEvent) -> Unit) {
    var pasted by rememberSaveable { mutableStateOf("") }
    Text(stringRes(R.string.aiset_openrouter_paste_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
    OutlinedTextField(
        value = pasted,
        onValueChange = { pasted = it },
        placeholder = { Text("http://localhost:…/callback?code=…", fontFamily = FontFamily.Monospace) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.fillMaxWidth()
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        CfSecondaryButton(
            text = stringRes(R.string.aiset_openrouter_paste_apply),
            onClick = { onEvent(AiSettingsUiEvent.PasteOpenRouterCallback(pasted)) },
            enabled = pasted.contains("code="),
        )
        Spacer(modifier = Modifier.width(CfSpace.S))
        TextButton(onClick = { onEvent(AiSettingsUiEvent.CancelOpenRouterSignIn) }) {
            Text(stringRes(R.string.common_abbrechen))
        }
    }
}

// Ersatzschlüssel und Minutenlimit des aktiven Anbieters – selten gebraucht, daher eingeklappt.
@Composable
private fun AgentLimits(state: AiProviderState, onEvent: (AiSettingsUiEvent) -> Unit) {
    var open by rememberSaveable { mutableStateOf(state.backupKeyCount > 0 || state.requestsPerMinute.isNotBlank()) }
    ExpandableTitle(
        icon = Icons.Filled.Speed,
        title = stringRes(R.string.aiset_section_agent_limits, state.provider.displayName),
        open = open,
        onToggle = { open = !open },
    )
    AnimatedVisibility(open) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(
                value = state.backupKeys,
                onValueChange = { onEvent(AiSettingsUiEvent.BackupKeysChanged(state.provider, it)) },
                label = { Text(stringRes(R.string.aiset_backup_keys)) },
                supportingText = { Text(stringRes(R.string.aiset_backup_keys_desc, state.backupKeyCount)) },
                visualTransformation = if (state.keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                shape = MaterialTheme.shapes.small,
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.requestsPerMinute,
                onValueChange = { onEvent(AiSettingsUiEvent.RequestsPerMinuteChanged(state.provider, it)) },
                label = { Text(stringRes(R.string.aiset_rpm)) },
                supportingText = { Text(stringRes(R.string.aiset_rpm_desc)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.small,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ExpandableTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, open: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, tint = CfColors.textSecondary, modifier = Modifier.size(ICON.dp))
        Spacer(Modifier.width(CfSpace.S))
        Text(title, style = MaterialTheme.typography.titleSmall, color = CfColors.text, modifier = Modifier.weight(1f))
        IconButton(onClick = onToggle) {
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = title)
        }
    }
}

@Composable
private fun ColumnScope.PrivacySection(uiState: AiSettingsUiState, onEvent: (AiSettingsUiEvent) -> Unit) {
    Text(stringRes(R.string.aiset_section_privacy), style = MaterialTheme.typography.titleSmall, color = CfColors.text)
    AiPrivacyPolicy.entries.forEach { policy ->
        CfRadioOption(
            title = when (policy) {
                AiPrivacyPolicy.ALWAYS_ASK -> stringRes(R.string.ai_privacy_policy_always_ask)
                AiPrivacyPolicy.ONLY_SELECTED -> stringRes(R.string.ai_privacy_policy_only_selected)
                AiPrivacyPolicy.FULL_FILE -> stringRes(R.string.ai_privacy_policy_full_file)
            },
            description = when (policy) {
                AiPrivacyPolicy.ALWAYS_ASK -> stringRes(R.string.aiset_privacy_always_ask_desc)
                AiPrivacyPolicy.ONLY_SELECTED -> stringRes(R.string.aiset_privacy_only_selected_desc)
                AiPrivacyPolicy.FULL_FILE -> stringRes(R.string.aiset_privacy_full_file_desc)
            },
            selected = uiState.privacyPolicy == policy,
            onClick = { onEvent(AiSettingsUiEvent.PolicyChanged(policy)) },
        )
    }
    OutlinedTextField(
        value = uiState.dailyLimit.toString(),
        onValueChange = { onEvent(AiSettingsUiEvent.DailyLimitChanged(it.toIntOrNull() ?: 0)) },
        label = { Text(stringRes(R.string.ai_daily_limit)) },
        supportingText = { Text(stringRes(R.string.aiset_today_count, uiState.todayCount)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = MaterialTheme.shapes.small,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

// Hinweis, wo es einen Schlüssel gibt (öffnet die Seite des Anbieters).
@Composable
private fun KeyHint(provider: AiProviderType) {
    val page = aiProviderKeyPage(provider)
    val uri = LocalUriHandler.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextButton(onClick = { runCatching { uri.openUri("https://$page") } }) {
            Text(stringRes(R.string.agent_keys_hint, page), style = MaterialTheme.typography.labelLarge, color = CfColors.brand)
        }
    }
}

@Composable
private fun endpointHint(provider: AiProviderType): String? = when (provider) {
    AiProviderType.GEMINI -> stringRes(R.string.aiset_endpoint_hint_gemini)
    AiProviderType.ANTHROPIC -> stringRes(R.string.aiset_endpoint_hint_anthropic)
    AiProviderType.OPENAI -> stringRes(R.string.aiset_endpoint_hint_openai)
    AiProviderType.OPENCODE -> stringRes(R.string.aiset_endpoint_hint_opencode)
    AiProviderType.GROK, AiProviderType.OPENROUTER -> null
}

@Composable
private fun CheckResult(state: AiCheckState, success: @Composable (String) -> String) {
    val (ok, text) = when (state) {
        is AiCheckState.Success -> true to success(state.detail)
        is AiCheckState.Failure -> false to stringRes(R.string.ai_connection_failed, state.message)
        else -> return
    }
    val tint = if (ok) CfColors.brand else CfColors.error
    Row(verticalAlignment = Alignment.Top) {
        Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error, contentDescription = null, tint = tint, modifier = Modifier.size(ICON.dp))
        Spacer(modifier = Modifier.width(CfSpace.S))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = tint, modifier = Modifier.weight(1f))
    }
}

private const val HEADER_TILE = 48
private const val BUSY = 18
private const val ICON = 20
