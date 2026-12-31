// Plugin: Empfehlungen – Workspace durchsuchen und passende Plugins vorschlagen (reine Logik, testbar)
package com.codeforge.plugin.recommendations

import com.codeforge.core.domain.config.WorkspaceExtensions
import java.io.File

/** Woher eine Empfehlung stammt (Reihenfolge = Anzeige-Reihenfolge, wie in VS Code). */
enum class Origin(val title: String) {
    /** `.codeforge/extensions.json` des Workspace. */
    WORKSPACE("Workspace-Empfehlungen"),

    /** `.vscode/extensions.json`, auf CodeForge-Plugins abgebildet. */
    VSCODE("Aus VS Code übernommen"),

    /** Aus Dateien des Projekts erkannt. */
    DETECTED("Passend zum Projekt"),
}

/** Eine Empfehlung mit Begründung(en). */
data class Recommendation(val id: String, val name: String, val origin: Origin, val reasons: List<String>, val installed: Boolean)

/** Gefundene Merkmale des Workspace. */
data class WorkspaceFacts(
    val fileNames: Set<String> = emptySet(),
    val extensions: Map<String, Int> = emptyMap(),
    val relativePaths: Set<String> = emptySet(),
    val dirNames: Set<String> = emptySet(),
    val buildText: String = "",
    val vscodeRecommendations: List<String> = emptyList(),
    val workspace: WorkspaceExtensions.Recommendations = WorkspaceExtensions.Recommendations(),
)

/** Durchsucht einen Workspace und leitet Empfehlungen ab. */
object Recommender {
    private val SKIP_DIRS = setOf("build", "node_modules", ".gradle", ".idea", ".dart_tool", "target", ".venv", "venv", "__pycache__", "dist", "out")
    private val VISIBLE_DOT_DIRS = setOf(".github", ".vscode", ".codeforge")
    private const val MAX_FILES = 20_000
    private const val MAX_DEPTH = 8
    private const val MAX_BUILD_BYTES = 256 * 1024L
    private val BUILD_FILES = setOf("build.gradle", "build.gradle.kts", "settings.gradle.kts", "settings.gradle", "libs.versions.toml")

    /** Liest Merkmale unter [root] (Tiefe und Dateizahl begrenzt, Build-Ordner übersprungen). */
    fun scan(root: File): WorkspaceFacts {
        val names = HashSet<String>()
        val exts = HashMap<String, Int>()
        val paths = HashSet<String>()
        val dirs = HashSet<String>()
        val build = StringBuilder()
        var count = 0
        root.walkTopDown()
            .maxDepth(MAX_DEPTH)
            .onEnter { dir ->
                if (dir == root) return@onEnter true
                dirs += dir.name // auch übersprungene (z. B. .git) zählen als Merkmal
                dir.name !in SKIP_DIRS && (!dir.name.startsWith(".") || dir.name in VISIBLE_DOT_DIRS)
            }
            .filter { it.isFile }
            .takeWhile { count++ < MAX_FILES }
            .forEach { f ->
                names += f.name
                f.extension.lowercase().takeIf { it.isNotEmpty() }?.let { exts.merge(it, 1, Int::plus) }
                paths += f.relativeTo(root).invariantSeparatorsPath
                if (f.name in BUILD_FILES && f.length() < MAX_BUILD_BYTES) build.append(runCatching { f.readText() }.getOrDefault("")).append('\n')
            }
        val vscode = File(root, ".vscode/extensions.json").takeIf { it.isFile }?.let { WorkspaceExtensions.parse(it.readText()).recommended }.orEmpty()
        val workspace = WorkspaceExtensions.parse(File(root, ".codeforge/${WorkspaceExtensions.FILE_NAME}").takeIf { it.isFile }?.readText())
        return WorkspaceFacts(names, exts, paths, dirs, build.toString(), vscode, workspace)
    }

    /**
     * Empfehlungen aus [facts]: zuerst die des Workspace, dann aus VS Code abgebildete, dann erkannte. Unerwünschte
     * (`unwantedRecommendations`) entfallen; eine ID erscheint nur einmal (mit allen Gründen der stärksten Quelle).
     * Installierte bleiben mit [Recommendation.installed] = true in der Liste (die Ansicht kann sie ausblenden).
     */
    fun recommend(facts: WorkspaceFacts, installed: Set<String>): List<Recommendation> {
        val found = LinkedHashMap<String, Pair<Origin, MutableList<String>>>()
        fun add(id: String, origin: Origin, reason: String) {
            if (id in facts.workspace.unwanted) return
            val entry = found.getOrPut(id) { origin to mutableListOf() }
            if (entry.first == origin && reason !in entry.second) entry.second += reason
        }
        facts.workspace.recommended.forEach { add(it, Origin.WORKSPACE, "In .codeforge/extensions.json empfohlen") }
        facts.vscodeRecommendations.forEach { ext ->
            RecommendationData.VSCODE[ext.lowercase()]?.let { add(it, Origin.VSCODE, "Ersetzt $ext") }
        }
        var languageServer = false
        RecommendationData.RULES.filter { matches(it, facts) }.forEach { rule ->
            rule.plugins.forEach { id ->
                add(id, Origin.DETECTED, rule.reason)
                if (id.endsWith(".lsp")) languageServer = true
            }
        }
        if (languageServer) add(ERROR_LENS, Origin.DETECTED, "Meldungen der Sprachserver direkt in der Zeile")
        return found.map { (id, v) -> Recommendation(id, RecommendationData.NAMES[id] ?: id, v.first, v.second, id in installed) }
            .sortedWith(compareBy<Recommendation> { it.origin.ordinal }.thenBy { it.installed }.thenBy { it.name.lowercase() })
    }

    /** Ob [rule] auf [facts] zutrifft. */
    fun matches(rule: RecommendationData.Rule, facts: WorkspaceFacts): Boolean {
        val options = rule.pattern.split('|')
        return when (rule.kind) {
            "file" -> options.any { it in facts.fileNames }
            "ext" -> options.any { (facts.extensions[it] ?: 0) > 0 }
            "path" -> options.any { p -> facts.relativePaths.any { it == p || it.startsWith("$p/") || it.endsWith("/$p") || it.contains("/$p/") } }
            "dir" -> options.any { it in facts.dirNames }
            "text" -> options.any { facts.buildText.contains(it) }
            "name" -> Regex(rule.pattern, RegexOption.IGNORE_CASE).let { r -> facts.fileNames.any { r.matches(it) } }
            else -> false
        }
    }

    /** Installierte IDs aus der Ausgabe von `cfm.plugins.installed` (erste Spalte je Zeile). */
    fun parseInstalled(output: String?): Set<String> =
        output.orEmpty().lineSequence().map { it.substringBefore('\t').trim() }.filter { it.isNotEmpty() }.toSet()

    private const val ERROR_LENS = "com.codeforge.plugin.error-lens.code"
}
