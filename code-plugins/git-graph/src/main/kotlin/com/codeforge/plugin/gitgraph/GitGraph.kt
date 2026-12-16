/**
 * Modul: :code-plugins:git-graph
 *
 * `git log` lesen und den Commit-Graphen in Spuren legen (reine Logik – GitGraphTest).
 */
package com.codeforge.plugin.gitgraph

/** Ein Commit aus `git log`. */
data class Commit(
    val hash: String,
    val parents: List<String>,
    val author: String,
    val time: Long,
    val refs: List<String>,
    val subject: String,
) {
    val short: String get() = hash.take(SHORT)

    private companion object {
        const val SHORT = 7
    }
}

/** Linienstück einer Zeile: von Spalte [from] nach [to]; [top] = obere Hälfte (zur Commit-Mitte), sonst untere. */
data class Segment(val from: Int, val to: Int, val top: Boolean)

/** Eine Zeile des Graphen: Commit in Spalte [column], Linien und Breite (höchste Spalte + 1). */
data class GraphRow(val commit: Commit, val column: Int, val segments: List<Segment>, val width: Int)

object GitGraph {
    private const val SEP = '\u001f'
    private const val FIELDS = 6

    /** Format für `git log --pretty=format:…` passend zu [parse]. */
    const val FORMAT = "%H%x1f%P%x1f%an%x1f%at%x1f%D%x1f%s"

    /** Liest die Ausgabe von `git log --pretty=format:FORMAT`. */
    fun parse(log: String): List<Commit> = log.lineSequence().mapNotNull { line ->
        val f = line.split(SEP)
        if (f.size < FIELDS || f[0].length < MIN_HASH) return@mapNotNull null
        Commit(
            hash = f[0],
            parents = f[1].split(' ').filter { it.isNotEmpty() },
            author = f[2],
            time = f[3].toLongOrNull() ?: 0,
            refs = f[4].split(", ").map { it.trim() }.filter { it.isNotEmpty() },
            subject = f.drop(FIELDS - 1).joinToString(SEP.toString()),
        )
    }.toList()

    /**
     * Legt die Commits (neueste zuerst, wie `git log --date-order`) in Spuren: Jede Spur erwartet einen Commit; ein
     * Commit übernimmt die erste Spur, die ihn erwartet, weitere solche Spuren laufen in ihn hinein (Verzweigung).
     * Der erste Elternteil bleibt in der Spur, weitere Eltern bekommen eine freie Spur (Merge).
     */
    fun layout(commits: List<Commit>): List<GraphRow> {
        val lanes = mutableListOf<String?>()
        return commits.map { c ->
            var col = lanes.indexOf(c.hash)
            val fresh = col < 0
            if (fresh) {
                col = lanes.indexOf(null).takeIf { it >= 0 } ?: lanes.size.also { lanes += null }
                lanes[col] = c.hash
            }
            val before = lanes.toList()
            lanes.indices.filter { lanes[it] == c.hash }.forEach { lanes[it] = null }
            val moved = mutableListOf<Segment>()
            c.parents.forEachIndexed { i, p ->
                val existing = lanes.indexOf(p)
                when {
                    i == 0 && existing < 0 -> lanes[col] = p
                    // Erwartet eine weiter rechts liegende Spur denselben Elternteil, rückt sie in diese Spur.
                    i == 0 && existing > col -> {
                        lanes[existing] = null
                        lanes[col] = p
                        moved += Segment(existing, col, top = false)
                    }
                    p in lanes -> Unit
                    else -> {
                        val free = lanes.indexOf(null).takeIf { it >= 0 } ?: lanes.size.also { lanes += null }
                        lanes[free] = p
                    }
                }
            }
            while (lanes.isNotEmpty() && lanes.last() == null) lanes.removeAt(lanes.lastIndex)
            val segments = mutableListOf<Segment>()
            before.forEachIndexed { i, h ->
                if (h != null && !(fresh && i == col)) segments += Segment(i, if (h == c.hash) col else i, top = true)
            }
            lanes.forEachIndexed { j, h -> if (h != null) segments += Segment(if (h in c.parents) col else j, j, top = false) }
            segments += moved
            val width = maxOf(before.size, lanes.size, col + 1)
            GraphRow(c, col, segments, width)
        }
    }

    /** Anzeige der Refs: `HEAD -> main` → „main“ (HEAD markiert), `tag: v1` → „v1“. */
    fun labels(refs: List<String>): List<Pair<String, RefKind>> = refs.map { r ->
        when {
            r.startsWith("HEAD -> ") -> r.removePrefix("HEAD -> ") to RefKind.HEAD
            r == "HEAD" -> "HEAD" to RefKind.HEAD
            r.startsWith("tag: ") -> r.removePrefix("tag: ") to RefKind.TAG
            r.contains('/') -> r to RefKind.REMOTE
            else -> r to RefKind.BRANCH
        }
    }

    private const val MIN_HASH = 7
}

/** Art eines Refs für die Farbe des Schildchens. */
enum class RefKind { HEAD, BRANCH, REMOTE, TAG }
