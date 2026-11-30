/**
 * Modul: :libs:gradle-tooling-bridge
 * @author Thomas Schmid
 */
package com.codeforge.libs.gradle_tooling_bridge

import java.io.File

/**
 * Flutter-Projekte (`pubspec.yaml` ohne `gradlew` im Wurzelordner): Gradle-Tasks der Oberfläche werden auf
 * `flutter`-Befehle abgebildet, damit Start-Knopf, Varianten und Task-Liste auch hier funktionieren.
 */
object FlutterCommand {
    private const val PUBSPEC = "pubspec.yaml"
    private const val CREATE_ARGS = ".codeforge/flutter-create"
    private val ASSEMBLE = Regex("""^(?::app)?:?assemble([A-Z]\w*)$""")
    private val BUILD_TYPES = listOf("Debug", "Release", "Profile")
    private val SAFE_ARG = Regex("""[A-Za-z0-9._=:/@+-]+""")
    private val ORG = Regex("""[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)*""")
    private val DART_NAME = Regex("""[a-z][a-z0-9_]*""")

    /** Ob [root] ein Flutter-Projekt ohne eigenen Gradle-Wrapper ist. */
    fun isFlutterProject(root: File): Boolean = File(root, PUBSPEC).isFile && !File(root, "gradlew").exists()

    /**
     * Flutter-Argumente für einen Task der Oberfläche: `assembleDebug` → `build apk --debug`,
     * `assembleFreeRelease` → `build apk --flavor free --release`, Task-Liste/Sync → `pub get`, `clean` → `clean`,
     * `flutter …` → unverändert. Unbekanntes geht als Flutter-Befehl durch (z. B. `test`, `analyze`, `doctor`).
     */
    fun argsFor(task: String): List<String> {
        val parts = task.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = parts.firstOrNull()
        val assemble = first?.let { ASSEMBLE.find(it)?.groupValues?.get(1) }
        return when {
            first == null -> listOf("build", "apk", "--debug")
            first == "flutter" -> parts.drop(1)
            assemble != null -> buildApk(assemble)
            first == "tasks" || first == "help" -> listOf("pub", "get")
            first == "test" || first == "testDebugUnitTest" -> listOf("test")
            first == "lint" -> listOf("analyze")
            else -> parts
        }
    }

    private fun buildApk(variant: String): List<String> {
        val type = BUILD_TYPES.firstOrNull { variant.endsWith(it) } ?: "Debug"
        val flavor = variant.removeSuffix(type).replaceFirstChar(Char::lowercaseChar)
        return buildList {
            addAll(listOf("build", "apk"))
            if (flavor.isNotEmpty()) addAll(listOf("--flavor", flavor))
            add("--" + type.lowercase())
        }
    }

    /**
     * Shell-Skript für `bash -c`: prüft, ob `flutter` installiert ist, legt beim ersten Mal `android/` per
     * `flutter create --platforms=android .` an (Argumente aus `.codeforge/flutter-create`) und führt [args] aus.
     */
    fun script(root: File, args: List<String>): String {
        val createArgs = createArgs(File(root, CREATE_ARGS).takeIf { it.isFile }?.readText().orEmpty())
        val quoted = args.joinToString(" ") { quote(it) }
        return buildString {
            appendLine("command -v flutter >/dev/null 2>&1 || { echo 'Flutter ist nicht installiert: SDK-Manager → Flutter & Rust → flutter;… installieren'; exit 127; }")
            appendLine("export CI=true FLUTTER_SUPPRESS_ANALYTICS=true")
            appendLine("if [ ! -d android ]; then echo '> flutter create --platforms=android .'; flutter create --platforms=android $createArgs . || exit \$?; fi")
            appendLine("echo '> flutter $quoted'")
            append("exec flutter $quoted")
        }
    }

    // Nur `--org <a.b.c>` und `--project-name <name>` aus der Datei (sonst nichts – sie liegt im Projekt).
    private fun createArgs(text: String): String {
        val tokens = text.trim().split(Regex("\\s+"))
        return tokens.zipWithNext().filter { (key, value) ->
            (key == "--org" && ORG.matches(value)) || (key == "--project-name" && DART_NAME.matches(value))
        }.joinToString(" ") { (key, value) -> "$key $value" }
    }

    private fun quote(s: String): String = if (SAFE_ARG.matches(s)) s else "'" + s.replace("'", "'\\''") + "'"
}
