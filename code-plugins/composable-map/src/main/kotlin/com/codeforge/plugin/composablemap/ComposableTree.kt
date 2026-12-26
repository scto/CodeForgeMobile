/**
 * Plugin: Composable Map – Baumzeilen für die Seitenleiste (rein, testbar).
 */
package com.codeforge.plugin.composablemap

/** Eine sichtbare Zeile im Aufrufbaum; [key] ist der Pfad von der Wurzel und damit eindeutig. */
data class TreeRow(
    val key: String,
    val node: ComposableNode,
    val depth: Int,
    val childCount: Int,
    val expanded: Boolean,
)

/** Zeilen des Aufrufbaums. */
object ComposableTree {
    private const val MAX_ROWS = 5_000

    /** Mit Suchtext: flache Trefferliste. Sonst Wurzeln und aufgeklappte Kinder (Zyklen werden nicht erneut geöffnet). */
    fun rows(graph: ComposableGraph, expanded: Set<String>, query: String): List<TreeRow> {
        val children = children(graph)
        val q = query.trim().lowercase()
        if (q.isNotEmpty()) {
            return graph.nodes.asSequence()
                .filter { it.name.lowercase().contains(q) || it.relativePath.lowercase().contains(q) }
                .sortedWith(compareBy({ it.name }, { it.relativePath }))
                .map { TreeRow(it.id, it, 0, children[it.id].orEmpty().size, expanded = false) }
                .take(MAX_ROWS)
                .toList()
        }
        val out = ArrayList<TreeRow>()
        fun visit(node: ComposableNode, key: String, depth: Int, path: Set<String>) {
            if (out.size >= MAX_ROWS) return
            val kids = children[node.id].orEmpty()
            val open = key in expanded && kids.isNotEmpty()
            out += TreeRow(key, node, depth, kids.size, open)
            if (!open) return
            for (child in kids) if (child.id !in path) visit(child, "$key/${child.id}", depth + 1, path + child.id)
        }
        roots(graph).forEach { visit(it, it.id, 0, setOf(it.id)) }
        return out
    }

    /** Wurzeln: nicht aufgerufen; gibt es keine (nur Zyklen), alle Knoten. */
    fun roots(graph: ComposableGraph): List<ComposableNode> {
        val called = graph.edges.mapTo(HashSet()) { it.second }
        val roots = graph.nodes.filter { it.id !in called }.ifEmpty { graph.nodes }
        return roots.sortedWith(compareBy({ it.module }, { it.name }))
    }

    private fun children(graph: ComposableGraph): Map<String, List<ComposableNode>> {
        val byId = graph.nodes.associateBy { it.id }
        return graph.edges.groupBy({ it.first }, { byId[it.second] })
            .mapValues { (_, list) -> list.filterNotNull().sortedBy { it.name } }
    }
}
