package com.codeforge.libs.gradle_tooling_bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FlutterCommandTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun mapsAssembleTasks() {
        assertEquals(listOf("build", "apk", "--debug"), FlutterCommand.argsFor("assembleDebug"))
        assertEquals(listOf("build", "apk", "--release"), FlutterCommand.argsFor(":app:assembleRelease"))
        assertEquals(listOf("build", "apk", "--flavor", "free", "--profile"), FlutterCommand.argsFor("assembleFreeProfile"))
    }

    @Test
    fun mapsOtherTasks() {
        assertEquals(listOf("pub", "get"), FlutterCommand.argsFor("tasks --all"))
        assertEquals(listOf("clean"), FlutterCommand.argsFor("clean"))
        assertEquals(listOf("doctor", "-v"), FlutterCommand.argsFor("flutter doctor -v"))
        assertEquals(listOf("analyze"), FlutterCommand.argsFor("analyze"))
    }

    @Test
    fun detectsFlutterProject() {
        val root = tmp.newFolder("p")
        assertFalse(FlutterCommand.isFlutterProject(root))
        File(root, "pubspec.yaml").writeText("name: p\n")
        assertTrue(FlutterCommand.isFlutterProject(root))
        File(root, "gradlew").writeText("")
        assertFalse(FlutterCommand.isFlutterProject(root))
    }

    @Test
    fun scriptCreatesAndroidOnce() {
        val root = tmp.newFolder("q")
        File(root, ".codeforge").mkdirs()
        File(root, ".codeforge/flutter-create").writeText("--org com.example --project-name my_app --org x;rm -rf /\n")
        val script = FlutterCommand.script(root, listOf("build", "apk", "--debug"))
        assertTrue(script.contains("flutter create --platforms=android --org com.example --project-name my_app"))
        assertFalse(script.contains("x;rm"))
        assertTrue(script.contains("set -- build apk --debug"))
        assertTrue(script.endsWith("cf_flutter \"\$@\"; exit \$?"))
    }

    @Test
    fun scriptBuildsOnlyForDeviceAbi() {
        val script = FlutterCommand.script(tmp.newFolder("r"), listOf("build", "apk", "--debug"))
        assertTrue(script.contains("--target-platform \"\$(cf_abi)\""))
        assertTrue(script.contains("aarch64|arm64) echo android-arm64"))
        assertTrue(script.contains("cf_apk_report"))
    }
}
