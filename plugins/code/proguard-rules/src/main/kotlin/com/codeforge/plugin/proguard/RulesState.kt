/**
 * Plugin: ProGuard/R8-Regeln – Zustand: Regeldateien finden, lesen, umschalten, Vorlagen einfügen.
 */
package com.codeforge.plugin.proguard

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zustand der Ansicht. */
data class RulesUi(
    val root: String? = null,
    val files: List<RuleFile> = emptyList(),
    val selected: String? = null,
    val category: RuleCategory? = null,
    val showDisabled: Boolean = true,
    val loading: Boolean = false,
    val message: String? = null,
) {
    /** Ausgewählte Datei (Standard: erste). */
    val file: RuleFile? get() = files.firstOrNull { it.path == selected } ?: files.firstOrNull()
}

class RulesState(private val scope: CoroutineScope, private val ide: IdeApi) {
    private val _ui = MutableStateFlow(RulesUi())
    val ui: StateFlow<RulesUi> = _ui.asStateFlow()
    private var job: Job? = null

    /** Sucht alle Regeldateien des Projekts neu. */
    fun reload(root: String? = ide.files.projectRoot()) {
        job?.cancel()
        if (root == null) {
            _ui.value = RulesUi()
            return
        }
        _ui.update { it.copy(root = root, loading = true) }
        job = scope.launch {
            val files = withContext(Dispatchers.IO) { runCatching { RuleFiles.find(File(root)) }.getOrDefault(emptyList()) }
            _ui.update { it.copy(files = files, loading = false, selected = it.selected?.takeIf { s -> files.any { f -> f.path == s } }) }
        }
    }

    fun select(path: String) = _ui.update { it.copy(selected = path) }

    fun filter(category: RuleCategory?) = _ui.update { it.copy(category = category) }

    fun toggleShowDisabled() = _ui.update { it.copy(showDisabled = !it.showDisabled) }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    /** Schaltet [rule] in [file] aus (auskommentieren) bzw. wieder ein. */
    fun toggle(file: RuleFile, rule: ProguardRule) = scope.launch {
        val text = withContext(Dispatchers.IO) { File(file.path).readText() }
        ide.files.write(file.path, ProguardRules.toggle(text, rule))
        reload(_ui.value.root)
    }

    /** Hängt [templates] an [targetPath] an (legt die Datei bei Bedarf an). */
    fun addTemplates(targetPath: String, templates: List<RuleTemplate>) = scope.launch {
        val text = withContext(Dispatchers.IO) { File(targetPath).takeIf { it.isFile }?.readText().orEmpty() }
        val updated = ProguardRules.appendTemplates(text, templates)
        if (updated != text) ide.files.write(targetPath, updated)
        val added = templates.size - ProguardRules.presentTemplates(text, templates).size
        _ui.update { it.copy(message = if (added > 0) "$added Vorlage(n) eingefügt" else "Schon vorhanden") }
        reload(_ui.value.root)
    }

    /** Öffnet [file] an der Regel [rule]. */
    fun open(file: RuleFile, rule: ProguardRule?) = scope.launch { ide.editor.open(file.path, rule?.startLine ?: 0, 0) }

    /** Vorlagen, die in [path] schon stehen. */
    suspend fun presentIn(path: String): Set<String> = withContext(Dispatchers.IO) {
        File(path).takeIf { it.isFile }?.readText()?.let { ProguardRules.presentTemplates(it) }.orEmpty()
    }
}

/** Findet Regeldateien: `*.pro` sowie `proguard*.txt` außerhalb von build-, Git- und Abhängigkeitsordnern. */
object RuleFiles {
    private val SKIP = setOf("build", ".git", ".gradle", "node_modules", ".idea", ".kotlin", ".cxx", "intermediates")
    private const val MAX_FILES = 200

    fun find(root: File): List<RuleFile> {
        val base = root.absoluteFile
        return base.walkTopDown()
            .onEnter { it == base || it.name !in SKIP }
            .filter { it.isFile && isRuleFile(it.name) }
            .take(MAX_FILES)
            .map { f ->
                RuleFile(f.absolutePath, f.relativeTo(base).invariantSeparatorsPath, runCatching { ProguardRules.parse(f.readText()) }.getOrDefault(emptyList()))
            }
            .sortedWith(compareBy<RuleFile> { !it.relativePath.endsWith("proguard-rules.pro") }.thenBy { it.relativePath })
            .toList()
    }

    /** `proguard-rules.pro`, `consumer-rules.pro`, `*.pro`, `proguard*.txt`. */
    fun isRuleFile(name: String): Boolean {
        val n = name.lowercase()
        return n.endsWith(".pro") || (n.startsWith("proguard") && n.endsWith(".txt"))
    }
}
