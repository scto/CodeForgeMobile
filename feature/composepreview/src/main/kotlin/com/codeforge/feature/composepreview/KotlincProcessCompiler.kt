/**
 * Modul: :feature:composepreview
 * @author Thomas Schmid
 */
package com.codeforge.feature.composepreview

import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/** Kompiliert Vorschau-Code mit `kotlinc` als eigenem Prozess. */
@Singleton
internal open class KotlincProcessCompiler @Inject constructor() : PreviewCompiling {

    /** Zeitlimit in ms. */
    var timeoutMillis: Long = 120_000L
    /** Warmen Compiler-Daemon nutzen (Fallback auf Einzelprozess bei jedem Problem). */
    var useDaemon: Boolean = true
    private val daemon = KotlincDaemon.shared

    /** Maximaler Heap des Prozesses. */
    var maxHeapMemory: String = "768m"

    /** Gespeicherte Compiler-Umgebung der letzten Vorschau (für das Vorwärmen). */
    internal open val warmupStore: KotlincWarmupStore get() = KotlincWarmupStore.shared

    /**
     * Startet den Daemon und kompiliert einmal eine kleine Compose-Datei mit dem Klassenpfad der letzten Vorschau
     * (plus D8). Die teure erste Kompilierung (Klassen laden, JIT, JARs indizieren) passiert so im Hintergrund statt
     * beim ersten Tastendruck. Ohne gespeicherte Umgebung wird nur der Prozess gestartet.
     */
    override suspend fun prewarm() {
        if (!useDaemon) return
        val kotlincBin = resolveKotlincBinary() ?: return
        val libDir = File(kotlincBin.parentFile?.parentFile, "lib")
        if (!File(libDir, KOTLIN_COMPILER_JAR).isFile || !daemon.prewarm(libDir) || daemon.isWarm) return
        val profile = warmupStore.load()?.takeIf { p -> KotlincWarmup.isUsable(p) { File(it).exists() } } ?: return
        withContext(Dispatchers.IO) {
            val work = File(System.getProperty("java.io.tmpdir") ?: return@withContext, "cf-kotlinc-warmup")
            runCatching {
                work.deleteRecursively()
                val stub = File(work, KotlincWarmup.STUB_FILE).apply { parentFile?.mkdirs(); writeText(KotlincWarmup.STUB_SOURCE) }
                val classes = File(work, "classes")
                val args = buildCommandLine(kotlincBin, File(profile.pluginJar), profile.classpath, listOf(stub), classes).drop(1)
                val run = daemon.run(libDir, args, timeoutMillis)
                val classFiles = classes.classFiles()
                val d8 = profile.d8Jar?.let(::File)?.takeIf { it.isFile }
                if (run?.exitCode == 0 && d8 != null && classFiles.isNotEmpty()) {
                    val dexArgs = listOf("--min-api", "26", "--debug", "--output", File(work, "dex").apply { mkdirs() }.absolutePath) +
                        classFiles.map { it.absolutePath }
                    daemon.dex(libDir, d8, dexArgs, timeoutMillis)
                }
            }
            work.deleteRecursively()
        }
    }

    override suspend fun compile(
        sourceFiles: List<File>,
        outputDir: File,
        runtimeClasspathJars: List<File>,
        androidPlatformJar: File
    ): CompileResult = withContext(Dispatchers.IO) {
        val kotlincBin = resolveKotlincBinary()
        val pluginJar = resolveComposePluginJar()

        if (kotlincBin == null || pluginJar == null) {
            return@withContext CompileResult(
                success = false,
                outputDir = outputDir,
                errorMessages = listOf(Res.string(R.string.composepreview_kotlin_compiler_fehlt))
            )
        }

        outputDir.mkdirs()

        val fullClasspath = buildList {
            addAll(runtimeClasspathJars)
            add(androidPlatformJar)
            val hasStdlib = runtimeClasspathJars.any { it.name.contains("kotlin-stdlib") }
            if (!hasStdlib) {
                resolveKotlinStdlibJar()?.let { add(it) }
            }
        }.joinToString(File.pathSeparator) { it.absolutePath }

        val command = buildCommandLine(
            kotlincBin = kotlincBin,
            pluginJar = pluginJar,
            classpath = fullClasspath,
            sourceFiles = sourceFiles,
            outputDir = outputDir
        )

        // Schneller Weg: warmer Daemon. Nur wenn die Compiler-JARs neben dem Binary liegen; sonst/bei Fehlern Einzelprozess.
        val libDir = File(kotlincBin.parentFile?.parentFile, "lib")
        if (useDaemon && File(libDir, KOTLIN_COMPILER_JAR).isFile) {
            warmupStore.rememberCompile(fullClasspath, pluginJar.absolutePath)
            val daemonRun = daemon.run(libDir, command.drop(1), timeoutMillis)
            if (daemonRun == null) {
                runCatching { android.util.Log.w("CFPreviewPerf", "kotlinc-Daemon nicht verfügbar, nutze Einzelprozess") }
            }
            daemonRun?.let { run ->
                val classFiles = outputDir.classFiles()
                val ok = run.exitCode == 0 && classFiles.isNotEmpty()
                return@withContext CompileResult(
                    success = ok,
                    outputDir = outputDir,
                    errorMessages = if (ok) emptyList() else KotlincOutputParser.parseErrors(run.output)
                )
            }
        }

        val workingDirectory = sourceFiles.firstOrNull()?.parentFile ?: File(TermuxEnvironment.home)
        val env = TermuxEnvironment.environment().toMutableMap().apply {
            put("JAVA_OPTS", "-Xmx$maxHeapMemory -Djansi.passthrough=true $SHORT_RUN_JVM_FLAGS")
            put("JAVA_TOOL_OPTIONS", "")
        }

        val processBuilder = ProcessBuilder(command)
            .directory(workingDirectory)
            .redirectErrorStream(true)

        processBuilder.environment().clear()
        processBuilder.environment().putAll(env)

        val process = try {
            processBuilder.start()
        } catch (e: Exception) {
            return@withContext CompileResult(
                success = false,
                outputDir = outputDir,
                errorMessages = listOf(
                    e.message ?: Res.string(R.string.composepreview_kotlin_compiler_fehlt)
                )
            )
        }

        val outputDeferred = async(Dispatchers.IO) {
            process.inputStream.bufferedReader().use { it.readText() }
        }

        // Bricht die Coroutine ab (z. B. neuer Tastendruck), muss auch der Prozess sterben: sonst läuft die JVM weiter.
        val completed = try {
            kotlinx.coroutines.runInterruptible(Dispatchers.IO) {
                process.waitFor(timeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            process.destroyForcibly()
            outputDeferred.cancel()
            throw e
        }

        if (!completed) {
            process.destroyForcibly()
            outputDeferred.cancel()
            return@withContext CompileResult(
                success = false,
                outputDir = outputDir,
                errorMessages = listOf("Compilation timed out after ${timeoutMillis / 1000}s")
            )
        }

        val rawOutput = outputDeferred.await()
        val exitCode = process.exitValue()

        val classFiles = outputDir.classFiles()
        val success = exitCode == 0 && classFiles.isNotEmpty()

        val errorMessages = if (!success) {
            KotlincOutputParser.parseErrors(rawOutput)
        } else {
            emptyList()
        }

        CompileResult(
            success = success,
            outputDir = outputDir,
            errorMessages = errorMessages
        )
    }

    override suspend fun compile(
        sourceFile: File,
        outputDir: File,
        runtimeClasspathJars: List<File>,
        androidPlatformJar: File
    ): CompileResult = compile(
        sourceFiles = listOf(sourceFile),
        outputDir = outputDir,
        runtimeClasspathJars = runtimeClasspathJars,
        androidPlatformJar = androidPlatformJar
    )

    /** Baut die Kommandozeile. */
    internal fun buildCommandLine(
        kotlincBin: File,
        pluginJar: File,
        classpath: String,
        sourceFiles: List<File>,
        outputDir: File
    ): List<String> = buildList {
        add(kotlincBin.absolutePath)
        add("-no-stdlib")
        add("-no-reflect")
        // Compose ab 1.12 (BOM 2026.08) ist mit JVM-Ziel 11 gebaut; kotlinc nimmt sonst 1.8 und kann Inline-Funktionen
        // daraus nicht einbetten („cannot inline bytecode built with JVM target 11 …“).
        add("-jvm-target")
        add(JVM_TARGET)
        // Vorschau braucht keine Laufzeitprüfungen und keine Warnungen: weniger Bytecode, weniger Ausgabe.
        add("-nowarn")
        add("-Xno-call-assertions")
        add("-Xno-param-assertions")
        add("-Xno-receiver-assertions")
        add("-Xplugin=${pluginJar.absolutePath}")
        add("-classpath")
        add(classpath)
        sourceFiles.forEach { add(it.absolutePath) }
        add("-d")
        add(outputDir.absolutePath)
    }

    /** Baut die Kommandozeile (mit zusätzlichen Pfaden). */
    internal fun buildCommandLine(
        kotlincBin: File,
        pluginJar: File,
        classpath: String,
        sourceFile: File,
        outputDir: File
    ): List<String> = buildCommandLine(
        kotlincBin = kotlincBin,
        pluginJar = pluginJar,
        classpath = classpath,
        sourceFiles = listOf(sourceFile),
        outputDir = outputDir
    )

    /** Pfad zu `kotlinc` oder `null`. */
    internal open fun resolveKotlincBinary(): File? {
        val candidates = listOf(
            File(TermuxEnvironment.prefix, "opt/kotlin/bin/kotlinc"),
            File(TermuxEnvironment.prefix, "bin/kotlinc")
        )
        return candidates.firstOrNull { it.isFile && it.canExecute() }
    }

    /** Pfad zum Compose-Compiler-Plugin oder `null`. */
    internal open fun resolveComposePluginJar(): File? {
        val candidates = listOf(
            File(TermuxEnvironment.prefix, "opt/kotlin/lib/compose-compiler-plugin.jar"),
            File(TermuxEnvironment.prefix, "lib/compose-compiler-plugin.jar")
        )
        return candidates.firstOrNull { it.isFile }
    }

    /** Pfad zur Kotlin-Stdlib oder `null`. */
    internal open fun resolveKotlinStdlibJar(): File? {
        val candidates = listOf(
            File(TermuxEnvironment.prefix, "opt/kotlin/lib/kotlin-stdlib.jar"),
            File(TermuxEnvironment.prefix, "lib/kotlin-stdlib.jar")
        )
        return candidates.firstOrNull { it.isFile }
    }
}

/** Liest Fehler aus der Ausgabe von `kotlinc`. */
internal object KotlincOutputParser {
    private val UNRESOLVED = Regex("""unresolved reference:?\s*['"]?([A-Za-z_][A-Za-z0-9_]*)['"]?""")
    private const val MAX_SHOWN = 12
    private const val MAX_NAMES = 6


    private val LINE_ERROR_REGEX = Regex("""^(.*?\.kt):(\d+):(\d+):\s*error:\s*(.*)$""", RegexOption.MULTILINE)
    private val R_REFERENCE_REGEX = Regex("""\bunresolved reference:?\s*['"]?R['"]?|\bunresolved reference:?\s*['"]?(?:string|drawable|color|layout|id)['"]?""")

    /**
     * Viele gleiche „unresolved reference“-Fehler zu einer Zeile zusammenfassen: Name und Anzahl, die häufigsten zuerst,
     * dazu der Hinweis aus [hint] (Typen aus anderen Modulen oder generiertem Code). Danach höchstens [MAX_SHOWN]
     * übrige Fehler und die Zahl der ausgelassenen.
     */
    fun summarize(errors: List<String>, hint: (names: String) -> String): List<String> {
        val unresolved = errors.mapNotNull { e -> UNRESOLVED.find(e)?.groupValues?.get(1) }
        if (unresolved.size < MAX_SHOWN) return errors
        val names = unresolved.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        val label = names.take(MAX_NAMES).joinToString { "${it.key} (${it.value}×)" } +
            if (names.size > MAX_NAMES) ", …" else ""
        val others = errors.filter { UNRESOLVED.find(it) == null }
        val shown = others.take(MAX_SHOWN)
        val rest = others.size - shown.size
        return listOf(hint(label)) + shown + if (rest > 0) listOf("… +$rest") else emptyList()
    }

    /** Fehlermeldungen aus der Ausgabe. */
    fun parseErrors(output: String): List<String> {
        val lineErrors = LINE_ERROR_REGEX.findAll(output).map { match ->
            val (file, line, col, msg) = match.destructured
            val fileName = File(file).name
            val resourceNote = if (R_REFERENCE_REGEX.containsMatchIn(msg)) {
                val str = try {
                    Res.string(R.string.composepreview_ressource_nicht_verfuegbar, "R.*")
                } catch (_: Exception) {
                    null
                }
                if (str != null && !str.startsWith("@string/")) " ($str)" else " (R.*: Resource is not available in isolated preview)"
            } else ""
            "$fileName:$line:$col $msg$resourceNote"
        }.toList()

        if (lineErrors.isNotEmpty()) return lineErrors

        val meaningfulLines = output.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("Picked up") &&
                    !line.startsWith("Failed to load native library") &&
                    !line.startsWith("java.lang.UnsatisfiedLinkError") &&
                    !line.startsWith("dlopen failed") &&
                    !line.startsWith("WARNING:")
            }

        return if (meaningfulLines.isNotEmpty()) {
            meaningfulLines
        } else if (output.isNotBlank()) {
            listOf(output.trim())
        } else {
            listOf("Unknown compilation error (exit code != 0)")
        }
    }
}

/**
 * Kurzläufer-Profil für die JVM von `kotlinc`/`d8`: nur C1 (schnellerer Start), Serial-GC (keine GC-Threads),
 * kein Perf-Data-Mapping, Class-Data-Sharing wo vorhanden.
 */
/** JVM-Ziel für Vorschau-Code (muss ≥ dem der Compose-Bibliotheken sein). */
internal const val JVM_TARGET = "11"

/** Alle `.class`-Dateien unter diesem Verzeichnis. */
internal fun File.classFiles(): List<File> = walkTopDown().filter { it.extension == "class" }.toList()

/** Kennzeichen einer vollständigen Kotlin-Distribution im lib-Verzeichnis. */
internal const val KOTLIN_COMPILER_JAR = "kotlin-compiler.jar"

internal const val SHORT_RUN_JVM_FLAGS = "-XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:-UsePerfData -Xshare:auto"
