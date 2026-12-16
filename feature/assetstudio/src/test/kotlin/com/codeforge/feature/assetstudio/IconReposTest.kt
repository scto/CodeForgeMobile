package com.codeforge.feature.assetstudio

import com.codeforge.feature.assetstudio.logic.IconRepo
import com.codeforge.feature.assetstudio.logic.IconRepos
import com.codeforge.feature.assetstudio.logic.RepoIcon
import com.codeforge.feature.assetstudio.logic.SvgToVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IconReposTest {

    @Test
    fun parsesInputForms() {
        assertEquals(IconRepo("lucide-icons", "lucide"), IconRepos.parse("lucide-icons/lucide"))
        assertEquals(IconRepo("tabler", "tabler-icons", "icons/outline"), IconRepos.parse("tabler/tabler-icons/icons/outline/"))
        assertEquals(
            IconRepo("tailwindlabs", "heroicons", "optimized/24/solid", ref = "master"),
            IconRepos.parse("https://github.com/tailwindlabs/heroicons/tree/master/optimized/24/solid"),
        )
        assertEquals(IconRepo("a", "b"), IconRepos.parse("github.com/a/b.git"))
        assertNull(IconRepos.parse("nurname"))
        assertNull(IconRepos.parse("a b/c"))
    }

    @Test
    fun parsesTreeWithPathAndSuffix() {
        val json = """
            {"sha":"x","tree":[
            {"path":"assets/Add/SVG/ic_fluent_add_24_regular.svg","type":"blob"},
            {"path":"assets/Add/SVG/ic_fluent_add_20_filled.svg","type":"blob"},
            {"path":"assets/Add","type":"tree"},
            {"path":"README.md","type":"blob"}]}
        """.trimIndent()
        val repo = IconRepo("microsoft", "fluentui-system-icons", "assets", suffix = "_24_regular.svg")
        val icons = IconRepos.parseTree(json, repo)
        assertEquals(listOf(RepoIcon("assets/Add/SVG/ic_fluent_add_24_regular.svg", "ic fluent add")), icons)
        val all = IconRepos.icons(listOf("icons/a-b.svg", "icons/c.xml", "other/d.svg", "icons/e.png"), IconRepo("o", "r", "icons"))
        assertEquals(listOf("a b", "c"), all.map { it.name })
    }

    @Test
    fun namesSearchAndUrls() {
        val icon = RepoIcon("icons/arrow-left.svg", "arrow left")
        assertEquals("ic_arrow_left", IconRepos.resourceName(icon))
        assertEquals("ic_n2fa", IconRepos.resourceName(RepoIcon("x/2fa.svg", "2fa")))
        assertEquals(listOf(icon), IconRepos.search(listOf(icon, RepoIcon("x", "home")), "left arr"))
        val repo = IconRepo("o", "r", "icons")
        assertEquals("https://raw.githubusercontent.com/o/r/HEAD/icons/a.svg", IconRepos.rawUrl(repo, "icons/a.svg"))
        assertEquals("https://cdn.jsdelivr.net/gh/o/r/icons/a.svg", IconRepos.cdnUrl(repo, "icons/a.svg"))
        assertEquals("https://cdn.jsdelivr.net/gh/o/r@v1/a.svg", IconRepos.cdnUrl(repo.copy(ref = "v1"), "a.svg"))
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val list = listOf(IconRepos.PRESETS.first(), IconRepo("a", "b", "x", "dev", ".svg", "Eigene", ""))
        assertEquals(list, IconRepos.decode(IconRepos.encode(list)))
        assertTrue(IconRepos.decode("kaputt").isEmpty())
    }

    @Test
    fun currentColorStrokesConvert() {
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M5 12h14"/></svg>"""
        val xml = SvgToVector.convert(svg)!!.xml
        assertTrue(xml, xml.contains("android:strokeColor=\"#FF000000\"") || xml.contains("android:strokeColor=\"#000000\""))
    }
}
