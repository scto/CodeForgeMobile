package com.codeforge.plugin.gitfilehistory

/** Commit im Verlauf einer Datei; [path] ist der Dateiname in diesem Commit (bei Umbenennungen anders). */
data class Commit(val hash: String, val short: String, val author: String, val time: Long, val subject: String, val path: String)

/** Zeile eines Diffs. */
data class DiffLine(val text: String, val kind: Kind) {
    enum class Kind { ADDED, REMOVED, HUNK, META, CONTEXT }
}

/** Git-Aufrufe und Auswertung für den Dateiverlauf. */
object History {
    private const val US = '\u001F'
    private const val RS = '\u001E'

    /** `git log` mit Umbenennungen; Ausgabe mit [parseLog] lesen. */
    fun logCommand(file: String, max: Int): String =
        "git log --follow -n $max --name-only --format='%x1e%H%x1f%h%x1f%an%x1f%at%x1f%s' -- ${quote(file)}"

    fun parseLog(out: String): List<Commit> = out.split(RS).mapNotNull { block ->
        val lines = block.trim('\n').lines()
        val head = lines.firstOrNull()?.split(US) ?: return@mapNotNull null
        if (head.size < 5) return@mapNotNull null
        val path = lines.drop(1).firstOrNull { it.isNotBlank() }.orEmpty()
        Commit(head[0], head[1], head[2], head[3].toLongOrNull() ?: 0L, head[4], path)
    }

    /** Änderungen des Commits an der Datei. */
    fun showCommand(commit: Commit): String = "git show --no-color --format= ${commit.hash} -- ${quote(commit.path)}"

    /** Unterschied zwischen dem Commit und dem Arbeitsstand. */
    fun diffWorkingCommand(commit: Commit, file: String): String =
        "git diff --no-color ${commit.hash} -- ${quote(file)}"

    /** Datei auf den Stand des Commits zurücksetzen (Arbeitsverzeichnis). */
    fun restoreCommand(commit: Commit, file: String): String =
        "git show ${commit.hash}:${quote(gitPath(commit.path))} > ${quote(file)}"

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

    // Pfad aus `--name-only` ist relativ zur Repository-Wurzel: für `git show <rev>:<pfad>` mit `./`-freiem Präfix `:/`.
    private fun gitPath(path: String) = if (path.startsWith("/")) path else "/$path"

    fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    private const val MINUTE = 60L
    private const val HOUR = 3_600L
    private const val DAY = 86_400L
    private const val MONTH = 30 * DAY
    private const val YEAR = 365 * DAY
}
