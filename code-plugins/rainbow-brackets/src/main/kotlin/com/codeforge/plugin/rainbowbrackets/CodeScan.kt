package com.codeforge.plugin.rainbowbrackets

/**
 * Kleiner, fehlertoleranter Scanner für Kommentare und Zeichenketten (kein Parser): reicht, um Klammern in Code von
 * Klammern in Text zu trennen und Kommentare zu finden. Sprachfamilie über die Sprach-ID bzw. Dateiendung.
 */
internal object CodeScan {
    /** Kommentar- und Zeichenketten-Syntax einer Sprachfamilie. */
    data class Syntax(
        val line: List<String>,
        val blocks: List<Pair<String, String>>,
        val singleQuoteStrings: Boolean,
        val backtickStrings: Boolean,
    )

    enum class Kind { COMMENT, STRING }

    /** Bereich [start] bis [end] (exklusiv) eines Kommentars oder einer Zeichenkette. */
    data class Span(val start: Int, val end: Int, val kind: Kind)

    private val C_BLOCK = listOf("/*" to "*/")
    private val XML_BLOCK = listOf("<!--" to "-->")
    private val HASH = setOf(
        "python", "shellscript", "sh", "bash", "ruby", "yaml", "toml", "r", "perl", "makefile", "dockerfile",
        "elixir", "nix", "julia", "properties", "ini", "cmake", "gitignore", "powershell", "graphql", "terraform", "hcl",
    )
    private val DASH = setOf("sql", "lua", "haskell", "elm", "ada")
    private val XML = setOf("xml", "html", "markdown", "vue", "svelte", "astro", "svg")
    private val SINGLE_QUOTE = setOf(
        "python", "javascript", "typescript", "javascriptreact", "typescriptreact", "shellscript", "sh", "bash",
        "ruby", "php", "sql", "lua", "yaml", "toml", "dart", "perl", "r", "groovy", "gradle", "powershell", "elixir",
        "css", "scss", "less", "vue", "svelte", "astro", "julia",
    )
    private val BACKTICK = setOf("javascript", "typescript", "javascriptreact", "typescriptreact", "go", "vue", "svelte", "astro")
    private val EXT = mapOf(
        "kt" to "kotlin", "kts" to "kotlin", "java" to "java", "py" to "python", "sh" to "sh", "rb" to "ruby",
        "yml" to "yaml", "yaml" to "yaml", "toml" to "toml", "js" to "javascript", "ts" to "typescript",
        "jsx" to "javascriptreact", "tsx" to "typescriptreact", "lua" to "lua", "sql" to "sql", "hs" to "haskell",
        "xml" to "xml", "html" to "html", "md" to "markdown", "dart" to "dart", "go" to "go", "rs" to "rust",
        "ex" to "elixir", "exs" to "elixir", "nix" to "nix", "jl" to "julia", "tf" to "terraform", "ml" to "ocaml",
        "properties" to "properties", "gradle" to "gradle", "php" to "php", "css" to "css", "scss" to "scss",
    )

    /** Sprach-ID aus [languageId] oder, falls leer/plaintext, aus der Endung von [path]. */
    fun language(languageId: String, path: String): String =
        languageId.takeUnless { it.isBlank() || it == "plaintext" } ?: EXT[path.substringAfterLast('.', "").lowercase()].orEmpty()

    fun syntax(language: String): Syntax = when {
        language in HASH -> Syntax(listOf("#"), if (language == "julia") listOf("#=" to "=#") else emptyList(), language in SINGLE_QUOTE, false)
        language in DASH -> Syntax(listOf("--"), if (language == "haskell" || language == "elm") listOf("{-" to "-}") else emptyList(), language in SINGLE_QUOTE, false)
        language in XML -> Syntax(emptyList(), XML_BLOCK, true, language in BACKTICK)
        language == "ocaml" -> Syntax(emptyList(), listOf("(*" to "*)"), false, false)
        language in setOf("css", "scss", "less") -> Syntax(if (language == "css") emptyList() else listOf("//"), C_BLOCK, true, false)
        language in setOf("clojure", "lisp", "scheme") -> Syntax(listOf(";"), emptyList(), false, false)
        language == "php" -> Syntax(listOf("//", "#"), C_BLOCK, true, false)
        else -> Syntax(listOf("//"), C_BLOCK, language in SINGLE_QUOTE, language in BACKTICK)
    }

    /** Kommentare und Zeichenketten in [text], aufsteigend; offene Bereiche enden am Textende bzw. Zeilenende. */
    @Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "LoopWithTooManyJumpStatements")
    fun spans(text: String, syntax: Syntax): List<Span> {
        val out = ArrayList<Span>()
        var i = 0
        val n = text.length
        while (i < n) {
            val block = syntax.blocks.firstOrNull { text.startsWith(it.first, i) }
            if (block != null) {
                val close = text.indexOf(block.second, i + block.first.length)
                val end = if (close < 0) n else close + block.second.length
                out += Span(i, end, Kind.COMMENT)
                i = end
                continue
            }
            if (syntax.line.any { text.startsWith(it, i) }) {
                val end = text.indexOf('\n', i).let { if (it < 0) n else it }
                out += Span(i, end, Kind.COMMENT)
                i = end
                continue
            }
            val c = text[i]
            val isQuote = c == '"' || (c == '`' && syntax.backtickStrings) || (c == '\'' && syntax.singleQuoteStrings)
            if (isQuote) {
                val triple = c != '`' && text.startsWith("$c$c$c", i)
                val end = if (triple) {
                    text.indexOf("$c$c$c", i + 3).let { if (it < 0) n else it + 3 }
                } else {
                    stringEnd(text, i, c)
                }
                out += Span(i, end, Kind.STRING)
                i = end
                continue
            }
            if (c == '\'') {
                // Zeichenliteral ('a', '\n') – sonst Lebensdauer/Apostroph, kein String.
                val close = text.indexOf('\'', i + 1)
                if (close in (i + 2)..(i + 7) && text.substring(i + 1, close).none { it == '\n' }) {
                    out += Span(i, close + 1, Kind.STRING)
                    i = close + 1
                    continue
                }
            }
            i++
        }
        return out
    }

    private fun stringEnd(text: String, start: Int, quote: Char): Int {
        var j = start + 1
        while (j < text.length) {
            val ch = text[j]
            when {
                ch == '\\' -> j++
                ch == quote -> return j + 1
                ch == '\n' && quote != '`' -> return j
            }
            j++
        }
        return text.length
    }

    /** Offsets in [text], die in keinem Span liegen, als Prädikat (für Klammerzählung). */
    fun codeMask(text: String, spans: List<Span>): BooleanArray {
        val mask = BooleanArray(text.length) { true }
        spans.forEach { s -> for (k in s.start until s.end.coerceAtMost(text.length)) mask[k] = false }
        return mask
    }
}
