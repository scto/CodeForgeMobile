// Plugin: Flutter-Generatoren – Zustand und Schreiben (nie überschreiben).
package com.codeforge.plugin.fluttergen

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GeneratorUi(val options: GenOptions = GenOptions(GenKind.BLOC, "", ""), val existing: Set<String> = emptySet(), val message: String? = null)

class GeneratorState(private val scope: CoroutineScope, private val ide: IdeApi) {
    private val _ui = MutableStateFlow(GeneratorUi())
    val ui: StateFlow<GeneratorUi> = _ui.asStateFlow()

    fun edit(change: (GenOptions) -> GenOptions) = _ui.update { it.copy(options = change(it.options), message = null) }
    fun setKind(kind: GenKind) = edit { it.copy(kind = kind) }
    fun setName(name: String) = edit { it.copy(name = name) }

    /** Ordner vorbelegen (aus dem Dateibaum). */
    fun preset(folder: String?) {
        val root = ide.files.projectRoot() ?: return
        val rel = folder?.let { File(it).absolutePath.removePrefix(File(root).absolutePath).trim('/') }
        _ui.update { it.copy(options = it.options.copy(folder = rel.orEmpty()), message = null) }
    }

    /** Schreibt die Dateien, die es noch nicht gibt, und öffnet die erste. */
    fun generate(files: List<GenFile>) {
        val root = ide.files.projectRoot() ?: return
        scope.launch {
            val existing = files.filter { ide.files.exists(File(root, it.path).absolutePath) }.map { it.path }.toSet()
            val written = (files.filterNot { it.path in existing }).onEach { ide.files.write(File(root, it.path).absolutePath, it.content) }
            written.firstOrNull()?.let { ide.editor.open(File(root, it.path).absolutePath) }
            _ui.update {
                it.copy(
                    existing = existing,
                    message = "${written.size} Datei(en) erzeugt" + if (existing.isNotEmpty()) ", ${existing.size} vorhanden (unverändert)" else "",
                )
            }
        }
    }
}
