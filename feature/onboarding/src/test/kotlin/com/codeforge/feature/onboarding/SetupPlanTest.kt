// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import com.codeforge.core.domain.model.ToolItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupPlanTest {

    @Test
    fun kotlinProfileKeys() {
        val c = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA), CATALOG).associateBy { it.key }
        assertTrue(ComponentKey.JDK in c && ComponentKey.GRADLE in c && ComponentKey.KOTLIN in c)
        assertTrue(ComponentKey.FLUTTER !in c)
        // NDK/CMake nach dem SDK wählbar, aber nicht vorausgewählt; Suiten vorausgewählt.
        assertFalse(c.getValue(ComponentKey.NDK).enabled)
        assertTrue(c.getValue(ComponentKey.KOTLIN_SUITE).enabled && c.getValue(ComponentKey.XML_SUITE).enabled)
    }

    @Test
    fun toolCatalogDrivesOptions() {
        val tools = com.codeforge.core.domain.model.ToolCatalog.parse(
            """
                {"tools":[{"id":"ndk","releases":[
                {"id":"ndk;r31","version":"r31","downloadBytes":209715200},
                {"id":"ndk;r28","version":"r28","recommended":true,"notes":"n"},
                {"id":"ndk;r27","version":"r27","distros":["termux"]}]}]}
            """.trimIndent(),
        )
        val opts = SetupPlan.optionsFor(ComponentKey.NDK, CATALOG, tools = tools, distro = SetupPlan.DISTRO_UBUNTU)
        // r31 nur aus dem Katalog, r27 für Ubuntu ausgeschlossen, Empfehlung laut Katalog.
        assertTrue(opts.any { it.id == "ndk;r31" && it.downloadMb == 200 })
        assertFalse(opts.any { it.id == "ndk;r27" })
        assertEquals("ndk;r28", SetupPlan.recommended(ComponentKey.NDK, opts)?.id)
    }

    @Test
    fun suitesArePlugins() {
        val opts = SetupPlan.optionsFor(ComponentKey.JAVA_SUITE, CATALOG, setOf("com.codeforge.plugin.java-suite"))
        assertEquals(listOf("com.codeforge.plugin.java-suite"), opts.map { it.id })
        assertTrue(opts.single().installed)
        assertFalse(SetupPlan.showsVersion(SetupPlan.PLUGIN_VERSION))
    }

    @Test
    fun nativeProfileKeys() {
        val keys = SetupPlan.components(setOf(SetupProfile.NATIVE), CATALOG).map { it.key }
        assertTrue(ComponentKey.NDK in keys && ComponentKey.CMAKE in keys)
        val c = SetupPlan.components(setOf(SetupProfile.NATIVE), CATALOG).associateBy { it.key }
        assertTrue(c.getValue(ComponentKey.NDK).enabled && c.getValue(ComponentKey.CMAKE).enabled)
    }

    @Test
    fun recommendedVersions() {
        val c = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA, SetupProfile.NATIVE), CATALOG).associateBy { it.key }
        assertEquals("jdk;21", c.getValue(ComponentKey.JDK).selectedId)
        assertEquals("build-tools;37.0.0", c.getValue(ComponentKey.BUILD_TOOLS).selectedId)
        assertEquals("platforms;android-37.0", c.getValue(ComponentKey.PLATFORM).selectedId)
        assertEquals("ndk;r29", c.getValue(ComponentKey.NDK).selectedId)
    }

    @Test
    fun installedIsSkipped() {
        val catalog = CATALOG + ToolItem("jdk;17", "17", true, "/x")
        val comps = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA), catalog.filterNot { it.id == "jdk;17" && !it.isInstalled })
        assertEquals("jdk;17", comps.first { it.key == ComponentKey.JDK }.selectedId)
        assertEquals(QueueState.SKIPPED, SetupPlan.queue(comps).first { it.key == ComponentKey.JDK }.state)
    }

    @Test
    fun selectionSurvivesProfiles() {
        val first = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA), CATALOG)
            .map { if (it.key == ComponentKey.JDK) it.copy(selectedId = "jdk;25") else it }
        val second = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA, SetupProfile.FLUTTER), CATALOG, first)
        assertEquals("jdk;25", second.first { it.key == ComponentKey.JDK }.selectedId)
        assertTrue(second.any { it.key == ComponentKey.FLUTTER })
    }

    @Test
    fun newestFirst() {
        val ndk = SetupPlan.optionsFor(ComponentKey.NDK, CATALOG).map { it.version }
        assertEquals(listOf("r30", "r29", "r28", "r27d"), ndk)
        assertTrue(SetupPlan.compareVersions("37.0.0", "36.1.0") > 0)
        assertTrue(SetupPlan.compareVersions("latest", "13114758") > 0)
    }

    @Test
    fun optionalOffLeavesQueue() {
        val comps = SetupPlan.components(setOf(SetupProfile.KOTLIN_JAVA), CATALOG)
        val off = comps.map { if (it.key == ComponentKey.KOTLIN) it.copy(enabled = false) else it }
        assertTrue(SetupPlan.queue(off).none { it.key == ComponentKey.KOTLIN })
        assertEquals(SetupPlan.estimate(comps).downloadMb - ComponentKey.KOTLIN.downloadMb, SetupPlan.estimate(off).downloadMb)
    }

    @Test
    fun overallCountsRunning() {
        val q = listOf(
            QueueItem("a", ComponentKey.JDK, "21", QueueState.DONE),
            QueueItem("b", ComponentKey.GIT, "pkg", QueueState.RUNNING, percent = 50),
        )
        assertEquals(75, SetupPlan.overallPercent(q))
    }

    companion object {
        val CATALOG = listOf(
            ToolItem("jdk;17", "17", false, null),
            ToolItem("jdk;21", "21", false, null),
            ToolItem("jdk;25", "25", false, null),
            ToolItem("cmdline-tools;latest", "13114758", false, null),
            ToolItem("platforms;android-36", "36", false, null),
            ToolItem("platforms;android-37.0", "37.0", false, null),
            ToolItem("build-tools;36.1.0", "36.1.0", false, null),
            ToolItem("build-tools;37.0.0", "37.0.0", false, null),
            ToolItem("platform-tools;37.0.0", "37.0.0", false, null),
            ToolItem("ndk;r27d", "r27d", false, null),
            ToolItem("ndk;r28", "r28", false, null),
            ToolItem("ndk;r29", "r29", false, null),
            ToolItem("ndk;r30", "r30", false, null),
            ToolItem("cmake;3.22.1", "3.22.1", false, null),
            ToolItem("cmake;4.1.2", "4.1.2", false, null),
            ToolItem("flutter;3.47.8", "3.47.8", false, null),
        )
    }
}
