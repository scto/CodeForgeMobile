/**
 * Plugin: Version Lens (API 7, App-Prozess)
 *
 * Nach dem Vorbild von Version Lens (pflannery.vscode-versionlens, ISC): zeigt in Gradle-Versionskatalogen,
 * Gradle-Skripten, pubspec.yaml, Cargo.toml und package.json an jeder Abhängigkeit, ob eine neuere Version existiert
 * (Google Maven, Maven Central, Gradle-Plugin-Portal, pub.dev, crates.io, npm). Aktualisieren per Editor-Aktion für die
 * Cursorzeile oder die ganze Datei. Ergebnisse werden 6 Stunden zwischengespeichert; Abfragen laufen im Hintergrund,
 * die Hinweise erscheinen beim nächsten Tippen bzw. Cursorwechsel.
 */
package com.codeforge.plugin.versionlens

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_api.TextEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap

class VersionLensPlugin : CodeForgePlugin {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<String, Pair<Long, List<String>>>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val limiter = Semaphore(PARALLEL)
    private lateinit var context: PluginContext

    override fun onLoad(context: PluginContext) {
        this.context = context
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        context.register(PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER, LineAnnotationProvider { editor, _ -> annotate(editor) })
        context.register(PluginExtensionPoints.EDITOR_ACTION, UpdateAction(all = false))
        context.register(PluginExtensionPoints.EDITOR_ACTION, UpdateAction(all = true))
    }

    override fun onUnload() {
        scope.cancel()
        cache.clear()
        pending.clear()
    }

    private fun enabled() = context.settings().getString("enabled").toBooleanStrictOrNull() ?: true
    private fun showCurrent() = context.settings().getString("showUpToDate").toBooleanStrictOrNull() ?: false

    private fun key(d: Dependency) = "${d.ecosystem}:${d.coordinate}"

    /** Neueste passende Version aus dem Zwischenspeicher; startet die Abfrage, wenn sie fehlt oder alt ist. */
    private fun latest(d: Dependency): String? {
        val k = key(d)
        val hit = cache[k]
        if ((hit == null || System.currentTimeMillis() - hit.first > TTL_MS) && pending.add(k)) {
            scope.launch {
                limiter.withPermit {
                    val versions = runCatching { Registry.versions(d) }.getOrDefault(emptyList())
                    cache[k] = System.currentTimeMillis() to versions
                    pending.remove(k)
                }
            }
        }
        return hit?.second?.let { Versions.latest(d.version, it) }
    }

    private fun annotate(editor: EditorContext): List<LineAnnotation> {
        if (!enabled()) return emptyList()
        return Dependencies.parse(editor.filePath, editor.text).groupBy { it.line }.mapNotNull { (line, deps) ->
            val texts = deps.mapNotNull { d ->
                val l = latest(d) ?: return@mapNotNull null
                when {
                    Versions.isNewer(l, d.version) -> "↑ $l"
                    showCurrent() -> "✓"
                    else -> null
                }
            }
            if (texts.isEmpty()) null else {
                val newer = texts.any { it.startsWith("↑") }
                LineAnnotation(line, texts.joinToString("  "), if (newer) LineAnnotation.KIND_INFO else LineAnnotation.KIND_MUTED)
            }
        }
    }

    private inner class UpdateAction(private val all: Boolean) : EditorAction {
        override val id = if (all) "updateAll" else "updateLine"
        override val title = if (all) "Version Lens: Alle Abhängigkeiten aktualisieren" else "Version Lens: Abhängigkeit aktualisieren"
        override val kind = if (all) EditorAction.KIND_SOURCE else EditorAction.KIND_QUICKFIX

        override fun isAvailable(context: EditorContext): Boolean =
            Dependencies.parse(context.filePath, context.text).any { all || it.line == context.cursorLine }

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            val deps = Dependencies.parse(context.filePath, context.text).filter { all || it.line == context.cursorLine }
            val edits = deps.mapNotNull { d ->
                val versions = cache[key(d)]?.second ?: Registry.versions(d).also { cache[key(d)] = System.currentTimeMillis() to it }
                val l = Versions.latest(d.version, versions)?.takeIf { Versions.isNewer(it, d.version) } ?: return@mapNotNull null
                TextEdit(d.versionStart, d.versionEnd, l)
            }.distinctBy { it.start }.sortedByDescending { it.start }
            return if (edits.isEmpty()) {
                listOf(EditorEffect.ShowMessage("Alles aktuell"))
            } else {
                listOf(EditorEffect.ApplyEdits(edits), EditorEffect.ShowMessage("${edits.size} Version(en) aktualisiert"))
            }
        }
    }

    private companion object {
        const val TTL_MS = 6 * 60 * 60 * 1000L
        const val PARALLEL = 4
    }
}
