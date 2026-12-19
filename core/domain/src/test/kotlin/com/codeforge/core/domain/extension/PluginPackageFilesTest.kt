/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.model.PluginDocument
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PluginPackageFilesTest {
    private fun dir(vararg files: Pair<String, String>): File {
        val root = Files.createTempDirectory("cfpkg").toFile()
        files.forEach { (name, text) -> File(root, name).apply { parentFile?.mkdirs() }.writeText(text) }
        return root
    }

    private fun manifest(json: String) = PluginManifestParser.parse(json).getOrThrow()

    @Test
    fun parsesMetadataFields() {
        val m = manifest(
            """{"id":"a.b","name":"N","version":"1","repository":"https://github.com/x/y",""" +
                """"homepage":"http://insecure","license":"MIT","icon":"../evil.png"}""",
        )
        assertEquals("https://github.com/x/y", m.repository)
        assertEquals("", m.homepage)
        assertEquals("MIT", m.license)
        assertEquals("", m.icon)
    }

    @Test
    fun prefersLanguageDocument() {
        val d = dir("CHANGELOG.md" to "en", "CHANGELOG.de.md" to "de")
        assertEquals("de", PluginPackageFiles.readDocument(d, PluginDocument.CHANGELOG, "de"))
        assertEquals("en", PluginPackageFiles.readDocument(d, PluginDocument.CHANGELOG, "fr"))
        assertNull(PluginPackageFiles.readDocument(d, PluginDocument.LICENSE, "de"))
    }

    @Test
    fun firstPartyFallbacks() {
        val d = dir("build-info.json" to """{"commit":"abc","builtAt":"2026-11-20T10:00:00Z"}""")
        val details = PluginPackageFiles.details(d, manifest("""{"id":"a.b","name":"N","version":"1","publisher":"codeforge"}"""), "de")
        assertEquals(PluginPackageFiles.FIRST_PARTY_REPOSITORY, details.repository)
        assertEquals(PluginPackageFiles.FIRST_PARTY_LICENSE, details.license)
        assertEquals("2026-11-20", details.builtAt)
        assertFalse(details.hasChangelog)
    }

    @Test
    fun homepageSameAsRepoHidden() {
        val json = """{"id":"a.b","name":"N","version":"1","repository":"https://x.org/r","homepage":"https://x.org/r/"}"""
        val details = PluginPackageFiles.details(dir(), manifest(json), "de")
        assertEquals("", details.homepage)
        assertEquals("", details.license)
    }

    @Test
    fun iconInsidePackageOnly() {
        val d = dir("icon.png" to "png", "LICENSE" to "MIT text")
        val details = PluginPackageFiles.details(d, manifest("""{"id":"a.b","name":"N","version":"1","icon":"icon.png"}"""), "de")
        assertTrue(details.iconPath!!.endsWith("icon.png"))
        assertTrue(details.hasLicenseFile)
    }
}
