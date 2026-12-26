/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Wann ein Befehl des Befehlsverzeichnisses in der Befehlspalette erscheint. Entscheidend ist die tatsächliche Lage beim
 * Öffnen: welche Datei aktiv ist, ob ein Projekt (und welches) offen ist, ob die Programme des zugehörigen Plugins
 * installiert sind, ob es für die Datei einen Formatierer oder Sprachserver gibt.
 */
package com.codeforge.core.domain.extension.ide

import com.codeforge.core.domain.extension.ActiveContributions

/** Lage beim Öffnen der Palette. */
data class CommandScene(
    /** Aktive Datei oder `null`. */
    val filePath: String? = null,
    /** Wurzel des geöffneten Projekts oder `null`. */
    val projectRoot: String? = null,
    /** Projekt ist ein Git-Repository. */
    val gitRepo: Boolean = false,
    /** Text ist markiert. */
    val hasSelection: Boolean = false,
    /** Ein Sprachserver ist für die aktive Datei verbunden. */
    val lspConnected: Boolean = false,
    /** Für die aktive Datei gibt es einen Formatierer (Plugin, eingebaut oder Sprachserver). */
    val canFormat: Boolean = false,
    /** Plugins, deren Programme (`contributes.requires`) noch fehlen. */
    val pluginsMissingTools: Set<String> = emptySet(),
    /** Prüft, ob es im Projekt eine Datei dieses Namens (relativ zur Wurzel) gibt. */
    val projectHas: (String) -> Boolean = { false },
) {
    /** Dateiendung der aktiven Datei in Kleinbuchstaben (leer ohne Datei). */
    val extension: String get() = filePath?.substringAfterLast('/')?.substringAfterLast('.', "")?.lowercase().orEmpty()

    /** Dateiname der aktiven Datei (leer ohne Datei). */
    val fileName: String get() = filePath?.substringAfterLast('/').orEmpty()
}

/** Wofür ein Plugin zuständig ist (aus seinen Beiträgen abgeleitet). */
data class PluginScope(
    val pluginId: String,
    /** Dateiendungen der Sprachen des Plugins (Grammatiken, Tree-sitter, Formatierer). */
    val extensions: Set<String>,
    /** Dateinamen, an denen ein passendes Projekt erkennbar ist (z. B. `Cargo.toml`). */
    val projectMarkers: Set<String>,
) {
    /** Das Plugin gehört zu Sprachen (sonst gilt es überall). */
    val isLanguagePlugin: Boolean get() = extensions.isNotEmpty()
}

/** Regeln der Sichtbarkeit. */
object CommandAvailability {

    /**
     * IDs der Befehle aus [commands], die in [scene] nicht angeboten werden. [contributions] liefert Plugin-Bezug,
     * Sprachen, `requiresActiveFile`/`requiresSelection` und die Ziele deklarativer Befehle.
     */
    fun hidden(commands: List<IdeCommandInfo>, contributions: ActiveContributions, scene: CommandScene): Set<String> {
        val scopes = scopes(contributions)
        val declared = contributions.commands.associate { it.item.id to it }
        val out = HashSet<String>()
        for (info in commands) {
            if (!isAvailable(info, declared[info.id]?.item, scopes[info.pluginId ?: declared[info.id]?.pluginId], scene)) {
                out += info.id
            }
        }
        return out
    }

    /** Ob ein einzelner Befehl in [scene] erscheint. */
    fun isAvailable(info: IdeCommandInfo, declared: CommandContribution?, scope: PluginScope?, scene: CommandScene): Boolean {
        val pluginId = info.pluginId ?: scope?.pluginId
        val toolsPresent = pluginId == null || pluginId !in scene.pluginsMissingTools
        val declaredOk = declared == null || declared.availableIn(scene.filePath != null, scene.hasSelection)
        // Deklarative Befehle erben die Bedingung ihres Ziels (z. B. `cfm.editor.format`).
        val targetOk = declared?.run?.command?.let { builtinAvailable(it, scene) } ?: true
        val languageOk = scope == null || !scope.isLanguagePlugin || scopeMatches(scope, declared, scene)
        val providerOk = info.availability?.invoke(scene) != false
        return toolsPresent && declaredOk && targetOk && languageOk && providerOk && builtinAvailable(info.id, scene)
    }

    /** Bedingungen der eingebauten `cfm.*`-Befehle; andere IDs gelten als verfügbar. */
    @Suppress("CyclomaticComplexMethod")
    fun builtinAvailable(id: String, scene: CommandScene): Boolean {
        val project = scene.projectRoot != null
        val file = scene.filePath != null
        return when {
            !id.startsWith("cfm.") -> true
            id.startsWith("cfm.git.") || id == "cfm.navigate.git" -> scene.gitRepo
            id == "cfm.editor.format" -> file && (scene.canFormat || scene.lspConnected)
            id == "cfm.editor.insert" -> file
            id == "cfm.editor.open" || id == "cfm.editor.saveAll" -> true
            id.startsWith("cfm.editor.") -> file
            id.startsWith("cfm.build.") || id.startsWith("cfm.run.") || id.startsWith("cfm.test.") -> project && hasBuild(scene)
            id == "cfm.navigate.build" -> project
            id == "cfm.config.openWorkspace" || id == "cfm.file.new" || id.startsWith("cfm.workspace.") || id.startsWith("cfm.task.") || id.startsWith("cfm.launch.") -> project
            else -> true
        }
    }

    // Sprach-Plugin: die aktive Datei gehört zu seinen Sprachen; Befehle ohne Datei-Bezug auch, wenn das Projekt passt.
    private fun scopeMatches(scope: PluginScope, declared: CommandContribution?, scene: CommandScene): Boolean {
        if (scene.extension in scope.extensions) return true
        if (declared?.requiresActiveFile == true) return false
        if (scene.projectRoot == null) return false
        return scope.projectMarkers.isEmpty() || scope.projectMarkers.any(scene.projectHas)
    }

    private fun hasBuild(scene: CommandScene): Boolean = ProjectMarkers.BUILD_FILES.any(scene.projectHas)

    /** Zuständigkeit je Plugin aus den aktiven Beiträgen. */
    fun scopes(c: ActiveContributions): Map<String, PluginScope> {
        val ext = HashMap<String, MutableSet<String>>()
        fun add(pluginId: String, values: Iterable<String>) {
            ext.getOrPut(pluginId) { HashSet() }.addAll(values.map { it.removePrefix(".").lowercase() })
        }
        c.grammars.forEach { add(it.pluginId, it.item.extensions) }
        c.treeSitterGrammars.forEach { add(it.pluginId, it.item.extensions) }
        c.formatters.forEach { add(it.pluginId, it.item.extensions) }
        val markers = HashMap<String, MutableSet<String>>()
        c.lspServers.forEach { markers.getOrPut(it.pluginId) { HashSet() }.addAll(it.item.rootMarkers) }
        return ext.mapValues { (id, e) ->
            PluginScope(id, e, markers[id].orEmpty() + e.flatMap { ProjectMarkers.forExtension(it) })
        }
    }
}

/** Dateien, an denen ein Projekt einer Sprache erkennbar ist. */
object ProjectMarkers {
    /** Build-Dateien, ohne die Build-/Ausführen-Befehle nichts tun. */
    val BUILD_FILES: List<String> = listOf(
        "build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "pom.xml", "pubspec.yaml",
        "Cargo.toml", "go.mod", "package.json", "CMakeLists.txt", "Makefile", "build.zig", "pyproject.toml",
        "composer.json",
    )

    private val GRADLE = setOf("build.gradle", "build.gradle.kts", "settings.gradle", "settings.gradle.kts", "pom.xml")
    private val NODE = setOf("package.json")
    private val BY_EXTENSION: Map<String, Set<String>> = buildMap {
        listOf("java", "kt", "kts", "groovy", "gradle", "aidl", "smali").forEach { put(it, GRADLE) }
        listOf("ts", "tsx", "js", "jsx", "mjs", "vue", "svelte", "astro").forEach { put(it, NODE) }
        put("dart", setOf("pubspec.yaml"))
        put("rs", setOf("Cargo.toml"))
        put("go", setOf("go.mod"))
        put("py", setOf("pyproject.toml", "setup.py", "requirements.txt"))
        put("php", setOf("composer.json"))
        put("zig", setOf("build.zig"))
        listOf("c", "cc", "cpp", "cxx", "h", "hpp").forEach { put(it, setOf("CMakeLists.txt", "Makefile")) }
    }

    /** Marker für Dateien mit Endung [extension]; leer = keine bekannten Marker. */
    fun forExtension(extension: String): Set<String> = BY_EXTENSION[extension].orEmpty()
}
