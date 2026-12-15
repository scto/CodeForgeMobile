// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import com.codeforge.feature.composepreview.gradle.GradlePreviewModule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class PreviewDaemonProtocolTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val descriptorJson = """
        {"schemaVersion":2,"modulePath":":app","variant":"debug","enabled":true,
         "mainClass":"ee.schimke.composeai.daemon.DaemonMain","javaLauncher":null,
         "classpath":["/a/daemon.jar","/b/classes"],
         "jvmArgs":["-Xmx1024m","-cp","/evil","--add-opens=java.base/java.lang=ALL-UNNAMED","--disable-@files","--class-path=/x"],
         "systemProperties":{"composeai.daemon.modulePath":":app"},
         "workingDirectory":"/p/app","manifestPath":"/p/app/build/compose-previews/previews.json",
         "btaCompile":{"implClasspath":[],"compileClasspath":[],"compilerPlugins":[],"outputDir":"/o",
                       "moduleName":"app_debug","icWorkingDir":"/ic"},
         "sourceWatch":{"sourceDirs":["/p/app/src/main/kotlin"],"resourceDirs":[],"buildFiles":["/p/app/build.gradle.kts"]},
         "futureField":42}
    """.trimIndent()

    @Test
    fun parsesDescriptor() {
        val d = DaemonLaunchDescriptor.parse(descriptorJson)!!
        assertEquals(":app", d.modulePath)
        assertEquals(listOf("/a/daemon.jar", "/b/classes"), d.classpath)
        assertTrue(d.inProcessCompile)
        assertEquals(listOf("/p/app/src/main/kotlin"), d.sourceDirs)
        assertEquals(listOf("/p/app/build.gradle.kts"), d.buildFiles)
    }

    @Test
    fun rejectsBadSchemaOrKapt() {
        assertNull(DaemonLaunchDescriptor.parse(descriptorJson.replace("\"schemaVersion\":2", "\"schemaVersion\":3")))
        val kapt = descriptorJson.replace(""""icWorkingDir":"/ic"""", """"icWorkingDir":"/ic","ineligibilityReason":"kapt"""")
        assertFalse(DaemonLaunchDescriptor.parse(kapt)!!.inProcessCompile)
        assertNull(DaemonLaunchDescriptor.parse("not json"))
    }

    @Test
    fun javaArgsKeepArgfile() {
        val d = DaemonLaunchDescriptor.parse(descriptorJson)!!
        val args = d.javaArguments(File("/tmp/cp.argfile"), mapOf("x" to "y"))
        assertEquals("@/tmp/cp.argfile", args.first())
        assertEquals("ee.schimke.composeai.daemon.DaemonMain", args.last())
        assertFalse(args.any { it == "-cp" || it == "/evil" || it.startsWith("--class-path") || it == "--disable-@files" })
        assertTrue("-Dx=y" in args)
        assertTrue("-Dcomposeai.daemon.modulePath=:app" in args)
        assertEquals("""-cp "/a/daemon.jar:/b/classes"""" + '\n', d.argfileContent())
    }

    @Test
    fun staleWhenBuildScriptNewer() {
        val root = tmp.newFolder("p")
        val app = File(root, "app").apply { mkdirs() }
        val script = File(app, "build.gradle.kts").apply { writeText("") }
        val descriptorFile = File(app, DaemonLaunchDescriptor.FILE).apply { parentFile.mkdirs(); writeText("") }
        val module = GradlePreviewModule(root, app, ":app")
        val d = DaemonLaunchDescriptor.parse(descriptorJson)!!.copy(buildFiles = listOf(script.absolutePath))
        script.setLastModified(1_000_000L); descriptorFile.setLastModified(2_000_000L)
        assertFalse(DaemonLaunchDescriptor.isStale(descriptorFile, d, module))
        script.setLastModified(3_000_000L)
        assertTrue(DaemonLaunchDescriptor.isStale(descriptorFile, d, module))
    }

    @Test
    fun collectsKotlinSources() {
        val src = tmp.newFolder("src")
        File(src, "a/A.kt").apply { parentFile.mkdirs(); writeText("") }
        File(src, "b/B.java").apply { parentFile.mkdirs(); writeText("") }
        val d = DaemonLaunchDescriptor.parse(descriptorJson)!!.copy(sourceDirs = listOf(src.absolutePath, "/missing"))
        val sources = d.compileSources(listOf("/elsewhere/C.kt"))
        assertEquals(listOf("/elsewhere/C.kt", File(src, "a/A.kt").absolutePath).sorted(), sources.sorted())
    }

    @Test
    fun framingRoundTrip() {
        val a = DaemonFraming.encode("""{"jsonrpc":"2.0","id":1,"result":"ä"}""")
        val crlf = String(charArrayOf('\r', '\n'))
        val b = ("Content-Length: 2" + crlf + "Content-Type: application/vscode-jsonrpc; charset=utf-8" + crlf + crlf + "{}").toByteArray()
        val input = ByteArrayInputStream(a + b)
        assertEquals("""{"jsonrpc":"2.0","id":1,"result":"ä"}""", DaemonFraming.read(input))
        assertEquals("{}", DaemonFraming.read(input))
        assertNull(DaemonFraming.read(input))
    }

    @Test
    fun parsesNotifications() {
        fun obj(s: String) = Json.parseToJsonElement(s).jsonObject
        assertEquals(
            DaemonEvent.RenderFinished("p#A", "/r/a.png", 320),
            DaemonMessages.event("renderFinished", obj("""{"id":"p#A","pngPath":"/r/a.png","tookMs":320,"metrics":{}}"""))
        )
        assertEquals(
            DaemonEvent.RenderFailed("p#A", "sdkMismatch", "boom", "raise sdk"),
            DaemonMessages.event(
                "renderFailed",
                obj("""{"id":"p#A","error":{"kind":"sdkMismatch","message":"boom","suggestion":"raise sdk"}}""")
            )
        )
        assertEquals(
            DaemonEvent.Boot("sandboxReady", 1, 2, null),
            DaemonMessages.event("bootProgress", obj("""{"phase":"sandboxReady","slot":0,"readySlots":1,"totalSlots":2,"elapsedMs":9}"""))
        )
        assertNull(DaemonMessages.event("log", obj("""{"level":"info","message":"x"}""")))
    }

    @Test
    fun parsesCompileAndRenderResults() {
        val errors = DaemonMessages.compileOutcome(
            Json.parseToJsonElement(
                """{"result":"compileError","durationMs":5,"errors":[{"file":"/a/Hi.kt","line":4,"column":17,"message":"Unresolved reference"}]}"""
            )
        )
        assertEquals(
            DaemonCompileOutcome.Errors(listOf(DaemonCompileError("/a/Hi.kt", 4, 17, "Unresolved reference"))),
            errors
        )
        assertEquals(DaemonCompileOutcome.Ok(12), DaemonMessages.compileOutcome(Json.parseToJsonElement("""{"result":"ok","durationMs":12}""")))
        assertEquals(DaemonCompileOutcome.Fallback, DaemonMessages.compileOutcome(Json.parseToJsonElement("""{"result":"fallback"}""")))
        val queued = DaemonMessages.renderQueued(
            Json.parseToJsonElement("""{"queued":["a"],"rejected":[{"id":"b","reason":"unknown preview ID"}]}""")
        )
        assertEquals(listOf("a"), queued.queued)
        assertEquals(mapOf("b" to "unknown preview ID"), queued.rejected)
    }
}
