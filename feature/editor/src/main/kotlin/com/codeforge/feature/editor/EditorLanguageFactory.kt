/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor

import android.content.Context
import com.codeforge.core.domain.extension.Resolved
import com.codeforge.core.domain.extension.TreeSitterGrammarContribution
import android.util.Log
import com.codeforge.feature.editor.lsp.LspAwareLanguage
import com.codeforge.feature.editor.lsp.LspCompletionProvider
import com.codeforge.feature.editor.lsp.WordListLanguage
import com.codeforge.feature.editor.textmate.BundledGrammars
import com.codeforge.feature.editor.treesitter.TreeSitterGrammar
import com.codeforge.feature.editor.treesitter.TreeSitterLanguageSupport
import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage

/** Art der Sprachunterstützung im Editor. */
enum class EditorLanguageType(val scopeName: String) {
    KOTLIN("source.kotlin"),
    JAVA("source.java"),
    XML("text.xml"),
    GRADLE_KTS("source.kotlin"),
    JSON("source.json"),
    PLAIN("text.plain");

    /**
     * `true`, wenn in `assets/textmate/languages.json` eine Grammatik für [scopeName] registriert ist.
     * [PLAIN] hat bewusst keine (kein TextMate-Scope „text.plain“): `TextMateLanguage.create` wirft dafür
     * eine [IllegalArgumentException] („Language … scope name not found“).
     */
    val hasGrammar: Boolean get() = this != PLAIN

    companion object {
        fun fromPath(path: String): EditorLanguageType = when (path.substringAfterLast('.', "")) {
            "kt" -> KOTLIN
            "kts" -> GRADLE_KTS
            "java" -> JAVA
            "xml" -> XML
            "json" -> JSON
            else -> PLAIN
        }
    }
}

/**
 * Entscheidet pro Datei, ob TreeSitter (präziser, benötigt native Libs — siehe
 * TREESITTER.md) oder TextMate (regelbasiert, immer verfügbar) als
 * [io.github.rosemoe.sora.lang.Language]-Backend verwendet wird, und verdrahtet in
 * jedem Fall den LSP-gestützten [LspCompletionProvider] für Auto-Completion-Snippets.
 */
object EditorLanguageFactory {


    /** Erzeugt die Sprache für den Pfad (TextMate, Tree-sitter oder LSP). */
    fun create(
        context: Context,
        path: String,
        languageType: EditorLanguageType,
        useTreeSitter: Boolean,
        completionProvider: LspCompletionProvider?,
        /** Scope einer Plugin-Grammatik; hat Vorrang vor der eingebauten Grammatik. */
        extensionScope: String? = null,
        /** API 6: Tree-sitter-Grammatik eines Plugins; hat Vorrang vor dem eingebauten Parser. */
        pluginTreeSitter: Resolved<TreeSitterGrammarContribution>? = null,
        /** Semantic Tokens des Sprachservers über der Färbung (`null` = keine). */
        semanticTokens: com.codeforge.feature.editor.semantic.SoraSemanticTokens? = null,
    ): Language = TabPolicyLanguage(
        createInner(context, path, languageType, useTreeSitter, completionProvider, extensionScope, pluginTreeSitter),
        semantic = semanticTokens,
    )

    private fun createInner(
        context: Context,
        path: String,
        languageType: EditorLanguageType,
        useTreeSitter: Boolean,
        completionProvider: LspCompletionProvider?,
        extensionScope: String?,
        pluginTreeSitter: Resolved<TreeSitterGrammarContribution>?
    ): Language {
        // TextMateLanguage.create(scope, autoCompleteSymbols) — zweiter Parameter aktiviert
        // sora-editors eingebaute Symbol-Vervollständigung (Klammern/Bezeichner aus dem
        // aktuellen Dokument). Die LSP-gestützte Vervollständigung (Snippets, Member-Access)
        // wird zusätzlich darüber gelegt, siehe [LspAwareLanguage] / [SoraCodeEditor].
        // Dateien ohne Grammatik (PLAIN: .md, .txt, .toml, .yml, .sh, .gradle …) oder ein nicht
        // registrierter Scope dürfen den Editor nie zum Absturz bringen: Rückfall auf EmptyLanguage
        // (kein Highlighting, Text bleibt bearbeitbar).
        val bundledScope = if (languageType == EditorLanguageType.PLAIN && extensionScope == null) {
            BundledGrammars.scopeForPath(path)
        } else {
            null
        }
        val scopeOverride = extensionScope ?: bundledScope
        // Tree-sitter (Einstellung „Tree-sitter verwenden“) für Sprachen mit eingebautem Parser (Kotlin, Java, JSON, XML,
        // C, C++) ersetzt nur die Basissprache; Wortliste und LSP liegen wie bei TextMate darüber. Farben überträgt
        // TreeSitterColors aus dem aktiven TextMate-Theme. Fehlt der Parser oder scheitert das Laden, gilt TextMate.
        // Plugin-Grammatiken (API 6) gelten zuerst und unabhängig von der Einstellung: das installierte Plugin ist die
        // Zustimmung. Scheitern sie, folgt der eingebaute Parser (mit Einstellung) bzw. TextMate.
        val treeSitter = pluginTreeSitter?.let { TreeSitterLanguageSupport.createPluginLanguage(it) }
            ?: if (useTreeSitter) TreeSitterGrammar.fromPath(path)?.let { TreeSitterLanguageSupport.createLanguage(context, it) } else null
        val base = treeSitter ?: baseLanguage(languageType, scopeOverride)
        val languageId = when (languageType) {
            EditorLanguageType.KOTLIN, EditorLanguageType.GRADLE_KTS -> "kotlin"
            EditorLanguageType.JAVA -> "java"
            EditorLanguageType.XML -> "xml"
            EditorLanguageType.JSON -> "json"
            EditorLanguageType.PLAIN -> "plaintext"
        }
        val wordScope = if (languageType == EditorLanguageType.PLAIN) scopeOverride else languageType.scopeName
        val withWords: Language =
            if (wordScope != null && base !is EmptyLanguage) WordListLanguage(base, context, wordScope) else base
        return if (completionProvider != null) LspAwareLanguage(withWords, completionProvider, languageId) else withWords
    }
}

private const val LANGUAGE_TAG = "EditorLanguageFactory"

// TextMate-Sprache: zuerst [scopeOverride] (Plugin- oder gebündelte Grammatik), dann die eingebaute Grammatik der
// Sprache; ohne passende Grammatik Klartext (EmptyLanguage).
private fun baseLanguage(languageType: EditorLanguageType, scopeOverride: String?): Language {
    val builtin = languageType.scopeName.takeIf { languageType.hasGrammar }
    return listOfNotNull(scopeOverride, builtin).distinct().firstNotNullOfOrNull { scope ->
        runCatching { TextMateLanguage.create(scope, true) }
            .onFailure { Log.w(LANGUAGE_TAG, "Grammatik '$scope' nicht nutzbar – Rückfall", it) }
            .getOrNull()
    } ?: EmptyLanguage()
}
