package com.codeforge.plugin.lintreports

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReportsTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun androidLintAndCheckstyle() {
        val root = tmp.root
        val lint = """<?xml version="1.0" encoding="UTF-8"?>
            <issues format="6" by="lint 8.7.0">
              <issue id="HardcodedText" severity="Warning" message="Hardcoded string &quot;Hi&quot;">
                <location file="${root.path}/app/src/main/res/layout/a.xml" line="12" column="9"/>
              </issue>
              <issue id="NewApi" severity="Error" message="Call requires API 31">
                <location file="app/src/main/java/A.kt" line="3" column="1"/>
              </issue>
            </issues>"""
        val l = Reports.androidLint(lint, root)
        assertEquals(listOf(Severity.WARNING, Severity.ERROR), l.map { it.severity })
        assertEquals("Hardcoded string \"Hi\"", l[0].message)
        assertEquals("${root.path}/app/src/main/java/A.kt", l[1].path)
        val cs = """<checkstyle version="4.3"><file name="src/B.kt"><error line="5" column="2" severity="warning" message="Magic number" source="detekt.MagicNumber"/></file></checkstyle>"""
        val c = Reports.checkstyle(cs, root, "detekt")
        assertEquals("MagicNumber", c.single().rule)
        assertEquals(5, c.single().line)
    }

    @Test
    fun sarifAndDiscovery() {
        val root = tmp.root
        val sarif = """{"version":"2.1.0","runs":[{"tool":{"driver":{"name":"Detekt"}},
            "originalUriBaseIds":{"%SRCROOT%":{"uri":"file://${root.path}/"}},
            "results":[{"ruleId":"detekt.style.MaxLineLength","level":"warning","message":{"text":"Line too long"},
            "locations":[{"physicalLocation":{"artifactLocation":{"uri":"app/src/C.kt","uriBaseId":"%SRCROOT%"},"region":{"startLine":7,"startColumn":3}}}]}]}]}"""
        val s = Reports.sarif(sarif, root).single()
        assertEquals("detekt", s.tool)
        assertEquals("${root.path}/app/src/C.kt", s.path)
        assertEquals(7, s.line)
        val reports = root.resolve("app/build/reports/detekt").apply { mkdirs() }
        reports.resolve("detekt.sarif").writeText(sarif)
        root.resolve("app/build/reports/lint-results-debug.xml").writeText("<issues/>")
        root.resolve("app/build/intermediates/x.sarif").apply { parentFile.mkdirs(); writeText(sarif) }
        val found = Reports.find(root).map { it.name }.sorted()
        assertEquals(listOf("detekt.sarif", "lint-results-debug.xml"), found)
        assertTrue(Reports.parse(reports.resolve("detekt.sarif"), root).isNotEmpty())
    }
}
