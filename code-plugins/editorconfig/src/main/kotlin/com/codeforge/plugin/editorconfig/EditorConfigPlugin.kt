/**
 * Plugin: EditorConfig (API 5, App-Prozess)
 *
 * Nach dem Vorbild von EditorConfig for VS Code (EditorConfig.EditorConfig, MIT): liest die `.editorconfig`-Dateien
 * des Projekts. Beim Wechsel der Datei stellt es Tabulatorbreite und echte Tabulatoren des Editors ein (und danach
 * wieder zurück), beim Speichern korrigiert es Zeilenenden, Leerraum am Zeilenende und die letzte Zeile.
 */
package com.codeforge.plugin.editorconfig

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class EditorConfigPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null
    private val mutex = Mutex()
    // Einstellungen des Nutzers vor der ersten Übernahme aus einer .editorconfig (zum Zurücksetzen).
    private var savedIndent: Pair<String?, String?>? = null
    // Pfad, dessen nächstes FileSaved von der eigenen Korrektur stammt.
    private var ownSave: String? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        ide.commands.register("fix", "EditorConfig auf aktuelle Datei anwenden", IdeCommandHandler {
            ide.editor.snapshot().path?.let { path -> fix(ide, path, save = false) }
            null
        }, CATEGORY)
        ide.commands.register("show", "EditorConfig: wirksame Regeln anzeigen", IdeCommandHandler {
            val path = ide.editor.snapshot().path
            context.hostServices.showMessage(EditorConfigFixer.details(path?.let { propertiesFor(ide, it) }.orEmpty()))
            null
        }, CATEGORY)
        ide.commands.register("create", "EditorConfig: .editorconfig anlegen", IdeCommandHandler {
            createTemplate(ide)
            null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.EditorActivated -> s.launch { activate(context, ide, event.path) }
                is PluginEvent.FileSaved -> s.launch { onSaved(context, ide, event.path) }
                is PluginEvent.ProjectClosed -> s.launch { restoreIndent(ide) }
                else -> Unit
            }
        })
        ide.editor.snapshot().path?.let { path -> s.launch { activate(context, ide, path) } }
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private suspend fun activate(context: PluginContext, ide: IdeApi, path: String) = mutex.withLock {
        val props = runCatching { propertiesFor(ide, path) }.getOrDefault(emptyMap())
        val summary = EditorConfigFixer.summary(props)
        if (summary == null) {
            ide.statusBar.remove(STATUS_ID)
        } else {
            ide.statusBar.set(STATUS_ID, summary, EditorConfigFixer.details(props), "${context.pluginId}.show")
        }
        val indent = EditorConfigFixer.indent(props)
        if (indent == null || !context.settings().flag(KEY_APPLY_INDENT)) {
            restoreIndentLocked(ide)
            return@withLock
        }
        if (savedIndent == null) savedIndent = ide.settings.get(TAB_SIZE) to ide.settings.get(HARD_TABS)
        ide.settings.set(TAB_SIZE, indent.size.toString())
        ide.settings.set(HARD_TABS, indent.hardTabs.toString())
    }

    private suspend fun onSaved(context: PluginContext, ide: IdeApi, path: String) {
        if (ownSave == path) {
            ownSave = null
            return
        }
        if (context.settings().flag(KEY_FIX_ON_SAVE)) fix(ide, path, save = true)
    }

    // Korrigiert den Text der aktiven Datei; [save] speichert danach erneut (das folgende FileSaved wird übergangen).
    private suspend fun fix(ide: IdeApi, path: String, save: Boolean) {
        val snapshot = ide.editor.snapshot()
        if (snapshot.path != path) return
        val props = runCatching { propertiesFor(ide, path) }.getOrDefault(emptyMap())
        val edit = EditorConfigFixer.minimalEdit(snapshot.text, EditorConfigFixer.apply(snapshot.text, props)) ?: return
        if (!ide.editor.applyEdits(path, listOf(edit))) return
        if (save) {
            ownSave = path
            if (!ide.editor.save(path)) ownSave = null
        }
    }

    private suspend fun restoreIndent(ide: IdeApi) = mutex.withLock { restoreIndentLocked(ide) }

    private suspend fun restoreIndentLocked(ide: IdeApi) {
        val (size, tabs) = savedIndent ?: return
        size?.let { ide.settings.set(TAB_SIZE, it) }
        tabs?.let { ide.settings.set(HARD_TABS, it) }
        savedIndent = null
    }

    // .editorconfig-Dateien vom Ordner der Datei bis zur Projektwurzel (nächste zuerst).
    private fun propertiesFor(ide: IdeApi, path: String): Map<String, String> {
        val root = ide.files.projectRoot()?.let { File(it).absolutePath.trimEnd('/') } ?: return emptyMap()
        val file = File(path).absolutePath
        if (!file.startsWith("$root/")) return emptyMap()
        val sources = generateSequence(File(file).parentFile) { dir -> dir.parentFile?.takeIf { dir.absolutePath != root } }
            .map { File(it, EditorConfig.FILE_NAME) }
            .filter { ide.files.exists(it.absolutePath) }
            .map { EcSource(it.parentFile.absolutePath, EditorConfig.parse(ide.files.read(it.absolutePath))) }
            .toList()
        return EditorConfig.resolve(file, sources)
    }

    private suspend fun createTemplate(ide: IdeApi) {
        val root = ide.files.projectRoot() ?: return
        val target = File(root, EditorConfig.FILE_NAME).absolutePath
        if (!ide.files.exists(target)) ide.files.write(target, TEMPLATE)
        ide.editor.open(target)
    }

    private fun com.codeforge.libs.plugin_api.PluginSettings.flag(key: String): Boolean =
        getString(key).toBooleanStrictOrNull() ?: true

    private companion object {
        const val CATEGORY = "EditorConfig"
        const val STATUS_ID = "editorconfig"
        const val TAB_SIZE = "editor.tabSize"
        const val HARD_TABS = "editor.hardTabs"
        const val KEY_APPLY_INDENT = "applyIndent"
        const val KEY_FIX_ON_SAVE = "fixOnSave"
        val TEMPLATE = """
            |# https://editorconfig.org
            |root = true
            |
            |[*]
            |charset = utf-8
            |end_of_line = lf
            |indent_style = space
            |indent_size = 4
            |insert_final_newline = true
            |trim_trailing_whitespace = true
            |
            |[*.{kt,kts}]
            |max_line_length = 120
            |
            |[*.{yml,yaml,json}]
            |indent_size = 2
            |
            |[*.md]
            |trim_trailing_whitespace = false
            |
            |[Makefile]
            |indent_style = tab
            |
        """.trimMargin()
    }
}
