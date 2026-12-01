package com.codeforge.libs.template_engine

import com.codeforge.core.domain.model.PluginTemplateRef
import com.codeforge.core.domain.model.ProjectRequest
import com.codeforge.core.domain.model.ProjectTemplateDescriptor
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionPatcherTest {
    private val t = ProjectTemplateDescriptor("t", PluginTemplateRef("p", "t", "", ""))

    @Test
    fun patchKts() {
        val req = ProjectRequest(t, "App", "com.a.b", "/tmp", targetSdk = 37, versionCode = 7, versionName = "2.1")
        val gradle = listOf("compileSdk = 35", "targetSdk = 35", "versionCode = 1", """versionName = "1.0"""").joinToString("\n")
        val out = VersionPatcher.patchGradle(gradle, req)
        assertTrue(out, "compileSdk = 37" in out && "targetSdk = 37" in out)
        assertTrue(out, "versionCode = 7" in out && """versionName = "2.1"""" in out)
    }

    @Test
    fun patchGroovy() {
        val req = ProjectRequest(t, "App", "com.a.b", "/tmp", targetSdk = 34, versionCode = 3, versionName = "1.2.3")
        val gradle = listOf("compileSdkVersion 36", "targetSdkVersion 33", "versionCode 1", "versionName '1.0'").joinToString("\n")
        val out = VersionPatcher.patchGradle(gradle, req)
        assertTrue(out, "compileSdkVersion 36" in out && "targetSdkVersion 34" in out)
        assertTrue(out, "versionCode 3" in out && "versionName '1.2.3'" in out)
    }
}
