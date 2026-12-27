/**
 * Modul: :feature:editor
 *
 * Semantic Tokens des Sprachservers als Zeilen-Index, der Bearbeitungen bis zur nächsten Antwort des Servers mitgeht,
 * und das Überlagern der Farbbereiche einer Zeile. Unabhängig vom Editor-Widget (Sora und xedit nutzen es).
 */
package com.codeforge.feature.editor.semantic

import com.codeforge.core.domain.model.LspSemanticToken
import com.codeforge.feature.editor.treesitter.TsColorGroup

/**
 * Tokens je Zeile, nach Spalte sortiert. Einfügen und Löschen verschieben die Tokens wie der Text (Zeilen darunter
 * rücken nach, Tokens hinter der Stelle wandern mit); ein Token, in das hineingeschrieben wird, entfällt bis zur
 * nächsten Antwort. So färbt eine veraltete Antwort nie falsche Zeichen.
 */
class SemanticTokenLines(tokens: List<LspSemanticToken> = emptyList()) {
    private var byLine: Map<Int, List<LspSemanticToken>> = index(tokens)

    /** `true`, wenn keine Tokens vorliegen. */
    val isEmpty: Boolean @Synchronized get() = byLine.isEmpty()

    /** Tokens der Zeile [line] (sortiert, ohne Überlappung). */
    @Synchronized
    fun line(line: Int): List<LspSemanticToken> = byLine[line].orEmpty()

    /** Text von ([startLine], [startCol]) bis ([endLine], [endCol]) eingefügt. */
    @Synchronized
    fun adjustInsert(startLine: Int, startCol: Int, endLine: Int, endCol: Int) {
        val lines = endLine - startLine
        val out = HashMap<Int, List<LspSemanticToken>>(byLine.size)
        for ((line, list) in byLine) {
            when {
                line < startLine -> out[line] = list
                line > startLine -> out[line + lines] = list.map { it.copy(line = line + lines) }
                else -> splitInsertLine(list, startCol, endLine, endCol, out)
            }
        }
        byLine = out
    }

    /** Text von ([startLine], [startCol]) bis ([endLine], [endCol]) gelöscht. */
    @Synchronized
    fun adjustDelete(startLine: Int, startCol: Int, endLine: Int, endCol: Int) {
        val lines = endLine - startLine
        val out = HashMap<Int, MutableList<LspSemanticToken>>(byLine.size)
        for ((line, list) in byLine) {
            if (line < startLine) out.getOrPut(line) { mutableListOf() } += list
            if (line > endLine) out.getOrPut(line - lines) { mutableListOf() } += list.map { it.copy(line = line - lines) }
            if (line == startLine) out.getOrPut(line) { mutableListOf() } += list.filter { it.start + it.length <= startCol }
            if (line == endLine) {
                out.getOrPut(startLine) { mutableListOf() } += list.filter { it.start >= endCol }
                    .map { it.copy(line = startLine, start = it.start - endCol + startCol) }
            }
        }
        byLine = out.filterValues { it.isNotEmpty() }.mapValues { (_, v) -> v.sortedBy { it.start } }
    }

    private fun splitInsertLine(
        list: List<LspSemanticToken>,
        col: Int,
        endLine: Int,
        endCol: Int,
        out: HashMap<Int, List<LspSemanticToken>>,
    ) {
        val before = list.filter { it.start + it.length <= col }
        val after = list.filter { it.start >= col }.map { it.copy(line = endLine, start = it.start - col + endCol) }
        if (endLine == list.first().line) {
            out[endLine] = before + after
        } else {
            if (before.isNotEmpty()) out[list.first().line] = before
            if (after.isNotEmpty()) out[endLine] = after
        }
    }

    private fun index(tokens: List<LspSemanticToken>): Map<Int, List<LspSemanticToken>> =
        tokens.groupBy { it.line }.mapValues { (_, v) -> v.sortedBy { it.start } }
}

/** Zuordnung LSP-Token-Art → Farbgruppe (dieselben Farben wie Tree-sitter, aus dem aktiven Theme). */
internal object SemanticTokenColors {
    private val TYPES: Map<String, TsColorGroup> = mapOf(
        "namespace" to TsColorGroup.NAMESPACE,
        "type" to TsColorGroup.TYPE,
        "class" to TsColorGroup.TYPE,
        "enum" to TsColorGroup.TYPE,
        "interface" to TsColorGroup.TYPE,
        "struct" to TsColorGroup.TYPE,
        "typeParameter" to TsColorGroup.TYPE,
        "parameter" to TsColorGroup.PARAMETER,
        "variable" to TsColorGroup.VARIABLE,
        "property" to TsColorGroup.PROPERTY,
        "event" to TsColorGroup.PROPERTY,
        "enumMember" to TsColorGroup.CONSTANT,
        "function" to TsColorGroup.FUNCTION,
        "method" to TsColorGroup.FUNCTION,
        "macro" to TsColorGroup.FUNCTION,
        "keyword" to TsColorGroup.KEYWORD,
        "modifier" to TsColorGroup.KEYWORD,
        "comment" to TsColorGroup.COMMENT,
        "string" to TsColorGroup.STRING,
        "number" to TsColorGroup.NUMBER,
        "regexp" to TsColorGroup.ESCAPE,
        "operator" to TsColorGroup.OPERATOR,
        "decorator" to TsColorGroup.ATTRIBUTE,
        "label" to TsColorGroup.LABEL,
    )

    /** Farbgruppe eines Tokens; `null` für unbekannte Arten (dann bleibt die Grundfärbung). */
    fun groupFor(token: LspSemanticToken): TsColorGroup? {
        val readonlyStatic = "readonly" in token.modifiers && "static" in token.modifiers
        if (token.type == "variable" && readonlyStatic) return TsColorGroup.CONSTANT
        return TYPES[token.type]
    }
}

/** Ein Farbbereich einer Zeile ab Spalte [column] mit dem Stil [style] (bis zum nächsten Bereich). */
data class StyleRun(val column: Int, val style: Long)

/** Legt Tokens über die Farbbereiche einer Zeile. */
object SemanticOverlay {
    /**
     * Neue Bereiche: an jeder Token-Grenze beginnt ein Bereich; innerhalb eines Tokens gilt [merge] aus Grundstil und
     * Token ([merge] liefert `null` = Grundstil behalten). Gleiche Nachbarn werden zusammengefasst.
     */
    fun apply(
        runs: List<StyleRun>,
        tokens: List<LspSemanticToken>,
        merge: (base: Long, token: LspSemanticToken) -> Long?,
    ): List<StyleRun> {
        if (tokens.isEmpty()) return runs
        val cuts = sortedSetOf<Int>()
        runs.forEach { cuts += it.column }
        tokens.forEach { cuts += it.start; cuts += it.start + it.length }
        val out = ArrayList<StyleRun>(cuts.size)
        var tokenIndex = 0
        for (col in cuts) {
            while (tokenIndex < tokens.size && tokens[tokenIndex].start + tokens[tokenIndex].length <= col) tokenIndex++
            val base = baseAt(runs, col)
            val token = tokens.getOrNull(tokenIndex)?.takeIf { it.start <= col }
            val style = token?.let { merge(base, it) } ?: base
            if (out.lastOrNull()?.style != style) out += StyleRun(col, style)
        }
        return out
    }

    private fun baseAt(runs: List<StyleRun>, col: Int): Long {
        var style = runs.firstOrNull()?.style ?: 0L
        for (run in runs) {
            if (run.column > col) break
            style = run.style
        }
        return style
    }
}
