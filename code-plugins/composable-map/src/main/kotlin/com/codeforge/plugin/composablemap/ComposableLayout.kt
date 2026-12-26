/**
 * Plugin: Composable Map – Ebenen-Layout und Zeichenszene (rein, ohne Android, testbar).
 *
 * Wurzeln (von keinem anderen Composable aufgerufen) stehen links, Aufgerufene rechts davon. Innerhalb einer Spalte
 * ordnet der Mittelwert der Aufrufer-Positionen die Knoten (weniger Kreuzungen). Die Szene ist eine Liste einfacher
 * Formen, die SVG- und PNG-Ausgabe gleich zeichnen.
 */
package com.codeforge.plugin.composablemap

/** Farbschema der Ausgabe. */
enum class MapTheme(val background: Int, val card: Int, val text: Int, val muted: Int, val edge: Int) {
    LIGHT(0xFFFFFFFF.toInt(), 0xFFF7F7F8.toInt(), 0xFF1E1E1E.toInt(), 0xFF6E6E73.toInt(), 0xFF9A9AA0.toInt()),
    DARK(0xFF1E1E1E.toInt(), 0xFF2C2C2E.toInt(), 0xFFF2F2F2.toInt(), 0xFFA1A1A6.toInt(), 0xFF6E6E73.toInt()),
}

/** Form der Zeichenszene (Koordinaten in Pixeln, Farben ARGB). */
sealed interface Shape {
    /** Abgerundetes Rechteck. */
    data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val fill: Int, val stroke: Int, val strokeWidth: Float) : Shape

    /** Einzeiliger Text, [y] ist die Grundlinie. */
    data class Label(val x: Float, val y: Float, val text: String, val size: Float, val color: Int, val bold: Boolean) : Shape

    /** Kubische Bézier-Kurve von ([x1],[y1]) nach ([x2],[y2]) mit waagerechten Tangenten. */
    data class Curve(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val color: Int, val alpha: Float) : Shape
}

/** Fertige Szene mit Größe. */
data class Scene(val width: Float, val height: Float, val background: Int, val shapes: List<Shape>)

/** Optionen für Layout und Szene. */
data class LayoutOptions(
    val includePreviews: Boolean = false,
    val includePrivate: Boolean = true,
    /** Composables mit kleinem Anfangsbuchstaben (liefern Werte wie `rememberX()`, keine Oberfläche). */
    val includeValueFunctions: Boolean = false,
    val module: String? = null,
    val theme: MapTheme = MapTheme.LIGHT,
    val title: String = "Composables",
)

/** Ebenen-Layout des Graphen. */
object ComposableLayout {
    /** Kartenhöhe. */
    const val NODE_H = 44f
    private const val V_GAP = 12f
    private const val H_GAP = 90f
    private const val MARGIN = 32f
    private const val HEADER = 96f
    private const val CHAR_W = 7.2f
    private const val MIN_W = 150f
    private const val MAX_CHARS = 40
    private const val RADIUS_PAD = 12f
    private const val TITLE_SIZE = 22f
    private const val NAME_SIZE = 13f
    private const val SUB_SIZE = 10.5f
    private const val LEGEND_SIZE = 12f
    private const val SWATCH = 12f
    private const val EDGE_ALPHA = 0.55f
    private const val TINT = 0x1F

    /** Feste, gut unterscheidbare Modul-Farben (wiederholen sich ab der elften Farbe). */
    val PALETTE = intArrayOf(
        0xFFE8590C.toInt(), 0xFF1C7ED6.toInt(), 0xFF2F9E44.toInt(), 0xFFAE3EC9.toInt(), 0xFFF59F00.toInt(),
        0xFF0C8599.toInt(), 0xFFD6336C.toInt(), 0xFF5C7CFA.toInt(), 0xFF74B816.toInt(), 0xFF868E96.toInt(),
    )

    /** Gefilterte Knoten und Kanten laut [options]. */
    fun filter(graph: ComposableGraph, options: LayoutOptions): ComposableGraph {
        val nodes = graph.nodes.filter {
            (options.includePreviews || !it.preview) && (options.includePrivate || !it.private) &&
                (options.includeValueFunctions || it.name.first().isUpperCase()) &&
                (options.module == null || it.module == options.module)
        }
        val ids = nodes.mapTo(HashSet()) { it.id }
        return graph.copy(nodes = nodes, edges = graph.edges.filterTo(LinkedHashSet()) { it.first in ids && it.second in ids })
    }

    /** Spalte je Knoten: kürzester Weg von einer Wurzel; reine Zyklen beginnen beim alphabetisch ersten Knoten. */
    fun layers(graph: ComposableGraph): Map<String, Int> {
        val children = graph.edges.groupBy({ it.first }, { it.second })
        val incoming = graph.edges.mapTo(HashSet()) { it.second }
        val sorted = graph.nodes.sortedWith(compareBy({ it.module }, { it.name }, { it.id }))
        val layer = HashMap<String, Int>()
        val queue = ArrayDeque<String>()
        fun seed(id: String) {
            layer[id] = 0
            queue.add(id)
            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                for (child in children[current].orEmpty()) {
                    if (child !in layer) {
                        layer[child] = layer.getValue(current) + 1
                        queue.add(child)
                    }
                }
            }
        }
        sorted.filter { it.id !in incoming }.forEach { if (it.id !in layer) seed(it.id) }
        sorted.forEach { if (it.id !in layer) seed(it.id) }
        return layer
    }

    /** Reihenfolge innerhalb jeder Spalte (Mittelwert der Aufrufer-Positionen, dann Modul und Name). */
    fun columns(graph: ComposableGraph, layer: Map<String, Int>): List<List<ComposableNode>> {
        val parents = graph.edges.groupBy({ it.second }, { it.first })
        val byLayer = graph.nodes.groupBy { layer[it.id] ?: 0 }
        val position = HashMap<String, Int>()
        return (0..(byLayer.keys.maxOrNull() ?: -1)).map { l ->
            val column = byLayer[l].orEmpty().sortedWith(
                compareBy<ComposableNode> { node ->
                    parents[node.id].orEmpty().mapNotNull { position[it] }.takeIf { it.isNotEmpty() }?.average() ?: Double.MAX_VALUE
                }.thenBy { it.module }.thenBy { it.name },
            )
            column.forEachIndexed { index, node -> position[node.id] = index }
            column
        }
    }

    /** Farbe je Modul (alphabetisch). */
    fun moduleColors(graph: ComposableGraph): Map<String, Int> =
        graph.nodes.map { it.module }.distinct().sorted().mapIndexed { i, m -> m to PALETTE[i % PALETTE.size] }.toMap()

    /** Baut die Szene aus dem (bereits gefilterten) Graphen. */
    fun scene(graph: ComposableGraph, options: LayoutOptions): Scene {
        val theme = options.theme
        val cols = columns(graph, layers(graph))
        val colors = moduleColors(graph)
        val widths = cols.map { col -> col.maxOfOrNull { width(it) } ?: MIN_W }
        val xs = widths.runningFold(MARGIN) { acc, w -> acc + w + H_GAP }
        val legendRows = legendRows(colors.keys.toList())
        val top = HEADER + legendRows * (LEGEND_SIZE + 10f)
        val maxRows = cols.maxOfOrNull { it.size } ?: 0
        val width = maxOf(xs.last() - H_GAP + MARGIN, 640f)
        val height = top + maxRows * (NODE_H + V_GAP) + MARGIN
        val boxes = HashMap<String, Pair<Float, Float>>()
        cols.forEachIndexed { c, col -> col.forEachIndexed { r, n -> boxes[n.id] = xs[c] to top + r * (NODE_H + V_GAP) } }
        val shapes = ArrayList<Shape>()
        shapes += Shape.Label(MARGIN, MARGIN + TITLE_SIZE, options.title, TITLE_SIZE, theme.text, bold = true)
        shapes += Shape.Label(MARGIN, MARGIN + TITLE_SIZE + 22f, "${graph.nodes.size} Composables · ${graph.edges.size} Aufrufe", LEGEND_SIZE, theme.muted, bold = false)
        shapes += legend(colors, theme)
        val nodeWidth = graph.nodes.associate { it.id to width(it) }
        for ((from, to) in graph.edges) {
            val a = boxes[from] ?: continue
            val b = boxes[to] ?: continue
            shapes += Shape.Curve(a.first + nodeWidth.getValue(from), a.second + NODE_H / 2, b.first, b.second + NODE_H / 2, theme.edge, EDGE_ALPHA)
        }
        for (col in cols) {
            for (node in col) {
                val (x, y) = boxes.getValue(node.id)
                val color = colors[node.module] ?: PALETTE.last()
                val fill = if (theme == MapTheme.LIGHT) blend(color, theme.card) else theme.card
                shapes += Shape.Box(x, y, width(node), NODE_H, fill, color, if (node.preview) 1f else 1.5f)
                shapes += Shape.Label(x + RADIUS_PAD, y + 18f, ellipsize(node.name), NAME_SIZE, theme.text, bold = true)
                shapes += Shape.Label(x + RADIUS_PAD, y + 34f, ellipsize("${node.relativePath.substringAfterLast('/')}:${node.line}"), SUB_SIZE, theme.muted, bold = false)
            }
        }
        return Scene(width, height, theme.background, shapes)
    }

    /** Geschätzte Kartenbreite (Name oder Datei:Zeile, gekürzt). */
    fun width(node: ComposableNode): Float {
        val chars = maxOf(ellipsize(node.name).length, ellipsize("${node.relativePath.substringAfterLast('/')}:${node.line}").length)
        return maxOf(MIN_W, chars * CHAR_W + 2 * RADIUS_PAD)
    }

    /** Kürzt [text] auf höchstens 40 Zeichen. */
    fun ellipsize(text: String): String = if (text.length <= MAX_CHARS) text else text.take(MAX_CHARS - 1) + "…"

    private const val LEGEND_PER_ROW = 6

    private fun legendRows(modules: List<String>): Int = (modules.size + LEGEND_PER_ROW - 1) / LEGEND_PER_ROW

    private fun legend(colors: Map<String, Int>, theme: MapTheme): List<Shape> = colors.entries.chunked(LEGEND_PER_ROW).flatMapIndexed { row, entries ->
        var x = MARGIN
        val y = HEADER + row * (LEGEND_SIZE + 10f)
        entries.flatMap { (module, color) ->
            val label = ellipsize(module)
            val items = listOf(
                Shape.Box(x, y, SWATCH, SWATCH, color, color, 0f),
                Shape.Label(x + SWATCH + 6f, y + SWATCH - 1f, label, LEGEND_SIZE, theme.text, bold = false),
            )
            x += SWATCH + 6f + label.length * CHAR_W + 18f
            items
        }
    }

    // Modulfarbe mit geringer Deckkraft über der Kartenfarbe.
    private fun blend(color: Int, base: Int): Int {
        fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF
        fun mix(shift: Int) = (ch(color, shift) * TINT + ch(base, shift) * (0xFF - TINT)) / 0xFF
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }
}
