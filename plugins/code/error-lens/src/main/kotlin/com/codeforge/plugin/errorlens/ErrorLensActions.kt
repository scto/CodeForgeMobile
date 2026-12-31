// Plugin: Error Lens – Problem-Navigation, Statusleiste und Ignorier-Kommentare (reine Logik)
package com.codeforge.plugin.errorlens

import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.PluginDiagnostic

/** Hilfen hinter den Befehlen von Error Lens (wie errorLens.* in VS Code). */
object ErrorLensActions {

    /** Nächstes Problem nach [cursor] (am Ende wieder von vorn); `null` = keine Probleme. */
    fun next(diagnostics: List<PluginDiagnostic>, cursor: Int): PluginDiagnostic? {
        val sorted = diagnostics.sortedBy { it.startOffset }
        return sorted.firstOrNull { it.startOffset > cursor } ?: sorted.firstOrNull()
    }

    /** Vorheriges Problem vor [cursor] (am Anfang wieder vom Ende). */
    fun previous(diagnostics: List<PluginDiagnostic>, cursor: Int): PluginDiagnostic? {
        val sorted = diagnostics.sortedBy { it.startOffset }
        return sorted.lastOrNull { it.startOffset < cursor } ?: sorted.lastOrNull()
    }

    /** Problem unter oder am nächsten zum Cursor. */
    fun closest(diagnostics: List<PluginDiagnostic>, cursor: Int): PluginDiagnostic? = diagnostics.minWithOrNull(
        compareBy<PluginDiagnostic> {
            when {
                cursor < it.startOffset -> it.startOffset - cursor
                cursor > it.endOffset -> cursor - it.endOffset
                else -> 0
            }
        }.thenBy { it.severity },
    )

    /**
     * Text für die Statusleiste: Zähler je Schweregrad und je nach [mode] die Meldung des nächsten Problems
     * (`closestProblem`) bzw. der Cursorzeile (`activeLine`); `counts` nur Zähler. `null` = nichts anzeigen.
     */
    fun statusText(text: String, diagnostics: List<PluginDiagnostic>, cursor: Int, mode: String, maxLength: Int): String? {
        if (mode == STATUS_OFF || diagnostics.isEmpty()) return null
        val errors = diagnostics.count { it.severity == ErrorLensSettings.ERROR }
        val warnings = diagnostics.count { it.severity == ErrorLensSettings.WARNING }
        val counts = buildString {
            if (errors > 0) append("⛔ ").append(errors)
            if (warnings > 0) append(if (isEmpty()) "" else " ").append("⚠ ").append(warnings)
            if (isEmpty()) append("ℹ ").append(diagnostics.size)
        }
        val pick = when (mode) {
            STATUS_ACTIVE_LINE -> {
                val starts = ErrorLens.lineStarts(text)
                val line = ErrorLens.lineOf(starts, cursor)
                diagnostics.filter { ErrorLens.lineOf(starts, it.startOffset) == line }.minByOrNull { it.severity }
            }
            STATUS_CLOSEST -> closest(diagnostics, cursor)
            else -> null
        } ?: return counts
        val message = pick.message.lineSequence().first().trim()
        val short = if (message.length > maxLength) message.take(maxLength - 1) + "…" else message
        return "$counts · $short"
    }

    /** Zeile (0-basiert) eines Problems. */
    fun lineOf(text: String, d: PluginDiagnostic): Int = ErrorLens.lineOf(ErrorLens.lineStarts(text), d.startOffset)

    /**
     * Ignorier-Kommentar für [d] (wie errorLens.disableLine): Vorlage je Quelle, z. B. ESLint
     * `// eslint-disable-next-line rule`, Ruff/Flake8 `# noqa: E501`, Detekt/Kotlin `@Suppress("Code")`,
     * ShellCheck, Pylint, TypeScript, Dart, Clippy. `null` = keine Vorlage für diese Quelle oder kein Code.
     */
    fun ignoreEdit(text: String, d: PluginDiagnostic): IdeTextEdit? {
        val source = d.source?.lowercase().orEmpty()
        val code = d.code?.trim().orEmpty()
        val rule = RULES.firstOrNull { r -> r.sources.any { source.contains(it) } } ?: return null
        if (rule.needsCode && code.isEmpty()) return null
        val starts = ErrorLens.lineStarts(text)
        val line = ErrorLens.lineOf(starts, d.startOffset)
        val lineStart = starts[line]
        val lineEnd = if (line + 1 < starts.size) starts[line + 1] - 1 else text.length
        val comment = rule.template.replace("\$code", code)
        return if (rule.sameLine) {
            IdeTextEdit(lineEnd, lineEnd, "  $comment")
        } else {
            val indent = text.substring(lineStart, lineEnd).takeWhile { it == ' ' || it == '\t' }
            IdeTextEdit(lineStart, lineStart, "$indent$comment\n")
        }
    }

    private data class Rule(val sources: List<String>, val template: String, val sameLine: Boolean = false, val needsCode: Boolean = true)

    private val RULES = listOf(
        Rule(listOf("eslint"), "// eslint-disable-next-line \$code"),
        Rule(listOf("ruff", "flake8", "pycodestyle", "pyflakes"), "# noqa: \$code", sameLine = true),
        Rule(listOf("pylint"), "# pylint: disable=\$code", sameLine = true),
        Rule(listOf("mypy"), "# type: ignore[\$code]", sameLine = true),
        Rule(listOf("shellcheck"), "# shellcheck disable=\$code"),
        Rule(listOf("typescript", "ts"), "// @ts-expect-error", needsCode = false),
        Rule(listOf("dart"), "// ignore: \$code"),
        Rule(listOf("clippy"), "#[allow(\$code)]"),
        Rule(listOf("ktlint"), "@Suppress(\"ktlint:\$code\")"),
        Rule(listOf("detekt", "kotlin"), "@Suppress(\"\$code\")"),
        Rule(listOf("stylelint"), "/* stylelint-disable-next-line \$code */"),
        Rule(listOf("markdownlint"), "<!-- markdownlint-disable-next-line \$code -->"),
    )

    const val STATUS_OFF = "off"
    const val STATUS_CLOSEST = "closestProblem"
    const val STATUS_ACTIVE_LINE = "activeLine"
    const val STATUS_COUNTS = "counts"
}
