// Plugin: GitLens – reine Logik (Git-Befehle bauen, Ausgaben lesen, Texte und Farben)
package com.codeforge.plugin.gitlens

import com.codeforge.libs.plugin_api.TextDecoration

/** Herkunft einer Zeile aus `git blame --porcelain`. [uncommitted] = noch nicht committet. */
data class LineBlame(
    val hash: String,
    val author: String,
    val authorMail: String,
    val time: Long,
    val summary: String,
    val previous: String? = null,
) {
    /** Noch nicht committete Zeile (Hash aus Nullen). */
    val uncommitted: Boolean get() = hash.all { it == '0' }

    /** Kurzform des Hashes. */
    val short: String get() = hash.take(SHORT)

    private companion object {
        const val SHORT = 7
    }
}

/** Commit in Zeilen- oder Dateiverlauf; [path] = Pfad im Commit (relativ zur Repository-Wurzel). */
data class Commit(val hash: String, val short: String, val author: String, val time: Long, val subject: String, val path: String = "")

/** Geänderter Bereich gegenüber HEAD (Zeilen 0-basiert, [count] Zeilen; bei [Kind.DELETED] die Zeile nach der Lücke). */
data class Change(val line: Int, val count: Int, val kind: Kind) {
    /** Art der Änderung. */
    enum class Kind { ADDED, MODIFIED, DELETED }
}

/** Zeile eines Diffs für die Seitenleiste. */
data class DiffLine(val text: String, val kind: Kind) {
    /** Art der Diff-Zeile. */
    enum class Kind { ADDED, REMOVED, HUNK, META, CONTEXT }
}

/**
 * Einstellungen (Namen angelehnt an gitlens.currentLine.* und gitlens.changes.*).
 *
 * @property format `$author`, `$date`, `$summary`, `$sha` – Vorlage des Zeilenhinweises
 * @property relativeDate „vor 3 Tagen“ statt Datum
 * @property showUncommitted Hinweis auch für noch nicht committete Zeilen
 * @property changes geänderte Zeilen gegenüber HEAD hinterlegen
 */
data class GitLensSettings(
    val format: String = DEFAULT_FORMAT,
    val relativeDate: Boolean = true,
    val showUncommitted: Boolean = true,
    val changes: Boolean = true,
) {
    companion object {
        const val DEFAULT_FORMAT = "\$author, \$date • \$summary"
    }
}

/** Git-Aufrufe und Auswertung für GitLens. */
object GitLens {
    private const val US = '\u001F'
    private const val RS = '\u001E'
    private const val ADDED_BG = 0x2E43A047
    private const val MODIFIED_BG = 0x2E1E88E5
    private const val DELETED_BG = 0x24E53935
    private const val DELETED_BORDER = 0x99E53935.toInt()
    private val HUNK = Regex("""^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@""")
    private const val LOG_FORMAT = "'%x1e%H%x1f%h%x1f%an%x1f%at%x1f%s'"

    /** Blame einer Zeile (1-basiert [line]); der Editor-Inhalt kommt über stdin. */
    fun blameCommand(file: String, line: Int): String =
        "git blame --porcelain --contents - -L $line,$line -- ${quote(file)} 2>/dev/null"

    /** Liest die erste Zeile aus `git blame --porcelain`. */
    fun parseBlame(out: String): LineBlame? {
        val lines = out.lines()
        val hash = lines.firstOrNull()?.substringBefore(' ')?.takeIf { it.length >= HASH_MIN } ?: return null
        fun field(name: String) = lines.firstOrNull { it.startsWith("$name ") }?.substring(name.length + 1)
        return LineBlame(
            hash = hash,
            author = field("author").orEmpty(),
            authorMail = field("author-mail").orEmpty().trim('<', '>'),
            time = field("author-time")?.toLongOrNull() ?: 0L,
            summary = field("summary").orEmpty(),
            previous = field("previous")?.substringBefore(' '),
        )
    }

    /** Text des Zeilenhinweises oder `null` (z. B. nicht committet und ausgeblendet). */
    fun format(blame: LineBlame, settings: GitLensSettings, nowSeconds: Long, me: String = ""): String? {
        if (blame.uncommitted) return if (settings.showUncommitted) "Du • Noch nicht committet" else null
        val author = if (me.isNotEmpty() && (blame.author == me || blame.authorMail == me)) "Du" else blame.author
        val date = if (settings.relativeDate) relative(blame.time, nowSeconds) else isoDate(blame.time)
        return settings.format.ifBlank { GitLensSettings.DEFAULT_FORMAT }
            .replace("\$author", author)
            .replace("\$date", date)
            .replace("\$summary", blame.summary)
            .replace("\$sha", blame.short)
            .trim()
    }

    /**
     * Unterschied der Datei zu HEAD für den Editor-Inhalt aus stdin (auch ungespeichert); nicht versionierte Dateien
     * liefern nichts (Exit-Code 3).
     */
    fun changesCommand(file: String): String {
        val q = quote(file)
        return "git ls-files --error-unmatch -- $q >/dev/null 2>&1 || exit 3; " +
            "t=\$(mktemp -d) || exit 4; git show HEAD:./$q > \"\$t/a\" 2>/dev/null || : > \"\$t/a\"; cat > \"\$t/b\"; " +
            "git diff --no-index --no-color -U0 \"\$t/a\" \"\$t/b\"; rm -rf \"\$t\"; exit 0"
    }

    /** Geänderte Bereiche aus einem `-U0`-Diff. */
    fun parseChanges(diff: String): List<Change> = diff.lineSequence().mapNotNull { HUNK.find(it) }.map { m ->
        val oldCount = m.groupValues[2].ifEmpty { "1" }.toInt()
        val newStart = m.groupValues[3].toInt()
        val newCount = m.groupValues[4].ifEmpty { "1" }.toInt()
        when {
            newCount == 0 -> Change(newStart, 0, Change.Kind.DELETED)
            oldCount == 0 -> Change(newStart - 1, newCount, Change.Kind.ADDED)
            else -> Change(newStart - 1, newCount, Change.Kind.MODIFIED)
        }
    }.toList()

    /** Hinterlegungen für [changes] in [text]: hinzugefügt grün, geändert blau, gelöscht rote Linie. */
    fun decorations(text: String, changes: List<Change>): List<TextDecoration> {
        if (text.isEmpty()) return emptyList()
        val starts = lineStarts(text)
        return changes.mapNotNull { c ->
            val first = c.line.coerceIn(0, starts.size - 1)
            val start = starts[first]
            when (c.kind) {
                Change.Kind.DELETED -> TextDecoration(start, lineEnd(text, starts, first).coerceAtLeast(start), DELETED_BG, DELETED_BORDER)
                else -> {
                    val last = (c.line + c.count - 1).coerceIn(first, starts.size - 1)
                    val end = lineEnd(text, starts, last)
                    if (end <= start) null else TextDecoration(start, end, if (c.kind == Change.Kind.ADDED) ADDED_BG else MODIFIED_BG)
                }
            }
        }
    }

    /** Verlauf einer Zeile (1-basiert) über `git log -L`. */
    fun lineHistoryCommand(file: String, line: Int, max: Int): String =
        "git log -n $max -s --format=$LOG_FORMAT -L $line,$line:${quote(file)}"

    /** Verlauf der Datei, auch über Umbenennungen. */
    fun fileHistoryCommand(file: String, max: Int): String =
        "git log --follow -n $max --name-only --format=$LOG_FORMAT -- ${quote(file)}"

    /** Commits aus [lineHistoryCommand]/[fileHistoryCommand]. */
    fun parseLog(out: String): List<Commit> = out.split(RS).mapNotNull { block ->
        val lines = block.trim('\n').lines()
        val head = lines.firstOrNull()?.split(US)?.takeIf { it.size >= LOG_FIELDS } ?: return@mapNotNull null
        val path = lines.drop(1).firstOrNull { it.isNotBlank() && !it.startsWith("diff ") }.orEmpty()
        Commit(head[0], head[1], head[2], head[3].toLongOrNull() ?: 0L, head[4], path)
    }

    /** Volle Nachricht und Kopfdaten eines Commits. */
    fun detailsCommand(hash: String): String = "git show -s --no-color --format='%H%n%an <%ae>%n%at%n%B' $hash"

    /** Änderungen des Commits an der Datei (über die Repository-Wurzel). */
    fun showCommand(hash: String, path: String): String =
        "git show --no-color --format= $hash -- ${quote(path.ifEmpty { "." })}"

    /** Unterschied des Commits zum Arbeitsstand der Datei. */
    fun compareWorkingCommand(hash: String, file: String): String = "git diff --no-color $hash -- ${quote(file)}"

    /** Text für den Hover: Autor, Datum, Hash und Nachricht. */
    fun hoverText(blame: LineBlame, message: String, nowSeconds: Long): String = buildString {
        if (blame.uncommitted) {
            append("**Noch nicht committet**\n\nDiese Zeile wurde seit dem letzten Commit geändert.")
            return@buildString
        }
        append("**").append(blame.author).append("**, ").append(relative(blame.time, nowSeconds))
        append(" (").append(isoDate(blame.time)).append(")\n\n")
        append(message.trim().ifEmpty { blame.summary })
        append("\n\n`").append(blame.short).append('`')
        blame.previous?.let { append(" · vorher `").append(it.take(SHORT_HASH)).append('`') }
    }

    /** Diff-Zeilen für die Seitenleiste. */
    fun parseDiff(out: String): List<DiffLine> = out.lines().dropLastWhile { it.isEmpty() }.map { l ->
        DiffLine(
            l,
            when {
                l.startsWith("+++") || l.startsWith("---") || l.startsWith("diff ") || l.startsWith("index ") -> DiffLine.Kind.META
                l.startsWith("@@") -> DiffLine.Kind.HUNK
                l.startsWith("+") -> DiffLine.Kind.ADDED
                l.startsWith("-") -> DiffLine.Kind.REMOVED
                else -> DiffLine.Kind.CONTEXT
            },
        )
    }

    /** Relative Zeitangabe für [epochSeconds] gegenüber [nowSeconds]. */
    fun relative(epochSeconds: Long, nowSeconds: Long): String {
        val d = (nowSeconds - epochSeconds).coerceAtLeast(0)
        return when {
            d < MINUTE -> "gerade eben"
            d < HOUR -> "vor ${d / MINUTE} Min."
            d < DAY -> "vor ${d / HOUR} Std."
            d < MONTH -> "vor ${d / DAY} Tagen"
            d < YEAR -> "vor ${d / MONTH} Monaten"
            else -> "vor ${d / YEAR} Jahren"
        }
    }

    /** Text für die Shell in einfachen Anführungszeichen. */
    fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    private fun isoDate(epochSeconds: Long): String =
        java.time.Instant.ofEpochSecond(epochSeconds).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()

    // Offsets der Zeilenanfänge.
    private fun lineStarts(text: String): IntArray {
        val starts = ArrayList<Int>()
        starts += 0
        text.forEachIndexed { i, c -> if (c == '\n') starts += i + 1 }
        return starts.toIntArray()
    }

    private fun lineEnd(text: String, starts: IntArray, line: Int): Int =
        if (line + 1 < starts.size) starts[line + 1] - 1 else text.length

    private const val HASH_MIN = 7
    private const val SHORT_HASH = 7
    private const val LOG_FIELDS = 5
    private const val MINUTE = 60L
    private const val HOUR = 3_600L
    private const val DAY = 86_400L
    private const val MONTH = 30 * DAY
    private const val YEAR = 365 * DAY
}
