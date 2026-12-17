package com.codeforge.plugin.partialdiff

/** Eine Zeile des Vergleichs: gleich, nur links (entfernt) oder nur rechts (hinzugefügt), mit Zeilennummern ab 1. */
data class DiffRow(val kind: Kind, val text: String, val left: Int?, val right: Int?) {
    /** Art der Zeile. */
    enum class Kind { SAME, REMOVED, ADDED }
}

/** Zeilenweiser Vergleich über die längste gemeinsame Teilfolge (LCS). */
object LineDiff {
    /** Größtes Produkt der Zeilenzahlen, bis zu dem exakt verglichen wird; darüber Zeile-für-Zeile. */
    const val MAX_CELLS = 4_000_000

    /** Vergleicht [a] und [b]; mit [ignoreWhitespace] zählen Leerzeichen-Unterschiede nicht. */
    fun diff(a: String, b: String, ignoreWhitespace: Boolean = false): List<DiffRow> {
        val left = lines(a)
        val right = lines(b)
        val key: (String) -> String = if (ignoreWhitespace) { s -> s.filterNot(Char::isWhitespace) } else { s -> s }
        val l = left.map(key)
        val r = right.map(key)
        if (left.size.toLong() * right.size > MAX_CELLS) return naive(left, right, l, r)
        val n = l.size
        val m = r.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                lcs[i][j] = if (l[i] == r[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
            }
        }
        val out = ArrayList<DiffRow>(n + m)
        var i = 0
        var j = 0
        while (i < n || j < m) {
            when {
                i < n && j < m && l[i] == r[j] -> out += DiffRow(DiffRow.Kind.SAME, right[j], ++i, ++j)
                j < m && (i == n || lcs[i][j + 1] >= lcs[i + 1][j]) -> out += DiffRow(DiffRow.Kind.ADDED, right[j], null, ++j)
                else -> out += DiffRow(DiffRow.Kind.REMOVED, left[i], ++i, null)
            }
        }
        return out
    }

    /** Anzahl hinzugefügter und entfernter Zeilen. */
    fun stats(rows: List<DiffRow>): Pair<Int, Int> =
        rows.count { it.kind == DiffRow.Kind.ADDED } to rows.count { it.kind == DiffRow.Kind.REMOVED }

    /** Text in Zeilen; ein abschließender Zeilenumbruch ergibt keine leere Zusatzzeile. */
    fun lines(text: String): List<String> =
        if (text.isEmpty()) emptyList() else text.replace("\r\n", "\n").removeSuffix("\n").split('\n')

    private fun naive(left: List<String>, right: List<String>, l: List<String>, r: List<String>): List<DiffRow> {
        val out = ArrayList<DiffRow>()
        for (k in 0 until maxOf(l.size, r.size)) {
            val a = l.getOrNull(k)
            val b = r.getOrNull(k)
            if (a != null && a == b) {
                out += DiffRow(DiffRow.Kind.SAME, right[k], k + 1, k + 1)
            } else {
                if (a != null) out += DiffRow(DiffRow.Kind.REMOVED, left[k], k + 1, null)
                if (b != null) out += DiffRow(DiffRow.Kind.ADDED, right[k], null, k + 1)
            }
        }
        return out
    }
}
