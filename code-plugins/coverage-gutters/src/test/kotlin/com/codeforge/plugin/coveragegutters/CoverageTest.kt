package com.codeforge.plugin.coveragegutters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CoverageTest {
    @get:Rule val tmp = TemporaryFolder()

    private val jacoco = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <!DOCTYPE report PUBLIC "-//JACOCO//DTD Report 1.1//EN" "report.dtd">
        <report name="app"><package name="com/x"><sourcefile name="A.kt">
        <line nr="3" mi="0" ci="4" mb="0" cb="0"/><line nr="4" mi="2" ci="3" mb="1" cb="1"/><line nr="5" mi="3" ci="0" mb="0" cb="0"/>
        </sourcefile></package></report>"""

    @Test
    fun jacocoAndLookup() {
        val cov = Coverage.jacoco(jacoco)
        val a = cov.getValue("com/x/A.kt")
        assertEquals(mapOf(3 to LineState.COVERED, 4 to LineState.PARTIAL, 5 to LineState.MISSED), a.lines)
        assertEquals(66, a.percent)
        val data = CoverageData(byPackagePath = cov)
        assertNotNull(data.forFile("/p/app/src/main/kotlin/com/x/A.kt", "package com.x\n\nfun a() = 1"))
    }

    @Test
    fun lcovAndDiscovery() {
        val root = tmp.root
        root.resolve("lib").mkdirs()
        root.resolve("lib/main.dart").writeText("void main() {}")
        val lcov = "SF:lib/main.dart\nDA:1,3\nDA:2,0\nDA:3,1\nBRDA:3,0,0,-\nend_of_record\n"
        root.resolve("coverage").mkdirs()
        root.resolve("coverage/lcov.info").writeText(lcov)
        root.resolve("app/build/reports/kover").mkdirs()
        root.resolve("app/build/reports/kover/report.xml").writeText(jacoco)
        val data = Coverage.load(root)
        val dart = data.forFile(root.resolve("lib/main.dart").path, "")!!
        assertEquals(mapOf(1 to LineState.COVERED, 2 to LineState.MISSED, 3 to LineState.PARTIAL), dart.lines)
        assertEquals(setOf("com/x/A.kt"), data.byPackagePath.keys)
    }
}
