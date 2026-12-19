package com.codeforge.core.domain.git

/**
 * Textlogik für den Eintrag `safe.directory` in der `~/.gitconfig`.
 *
 * Git verweigert Repositories, deren Besitzer nicht der laufende Benutzer ist ("dubious ownership").
 * Dieses Objekt führt keine Dateizugriffe aus: es liest die Einträge, entscheidet, was zu korrigieren
 * ist, und erzeugt den neuen Konfigurationstext. Der Schreibzugriff liegt beim Aufrufer.
 */
object SafeDirectory {

    private const val WILDCARD = "*"
    private const val SAFE_SECTION = "safe"
    private val sectionHeader = Regex("""^\s*\[\s*([A-Za-z0-9.\-]+)""")
    private val directoryKey = Regex("""^\s*directory\s*=\s*(.*)$""", RegexOption.IGNORE_CASE)

    /** Ergebnis einer Prüfung: Zeilen-Werte, die entfernt werden, und ob ein korrekter Eintrag ergänzt werden muss. */
    data class Plan(val remove: List<String>, val add: Boolean) {
        val changed: Boolean get() = remove.isNotEmpty() || add
    }

    private class SafeScan(val lines: MutableList<String>) {
        var hasSafe = false
        var safeEnd = -1
    }

    /** Alle Werte von `directory` im Abschnitt `[safe]` in Dateireihenfolge. */
    fun entries(text: String): List<String> {
        val values = mutableListOf<String>()
        var inSafe = false
        for (line in text.lines()) {
            val section = sectionName(line)
            if (section != null) {
                inSafe = section.equals(SAFE_SECTION, ignoreCase = true)
            } else if (inSafe) {
                directoryValue(line)?.let(values::add)
            }
        }
        return values
    }

    /** Kanonische Form eines Pfads: Leerraum und abschließende `/` entfernt, Wurzel bleibt `/`. */
    fun normalize(path: String): String {
        val trimmed = path.trim().trimEnd('/')
        return if (trimmed.isEmpty() && path.trim().startsWith('/')) "/" else trimmed
    }

    /**
     * Plant die Korrektur für [projectDir].
     *
     * - Ein Platzhalter `*` lässt die Konfiguration unangetastet.
     * - Korrekt ist genau ein Eintrag, der exakt dem kanonischen Pfad entspricht.
     * - Sonst werden alle Einträge mit gleichem Pfad entfernt und der korrekte Eintrag neu gesetzt.
     * - Veraltete Einträge mit gleichem Projektnamen, deren Ziel nicht mehr existiert, werden entfernt.
     */
    fun plan(entries: List<String>, projectDir: String, exists: (String) -> Boolean): Plan {
        if (WILDCARD in entries) return Plan(remove = emptyList(), add = false)
        val canonical = normalize(projectDir)
        val samePath = entries.filter { normalize(it) == canonical }
        val correct = samePath.size == 1 && samePath.single() == canonical
        val stale = entries.filter { isStaleSibling(it, canonical, exists) }
        val remove = (if (correct) emptyList() else samePath) + stale
        return Plan(remove = remove, add = !correct)
    }

    /** Wendet [plan] auf den Konfigurationstext an; ohne Änderung kommt [text] unverändert zurück. */
    fun rewrite(text: String, plan: Plan, projectDir: String): String {
        if (!plan.changed) return text
        val scan = removeEntries(text, plan.remove.toSet())
        if (plan.add) insertEntry(scan, entryLine(normalize(projectDir)))
        return scan.lines.joinToString("\n").let { if (it.endsWith("\n")) it else "$it\n" }
    }

    private fun removeEntries(text: String, removed: Set<String>): SafeScan {
        val scan = SafeScan(mutableListOf())
        var inSafe = false
        for (line in if (text.isEmpty()) emptyList() else text.lines()) {
            val section = sectionName(line)
            if (section != null) {
                inSafe = section.equals(SAFE_SECTION, ignoreCase = true)
                scan.hasSafe = scan.hasSafe || inSafe
            } else if (inSafe && isRemoved(line, removed)) {
                continue
            }
            scan.lines += line
            if (inSafe && line.isNotBlank()) scan.safeEnd = scan.lines.size
        }
        return scan
    }

    private fun isRemoved(line: String, removed: Set<String>): Boolean = directoryValue(line)?.let { it in removed } ?: false

    private fun isStaleSibling(entry: String, canonical: String, exists: (String) -> Boolean): Boolean {
        val normalized = normalize(entry)
        return normalized != canonical &&
            normalized.substringAfterLast('/') == canonical.substringAfterLast('/') &&
            !exists(normalized)
    }

    private fun insertEntry(scan: SafeScan, entry: String) {
        if (scan.hasSafe) {
            scan.lines.add(scan.safeEnd, entry)
        } else {
            scan.lines += "[$SAFE_SECTION]"
            scan.lines += entry
        }
    }

    private fun entryLine(path: String): String = "${'\t'}directory = ${'"'}${escape(path)}${'"'}"

    private fun sectionName(line: String): String? = sectionHeader.find(line)?.groupValues?.get(1)

    private fun directoryValue(line: String): String? {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("#") || trimmed.startsWith(";")) return null
        return directoryKey.find(line)?.groupValues?.get(1)?.trim()?.let(::unquote)
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            if (ch == '\\' || ch == '"') append('\\')
            append(ch)
        }
    }

    private fun unquote(raw: String): String {
        if (raw.length < 2 || !raw.startsWith('"') || !raw.endsWith('"')) return raw
        val out = StringBuilder()
        var escaped = false
        for (ch in raw.substring(1, raw.length - 1)) {
            if (escaped) {
                out.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }
}
