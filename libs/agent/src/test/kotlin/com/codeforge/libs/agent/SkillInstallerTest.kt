package com.codeforge.libs.agent

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillInstallerTest {

    private val root: File = Files.createTempDirectory("skills").toFile()
    private val installer = SkillInstaller(root)
    private val skillMd = listOf("---", "name: Code Review", "description: Prüft Diffs gründlich", "---", "# Review", "Schritte …", "")
        .joinToString("\n")

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            entries.forEach { (name, text) ->
                z.putNextEntry(ZipEntry(name))
                z.write(text.toByteArray())
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun installsZipFromSubfolder() {
        val result = installer.installBytes(zip("code-review/SKILL.md" to skillMd, "code-review/references/a.md" to "x"))
        result as SkillInstallResult.Installed
        assertEquals("code-review", result.skill.name)
        assertFalse(result.replaced)
        assertTrue(File(root, "code-review/references/a.md").isFile)
        assertEquals(listOf("code-review"), installer.installed().map { it.name })
        assertTrue(root.listFiles().orEmpty().none { it.name.startsWith(".staging") })
    }

    @Test
    fun installsAndReplacesMarkdown() {
        installer.installMarkdown(skillMd) as SkillInstallResult.Installed
        val again = installer.installMarkdown(skillMd.replace("gründlich", "kurz"))
        again as SkillInstallResult.Installed
        assertTrue(again.replaced)
        assertEquals("Prüft Diffs kurz", installer.installed().single().description)
    }

    @Test
    fun rejectsInvalidArchives() {
        assertTrue(installer.installBytes(zip("../evil/SKILL.md" to skillMd)) is SkillInstallResult.Failed)
        assertFalse(File(root.parentFile, "evil").exists())
        assertTrue(installer.installBytes(zip("readme.txt" to "nix")) is SkillInstallResult.Failed)
        assertTrue(installer.installBytes(zip("a/SKILL.md" to skillMd, "b/SKILL.md" to skillMd)) is SkillInstallResult.Failed)
        assertTrue(installer.installMarkdown("") is SkillInstallResult.Failed)
        assertTrue(installer.installed().isEmpty())
    }

    @Test
    fun removesInstalledSkill() {
        installer.installMarkdown(skillMd)
        assertTrue(installer.remove("code-review"))
        assertFalse(installer.remove("code-review"))
        assertTrue(installer.installed().isEmpty())
    }
}
