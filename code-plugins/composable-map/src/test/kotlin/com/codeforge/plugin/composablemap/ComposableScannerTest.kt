package com.codeforge.plugin.composablemap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposableScannerTest {
    private val root = "/p"
    private val screen = """
        package a

        // @Composable fun Commented() {}
        @Composable
        fun HomeScreen(modifier: Modifier = Modifier) {
            Column(modifier) {
                Header("Titel")
                Text("Header(")
                ItemList(items = emptyList())
            }
        }

        @Composable
        private fun Header(title: String) = Text(title)

        fun notComposable() { Header("x") }

        @Preview(showBackground = true)
        @Composable
        fun HomePreview() { HomeScreen() }
    """.trimIndent()
    private val list = """
        package a

        @Composable
        fun ItemList(items: List<String>, content: @Composable () -> Unit = {}) {
            LazyColumn { items(items) { Row(it) } }
        }

        @Composable
        internal fun RowScope.Row(text: String) { Text(text) }
    """.trimIndent()

    private val graph = ComposableScanner.build(
        root,
        listOf("/p/feature/home/src/main/kotlin/a/Home.kt" to screen, "/p/core/ui/src/main/kotlin/a/List.kt" to list),
    )

    private fun id(name: String) = graph.nodes.single { it.name == name }.id

    @Test
    fun findsComposables() {
        assertEquals(setOf("HomeScreen", "Header", "HomePreview", "ItemList", "Row"), graph.nodes.map { it.name }.toSet())
    }

    @Test
    fun flagsPreviewAndPrivate() {
        assertTrue(graph.nodes.single { it.name == "HomePreview" }.preview)
        assertTrue(graph.nodes.single { it.name == "Header" }.private)
        assertFalse(graph.nodes.single { it.name == "HomeScreen" }.preview)
    }

    @Test
    fun linksCallsAcrossFiles() {
        assertTrue(id("HomeScreen") to id("Header") in graph.edges)
        assertTrue(id("HomeScreen") to id("ItemList") in graph.edges)
        assertTrue(id("ItemList") to id("Row") in graph.edges)
        assertTrue(id("HomePreview") to id("HomeScreen") in graph.edges)
        assertEquals(4, graph.edges.size)
    }

    @Test
    fun detectsModuleAndLine() {
        val home = graph.nodes.single { it.name == "HomeScreen" }
        assertEquals("feature/home", home.module)
        assertEquals(5, home.line)
        assertEquals("core/ui", graph.nodes.single { it.name == "Row" }.module)
    }

    @Test
    fun stripsStringsAndComments() {
        val s = ComposableScanner.stripCommentsAndStrings("a /* b */ \"c\\\"d\" // e\nf")
        assertTrue(s.startsWith("a ") && s.endsWith("\nf"))
        assertFalse(s.contains('b') || s.contains('c') || s.contains('d') || s.contains('e'))
    }

    @Test
    fun layersRootsFirst() {
        val filtered = ComposableLayout.filter(graph, LayoutOptions())
        val layers = ComposableLayout.layers(filtered)
        assertEquals(0, layers[id("HomeScreen")])
        assertEquals(1, layers[id("ItemList")])
        assertEquals(2, layers[id("Row")])
        assertFalse(filtered.nodes.any { it.preview })
    }

    @Test
    fun rendersSvg() {
        val options = LayoutOptions(title = "A & B")
        val svg = SvgRenderer.render(ComposableLayout.scene(ComposableLayout.filter(graph, options), options))
        assertTrue(svg.startsWith("<?xml"))
        assertTrue(svg.contains("A &amp; B"))
        assertTrue(svg.contains(">HomeScreen<"))
        assertEquals(3, Regex("<path ").findAll(svg).count())
        assertTrue(svg.trimEnd().endsWith("</svg>"))
    }

    @Test
    fun treeExpandsChildren() {
        val filtered = ComposableLayout.filter(graph, LayoutOptions())
        val collapsed = ComposableTree.rows(filtered, emptySet(), "")
        assertEquals(listOf("HomeScreen"), collapsed.map { it.node.name })
        val open = ComposableTree.rows(filtered, setOf(id("HomeScreen")), "")
        assertEquals(listOf("HomeScreen", "Header", "ItemList"), open.map { it.node.name })
        assertEquals(1, open[2].depth)
        assertEquals(listOf("Row"), ComposableTree.rows(filtered, emptySet(), "row").map { it.node.name })
    }

    @Test
    fun scalesLargeImages() {
        assertEquals(2f, PngRendererScale.of(1000f, 800f))
        assertTrue(PngRendererScale.of(2000f, 40000f) < 1f)
    }

    @Test
    fun hidesValueComposables() {
        val g = ComposableScanner.build("/p", listOf("/p/a.kt" to "@Composable\nfun Screen() { val c = rememberColor() }\n@Composable\nfun rememberColor(): Int = 1\n"))
        assertEquals(listOf("Screen"), ComposableLayout.filter(g, LayoutOptions()).nodes.map { it.name })
        assertEquals(2, ComposableLayout.filter(g, LayoutOptions(includeValueFunctions = true)).nodes.size)
    }
}
