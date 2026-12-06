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

    // Bau im gemeinsamen Speicher: Quelle in einen privaten Arbeitsordner spiegeln (Caches build/, .dart_tool/ und
    // android/.gradle bleiben dort), bauen, Ergebnisse zurückkopieren.
    private val MIRROR_BUILD = """
        src=${'$'}(pwd -P)
        case "${'$'}1:${'$'}src" in
          build:/storage/*|build:/sdcard/*|build:/mnt/*)
            work="${'$'}HOME/.cache/codeforge/flutter-build/${'$'}(printf '%s' "${'$'}src" | md5sum | cut -c1-12)"
            echo "> Projekt im gemeinsamen Speicher (ohne Ausführrechte) – baue in ${'$'}work"
            mkdir -p "${'$'}work"
            find "${'$'}work" -mindepth 1 -maxdepth 1 ! -name build ! -name .dart_tool ! -name android -exec rm -rf {} +
            [ -d "${'$'}work/android" ] && find "${'$'}work/android" -mindepth 1 -maxdepth 1 ! -name .gradle -exec rm -rf {} +
            tar -C "${'$'}src" --exclude=./build --exclude=./.dart_tool --exclude=./android/.gradle --exclude=./.git -cf - .               | tar -C "${'$'}work" -xf - || exit 1
            chmod +x "${'$'}work/android/gradlew" 2>/dev/null
            cd "${'$'}work" || exit 1
            cf_flutter "${'$'}@"; rc=${'$'}?
            if [ -d "${'$'}work/build/app/outputs" ]; then
              mkdir -p "${'$'}src/build/app" && rm -rf "${'$'}src/build/app/outputs" && cp -r "${'$'}work/build/app/outputs" "${'$'}src/build/app/"
              echo "> Ergebnisse nach ${'$'}src/build/app/outputs kopiert"
            fi
            exit ${'$'}rc ;;
        esac

    """.trimIndent() + "\n"

    // `flutter build` ruft Gradle sonst mit `-q` auf und zeigt minutenlang nichts (die Zeile „Running Gradle task …“
    // endet erst nach dem Build). Mit `-v` kommt die Gradle-Ausgabe zeilenweise; der Filter entfernt die
    // Zeitstempel und lässt nur Tasks, Fehler, Warnungen und Downloads durch – nach einem Fehler alles.
    // `flutter build apk` baut ohne Angabe für arm, arm64 und x64 – auf dem Telefon dreifache Zeit und eine sehr große
    // APK. Ohne eigenes `--target-platform`/`--split-per-abi` wird nur für die Architektur des Geräts gebaut.
    // Nach dem Build: Größe der APKs und ihre größten Einträge (zeigt sofort, was den Platz belegt).
    private val FLUTTER_FN = """
        cf_abi() {
          case "${'$'}(uname -m)" in
            aarch64|arm64) echo android-arm64 ;;
            armv7*|armv8l|arm) echo android-arm ;;
            x86_64) echo android-x64 ;;
            *) echo android-arm64 ;;
          esac
        }
        cf_apk_report() {
          for apk in build/app/outputs/flutter-apk/*.apk; do
            [ -f "${'$'}apk" ] || continue
            echo "> ${'$'}apk: ${'$'}(du -h "${'$'}apk" | cut -f1)"
            unzip -l "${'$'}apk" 2>/dev/null | awk 'NF>=4 && ${'$'}1 ~ /^[0-9]+${'$'}/ {print}' | sort -rn | head -5 |
              awk '{ printf "    %8.1f MB  %s\n", ${'$'}1/1048576, ${'$'}4 }'
          done
        }
        cf_flutter() {
          case "${'$'}1" in build) ;; *) flutter "${'$'}@"; return ${'$'}? ;; esac
          case " ${'$'}* " in
            *" --target-platform"*|*" --split-per-abi "*) ;;
            " build apk "*|" build appbundle "*) set -- "${'$'}@" --target-platform "${'$'}(cf_abi)"
              echo "> nur für ${'$'}(cf_abi) (Architektur des Geräts; andere mit --target-platform)" ;;
          esac
          flutter -v "${'$'}@" 2>&1 | awk '
            { line = ${'$'}0; traced = sub(/^\[[ +0-9a-z.]*\] /, "", line) }
            !traced { print line; fflush(); next }
            fail || line ~ /^> Task |^BUILD |FAILURE|What went wrong|^\* |[Ee]rror|[Ee]xception|^e: |^w: |[Ww]arning:|Running Gradle task|Built build|Downloading / { print line; fflush() }
            line ~ /FAILURE|What went wrong/ { fail = 1 }'
          rc=${'$'}{PIPESTATUS[0]}
          [ "${'$'}rc" = 0 ] && [ "${'$'}2" = apk ] && cf_apk_report
          return ${'$'}rc
        }

    """.trimIndent() + "\n"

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
     * `flutter build` im gemeinsamen Speicher (`/storage/…`, ohne Ausführrechte – `android/gradlew` lässt sich dort nicht
     * starten) läuft in einer Kopie unter `$HOME/.cache/codeforge/flutter-build/`; die Ergebnisse (`build/app/outputs`)
     * kommen danach ins Projekt zurück.
     */
    fun script(root: File, args: List<String>): String {
        val createArgs = createArgs(File(root, CREATE_ARGS).takeIf { it.isFile }?.readText().orEmpty())
        val quoted = args.joinToString(" ") { quote(it) }
        return buildString {
            appendLine("command -v flutter >/dev/null 2>&1 || { echo 'Flutter ist nicht installiert: Store → Flutter SDK installieren'; exit 127; }")
            appendLine("export CI=true FLUTTER_SUPPRESS_ANALYTICS=true")
            appendLine("if [ ! -d android ]; then echo '> flutter create --platforms=android .'; flutter create --platforms=android $createArgs . || exit \$?; fi")
            appendLine("set -- $quoted")
            appendLine("echo \"> flutter \$*\"")
            append(FLUTTER_FN)
            append(MIRROR_BUILD)
            append("cf_flutter \"\$@\"; exit \$?")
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
