package com.codeforge.plugin.recommendations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RecommenderTest {

    private fun workspace(vararg files: Pair<String, String>): File {
        val root = File.createTempFile("cfrec", "").apply { delete(); mkdirs() }
        files.forEach { (path, text) -> File(root, path).apply { parentFile?.mkdirs() }.writeText(text) }
        return root
    }

    private fun ids(list: List<Recommendation>) = list.map { it.id }

    @Test
    fun detectsAndroidComposeProject() {
        val root = workspace(
            "settings.gradle.kts" to "include(\":app\")",
            "app/build.gradle.kts" to "dependencies { implementation(\"androidx.compose.ui:ui\") }",
            "app/src/main/AndroidManifest.xml" to "<manifest/>",
            "app/src/main/res/values/strings.xml" to "<resources/>",
            "app/build/generated/x.py" to "# übersprungen",
            "docs/plan.drawio.svg" to "<svg/>",
        )
        File(root, ".git").mkdirs()
        val recs = Recommender.recommend(Recommender.scan(root), installed = setOf("com.codeforge.plugin.gradle-tasks.code"))
        val list = ids(recs)
        assertTrue("com.codeforge.plugin.kmp-lsp.lsp" in list)
        assertTrue("com.codeforge.plugin.composable-map.code" in list)
        assertTrue("com.codeforge.plugin.string-editor.code" in list)
        assertTrue("com.codeforge.plugin.drawio-editor.code" in list)
        assertTrue("com.codeforge.plugin.gitlens.code" in list)
        assertTrue("com.codeforge.plugin.error-lens.code" in list) // wegen Sprachserver
        assertFalse("com.codeforge.plugin.pyright.lsp" in list) // build/ wird übersprungen
        assertTrue(recs.first { it.id == "com.codeforge.plugin.gradle-tasks.code" }.installed)
        assertEquals("Gradle-Projekt", recs.first { it.id == "com.codeforge.plugin.gradle-tasks.code" }.reasons.first())
    }

    @Test
    fun workspaceAndVsCodeComeFirstAndUnwantedIsHonoured() {
        val root = workspace(
            ".codeforge/extensions.json" to """{ "recommendations": ["x.custom"], "unwantedRecommendations": ["com.codeforge.plugin.rust-analyzer.lsp"] }""",
            ".vscode/extensions.json" to """{ "recommendations": ["usernamehw.errorlens", "Hediet.vscode-drawio", "unknown.ext"] }""",
            "Cargo.toml" to "[package]",
        )
        val recs = Recommender.recommend(Recommender.scan(root), emptySet())
        assertEquals(Origin.WORKSPACE, recs.first().origin)
        assertEquals("x.custom", recs.first().id)
        val vs = recs.filter { it.origin == Origin.VSCODE }.map { it.id }
        assertEquals(setOf("com.codeforge.plugin.error-lens.code", "com.codeforge.plugin.drawio-editor.code"), vs.toSet())
        assertFalse("com.codeforge.plugin.rust-analyzer.lsp" in ids(recs))
        assertTrue("com.codeforge.plugin.rust.grammar" in ids(recs))
        assertEquals(1, recs.count { it.id == "com.codeforge.plugin.error-lens.code" })
    }

    @Test
    fun parsesInstalledOutput() {
        assertEquals(setOf("a.b", "c.d"), Recommender.parseInstalled("a.b\t1.0\tenabled\nc.d\t-\tprovided\n"))
        assertTrue(Recommender.parseInstalled(null).isEmpty())
    }

    @Test
    fun everyRulePluginHasAName() {
        RecommendationData.RULES.flatMap { it.plugins }.forEach { assertTrue(it, it in RecommendationData.NAMES) }
        RecommendationData.VSCODE.values.forEach { assertTrue(it, it in RecommendationData.NAMES) }
    }
}
