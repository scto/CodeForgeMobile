// Modul: :core:domain
package com.codeforge.core.domain.model

/** Art einer Diff-Zeile. */
enum class DiffLineType { ADDED, REMOVED, CONTEXT, NO_NEWLINE }

/** Zeile eines Diffs mit Art, Text und alter/neuer Zeilennummer (jeweils `null`, wo nicht vorhanden). */
data class DiffLine(val type: DiffLineType, val text: String, val oldNumber: Int?, val newNumber: Int?)

/** Ein Hunk: Kopfzeile (`@@ … @@`) und seine Zeilen. */
data class DiffHunk(val header: String, val lines: List<DiffLine>)

/**
 * Diff einer Datei: alter/neuer Pfad, Hunks, ob die Datei binär ist, und der Git-Modus vorher/nachher
 * ([oldMode]/[newMode], z. B. `100644` → `100755`; `null`, wenn der Diff keinen Moduswechsel nennt).
 */
data class DiffFile(
    val oldPath: String,
    val newPath: String,
    val hunks: List<DiffHunk>,
    val isBinary: Boolean,
    val oldMode: String? = null,
    val newMode: String? = null,
) {
    /** `true`, wenn sich nur bzw. auch das Ausführrecht ändert (100644 ↔ 100755). */
    val modeChanged: Boolean get() = oldMode != null && newMode != null && oldMode != newMode

    /** `true`, wenn die Datei nach der Änderung ausführbar ist. */
    val becomesExecutable: Boolean get() = newMode == GIT_EXECUTABLE_MODE
    /** Anzuzeigender Pfad (bei gelöschten Dateien der alte). */
    val displayPath: String get() = if (newPath == "/dev/null") oldPath else newPath
    /** Anzahl hinzugefügter Zeilen. */
    val added: Int get() = hunks.sumOf { h -> h.lines.count { it.type == DiffLineType.ADDED } }
    /** Anzahl entfernter Zeilen. */
    val removed: Int get() = hunks.sumOf { h -> h.lines.count { it.type == DiffLineType.REMOVED } }
}

/** Git-Modus einer ausführbaren Datei. */
const val GIT_EXECUTABLE_MODE = "100755"

/** Parser für Unified-Diff-Text (`git diff`-Ausgabe). */
object UnifiedDiffParser {

    private val HUNK = Regex("""^@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@.*""")

    /**
     * Zerlegt einen unified Diff in Dateien, Hunks und Zeilen.
     *
     * @param diff Text des Diffs (`git diff`-Format).
     */
    fun parse(diff: String): List<DiffFile> {
        val files = ArrayList<DiffFile>()
        var oldPath = ""
        var newPath = ""
        var binary = false
        var oldMode: String? = null
        var newMode: String? = null
        var hunks = ArrayList<DiffHunk>()
        var header: String? = null
        var lines = ArrayList<DiffLine>()
        var oldNo = 0
        var newNo = 0
        var open = false

        fun closeHunk() { header?.let { hunks += DiffHunk(it, lines) }; header = null; lines = ArrayList() }
        fun closeFile() {
            closeHunk()
            if (open) files += DiffFile(oldPath, newPath, hunks, binary, oldMode, newMode)
            hunks = ArrayList(); binary = false; open = false; oldMode = null; newMode = null
        }

        for (raw in diff.split('\n')) {
            val line = raw.removeSuffix("\r")
            when {
                line.startsWith("diff --git ") -> {
                    closeFile()
                    open = true
                    val parts = line.removePrefix("diff --git ").split(" b/", limit = 2)
                    oldPath = parts[0].removePrefix("a/")
                    newPath = parts.getOrElse(1) { oldPath }
                }
                !open -> Unit
                header == null && line.startsWith("--- ") -> oldPath = line.removePrefix("--- ").removePrefix("a/")
                header == null && line.startsWith("+++ ") -> newPath = line.removePrefix("+++ ").removePrefix("b/")
                header == null && line.startsWith("Binary files ") -> binary = true
                header == null && line.startsWith("old mode ") -> oldMode = line.removePrefix("old mode ").trim()
                header == null && line.startsWith("new mode ") -> newMode = line.removePrefix("new mode ").trim()
                header == null && line.startsWith("new file mode ") -> newMode = line.removePrefix("new file mode ").trim()
                header == null && line.startsWith("deleted file mode ") -> oldMode = line.removePrefix("deleted file mode ").trim()
                HUNK.matches(line) -> {
                    closeHunk()
                    val m = HUNK.matchEntire(line)!!
                    oldNo = m.groupValues[1].toInt(); newNo = m.groupValues[2].toInt()
                    header = line
                }
                header != null -> when {
                    line.startsWith("+") -> lines += DiffLine(DiffLineType.ADDED, line.substring(1), null, newNo++)
                    line.startsWith("-") -> lines += DiffLine(DiffLineType.REMOVED, line.substring(1), oldNo++, null)
                    line.startsWith("\\") -> lines += DiffLine(DiffLineType.NO_NEWLINE, line.substring(1).trim(), null, null)
                    line.startsWith(" ") -> lines += DiffLine(DiffLineType.CONTEXT, line.substring(1), oldNo++, newNo++)
                    line.isEmpty() -> Unit // Leerzeile am Ende des Diffs
                }
            }
        }
        closeFile()
        return files
    }
}
