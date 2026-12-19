package com.codeforge.core.domain.extension.ide

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.FormatterContribution
import com.codeforge.core.domain.extension.GrammarContribution
import com.codeforge.core.domain.extension.Resolved
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandAvailabilityTest {

    private val java = "com.codeforge.plugin.java-suite"
    private val format = IdeCommandInfo("java.suite.format", "Java: formatieren", "Java", java)
    private val assemble = IdeCommandInfo("java.suite.assemble", "Java: bauen", "Java", java)
    private val gitPull = IdeCommandInfo("cfm.git.pull", "Git: Pull", "Git")
    private val commands = listOf(format, assemble, gitPull)

    private val contributions = ActiveContributions(
        grammars = listOf(resolved(GrammarContribution("java", "source.java", "g.json", listOf("java")))),
        formatters = listOf(resolved(FormatterContribution("gjf", "gjf", listOf("java"), command = listOf("java")))),
        commands = listOf(
            resolved(CommandContribution("java.suite.format", "Java: formatieren", requiresActiveFile = true, run = CommandRun("cfm.editor.format"))),
            resolved(CommandContribution("java.suite.assemble", "Java: bauen", run = CommandRun("cfm.build.run"))),
        ),
    )

    private fun <T> resolved(item: T) = Resolved(java, "/p/$java", item)

    private fun hidden(scene: CommandScene) = CommandAvailability.hidden(commands, contributions, scene)

    @Test
    fun `java hidden on kotlin file`() {
        val h = hidden(CommandScene(filePath = "/p/A.kt"))
        assertTrue(format.id in h)
        assertTrue(assemble.id in h)
    }

    @Test
    fun `java shown on java file`() {
        val h = hidden(CommandScene(filePath = "/p/A.java", canFormat = true))
        assertFalse(format.id in h)
    }

    @Test
    fun `missing tools hide commands`() {
        val h = hidden(CommandScene(filePath = "/p/A.java", canFormat = true, pluginsMissingTools = setOf(java)))
        assertTrue(format.id in h)
    }

    @Test
    fun `build needs gradle project`() {
        val noBuild = hidden(CommandScene(projectRoot = "/p"))
        assertTrue(assemble.id in noBuild)
        val gradle = hidden(CommandScene(projectRoot = "/p", projectHas = { it == "build.gradle.kts" }))
        assertFalse(assemble.id in gradle)
    }

    @Test
    fun `git commands need repository`() {
        assertTrue(gitPull.id in hidden(CommandScene(projectRoot = "/p")))
        assertFalse(gitPull.id in hidden(CommandScene(projectRoot = "/p", gitRepo = true)))
    }

    @Test
    fun `scopes come from contributions`() {
        val scope = CommandAvailability.scopes(contributions)[java]!!
        assertEquals(setOf("java"), scope.extensions)
        assertTrue("build.gradle" in scope.projectMarkers)
    }

    @Test
    fun providerHidesCommand() {
        val onlyKotlin = IdeCommandInfo("x.fmt", "X", "X", "x.plugin", availability = { it.extension == "kt" })
        val scene = CommandScene(filePath = "/p/A.java")
        assertFalse(CommandAvailability.isAvailable(onlyKotlin, null, null, scene))
        assertTrue(CommandAvailability.isAvailable(onlyKotlin, null, null, scene.copy(filePath = "/p/A.kt")))
    }
}
