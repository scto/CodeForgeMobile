// Plugin: GitHub Pull Requests und Issues
package com.codeforge.plugin.githubprs

import com.codeforge.libs.plugin_api.PluginContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.File

/** Zustand von Liste und Detailansicht. */
data class PrUiState(
    val repo: RepoRef? = null,
    val pulls: Boolean = true,
    val open: Boolean = true,
    val items: List<Item> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val selected: Item? = null,
    val comments: List<Comment> = emptyList(),
    val files: List<PrFile> = emptyList(),
    val checks: Checks = Checks()
)

/** Lädt Listen und Details über [GhClient]; Auschecken über die Shell. */
class PrState(private val scope: CoroutineScope, private val context: PluginContext, private val projectRoot: () -> String?) {
    private val _ui = MutableStateFlow(PrUiState())

    /** Aktueller Zustand. */
    val ui: StateFlow<PrUiState> = _ui.asStateFlow()

    /** Liste neu laden. */
    fun refresh() = io("Laden") { c, repo ->
        val s = _ui.value
        val state = if (s.open) "open" else "closed"
        val items = if (s.pulls) c.pulls(repo, state) else c.issues(repo, state)
        _ui.update { it.copy(items = items) }
    }

    /** Zwischen Pull Requests und Issues wechseln. */
    fun showPulls(pulls: Boolean) {
        _ui.update { it.copy(pulls = pulls, items = emptyList()) }
        refresh()
    }

    /** Offene oder geschlossene zeigen. */
    fun showOpen(open: Boolean) {
        _ui.update { it.copy(open = open, items = emptyList()) }
        refresh()
    }

    /** Eintrag öffnen: Kommentare, bei Pull Requests Dateien und Prüfungen. */
    fun select(item: Item) {
        _ui.update { it.copy(selected = item, comments = emptyList(), files = emptyList(), checks = Checks(), message = null) }
        loadDetail(item)
    }

    /** Kommentar schreiben. */
    fun comment(text: String) = io("Kommentieren") { c, repo ->
        val item = _ui.value.selected ?: return@io
        c.comment(repo, item.number, text)
        _ui.update { it.copy(comments = c.comments(repo, item.number), message = "Kommentar gesendet") }
    }

    /** Schließen oder wieder öffnen. */
    fun toggleState() = io("Status ändern") { c, repo ->
        val item = _ui.value.selected ?: return@io
        val reopen = item.state == "closed"
        c.setState(repo, item.number, open = reopen)
        val updated = item.copy(state = if (reopen) "open" else "closed")
        _ui.update { s -> s.copy(selected = updated, items = s.items.filterNot { it.number == item.number }, message = if (reopen) "Wieder geöffnet" else "Geschlossen") }
    }

    /** Issue anlegen und öffnen. */
    fun createIssue(title: String, body: String, done: () -> Unit) = io("Issue anlegen") { c, repo ->
        val n = c.createIssue(repo, title, body)
        _ui.update { it.copy(message = "Issue #$n angelegt") }
        withContext(Dispatchers.Main) { done() }
    }

    /** Pull-Request-Branch lokal als `pr-<N>` auschecken. */
    fun checkout() = scope.launch {
        val item = _ui.value.selected ?: return@launch
        val root = projectRoot() ?: return@launch
        _ui.update { it.copy(loading = true, message = null, error = null) }
        val branch = "pr-${item.number}"
        val (code, out) = shell("git fetch origin pull/${item.number}/head:$branch && git checkout $branch", root)
        _ui.update {
            it.copy(loading = false, message = if (code == 0) "Ausgecheckt: $branch" else null,
                error = if (code == 0) null else "Auschecken fehlgeschlagen: ${out.lines().lastOrNull { l -> l.isNotBlank() }.orEmpty()}")
        }
    }

    /** Meldung oder Fehler schließen. */
    fun dismiss() = _ui.update { it.copy(error = null, message = null) }

    private fun loadDetail(item: Item) = io("Details laden") { c, repo ->
        val comments = c.comments(repo, item.number)
        _ui.update { it.copy(comments = comments) }
        if (item.isPr) {
            val full = c.pull(repo, item.number)
            val files = c.files(repo, item.number)
            val checks = full.headSha?.let { runCatching { c.checks(repo, it) }.getOrNull() } ?: Checks()
            _ui.update { it.copy(selected = full, files = files, checks = checks) }
        }
    }

    private suspend fun shell(script: String, dir: String): Pair<Int, String> = runInterruptible(Dispatchers.IO) {
        runCatching {
            val spec = context.hostServices.buildShellCommand("$script 2>&1", dir)
            val p = ProcessBuilder(spec.command).directory(File(spec.workingDirectory)).also { it.environment().putAll(spec.processEnv) }.start()
            val text = p.inputStream.bufferedReader().readText()
            p.waitFor() to text
        }.getOrElse { -1 to (it.message ?: "") }
    }

    private fun io(what: String, block: suspend (GhClient, RepoRef) -> Unit) = scope.launch {
        val s = context.settings()
        val api = s.getString("apiUrl").trim().ifEmpty { DEFAULT_API }
        // Eigenes Token des Plugins hat Vorrang, sonst das der App (Einstellungen → Git → GitHub).
        val token = s.getString("token").trim().ifEmpty { appToken(context, api) }
        if (token.isEmpty()) {
            _ui.update { it.copy(error = "GitHub-Token fehlt – in den App-Einstellungen bei GitHub anmelden oder im Plugin eintragen") }
            return@launch
        }
        val repo = GitHub.parseSlug(s.getString("repo"))
            ?: projectRoot()?.let { GitHub.originUrl(File(it)) }?.let(GitHub::parseRemote)
        if (repo == null) {
            _ui.update { it.copy(error = "Kein github.com-Remote gefunden – im Plugin unter „Repository“ owner/name eintragen") }
            return@launch
        }
        _ui.update { it.copy(repo = repo, loading = true, error = null) }
        try {
            withContext(Dispatchers.IO) { block(GhClient(api, token), repo) }
        } catch (e: GitHubException) {
            _ui.update { it.copy(error = "$what: ${e.message}") }
        } catch (e: java.io.IOException) {
            _ui.update { it.copy(error = "$what: Netzwerkfehler (${e.message})") }
        } finally {
            _ui.update { it.copy(loading = false) }
        }
    }

    private companion object {
        const val DEFAULT_API = "https://api.github.com"
    }
}

// Token aus den App-Einstellungen (API 9, Berechtigung git.credentials): api.github.com → github.com,
// GitHub Enterprise https://ghe.example.com/api/v3 → ghe.example.com.
internal suspend fun appToken(context: com.codeforge.libs.plugin_api.PluginContext, apiUrl: String): String {
    val host = runCatching { java.net.URI(apiUrl).host }.getOrNull()?.removePrefix("api.") ?: return ""
    return runCatching { context.ide().git.accessToken(host) }.getOrNull().orEmpty()
}
