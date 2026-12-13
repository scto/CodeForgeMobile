// Modul: :feature:git
package com.codeforge.feature.git.github

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.launch

/** Einstieg des GitHub-Managers: Anmeldung oder Übersicht mit Seitenleiste. */
@Composable
fun GitHubManagerRoute(
    onBack: () -> Unit,
    onOpenVersionControl: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GitHubViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { if (it is GitHubEffect.Message) snackbar.showSnackbar(it.text) }
    }
    when (state.phase) {
        GitHubPhase.LOADING -> SettingsScaffold(title = stringRes(R.string.github_title), onBack = onBack, modifier = modifier) { p ->
            Column(Modifier.fillMaxSize().padding(p), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
            }
        }
        GitHubPhase.SIGNED_OUT -> GitHubLoginScreen(state.login, viewModel::onEvent, onBack, snackbar, modifier)
        GitHubPhase.SIGNED_IN -> GitHubManagerScreen(state, viewModel::onEvent, onBack, onOpenVersionControl, snackbar, modifier)
    }
}

/** Anmeldung mit Nutzername und Personal Access Token. */
@Composable
fun GitHubLoginScreen(
    form: GitHubLoginForm,
    onEvent: (GitHubEvent) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val uri = LocalUriHandler.current
    SettingsScaffold(
        title = stringRes(R.string.github_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(CfSpace.L),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M),
        ) {
            CfCard {
                Icon(Icons.Filled.Key, contentDescription = null, tint = CfColors.brand, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(CfSpace.S))
                Text(stringRes(R.string.github_login_title), style = MaterialTheme.typography.titleMedium)
                Text(stringRes(R.string.github_login_text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
            CfField(label = stringRes(R.string.github_login_username), supporting = stringRes(R.string.github_login_username_hint)) {
                OutlinedTextField(
                    value = form.username,
                    onValueChange = { onEvent(GitHubEvent.UsernameChanged(it)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TokenField(form, onEvent)
            CfPrimaryButton(
                text = stringRes(if (form.signingIn) R.string.github_login_checking else R.string.github_login_submit),
                onClick = { onEvent(GitHubEvent.SignIn) },
                enabled = form.canSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
            CfSecondaryButton(
                text = stringRes(R.string.github_login_create_token),
                onClick = { uri.openUri(GitHubFormat.NEW_TOKEN_URL) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringRes(R.string.github_login_security), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun TokenField(form: GitHubLoginForm, onEvent: (GitHubEvent) -> Unit) {
    CfField(label = stringRes(R.string.github_login_token), supporting = stringRes(R.string.github_login_token_hint), error = form.error) {
        OutlinedTextField(
            value = form.token,
            onValueChange = { onEvent(GitHubEvent.TokenChanged(it)) },
            singleLine = true,
            isError = form.error != null,
            shape = MaterialTheme.shapes.small,
            visualTransformation = if (form.tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { onEvent(GitHubEvent.ToggleTokenVisible) }) {
                    Icon(
                        if (form.tokenVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = stringRes(R.string.github_login_toggle_token),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Übersicht mit Seitenleiste (Drawer). */
@Composable
fun GitHubManagerScreen(
    state: GitHubUiState,
    onEvent: (GitHubEvent) -> Unit,
    onBack: () -> Unit,
    onOpenVersionControl: () -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    ModalNavigationDrawer(
        drawerState = drawer,
        modifier = modifier,
        drawerContent = {
            GitHubDrawer(
                state = state,
                onSection = { scope.launch { drawer.close() } },
                onOpenVersionControl = onOpenVersionControl,
                onSignOut = { onEvent(GitHubEvent.SignOut) },
            )
        },
    ) {
        SettingsScaffold(
            title = stringRes(R.string.github_title),
            onBack = onBack,
            snackbarHost = { SnackbarHost(snackbar) },
            actions = {
                CfIconButton(Icons.Filled.Menu, stringRes(R.string.github_menu), onClick = { scope.launch { drawer.open() } })
                CfIconButton(Icons.Filled.Search, stringRes(R.string.github_search), onClick = { uri.openUri(GitHubFormat.SEARCH_URL) })
                CfIconButton(Icons.Filled.Notifications, stringRes(R.string.github_notifications), onClick = { uri.openUri(GitHubFormat.NOTIFICATIONS_URL) })
                GitHubAvatar(state, size = 32.dp, modifier = Modifier.padding(end = CfSpace.S), shape = CircleShape)
            },
        ) { padding ->
            GitHubDashboard(state = state, onEvent = onEvent, modifier = Modifier.padding(padding))
        }
    }
}
