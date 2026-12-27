package com.codeforge.plugin.regextester

/** Zielsprachen für den erzeugten Code. */
enum class Lang(val label: String) { KOTLIN("Kotlin"), JAVA("Java"), DART("Dart"), JS("JavaScript") }

/** Fertiger Code für einen Ausdruck mit Optionen. */
object CodeSnippets {
    /** Code in [lang]. */
    fun code(pattern: String, flags: Set<Flag>, lang: Lang): String = when (lang) {
        Lang.KOTLIN -> kotlin(pattern, flags)
        Lang.JAVA -> java(pattern, flags)
        Lang.DART -> dart(pattern, flags)
        Lang.JS -> js(pattern, flags)
    }

    private fun kotlin(p: String, flags: Set<Flag>): String {
        val literal = if ("\"\"\"" in p || p.endsWith("\"")) quoted(p) else "\"\"\"$p\"\"\""
        val opts = flags.map {
            when (it) {
                Flag.IGNORE_CASE -> "RegexOption.IGNORE_CASE"
                Flag.MULTILINE -> "RegexOption.MULTILINE"
                Flag.DOT_ALL -> "RegexOption.DOT_MATCHES_ALL"
                Flag.COMMENTS -> "RegexOption.COMMENTS"
            }
        }
        return when (opts.size) {
            0 -> "val regex = Regex($literal)"
            1 -> "val regex = Regex($literal, ${opts.single()})"
            else -> "val regex = Regex($literal, setOf(${opts.joinToString()}))"
        }
    }

    private fun java(p: String, flags: Set<Flag>): String {
        val opts = flags.map {
            when (it) {
                Flag.IGNORE_CASE -> "Pattern.CASE_INSENSITIVE"
                Flag.MULTILINE -> "Pattern.MULTILINE"
                Flag.DOT_ALL -> "Pattern.DOTALL"
                Flag.COMMENTS -> "Pattern.COMMENTS"
            }
        }
        val args = if (opts.isEmpty()) quoted(p) else "${quoted(p)}, ${opts.joinToString(" | ")}"
        return "Pattern pattern = Pattern.compile($args);"
    }

    private fun dart(p: String, flags: Set<Flag>): String {
        val literal = if ('\'' in p) quoted(p).replace("$", "\\$") else "r'$p'"
        val opts = buildList {
            if (Flag.IGNORE_CASE in flags) add("caseSensitive: false")
            if (Flag.MULTILINE in flags) add("multiLine: true")
            if (Flag.DOT_ALL in flags) add("dotAll: true")
        }
        return "final regex = RegExp(${(listOf(literal) + opts).joinToString()});"
    }

    private fun js(p: String, flags: Set<Flag>): String {
        val f = "g" + (if (Flag.IGNORE_CASE in flags) "i" else "") + (if (Flag.MULTILINE in flags) "m" else "") +
            (if (Flag.DOT_ALL in flags) "s" else "")
        return "const regex = /${p.replace("/", "\\/")}/$f;"
    }

    /** Als normaler String in Anführungszeichen mit maskierten Backslashes und Anführungszeichen. */
    fun quoted(p: String): String = "\"" + p.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}
