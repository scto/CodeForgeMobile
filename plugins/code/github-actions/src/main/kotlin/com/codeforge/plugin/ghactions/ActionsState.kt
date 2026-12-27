// Plugin: GitHub Actions
package com.codeforge.plugin.ghactions

import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand von Liste und Lauf-Ansicht. */
data class ActionsUiState(
    val repo: RepoRef? = null,
    val runs: List<WorkflowRun> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selected: WorkflowRun? = null,
    val jobs: List<WorkflowJob> = emptyList(),
    val logJobId: Long? = null,
    val log: List<String> = emptyList(),
    val message: String? = null
)

/** Holt Läufe, Jobs und Logs über [GitHubClient] (Dispatchers.IO); aktualisiert laufende Läufe alle 15 s. */
class ActionsState(
    private val scope: CoroutineScope,
    private val context: PluginContext,
    private val projectRoot: () -> String?
) {
    private val _ui = MutableStateFlow(ActionsUiState())
    /** Aktueller Zustand. */
    val ui: StateFlow<ActionsUiState> = _ui.asStateFlow()
    private var poll: Job? = null

    /** Läufe neu laden (Repository aus Einstellung oder origin). */
    fun refresh() = io("Läufe laden") { client ->
        val repo = repository() ?: run {
            val remote = projectRoot()?.let { GitHubActions.originUrl(File(it)) }
            val error = if (remote == null) {
                "Kein Git-Repository mit Remote gefunden – im Plugin unter „Repository“ owner/name eintragen"
            } else {
                "Remote „$remote“ ist kein github.com-Repository – im Plugin unter „Repository“ owner/name eintragen"
            }
            _ui.update { it.copy(error = error) }
            return@io
        }
        val runs = client.runs(repo, perPage())
        _ui.update { s -> s.copy(repo = repo, runs = runs, selected = s.selected?.let { sel -> runs.firstOrNull { it.id == sel.id } ?: sel }) }
        schedulePoll()
    }

    /** Lauf öffnen: Jobs laden. */
    fun select(run: WorkflowRun) {
        _ui.update { it.copy(selected = run, jobs = emptyList(), logJobId = null, log = emptyList()) }
        loadJobs()
    }

    /** Log eines Jobs laden. */
    fun showLog(job: WorkflowJob) {
        // GitHub stellt das Log eines Jobs erst nach dessen Ende bereit (vorher 404 „BlobNotFound“).
        if (GitHubActions.active(job.status)) {
            _ui.update { it.copy(logJobId = job.id, log = emptyList(), message = LOG_PENDING) }
            return
        }
        io("Log laden") { client ->
            val repo = _ui.value.repo ?: return@io
            val text = try {
                client.jobLog(repo, job.id)
            } catch (e: GitHubException) {
                if (e.code != HTTP_NOT_FOUND) throw e
                _ui.update { it.copy(logJobId = job.id, log = emptyList(), message = LOG_MISSING) }
                return@io
            }
            _ui.update { it.copy(logJobId = job.id, log = GitHubActions.cleanLog(text, MAX_LOG_LINES)) }
        }
    }

    /** Neu starten. */
    fun rerun(failedOnly: Boolean) = action(if (failedOnly) "Fehlgeschlagene Jobs neu gestartet" else "Lauf neu gestartet") { c, repo, run ->
        c.rerun(repo, run.id, failedOnly)
    }

    /** Abbrechen. */
    fun cancel() = action("Abbruch angefordert") { c, repo, run -> c.cancel(repo, run.id) }

    /** Meldung schließen. */
    fun dismiss() = _ui.update { it.copy(error = null, message = null) }

    private fun loadJobs() = io("Jobs laden") { client ->
        val repo = _ui.value.repo ?: return@io
        val run = _ui.value.selected ?: return@io
        _ui.update { it.copy(jobs = client.jobs(repo, run.id)) }
    }

    private fun action(done: String, block: (GitHubClient, RepoRef, WorkflowRun) -> Unit) = io(done) { client ->
        val repo = _ui.value.repo ?: return@io
        val run = _ui.value.selected ?: return@io
        block(client, repo, run)
        _ui.update { it.copy(message = done) }
        delay(ACTION_SETTLE_MS)
        refresh().join()
        loadJobs()
    }

    // Laufende oder wartende Läufe regelmäßig neu laden, solange es welche gibt.
    private fun schedulePoll() {
        if (poll?.isActive == true || _ui.value.runs.none { GitHubActions.active(it.status) }) return
        poll = scope.launch {
            while (isActive && _ui.value.runs.any { GitHubActions.active(it.status) }) {
                delay(POLL_MS)
                refresh().join()
                if (_ui.value.selected?.let { GitHubActions.active(it.status) } == true) loadJobs().join()
            }
        }
    }

    private fun io(what: String, block: suspend (GitHubClient) -> Unit) = scope.launch {
        val s = context.settings()
        val api = s.getString("apiUrl").trim().ifEmpty { DEFAULT_API }
        // Eigenes Token des Plugins hat Vorrang, sonst das der App (Einstellungen → Git → GitHub).
        val token = s.getString("token").trim().ifEmpty { appToken(context, api) }
        if (token.isEmpty()) {
            _ui.update { it.copy(error = "GitHub-Token fehlt – in den App-Einstellungen bei GitHub anmelden oder im Plugin eintragen") }
            return@launch
        }
        _ui.update { it.copy(loading = true, error = null) }
        try {
            withContext(Dispatchers.IO) { block(GitHubClient(api, token)) }
        } catch (e: GitHubException) {
            _ui.update { it.copy(error = "$what: ${e.message}") }
        } catch (e: java.io.IOException) {
            _ui.update { it.copy(error = "$what: Netzwerkfehler (${e.message})") }
        } finally {
            _ui.update { it.copy(loading = false) }
        }
    }

    private fun repository(): RepoRef? =
        GitHubActions.parseSlug(context.settings().getString("repository"))
            ?: projectRoot()?.let { GitHubActions.originUrl(File(it)) }?.let(GitHubActions::parseRemote)

    private fun perPage() = context.settings().getString("perPage").toIntOrNull()?.coerceIn(MIN_PAGE, MAX_PAGE) ?: DEFAULT_PAGE

    private companion object {
        const val DEFAULT_API = "https://api.github.com"
        const val HTTP_NOT_FOUND = 404
        const val LOG_PENDING = "Der Job läuft noch – GitHub stellt das Log erst nach seinem Ende bereit"
        const val LOG_MISSING = "Für diesen Job gibt es kein Log mehr (z. B. nach einem Neustart oder abgelaufen)"
        const val MAX_LOG_LINES = 2_000
        const val POLL_MS = 15_000L
        const val ACTION_SETTLE_MS = 1_500L
        const val MIN_PAGE = 5
        const val MAX_PAGE = 100
        const val DEFAULT_PAGE = 30
    }
}

// Token aus den App-Einstellungen (API 9, Berechtigung git.credentials): api.github.com → github.com,
// GitHub Enterprise https://ghe.example.com/api/v3 → ghe.example.com.
internal suspend fun appToken(context: com.codeforge.libs.plugin_api.PluginContext, apiUrl: String): String {
    val host = runCatching { java.net.URI(apiUrl).host }.getOrNull()?.removePrefix("api.") ?: return ""
    return runCatching { context.ide().git.accessToken(host) }.getOrNull().orEmpty()
}
