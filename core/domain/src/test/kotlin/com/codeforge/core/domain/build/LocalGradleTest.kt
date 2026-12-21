package com.codeforge.core.domain.build

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalGradleTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val options = """{"settings":{"gradleWrapperEnabled":true,"gradleUserHome":"/h/.gradle"}}"""

    private fun gradleHome(dir: File): File = dir.apply { File(this, "bin").mkdirs(); File(this, "bin/gradle").writeText("") }

    @Test
    fun prefersTermuxPackage() {
        val prefix = tmp.newFolder("usr")
        val home = gradleHome(File(prefix, "opt/gradle"))
        gradleHome(File(tmp.root, "gh/wrapper/dists/gradle-9.9.4-bin/abc/gradle-9.9.4"))
        assertEquals(home, LocalGradle.installedHome(prefix, File(tmp.root, "gh")))
    }

    @Test
    fun picksNewestWrapperDist() {
        val dists = File(tmp.root, "gh/wrapper/dists")
        gradleHome(File(dists, "gradle-8.14-bin/x/gradle-8.14"))
        val newest = gradleHome(File(dists, "gradle-9.10-all/y/gradle-9.10"))
        gradleHome(File(dists, "gradle-9.9.4-bin/z/gradle-9.9.4"))
        assertEquals(newest, LocalGradle.installedHome(tmp.newFolder("usr"), File(tmp.root, "gh")))
        assertNull(LocalGradle.installedHome(tmp.newFolder("p2"), tmp.newFolder("empty")))
    }

    @Test
    fun adaptsServerWithoutWrapper() {
        val project = tmp.newFolder("project")
        val home = File("/opt/gradle")
        val adapted = LocalGradle.adaptLanguageServerOptions(options, project, home)
        val settings = Json.parseToJsonElement(adapted!!).jsonObject["settings"]!!.jsonObject
        assertEquals("false", settings["gradleWrapperEnabled"]!!.jsonPrimitive.content)
        assertEquals(home.absolutePath, settings["gradleHome"]!!.jsonPrimitive.content)
        assertEquals("/h/.gradle", settings["gradleUserHome"]!!.jsonPrimitive.content)
    }

    @Test
    fun keepsWrapperOrOwnChoice() {
        val project = tmp.newFolder("project")
        assertSame(options, LocalGradle.adaptLanguageServerOptions(options, project, null))
        File(project, "gradlew").writeText("")
        assertSame(options, LocalGradle.adaptLanguageServerOptions(options, project, File("/g")))
        val own = """{"settings":{"gradleWrapperEnabled":true,"gradleVersion":"8.14"}}"""
        assertSame(own, LocalGradle.adaptLanguageServerOptions(own, tmp.newFolder("other"), File("/g")))
        val notGradle = """{"settings":{"java":{}}}"""
        assertSame(notGradle, LocalGradle.adaptLanguageServerOptions(notGradle, tmp.newFolder("x"), File("/g")))
    }

    @Test
    fun detectsUnreachableHost() {
        assertEquals(
            "services.gradle.org",
            NetworkFailure.unreachableHost("Exception in thread \"main\" java.net.UnknownHostException: services.gradle.org")
        )
        assertEquals("repo.maven.apache.org", NetworkFailure.unreachableHost("Could not resolve host: repo.maven.apache.org"))
        assertNull(NetworkFailure.unreachableHost("e: Unresolved reference 'Variant'"))
    }
}
