/**
 * Plugin: Git Blame (API 7, App-Prozess)
 *
 * Zeigt am Ende der Cursorzeile Autor, Zeit und Commit (`git blame --porcelain --contents -`, der Editor-Inhalt kommt
 * über stdin – so stimmen die Zeilen auch bei ungespeicherten Änderungen). Ergebnisse werden je Datei, Zeile und
 * Textstand zwischengespeichert; außerhalb eines Git-Repositorys bleibt der Hinweis leer.
 */
package com.codeforge.plugin.gitblame

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

class GitBlamePlugin : CodeForgePlugin {

    private val cache = object : LinkedHashMap<String, BlameInfo?>(CACHE_SIZE, LOAD_FACTOR, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BlameInfo?>?) = size > CACHE_SIZE
    }

    override fun onLoad(context: PluginContext) {
        context.register(
            PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER,
            LineAnnotationProvider { editor, _ -> annotate(context, editor) }
        )
    }

    override fun onUnload() = synchronized(cache) { cache.clear() }

    private suspend fun annotate(context: PluginContext, editor: EditorContext): List<LineAnnotation> {
        val file = File(editor.filePath)
        val dir = file.parentFile?.takeIf { it.isDirectory } ?: return emptyList()
        val line = editor.cursorLine
        val key = "${editor.filePath}:$line:${editor.text.hashCode()}"
        val info = synchronized(cache) { if (cache.containsKey(key)) cache[key] else MISSING }
            .let { if (it === MISSING) blame(context, dir, file, line, editor.text).also { r -> remember(key, r) } else it }
            ?: return emptyList()
        val text = GitBlame.format(info, settings(context), TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()))
            ?: return emptyList()
        return listOf(LineAnnotation(line, text, LineAnnotation.KIND_MUTED))
    }

    private fun remember(key: String, info: BlameInfo?) = synchronized(cache) { cache[key] = info }

    private suspend fun blame(context: PluginContext, dir: File, file: File, line: Int, text: String): BlameInfo? {
        val n = line + 1
        val script = "git blame --porcelain --contents - -L $n,$n -- ${quote(file.name)} 2>/dev/null"
        val spec = context.hostServices.buildShellCommand(script, dir.absolutePath)
        return withTimeoutOrNull(TIMEOUT_MS) {
            runInterruptible(Dispatchers.IO) {
                val process = ProcessBuilder(spec.command).directory(File(spec.workingDirectory))
                    .also { it.environment().putAll(spec.processEnv) }
                    .start()
                try {
                    process.outputStream.bufferedWriter().use { it.write(text) }
                    val out = process.inputStream.bufferedReader().readText()
                    if (process.waitFor() == 0) GitBlame.parsePorcelain(out) else null
                } finally {
                    process.destroy()
                }
            }
        }
    }

    private fun settings(context: PluginContext): BlameSettings {
        val s = context.settings()
        return BlameSettings(
            format = s.getString("format").ifBlank { BlameSettings.FORMAT_FULL },
            relativeDate = s.getString("relativeDate").toBooleanStrictOrNull() ?: true,
            showUncommitted = s.getString("showUncommitted").toBooleanStrictOrNull() ?: true
        )
    }

    private companion object {
        const val CACHE_SIZE = 256
        const val LOAD_FACTOR = 0.75f
        const val TIMEOUT_MS = 1_200L
        val MISSING = BlameInfo("", "", 0L, "")

        fun quote(name: String) = "'" + name.replace("'", "'\\''") + "'"
    }
}
