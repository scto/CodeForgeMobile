/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Plugin-API 6: Tree-sitter-Grammatiken aus Plugins (`contributes.treeSitterGrammars`). Ein Plugin bringt die native
 * Parser-Bibliothek je ABI (`libtree-sitter-<name>.so`, Symbol `tree_sitter_<name>`) und die Query-Dateien mit. Weil die
 * Bibliothek nativer Code im App-Prozess ist, braucht das Plugin die Berechtigung `native`; der Store nimmt keine `.so`
 * an, solche Plugins gibt es nur per Sideload. Vor dem Laden prüft der Editor die ABI-Version der Grammatik.
 */
package com.codeforge.core.domain.extension

/**
 * Tree-sitter-Grammatik für [languageId]. [name] ergibt das Einstiegssymbol `tree_sitter_<name>`; [libraries] ordnet
 * jeder ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) einen Pfad im Plugin zu. [highlights] ist Pflicht,
 * [blocks] (Codeblöcke/Faltung) und [locals] sind optional. [extensions] ohne Punkt; auch ganze Dateinamen.
 */
data class TreeSitterGrammarContribution(
    val languageId: String,
    val name: String,
    val extensions: List<String>,
    val libraries: Map<String, String>,
    val highlights: String,
    val blocks: String? = null,
    val locals: String? = null
)

/** Regeln der Tree-sitter-Beiträge. */
object TreeSitterRules {
    /** Erste API-Version mit Tree-sitter-Grammatiken. */
    const val MIN_API = 6

    /** Bekannte Android-ABIs. */
    val ABIS: Set<String> = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    /** Gültige Grammatik-Namen (Teil des C-Symbols). */
    val NAME: Regex = Regex("[a-z][a-z0-9_]{0,40}")

    /** ABI-Versionen von Grammatiken, die die Tree-sitter-Laufzeit des Editors (android-tree-sitter 4.3) lesen kann. */
    val LANGUAGE_VERSIONS: IntRange = 13..14

    /** Erste unterstützte ABI aus [supportedAbis] (Reihenfolge des Geräts), für die [grammar] eine Bibliothek hat. */
    fun libraryFor(grammar: TreeSitterGrammarContribution, supportedAbis: List<String>): String? =
        supportedAbis.firstNotNullOfOrNull { grammar.libraries[it] }
}

/** Plugin-Grammatik für [path] (Endung oder exakter Dateiname, case-insensitiv); die erste aktive passende gewinnt. */
fun ActiveContributions.treeSitterGrammarForPath(path: String): Resolved<TreeSitterGrammarContribution>? {
    val name = path.substringAfterLast('/').lowercase()
    val ext = name.substringAfterLast('.', "")
    return treeSitterGrammars.firstOrNull { g ->
        g.item.extensions.any { e -> e.lowercase().removePrefix(".").let { it == ext || it == name } }
    }
}

/** Zustand der nativen Bibliothek einer Plugin-Grammatik (Anzeige in den Suite-Einstellungen). */
sealed interface TreeSitterLibraryStatus {
    /** Geladen; [abi] des Geräts, [languageVersion] der Grammatik. */
    data class Loaded(val abi: String, val languageVersion: Int) : TreeSitterLibraryStatus
    /** Keine Bibliothek für die ABIs des Geräts ([deviceAbis]). */
    data class NoLibraryForAbi(val deviceAbis: List<String>) : TreeSitterLibraryStatus
    /** Datei fehlt im Plugin-Ordner. */
    data class FileMissing(val path: String) : TreeSitterLibraryStatus
    /** ABI-Version [languageVersion] wird von der Laufzeit nicht unterstützt. */
    data class UnsupportedVersion(val languageVersion: Int) : TreeSitterLibraryStatus
    /** Laden fehlgeschlagen ([message]). */
    data class Failed(val message: String) : TreeSitterLibraryStatus
}

/** Prüft die Bibliothek einer Plugin-Grammatik (lädt sie bei Bedarf); umgesetzt vom Editor. */
fun interface TreeSitterLibraryProbe {
    /** Zustand der Bibliothek von [grammar]. */
    fun probe(grammar: Resolved<TreeSitterGrammarContribution>): TreeSitterLibraryStatus
}
