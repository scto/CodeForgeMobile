/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * TreeSitter-Sprachunterstützung für sora-editor (language-treesitter). Im Unterschied zu
 * TextMate (regelbasiert, rein JSON) benötigt TreeSitter pro Sprache eine kompilierte native
 * Parser-Bibliothek (libtree-sitter-kotlin.so etc.) — siehe TREESITTER.md, analog zur
 * proot/libtalloc-Problematik in :libs:terminal-engine.
 *
 * Die Core-Laufzeit (`libandroid-tree-sitter.so`) und die Parser für Kotlin, Java, JSON, XML, C, C++ kommen als AARs
 * aus `com.itsaky.androidide.treesitter`, Bash/CMake/TOML/YAML aus `src/main/jniLibs` (siehe TREESITTER.md). Farben:
 * [TsCaptureMapping] + [TreeSitterColors]; zusätzliche Prädikate: [ExtraPredicate].
 *
 * Diese Klasse kapselt den Verfügbarkeits-Check und liefert `null`, wenn die native
 * Parser-Bibliothek für eine Sprache nicht gebunden ist, sodass [EditorLanguageFactory]
 * transparent auf TextMate zurückfallen kann.
 */
package com.codeforge.feature.editor.treesitter

import android.content.Context
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.domain.extension.Resolved
import com.codeforge.core.domain.extension.TreeSitterGrammarContribution
import com.codeforge.core.domain.extension.TreeSitterLibraryStatus
import com.codeforge.core.domain.extension.TreeSitterRules
import com.itsaky.androidide.treesitter.TSLanguage
import java.io.File
import io.github.rosemoe.sora.editor.ts.TsLanguage
import io.github.rosemoe.sora.editor.ts.TsLanguageSpec
import io.github.rosemoe.sora.editor.ts.predicate.builtin.MatchPredicate
import io.github.rosemoe.sora.editor.ts.predicate.builtin.SetCapturePredicate
import io.github.rosemoe.sora.lang.Language

/** Unterstützte Tree-sitter-Grammatiken. */
enum class TreeSitterGrammar(
    val langName: String,
    val queryAssetDir: String,
    val libraryName: String = "tree-sitter-$langName"
) {
    KOTLIN("kotlin", "treesitter/kotlin"),
    JAVA("java", "treesitter/java"),
    JSON("json", "treesitter/json"),
    XML("xml", "treesitter/xml"),
    CPP("cpp", "treesitter/cpp"),
    C("c", "treesitter/c"),
    BASH("bash", "treesitter/bash"),
    CMAKE("cmake", "treesitter/cmake"),
    TOML("toml", "treesitter/toml"),
    YAML("yaml", "treesitter/yaml");

    companion object {
        fun fromPath(path: String): TreeSitterGrammar? {
            val fileName = path.substringAfterLast('/').substringAfterLast('\\')
            if (fileName.equals("CMakeLists.txt", ignoreCase = true)) {
                return CMAKE
            }
            return when (path.substringAfterLast('.', "")) {
                "kt", "kts" -> KOTLIN
                "java" -> JAVA
                "json" -> JSON
                "xml" -> XML
                "cpp", "cc", "cxx", "hpp", "hh", "hxx" -> CPP
                "c", "h" -> C
                "sh", "bash" -> BASH
                // ✅ gelöst: "CMakeLists.txt" wird oben direkt anhand des Dateinamens erkannt,
                // ".cmake"-Dateien (z. B. Helper-Module) über die Dateiendung.
                "cmake" -> CMAKE
                "toml" -> TOML
                "yml", "yaml" -> YAML
                else -> null
            }
        }
    }
}

/** Tree-sitter-Unterstützung für den Editor. */
object TreeSitterLanguageSupport {

    private val availability = mutableMapOf<TreeSitterGrammar, Boolean>()

    /**
     * Name der gemeinsamen Core-/Runtime-Bibliothek (JNI-Bridge), die vor jeder
     * Pro-Sprache-Bibliothek geladen werden muss. Siehe Klassen-Kommentar oben sowie
     * TREESITTER.md. Je nach tatsächlich verwendeter `android-tree-sitter`-Version kann der
     * Name abweichen (ältere Versionen: `android-tree-sitter`, neuere: schlicht
     * `tree-sitter`) — PRÜFEN, welcher Name zur tatsächlich eingebundenen .aar-Version passt
     * (z. B. per `unzip -l` auf die aufgelöste .aar im Gradle-Cache), sobald die Dependency
     * aus TREESITTER.md ergänzt ist, und hier ggf. korrigieren.
     */
    private const val CORE_LIBRARY_NAME = "android-tree-sitter"

    private var coreLibraryLoaded: Boolean? = null

    // Geladene Plugin-Grammatiken je Bibliothek (dlopen nur einmal je Prozess; misslungene merken wir als leer).
    private val pluginLanguages = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<TSLanguage>>()

    private const val TAG = "TreeSitterLanguageSupport"

    private fun ensureCoreLibraryLoaded(): Boolean = coreLibraryLoaded ?: run {
        val loaded = runCatching { System.loadLibrary(CORE_LIBRARY_NAME) }.isSuccess
        if (!loaded) {
            runCatching {
                android.util.Log.w(
                    TAG,
                    Res.string(R.string.editor_core_bibliothek_nicht_gefunden_treesit, CORE_LIBRARY_NAME)
                )
            }
        }
        coreLibraryLoaded = loaded
        loaded
    }

    /**
     * Prüft per `System.loadLibrary` (abgefangen), ob die native Parser-Bibliothek für
     * [grammar] in dieser Build-Variante gebunden ist — erst nachdem die Core-Bibliothek
     * erfolgreich geladen wurde (s. o.). Ergebnis wird pro Prozesslaufzeit zwischengespeichert,
     * da `loadLibrary` nach dem ersten (fehlgeschlagenen) Versuch wiederholbar, aber unnötig
     * teuer ist.
     */
    fun isAvailable(grammar: TreeSitterGrammar): Boolean = availability.getOrPut(grammar) {
        if (!ensureCoreLibraryLoaded()) return@getOrPut false
        runCatching { System.loadLibrary(grammar.libraryName) }.isSuccess
    }

    private fun loadTsLanguage(context: Context, grammar: TreeSitterGrammar): TSLanguage {
        val precompiled = runCatching {
            val className = when (grammar) {
                TreeSitterGrammar.KOTLIN -> "com.itsaky.androidide.treesitter.kotlin.TSLanguageKotlin"
                TreeSitterGrammar.JAVA -> "com.itsaky.androidide.treesitter.java.TSLanguageJava"
                TreeSitterGrammar.JSON -> "com.itsaky.androidide.treesitter.json.TSLanguageJson"
                TreeSitterGrammar.XML -> "com.itsaky.androidide.treesitter.xml.TSLanguageXml"
                TreeSitterGrammar.CPP -> "com.itsaky.androidide.treesitter.cpp.TSLanguageCpp"
                TreeSitterGrammar.C -> "com.itsaky.androidide.treesitter.c.TSLanguageC"
                else -> null
            }
            className?.let { name ->
                val clazz = Class.forName(name)
                val method = clazz.getMethod("getInstance")
                method.invoke(null) as? TSLanguage
            }
        }.getOrNull()

        if (precompiled != null) {
            return precompiled
        }

        return TSLanguage.loadLanguage(context, grammar.langName)
            ?: throw IllegalStateException("TSLanguage für ${grammar.langName} konnte nicht geladen werden")
    }

    /**
     * Sprache aus einer Plugin-Grammatik (API 6): passende Bibliothek für die ABI des Geräts, Query-Dateien aus dem
     * Plugin-Ordner. `null` (Rückfall auf TextMate), wenn Bibliothek oder `highlights` fehlen, das Laden scheitert oder
     * die ABI-Version der Grammatik nicht zur Laufzeit passt ([TreeSitterRules.LANGUAGE_VERSIONS]).
     */
    fun createPluginLanguage(grammar: Resolved<TreeSitterGrammarContribution>): Language? {
        val item = grammar.item
        val dir = File(grammar.pluginDir)
        val lib = TreeSitterRules.libraryFor(item, android.os.Build.SUPPORTED_ABIS.toList())?.let { File(dir, it) }
        val highlights = readQuery(dir, item.highlights)
        val usable = lib?.takeIf { it.isFile && highlights.isNotEmpty() && ensureCoreLibraryLoaded() }
        val tsLang = usable?.let { file ->
            pluginLanguages.computeIfAbsent(file.absolutePath) {
                java.util.Optional.ofNullable(loadCheckedPluginLanguage(file, item.name))
            }.orElse(null)
        }
        return tsLang?.let { lang ->
            runCatching {
                val spec = TsLanguageSpec(
                    language = lang,
                    highlightScmSource = highlights,
                    codeBlocksScmSource = queryOrEmpty(readQuery(dir, item.blocks)),
                    bracketsScmSource = EMPTY_QUERY,
                    localsScmSource = queryOrEmpty(readQuery(dir, item.locals)),
                    predicates = listOf(MatchPredicate, SetCapturePredicate, ExtraPredicate),
                )
                TsLanguage(spec) {
                    for ((capture, group) in TsCaptureMapping.rules) {
                        group.style applyTo capture
                    }
                }
            }.onFailure {
                android.util.Log.w(TAG, "Plugin-Grammatik ${item.name} (${grammar.pluginId}) nicht nutzbar", it)
            }.getOrNull()
        }
    }

    /**
     * Zustand der Bibliothek einer Plugin-Grammatik für die Suite-Einstellungen. Lädt sie dafür wie
     * [createPluginLanguage] (einmal je Prozess, Ergebnis im selben Cache).
     */
    fun probePluginLibrary(grammar: Resolved<TreeSitterGrammarContribution>): TreeSitterLibraryStatus {
        val abis = android.os.Build.SUPPORTED_ABIS.toList()
        val abi = abis.firstOrNull { grammar.item.libraries.containsKey(it) }
        val rel = abi?.let { grammar.item.libraries[it] }
        val lib = rel?.let { File(grammar.pluginDir, it) }
        return when {
            abi == null || rel == null || lib == null -> TreeSitterLibraryStatus.NoLibraryForAbi(abis)
            !lib.isFile -> TreeSitterLibraryStatus.FileMissing(rel)
            !ensureCoreLibraryLoaded() -> TreeSitterLibraryStatus.Failed("Tree-sitter-Laufzeit nicht geladen")
            else -> probeFile(lib, abi, grammar.item.name)
        }
    }

    // Lädt [lib] (oder nimmt sie aus dem Cache) und liefert ABI-Version bzw. Fehler.
    private fun probeFile(lib: File, abi: String, name: String): TreeSitterLibraryStatus {
        val cached = pluginLanguages[lib.absolutePath]?.orElse(null)
        val loaded = cached?.let { Result.success(it) }
            ?: runCatching { TSLanguage.loadLanguage(lib.absolutePath, name) ?: error("Symbol tree_sitter_$name fehlt") }
        val lang = loaded.getOrNull()
        val version = lang?.let { runCatching { it.languageVersion }.getOrDefault(-1) } ?: -1
        val supported = version in TreeSitterRules.LANGUAGE_VERSIONS
        if (lang != null && cached == null) {
            if (supported) pluginLanguages[lib.absolutePath] = java.util.Optional.of(lang) else runCatching { lang.close() }
        }
        return when {
            lang == null -> TreeSitterLibraryStatus.Failed(loaded.exceptionOrNull()?.message ?: "unbekannter Fehler")
            supported -> TreeSitterLibraryStatus.Loaded(abi, version)
            else -> TreeSitterLibraryStatus.UnsupportedVersion(version)
        }
    }

    private fun readQuery(dir: File, rel: String?): String =
        rel?.let { File(dir, it) }?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }.orEmpty()
            .let(TreeSitterQueryText::asciiComments)

    // Lädt `tree_sitter_<name>` aus [lib] und verwirft Grammatiken mit unpassender ABI-Version.
    private fun loadCheckedPluginLanguage(lib: File, name: String): TSLanguage? {
        val lang = runCatching { TSLanguage.loadLanguage(lib.absolutePath, name) }.getOrNull()
        val version = lang?.let { runCatching { it.languageVersion }.getOrDefault(-1) }
        if (lang != null && version !in TreeSitterRules.LANGUAGE_VERSIONS) {
            android.util.Log.w(TAG, "Grammatik $name hat ABI-Version $version, unterstützt: ${TreeSitterRules.LANGUAGE_VERSIONS}")
            runCatching { lang.close() }
        }
        return lang?.takeIf { version in TreeSitterRules.LANGUAGE_VERSIONS }
    }

    /**
     * Erzeugt eine TreeSitter-[Language]-Instanz für [grammar], oder `null` falls die
     * native Bibliothek fehlt bzw. die Query-Dateien (highlights.scm etc.) unter
     * `assets/[TreeSitterGrammar.queryAssetDir]` nicht vorhanden sind (siehe TREESITTER.md).
     */
    fun createLanguage(context: Context, grammar: TreeSitterGrammar): Language? {
        if (!isAvailable(grammar)) return null
        return runCatching {
            val highlightScm = context.assets.open("${grammar.queryAssetDir}/highlights.scm")
                .bufferedReader()
                .use { TreeSitterQueryText.asciiComments(it.readText()) }
            val blocksScm = runCatching {
                context.assets.open("${grammar.queryAssetDir}/blocks.scm").bufferedReader().use { TreeSitterQueryText.asciiComments(it.readText()) }
            }.getOrDefault("")
            val localsScm = runCatching {
                context.assets.open("${grammar.queryAssetDir}/locals.scm").bufferedReader().use { TreeSitterQueryText.asciiComments(it.readText()) }
            }.getOrDefault("")
            val tsLang = loadTsLanguage(context, grammar)
            val spec = TsLanguageSpec(
                language = tsLang,
                highlightScmSource = highlightScm,
                codeBlocksScmSource = queryOrEmpty(blocksScm),
                bracketsScmSource = EMPTY_QUERY,
                localsScmSource = queryOrEmpty(localsScm),
                predicates = listOf(MatchPredicate, SetCapturePredicate, ExtraPredicate),
            )
            // Jede Capture-Gruppe bekommt ihre Farbkennung; die Farben setzt TreeSitterColors.apply je Theme.
            TsLanguage(spec) {
                for ((capture, group) in TsCaptureMapping.rules) {
                    group.style applyTo capture
                }
            }
        }.onFailure {
            android.util.Log.w(
                TAG,
                Res.string(R.string.editor_treesitter_query_assets_fuer_fehlen, grammar),
                it
            )
        }.getOrNull()
    }
}

// android-tree-sitter lehnt leere Queries ab („Query cannot be null or blank“); ein reiner Kommentar ist eine gültige
// Query ohne Muster. Fehlende blocks/brackets/locals einer Grammatik dürfen die Färbung nicht verhindern.
private const val EMPTY_QUERY = "; (keine Muster)"

private fun queryOrEmpty(source: String): String = source.ifBlank { EMPTY_QUERY }
