/**
 * Modul: :code-plugins:code-runner
 *
 * Befehle je Dateiendung und Platzhalter ($file, $dir, $name, $nameNoExt) – reine Logik (RunnersTest).
 */
package com.codeforge.plugin.coderunner

import java.io.File

object Runners {
    private const val TMP = "\${TMPDIR:-/tmp}"

    /** Standardbefehle; `$file` usw. werden ersetzt und für die Shell gequotet. */
    val DEFAULTS: Map<String, String> = mapOf(
        "py" to "python3 \$file",
        "js" to "node \$file",
        "mjs" to "node \$file",
        "ts" to "npx --yes tsx \$file",
        "kts" to "kotlinc -script \$file",
        "kt" to "kotlinc \$file -include-runtime -d $TMP/\$nameNoExt.jar && java -jar $TMP/\$nameNoExt.jar",
        "java" to "java \$file",
        "c" to "clang \$file -o $TMP/\$nameNoExt && $TMP/\$nameNoExt",
        "cpp" to "clang++ -std=c++20 \$file -o $TMP/\$nameNoExt && $TMP/\$nameNoExt",
        "cc" to "clang++ -std=c++20 \$file -o $TMP/\$nameNoExt && $TMP/\$nameNoExt",
        "go" to "go run \$file",
        "rs" to "rustc \$file -o $TMP/\$nameNoExt && $TMP/\$nameNoExt",
        "dart" to "dart run \$file",
        "sh" to "bash \$file",
        "bash" to "bash \$file",
        "zsh" to "zsh \$file",
        "fish" to "fish \$file",
        "lua" to "lua \$file",
        "php" to "php \$file",
        "rb" to "ruby \$file",
        "pl" to "perl \$file",
        "r" to "Rscript \$file",
        "swift" to "swift \$file",
        "groovy" to "groovy \$file",
        "scala" to "scala \$file",
        "nim" to "nim c -r --hints:off \$file",
        "zig" to "zig run \$file",
        "jl" to "julia \$file",
        "ex" to "elixir \$file",
        "exs" to "elixir \$file",
        "clj" to "clojure \$file",
        "hs" to "runghc \$file",
        "ml" to "ocaml \$file",
        "awk" to "awk -f \$file",
        "sql" to "sqlite3 :memory: < \$file",
        "ps1" to "pwsh -File \$file",
    )

    /** Liest „endung=befehl; endung2=befehl2“ (Semikolon oder Zeilenumbruch getrennt). */
    fun parseOverrides(text: String): Map<String, String> = text.split(';', '\n')
        .map { it.trim() }
        .filter { '=' in it }
        .associate { it.substringBefore('=').trim().removePrefix(".").lowercase() to it.substringAfter('=').trim() }
        .filter { it.key.isNotEmpty() && it.value.isNotEmpty() }

    /** Shell-Zeile für [path] oder `null`, wenn die Endung unbekannt ist. Startet im Ordner der Datei. */
    fun commandFor(path: String, overrides: Map<String, String> = emptyMap()): String? {
        val f = File(path)
        val ext = f.extension.lowercase()
        val template = overrides[ext] ?: DEFAULTS[ext] ?: return null
        val dir = f.absoluteFile.parent ?: "."
        val cmd = template
            .replace("\$nameNoExt", quote(f.nameWithoutExtension))
            .replace("\$name", quote(f.name))
            .replace("\$dir", quote(dir))
            .replace("\$file", quote(f.absolutePath))
        return "cd ${quote(dir)} && $cmd"
    }

    /** In einfache Anführungszeichen setzen. */
    fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
