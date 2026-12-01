// Modul: :libs:template-engine
package com.codeforge.libs.template_engine

import com.codeforge.core.domain.model.ProjectRequest
import java.io.File

/**
 * Setzt Ziel-SDK, versionCode und versionName im erzeugten Projekt – auch bei Vorlagen ohne Platzhalter:
 * `targetSdk`/`targetSdkVersion`, `compileSdk`/`compileSdkVersion` (mindestens Ziel-SDK), `versionCode`,
 * `versionName` in allen `build.gradle(.kts)`; bei Flutter `version:` in `pubspec.yaml` (`<name>+<code>`).
 */
internal object VersionPatcher {
    private const val SCAN_DEPTH = 4
    private val TARGET = Regex("""(\btargetSdk(?:Version)?\s*=?\s*)(\d+)""")
    private val COMPILE = Regex("""(\bcompileSdk(?:Version)?\s*=?\s*)(\d+)""")
    private val CODE = Regex("""(\bversionCode\s*=?\s*)(\d+)""")
    private val NAME = Regex("""(\bversionName\s*=?\s*)(["'])[^"'\n]*\2""")
    private val PUBSPEC_VERSION = Regex("""(?m)^version:\s*\S+\s*$""")
    private val SEMVER = Regex("""^\d+\.\d+\.\d+""")

    /** Wendet die Werte aus [request] auf das Projekt in [root] an. */
    fun apply(root: File, request: ProjectRequest) {
        if (request.template.plugin.flutter) {
            File(root, "pubspec.yaml").takeIf { it.isFile }?.let { patchPubspec(it, request) }
            return
        }
        root.walkTopDown().maxDepth(SCAN_DEPTH)
            .filter { it.isFile && (it.name == "build.gradle" || it.name == "build.gradle.kts") }
            .forEach { f -> f.writeText(patchGradle(f.readText(), request)) }
    }

    /** Ersetzt die Werte in einem Gradle-Build-Skript. */
    fun patchGradle(text: String, request: ProjectRequest): String {
        var out = text
        val target = request.targetSdk
        if (target > 0) {
            out = TARGET.replace(out) { m -> m.groupValues[1] + target }
            out = COMPILE.replace(out) { m -> m.groupValues[1] + maxOf(m.groupValues[2].toInt(), target) }
        }
        out = CODE.replace(out) { m -> m.groupValues[1] + request.versionCode }
        out = NAME.replace(out) { m -> m.groupValues[1] + m.groupValues[2] + request.versionName + m.groupValues[2] }
        return out
    }

    private fun patchPubspec(file: File, request: ProjectRequest) {
        // Flutter verlangt x.y.z vor dem „+“: 1.0 → 1.0.0
        val name = request.versionName.takeIf { SEMVER.containsMatchIn(it) }
            ?: request.versionName.split('.').plus(listOf("0", "0")).take(3).joinToString(".") { p -> p.filter(Char::isDigit).ifEmpty { "0" } }
        val text = file.readText()
        val line = "version: $name+${request.versionCode}"
        file.writeText(if (PUBSPEC_VERSION.containsMatchIn(text)) PUBSPEC_VERSION.replace(text, line) else "$text\n$line\n")
    }
}
