package com.codeforge.libs.terminal_engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Aapt2ResolverTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun sdk(vararg versions: String, notExecutable: String? = null): File {
        val root = tmp.newFolder("sdk")
        versions.forEach { v ->
            File(root, "build-tools/$v").mkdirs()
            File(root, "build-tools/$v/aapt2").apply { writeText("#!/bin/sh\n"); setExecutable(v != notExecutable) }
        }
        return root
    }

    private fun project(build: String, toml: String? = null): File {
        val root = tmp.newFolder("project")
        File(root, "settings.gradle.kts").writeText("include(\":app\")")
        File(root, "app").mkdirs()
        File(root, "app/build.gradle.kts").writeText(build)
        toml?.let { File(root, "gradle").mkdirs(); File(root, "gradle/libs.versions.toml").writeText(it) }
        return root
    }

    @Test
    fun sortsVersionsNumerically() {
        val installed = Aapt2Resolver.installed(sdk("36.0.0", "37.0.3", "37.0.10"))
        assertEquals(listOf("37.0.10", "37.0.3", "36.0.0"), installed.map { it.first })
    }

    @Test
    fun exactBuildToolsVersionWins() {
        val choice = Aapt2Resolver.resolve(project("""android { buildToolsVersion = "36.0.0" }"""), sdk("36.0.0", "37.0.3"))
        assertEquals("36.0.0", choice?.version)
    }

    @Test
    fun sameMajorFromCompileSdk() {
        val choice = Aapt2Resolver.resolve(project("android { compileSdk = 37 }"), sdk("36.0.0", "37.0.3"))
        assertEquals("37.0.3", choice?.version)
    }

    @Test
    fun fallsBackToHighest() {
        val choice = Aapt2Resolver.resolve(project("""android { buildToolsVersion "35.0.0" }"""), sdk("36.0.0", "37.0.3"))
        assertEquals("37.0.3", choice?.version)
    }

    @Test
    fun versionCatalogAndComments() {
        val build = "// compileSdk = 35\nandroid { compileSdk = libs.versions.compileSdk.get().toInt() }"
        val choice = Aapt2Resolver.resolve(project(build, "[versions]\n" + """compileSdk = "36"""" + "\n"), sdk("36.0.0", "37.0.3"))
        assertEquals("36.0.0", choice?.version)
    }

    @Test
    fun fixesExecutableBit() {
        val root = sdk("37.0.3", notExecutable = "37.0.3")
        assertEquals("37.0.3", Aapt2Resolver.installed(root).single().first)
    }

    @Test
    fun noBuildToolsGivesNull() {
        assertNull(Aapt2Resolver.resolve(project("android { compileSdk = 37 }"), tmp.newFolder("empty")))
    }

    @Test
    fun managedLineReplaced() {
        val legacy = listOf("/sdk/build-tools/")
        val old = "org.gradle.jvmargs=-Xmx2g\nandroid.aapt2FromMavenOverride=/sdk/build-tools/36.0.0/aapt2\n"
        val updated = GradleAapt2Setup.withManagedOverride(old, "/sdk/build-tools/37.0.3/aapt2", legacy)!!
        assertTrue(updated.startsWith("org.gradle.jvmargs=-Xmx2g\n${GradleAapt2Setup.MARKER}\n"))
        assertTrue(updated.endsWith("android.aapt2FromMavenOverride=/sdk/build-tools/37.0.3/aapt2\n"))
        assertEquals(updated, GradleAapt2Setup.withManagedOverride(updated, "/sdk/build-tools/37.0.3/aapt2", legacy))
        val user = "android.aapt2FromMavenOverride=/my/aapt2\n"
        assertEquals(user, GradleAapt2Setup.withManagedOverride(user, "/sdk/build-tools/37.0.3/aapt2", legacy))
        assertTrue(GradleAapt2Setup.userOwnsProperty(user, legacy))
        assertFalse(GradleAapt2Setup.userOwnsProperty(updated, legacy))
    }
}
