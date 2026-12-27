// Plugin: Conventional Commits – Zustand, git status und Commit.
package com.codeforge.plugin.conventionalcommits

import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommitUi(
    val form: CommitForm = CommitForm(),
    val all: Boolean = false,
    val status: String = "",
    val busy: Boolean = false,
    val result: String? = null,
)

class CommitState(private val scope: CoroutineScope, context: PluginContext, private val ide: IdeApi) {
    private val shell = Shell(context)
    private val _ui = MutableStateFlow(CommitUi())
    val ui: StateFlow<CommitUi> = _ui.asStateFlow()

    fun edit(change: (CommitForm) -> CommitForm) = _ui.update { it.copy(form = change(it.form), result = null) }
    fun setAll(all: Boolean) = _ui.update { it.copy(all = all) }

    /** Zählt vorgemerkte und geänderte Dateien. */
    fun refreshStatus() {
        val root = ide.files.projectRoot() ?: return
        scope.launch {
            val r = shell.run("git status --porcelain", root)
            if (!r.ok) {
                _ui.update { it.copy(status = r.err.trim().ifEmpty { "Kein Git-Repository" }) }
                return@launch
            }
            val lines = r.out.lines().filter { it.length > 2 }
            val staged = lines.count { it[0] != ' ' && it[0] != '?' }
            val changed = lines.count { it[1] != ' ' && it[0] != '?' }
            val untracked = lines.count { it.startsWith("??") }
            _ui.update { it.copy(status = "Vorgemerkt: $staged · geändert: $changed · neu: $untracked") }
        }
    }

    /** `git commit -F -` mit der Nachricht über stdin. */
    fun commit() {
        val root = ide.files.projectRoot() ?: return
        val message = CommitMessage.build(_ui.value.form)
        _ui.update { it.copy(busy = true) }
        scope.launch {
            val r = shell.run("git commit ${if (_ui.value.all) "-a " else ""}-F -", root, stdin = message)
            _ui.update {
                it.copy(
                    busy = false,
                    result = (r.out + r.err).trim(),
                    form = if (r.ok) CommitForm(type = it.form.type, scope = it.form.scope) else it.form,
                )
            }
            refreshStatus()
        }
    }
}
