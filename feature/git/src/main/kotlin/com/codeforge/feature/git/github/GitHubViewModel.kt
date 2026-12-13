// Modul: :feature:git
package com.codeforge.feature.git.github

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.github.GitHubException
import com.codeforge.core.domain.github.GitHubRepository
import com.codeforge.core.domain.github.GitHubSession
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** ViewModel des GitHub-Managers: Anmeldung, Übersicht, Abmelden. */
@HiltViewModel
class GitHubViewModel @Inject constructor(private val github: GitHubRepository) : ViewModel() {

    private val _state = MutableStateFlow(GitHubUiState())

    /** UI-Zustand. */
    val state: StateFlow<GitHubUiState> = _state.asStateFlow()

    private val _effects = Channel<GitHubEffect>(Channel.BUFFERED)

    /** Einmalige Effekte. */
    val effects = _effects.receiveAsFlow()

    init {
        load(initial = true)
    }

    /** Verarbeitet eine Aktion. */
    fun onEvent(event: GitHubEvent) {
        when (event) {
            is GitHubEvent.UsernameChanged -> updateLogin { it.copy(username = event.value, error = null) }
            is GitHubEvent.TokenChanged -> updateLogin { it.copy(token = event.value, error = null) }
            GitHubEvent.ToggleTokenVisible -> updateLogin { it.copy(tokenVisible = !it.tokenVisible) }
            GitHubEvent.SignIn -> signIn()
            GitHubEvent.Refresh -> load(initial = false)
            GitHubEvent.SignOut -> signOut()
        }
    }

    private fun updateLogin(change: (GitHubLoginForm) -> GitHubLoginForm) = _state.update { it.copy(login = change(it.login)) }

    private fun signIn() {
        val form = _state.value.login
        if (!form.canSubmit) return
        updateLogin { it.copy(signingIn = true, error = null) }
        viewModelScope.launch {
            github.signIn(form.username, form.token)
                .onSuccess { session ->
                    _state.update { it.copy(login = GitHubLoginForm(), phase = GitHubPhase.SIGNED_IN, session = session) }
                    loadDetails(session)
                }
                .onFailure { e -> updateLogin { it.copy(signingIn = false, error = errorText(e)) } }
        }
    }

    private fun load(initial: Boolean) {
        _state.update { it.copy(refreshing = !initial, error = null) }
        viewModelScope.launch {
            val result = github.session()
            when {
                result == null -> {
                    _state.update { it.copy(phase = GitHubPhase.SIGNED_OUT, refreshing = false) }
                }
                result.isSuccess -> {
                    val session = result.getOrThrow()
                    _state.update { it.copy(phase = GitHubPhase.SIGNED_IN, session = session) }
                    loadDetails(session)
                }
                else -> {
                    onSessionError(result.exceptionOrNull())
                }
            }
        }
    }

    private fun onSessionError(e: Throwable?) {
        val unauthorized = (e as? GitHubException)?.unauthorized == true
        _state.update {
            it.copy(
                phase = if (unauthorized || it.session == null) GitHubPhase.SIGNED_OUT else GitHubPhase.SIGNED_IN,
                refreshing = false,
                login = if (unauthorized) it.login.copy(error = errorText(e)) else it.login,
                error = errorText(e),
            )
        }
    }

    private suspend fun loadDetails(session: GitHubSession) = coroutineScope {
        val repos = async { github.recentRepositories(RECENT) }
        val rate = async { github.rateLimit() }
        val avatar = async { github.avatar(session.user.avatarUrl, AVATAR_PX) }
        val bitmap = avatar.await()?.let { b -> runCatching { BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() }.getOrNull() }
        val repoResult = repos.await()
        val rateResult = rate.await()
        _state.update {
            it.copy(
                repos = repoResult.getOrDefault(it.repos),
                rateLimit = rateResult.getOrNull() ?: it.rateLimit,
                avatar = bitmap ?: it.avatar,
                refreshing = false,
                error = (repoResult.exceptionOrNull() ?: rateResult.exceptionOrNull())?.let(::errorText),
                loadedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    private fun signOut() {
        viewModelScope.launch {
            github.signOut()
            _state.value = GitHubUiState(phase = GitHubPhase.SIGNED_OUT)
            _effects.trySend(GitHubEffect.Message(Res.string(R.string.github_signed_out)))
        }
    }

    private fun errorText(e: Throwable?): String = when {
        e is GitHubException && e.unauthorized -> Res.string(R.string.github_error_token)
        e is GitHubException && e.status == 0 -> Res.string(R.string.github_error_network, e.message.orEmpty())
        else -> Res.string(R.string.github_error_generic, e?.message ?: "?")
    }

    private companion object {
        const val RECENT = 5
        const val AVATAR_PX = 160
    }
}
