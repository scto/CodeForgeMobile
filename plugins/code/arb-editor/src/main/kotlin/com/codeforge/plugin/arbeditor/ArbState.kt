// Plugin: ARB-Editor – Zustand, Laden, Ändern und Speichern.
package com.codeforge.plugin.arbeditor

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ArbUi(
    val dir: String? = null,
    val files: List<ArbFile> = emptyList(),
    val dirty: Set<String> = emptySet(),
    val onlyProblems: Boolean = false,
    val message: String? = null,
) {
    val rows: List<ArbRow> get() = Arb.rows(files)
    val templateLocale: String? get() = files.firstOrNull()?.locale
}

class ArbState(private val scope: CoroutineScope, private val ide: IdeApi) {
    private val _ui = MutableStateFlow(ArbUi())
    val ui: StateFlow<ArbUi> = _ui.asStateFlow()

    fun load() {
        val root = ide.files.projectRoot() ?: return
        scope.launch {
            val (dir, template) = Arb.config(File(root))
            val files = withContext(Dispatchers.IO) { Arb.load(dir, template) }
            _ui.value = ArbUi(dir.path, files, message = if (files.isEmpty()) "Keine .arb-Dateien in ${dir.path.removePrefix(root).trim('/')}" else null)
        }
    }

    fun toggleProblems() = _ui.update { it.copy(onlyProblems = !it.onlyProblems) }

    /** Werte einer Zeile setzen (je Sprache). */
    fun update(key: String, values: Map<String, String>) = _ui.update { ui ->
        val template = ui.templateLocale
        var dirty = ui.dirty
        val files = ui.files.map { f ->
            val v = values[f.locale] ?: return@map f
            if ((f.entries[key] as? String) == v) return@map f
            dirty = dirty + f.path
            Arb.set(f, key, v, f.locale == template)
        }
        ui.copy(files = files, dirty = dirty, message = null)
    }

    /** Schlüssel hinzufügen (leer in allen Sprachen, Vorlage mit Text). */
    fun add(key: String, templateText: String): Boolean {
        if (!Arb.validKey(key) || _ui.value.rows.any { it.key == key }) return false
        update(key, _ui.value.files.associate { it.locale to if (it.locale == _ui.value.templateLocale) templateText else "" })
        return true
    }

    fun rename(from: String, to: String): Boolean {
        if (!Arb.validKey(to) || _ui.value.rows.any { it.key == to }) return false
        _ui.update { ui -> ui.copy(files = ui.files.map { Arb.rename(it, from, to) }, dirty = ui.dirty + ui.files.map { it.path }) }
        return true
    }

    fun save() {
        val ui = _ui.value
        scope.launch {
            ui.files.filter { it.path in ui.dirty }.forEach { ide.files.write(it.path, Json.write(it.entries)) }
            _ui.update { it.copy(dirty = emptySet(), message = "${ui.dirty.size} Datei(en) gespeichert") }
        }
    }
}
