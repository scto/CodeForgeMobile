/**
 * Modul: :code-plugins:local-history
 *
 * Zeilen-Diff zweier Texte (LCS auf dem Mittelteil nach Abzug von gemeinsamem Anfang und Ende) und Darstellung als
 * Abschnitte mit Kontextzeilen. Große Mittelteile werden als „alles ersetzt“ gezeigt, damit der Speicher klein bleibt.
 */
package com.codeforge.plugin.localhistory

enum class DiffKind { SAME, ADDED, REMOVED, SKIPPED }

/** Eine Zeile des Diffs; [oldLine]/[newLine] 1-basiert oder 0, [text] bei SKIPPED: Anzahl ausgelassener Zeilen. */
data class DiffLine(val kind: DiffKind, val text: String, val oldLine: Int = 0, val newLine: Int = 0)

/** Ergebnis: Zeilen und Zähler. */
data class DiffResult(val lines: List<DiffLine>, val added: Int, val removed: Int) {
    val unchanged: Boolean get() = added == 0 && removed == 0
}

object LineDiff {
    private const val MAX_CELLS = 4_000_000L
    const val CONTEXT = 3

    /** Diff von [old] nach [new]; [context] Zeilen um Änderungen herum bleiben sichtbar, der Rest wird zusammengefasst. */
    fun diff(old: String, new: String, context: Int = CONTEXT): DiffResult {
        val a = split(old)
        val b = split(new)
        var start = 0
        while (start < a.size && start < b.size && a[start] == b[start]) start++
        var endA = a.size
        var endB = b.size
        while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) { endA--; endB-- }
        val raw = ArrayList<DiffLine>(a.size + b.size)
        for (i in 0 until start) raw += DiffLine(DiffKind.SAME, a[i], i + 1, i + 1)
        middle(a, b, start, endA, endB, raw)
        for (k in 0 until a.size - endA) raw += DiffLine(DiffKind.SAME, a[endA + k], endA + k + 1, endB + k + 1)
        return DiffResult(collapse(raw, context), raw.count { it.kind == DiffKind.ADDED }, raw.count { it.kind == DiffKind.REMOVED })
    }

    private fun middle(a: List<String>, b: List<String>, start: Int, endA: Int, endB: Int, out: MutableList<DiffLine>) {
        val n = endA - start
        val m = endB - start
        if (n.toLong() * m > MAX_CELLS) {
            for (i in start until endA) out += DiffLine(DiffKind.REMOVED, a[i], oldLine = i + 1)
            for (j in start until endB) out += DiffLine(DiffKind.ADDED, b[j], newLine = j + 1)
            return
        }
        // lcs[i][j] = Länge der LCS von a[start+i..] und b[start+j..]
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                lcs[i][j] = if (a[start + i] == b[start + j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
            }
        }
        var i = 0
        var j = 0
        while (i < n || j < m) {
            when {
                i < n && j < m && a[start + i] == b[start + j] -> {
                    out += DiffLine(DiffKind.SAME, a[start + i], start + i + 1, start + j + 1); i++; j++
                }
                j < m && (i == n || lcs[i][j + 1] >= lcs[i + 1][j]) -> {
                    out += DiffLine(DiffKind.ADDED, b[start + j], newLine = start + j + 1); j++
                }
                else -> { out += DiffLine(DiffKind.REMOVED, a[start + i], oldLine = start + i + 1); i++ }
            }
        }
    }

    // Lange Strecken unveränderter Zeilen auf [context] Zeilen um die Änderungen kürzen.
    private fun collapse(lines: List<DiffLine>, context: Int): List<DiffLine> {
        val keep = BooleanArray(lines.size)
        lines.forEachIndexed { i, l ->
            if (l.kind != DiffKind.SAME) for (k in maxOf(0, i - context)..minOf(lines.lastIndex, i + context)) keep[k] = true
        }
        val out = mutableListOf<DiffLine>()
        var skipped = 0
        lines.forEachIndexed { i, l ->
            if (keep[i]) {
                if (skipped > 0) out += DiffLine(DiffKind.SKIPPED, skipped.toString())
                skipped = 0
                out += l
            } else {
                skipped++
            }
        }
        if (skipped > 0 && out.isNotEmpty()) out += DiffLine(DiffKind.SKIPPED, skipped.toString())
        return out
    }

    private fun split(text: String): List<String> = if (text.isEmpty()) emptyList() else text.split("\r\n", "\n", "\r")
}
