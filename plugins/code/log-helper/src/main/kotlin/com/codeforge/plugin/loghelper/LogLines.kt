package com.codeforge.plugin.loghelper

/** Einfügung an [offset]. */
data class Insert(val offset: Int, val text: String)

/** Erzeugt und findet Log-Zeilen (Kennung [marker] in jeder Zeile, damit sie sich wieder entfernen lassen). */
object LogLines {
    /** Log-Stil für Kotlin/Java. */
    enum class AndroidStyle { PRINTLN, LOG, TIMBER }

    private val IDENT = Regex("""[A-Za-z_][A-Za-z0-9_]*(\.[A-Za-z_][A-Za-z0-9_]*)*""")

    fun language(languageId: String, path: String): String? {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when {
            languageId == "kotlin" || ext == "kt" || ext == "kts" -> "kotlin"
            languageId == "java" || ext == "java" -> "java"
            languageId == "dart" || ext == "dart" -> "dart"
            languageId in setOf("javascript", "typescript", "javascriptreact", "typescriptreact") ||
                ext in setOf("js", "ts", "jsx", "tsx", "mjs", "cjs", "vue", "svelte") -> "js"
            languageId == "python" || ext == "py" -> "python"
            languageId == "rust" || ext == "rs" -> "rust"
            languageId == "go" || ext == "go" -> "go"
            languageId == "swift" || ext == "swift" -> "swift"
            else -> null
        }
    }

    /** Ausdruck am Cursor: Auswahl oder Bezeichner (mit Punkt-Kette) um [offset]. */
    fun expressionAt(text: String, offset: Int, selStart: Int, selEnd: Int): String? {
        if (selStart != selEnd) return text.substring(minOf(selStart, selEnd), maxOf(selStart, selEnd)).trim().takeIf { it.isNotEmpty() && '\n' !in it }
        val lineStart = text.lastIndexOf('\n', (offset - 1).coerceAtLeast(0)).let { if (offset == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val col = offset - lineStart
        return IDENT.findAll(line).firstOrNull { col in it.range.first..(it.range.last + 1) }?.value
    }

    /** Zeile, die [expr] ausgibt, für [lang]; `null` bei unbekannter Sprache. */
    fun statement(lang: String, expr: String, location: String, marker: String, style: AndroidStyle): String? {
        val label = "$marker $location $expr"
        val simple = IDENT.matches(expr) && '.' !in expr
        val kt = if (simple) "\$$expr" else "\${$expr}"
        return when (lang) {
            "kotlin" -> when (style) {
                AndroidStyle.PRINTLN -> "println(\"$label = $kt\")"
                AndroidStyle.LOG -> "Log.d(\"$marker\", \"$location $expr = $kt\")"
                AndroidStyle.TIMBER -> "Timber.d(\"$label = %s\", $expr)"
            }
            "java" -> when (style) {
                AndroidStyle.PRINTLN -> "System.out.println(\"$label = \" + $expr);"
                AndroidStyle.LOG -> "Log.d(\"$marker\", \"$location $expr = \" + $expr);"
                AndroidStyle.TIMBER -> "Timber.d(\"$label = %s\", $expr);"
            }
            "dart" -> "debugPrint('$label = ${if (simple) "\$$expr" else "\${$expr}"}');"
            "js" -> "console.log(\"$label =\", $expr);"
            "python" -> "print(f\"$label = {$expr!r}\")"
            "rust" -> "println!(\"$label = {:?}\", $expr);"
            "go" -> "fmt.Println(\"$label =\", $expr)"
            "swift" -> "print(\"$label = \\($expr)\")"
            else -> null
        }
    }

    /** Einfügungen für eine Log-Zeile hinter der Zeile von [offset] (samt Import, falls nötig). */
    fun insertion(text: String, offset: Int, statement: String, lang: String, style: AndroidStyle): List<Insert> {
        val lineStart = text.lastIndexOf('\n', (offset - 1).coerceAtLeast(0)).let { if (offset == 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val opens = line.trimEnd().let { it.endsWith("{") || (lang == "python" && it.endsWith(":")) }
        val unit = if (indent.contains('\t')) "\t" else "    "
        val out = mutableListOf(Insert(lineEnd, "\n" + indent + (if (opens) unit else "") + statement))
        importFor(lang, style)?.let { imp -> addImport(text, imp, lang)?.let { out.add(0, it) } }
        return out
    }

    private fun importFor(lang: String, style: AndroidStyle): String? = when {
        lang !in setOf("kotlin", "java") -> null
        style == AndroidStyle.LOG -> "android.util.Log"
        style == AndroidStyle.TIMBER -> "timber.log.Timber"
        else -> null
    }

    private fun addImport(text: String, fqcn: String, lang: String): Insert? {
        if (Regex("""^\s*import\s+${Regex.escape(fqcn)}\s*;?\s*$""", RegexOption.MULTILINE).containsMatchIn(text)) return null
        val semi = if (lang == "java") ";" else ""
        val lastImport = Regex("""^\s*import\s+[^\n]+$""", RegexOption.MULTILINE).findAll(text).lastOrNull()
        val pkg = Regex("""^\s*package\s+[^\n]+$""", RegexOption.MULTILINE).find(text)
        return when {
            lastImport != null -> Insert(lastImport.range.last + 1, "\nimport $fqcn$semi")
            pkg != null -> Insert(pkg.range.last + 1, "\n\nimport $fqcn$semi")
            else -> Insert(0, "import $fqcn$semi\n\n")
        }
    }

    /** Bereiche (start, end) aller Zeilen mit [marker] samt Zeilenumbruch. */
    fun markedLines(text: String, marker: String): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var start = 0
        while (start < text.length) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            if (text.substring(start, end).contains("\"$marker") || text.substring(start, end).contains("'$marker")) {
                // Zeile samt vorangehendem Umbruch entfernen (keine Leerzeile zurücklassen)
                out += (if (start > 0) start - 1 else start) to (if (start == 0 && end < text.length) end + 1 else end)
            }
            start = end + 1
        }
        return out
    }

    /** Kommentar-Präfix für [lang]. */
    fun commentPrefix(lang: String?): String = if (lang == "python") "# " else "// "
}
