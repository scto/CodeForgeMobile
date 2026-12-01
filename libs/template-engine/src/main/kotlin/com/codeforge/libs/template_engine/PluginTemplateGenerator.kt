// Modul: :libs:template-engine
package com.codeforge.libs.template_engine

import com.codeforge.core.domain.extension.ProjectTemplateContribution
import com.codeforge.core.domain.model.ProjectHandle
import com.codeforge.core.domain.model.ProjectLanguage
import com.codeforge.core.domain.model.ProjectRequest
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * Erzeugt ein Projekt aus einer Plugin-Vorlage (`contributes.projectTemplates`): Ebenen `common/`, Sprache
 * (`kotlin/`|`java/`) und DSL (`kts/`|`groovy/`) werden nacheinander kopiert, Platzhalter in Pfaden und Textdateien
 * ersetzt, die Endung `.tpl` entfernt. Fehlende Gradle-Wrapper und Version Catalog kommen aus den Assets der App.
 *
 * Es wird nichts aus der Vorlage ausgeführt. Blockierend (Dateisystem) — der Aufrufer läuft auf einem IO-Dispatcher.
 */
class PluginTemplateGenerator(private val assets: AssetSource) {

    /** Erzeugt das Projekt aus [templateDir] in [projectDir] (existiert und ist leer). */
    fun generate(request: ProjectRequest, templateDir: File, projectDir: File): ProjectHandle {
        val values = placeholders(request)
        val layers = layersFor(request).map { File(templateDir, it) }.filter { it.isDirectory }
        require(layers.isNotEmpty()) { "Vorlage ohne passende Ebene (${layersFor(request).joinToString()}): ${templateDir.path}" }
        val root = projectDir.canonicalFile
        for (layer in layers) {
            layer.walkTopDown().filter { it.isFile }.forEach { src ->
                // `.tpl` kennzeichnet Dateien, die erst im erzeugten Projekt ihre Endung bekommen (z. B. `run.sh.tpl`).
                val rel = substitute(src.relativeTo(layer).invariantSeparatorsPath, values).removeSuffix(TPL_SUFFIX)
                val target = File(root, rel).canonicalFile
                require(target.path.startsWith(root.path + File.separator)) { "Pfad außerhalb des Projekts: $rel" }
                copy(src, target, values)
            }
        }
        if (request.template.plugin.flutter) writeFlutterCreateArgs(root, values) else addHostFiles(root)
        VersionPatcher.apply(root, request)
        val modules = root.walkTopDown().maxDepth(MODULE_SCAN_DEPTH)
            .count { it.isFile && it.name in BUILD_FILES && it.parentFile != root }
        return ProjectHandle(rootPath = projectDir.path, projectName = request.projectName, moduleCount = modules.coerceAtLeast(1))
    }

    private fun copy(src: File, target: File, values: Map<String, String>) {
        target.parentFile?.mkdirs()
        val bytes = src.readBytes()
        val text = if (bytes.size <= MAX_TEXT_BYTES) decodeUtf8(bytes) else null
        if (text != null) target.writeText(substitute(text, values)) else target.writeBytes(bytes)
        if (src.canExecute() || target.name == GRADLEW) target.setExecutable(true, false)
    }

    // Argumente für `flutter create` beim ersten Build (der Build legt damit `android/` an).
    private fun writeFlutterCreateArgs(root: File, values: Map<String, String>) {
        val file = File(root, FLUTTER_CREATE_FILE)
        file.parentFile?.mkdirs()
        file.writeText("--org ${values.getValue("org")} --project-name ${values.getValue("dartName")}\n")
    }

    // Gradle-Wrapper und Version Catalog der App, wenn die Vorlage keine eigenen mitbringt.
    private fun addHostFiles(root: File) {
        if (!File(root, GRADLEW).exists()) {
            copyAsset(assets, "gradlew/gradlew", File(root, GRADLEW))
            copyAsset(assets, "gradlew/gradlew.bat", File(root, "gradlew.bat"))
            File(root, GRADLEW).setExecutable(true, false)
        }
        val wrapper = File(root, "gradle/wrapper")
        if (!File(wrapper, "gradle-wrapper.properties").exists()) copyAssetsDir(assets, "gradle/wrapper", wrapper)
        val catalog = File(root, "gradle/libs.versions.toml")
        if (!catalog.exists()) copyAsset(assets, "gradle/libs.versions.toml", catalog)
    }

    /** Konstanten und Hilfen, auch für Tests und die Vorlagen-Prüfung. */
    companion object {
        private const val MAX_TEXT_BYTES = 1 shl 20
        private const val MODULE_SCAN_DEPTH = 4
        private const val GRADLEW = "gradlew"
        private const val TPL_SUFFIX = ".tpl"
        private val BUILD_FILES = setOf("build.gradle", "build.gradle.kts")
        private val PLACEHOLDER = Regex(
            """\{\{(\{?)(projectName|packageName|packagePath|packageJni|minSdk|targetSdk|versionCode|versionName|dartName|org)\}\}(\}?)"""
        )
        private val DART_INVALID = Regex("[^a-z0-9_]+")

        /** Datei mit den Argumenten für `flutter create` (relativ zum Projekt). */
        const val FLUTTER_CREATE_FILE = ".codeforge/flutter-create"

        /** Ebenen in Kopierreihenfolge: `common`, Sprache, DSL, Kombination (z. B. `kotlin-kts`). */
        fun layersFor(request: ProjectRequest): List<String> {
            if (request.template.plugin.flutter) return listOf("common", ProjectTemplateContribution.LANGUAGE_DART)
            val language = when (request.language) {
                ProjectLanguage.KOTLIN -> ProjectTemplateContribution.LANGUAGE_KOTLIN
                ProjectLanguage.JAVA -> ProjectTemplateContribution.LANGUAGE_JAVA
            }
            val dsl = if (request.useKotlinDsl) ProjectTemplateContribution.DSL_KTS else ProjectTemplateContribution.DSL_GROOVY
            return listOf("common", language, dsl, "$language-$dsl")
        }

        /** Werte der Platzhalter. */
        fun placeholders(request: ProjectRequest): Map<String, String> = mapOf(
            "projectName" to request.projectName,
            "packageName" to request.packageName,
            "packagePath" to request.packageName.replace('.', '/'),
            // JNI-Symbolname (`Java_<packageJni>_Klasse_methode`): `_` → `_1`, `.` → `_`.
            "packageJni" to request.packageName.replace("_", "_1").replace('.', '_'),
            "minSdk" to request.minSdk.toString(),
            "targetSdk" to (request.targetSdk.takeIf { it > 0 } ?: ProjectRequest.DEFAULT_TARGET_SDK).toString(),
            "versionCode" to request.versionCode.toString(),
            "versionName" to request.versionName,
            "dartName" to dartName(request.projectName),
            // Flutter `--org`: Paketname ohne letzten Teil (com.example.app → com.example)
            "org" to request.packageName.substringBeforeLast('.', request.packageName).ifBlank { "com.example" }
        )

        /** Dart-Paketname aus dem Projektnamen: klein, nur `a-z0-9_`, beginnt mit einem Buchstaben. */
        fun dartName(projectName: String): String {
            val base = projectName.trim()
                .replace(Regex("([a-z])([A-Z])"), "$1_$2")
                .lowercase()
                .replace(DART_INVALID, "_")
                .trim('_')
            return when {
                base.isEmpty() -> "app"
                base.first().isLetter() -> base
                else -> "app_$base"
            }
        }

        /**
         * Ersetzt bekannte `{{…}}`-Platzhalter; unbekannte bleiben stehen. Dreifach geklammert (`{{{packageName}}}`)
         * bleibt der Platzhalter als `{{packageName}}` erhalten – für Vorlagen, die selbst Vorlagen erzeugen.
         */
        fun substitute(text: String, values: Map<String, String>): String =
            PLACEHOLDER.replace(text) { m ->
                val (open, name, close) = m.destructured
                if (open.isNotEmpty() && close.isNotEmpty()) "{{$name}}" else open + (values[name] ?: "{{$name}}") + close
            }

        // Text = gültiges UTF-8 ohne NUL-Byte; alles andere wird unverändert kopiert.
        private fun decodeUtf8(bytes: ByteArray): String? {
            if (bytes.any { it.toInt() == 0 }) return null
            return try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            } catch (_: CharacterCodingException) {
                null
            }
        }
    }
}
