/**
 * Modul: :libs:terminal-engine
 * @author Thomas Schmid
 */
package com.codeforge.libs.terminal_engine

import java.io.File
import java.util.Properties

/** Gewähltes aapt2 für einen Build: Binary, build-tools-Version und Begründung (für das Build-Log). */
data class Aapt2Choice(val aapt2: File, val version: String, val reason: String)

/**
 * Wählt das aapt2 für Gradle-Builds auf dem Gerät. Das Android-Gradle-Plugin lädt sonst ein x86-aapt2 von Google
 * Maven (läuft auf ARM nicht) oder sucht `build-tools/<Standardversion>/aapt2`, das nicht installiert ist.
 *
 * Reihenfolge: gewünschte Version des Projekts (`buildToolsVersion`, sonst `compileSdk`) → 1. gleiche Version,
 * 2. gleiche Hauptversion (höchste), 3. höchste installierte Version. Reines Kotlin; das Init-Skript
 * `codeforge-aapt2.init.gradle.kts` (Asset) folgt derselben Logik.
 */
object Aapt2Resolver {
    /** Gradle-Property, über die AGP ein eigenes aapt2 verwendet. */
    const val PROPERTY = "android.aapt2FromMavenOverride"

    /** Werkzeuge in `build-tools/<version>/`, die ausführbar sein müssen. */
    val BUILD_TOOLS_BINARIES = listOf("aapt2", "aapt", "aidl", "zipalign", "apksigner", "d8", "dexdump", "split-select")

    private val NUMBER = Regex("""\d+""")
    private val BUILD_TOOLS_PATTERNS = listOf(
        Regex("""buildToolsVersion\s*(?:=\s*)?\(?\s*["']([0-9][0-9.]*)["']"""),
        Regex("""(?m)^\s*[\w-]*build-?[Tt]ools[\w-]*\s*=\s*["']([0-9][0-9.]*)["']"""),
    )
    private val COMPILE_SDK_PATTERNS = listOf(
        Regex("""compileSdk(?:Version)?\s*(?:=\s*)?\(?\s*["']?(?:android-)?(\d+)"""),
        Regex("""(?m)^\s*[\w-]*compile-?[Ss]dk[\w-]*\s*=\s*["']?(\d+)"""),
    )
    private val LINE_COMMENT = Regex("""(?m)//.*$|^\s*#.*$""")
    private val BLOCK_COMMENT = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)
    private const val BUILD_LOGIC_DEPTH = 6

    /** Vergleicht Versionen numerisch je Abschnitt (`37.0.3` > `37.0.0` > `36.1`). */
    val versionComparator: Comparator<String> = Comparator { a, b ->
        val pa = parts(a)
        val pb = parts(b)
        val diffs = (0 until maxOf(pa.size, pb.size)).map { pa.getOrElse(it) { 0 }.compareTo(pb.getOrElse(it) { 0 }) }
        diffs.firstOrNull { it != 0 } ?: 0
    }

    /** Hauptversion (`37.0.3` → 37). */
    fun major(version: String): Int? = parts(version).firstOrNull()

    /**
     * Installierte build-tools unter [sdkRoot] mit ausführbarem aapt2, höchste Version zuerst. Fehlende
     * Ausführungsrechte der Werkzeuge ([BUILD_TOOLS_BINARIES]) werden dabei ergänzt.
     */
    fun installed(sdkRoot: File): List<Pair<String, File>> =
        File(sdkRoot, "build-tools").listFiles().orEmpty()
            .filter { it.isDirectory }
            .onEach(::makeExecutable)
            .map { it.name to File(it, "aapt2") }
            .filter { (_, aapt2) -> aapt2.exists() && aapt2.canExecute() }
            .sortedWith { a, b -> versionComparator.compare(b.first, a.first) }

    /** Setzt die Ausführungsrechte der Werkzeuge eines build-tools-Ordners. */
    fun makeExecutable(buildToolsDir: File) {
        BUILD_TOOLS_BINARIES.map { File(buildToolsDir, it) }
            .filter { it.isFile && !it.canExecute() }
            .forEach { it.setExecutable(true, false) }
    }

    /**
     * Gewünschte Version des Projekts in [projectRoot]: `buildToolsVersion` (genau, `true`) aus Build-Dateien,
     * Versionskatalog oder build-logic; sonst `compileSdk` (Hauptversion, `false`); `null`, wenn nichts gefunden.
     */
    fun requested(projectRoot: File): Pair<String, Boolean>? {
        val texts = buildFiles(projectRoot).mapNotNull { f -> runCatching { stripComments(f.readText()) }.getOrNull() }
        firstMatch(texts, BUILD_TOOLS_PATTERNS)?.let { return it to true }
        return firstMatch(texts, COMPILE_SDK_PATTERNS)?.let { it to false }
    }

    /** Wählt aus [installed] (höchste zuerst) passend zu [requested]. */
    fun choose(installed: List<Pair<String, File>>, requested: Pair<String, Boolean>?): Aapt2Choice? {
        val highest = installed.firstOrNull() ?: return null
        if (requested == null) return Aapt2Choice(highest.second, highest.first, "höchste installierte Version")
        val (version, exact) = requested
        val same = installed.firstOrNull { exact && versionComparator.compare(it.first, version) == 0 }
        val sameMajor = installed.firstOrNull { major(it.first) == major(version) }
        return when {
            same != null -> Aapt2Choice(same.second, same.first, "gleiche Version $version")
            sameMajor != null -> Aapt2Choice(sameMajor.second, sameMajor.first, "gleiche Hauptversion ${major(version)} (angefragt $version)")
            else -> Aapt2Choice(highest.second, highest.first, "höchste installierte Version (angefragt $version nicht installiert)")
        }
    }

    /** Wahl für das Projekt [projectRoot] mit dem SDK [sdkRoot] (`local.properties` → `sdk.dir` hat Vorrang). */
    fun resolve(projectRoot: File, sdkRoot: File): Aapt2Choice? {
        val local = readProperties(File(projectRoot, "local.properties")).getProperty("sdk.dir")?.let(::File)
        val sdk = local?.takeIf { File(it, "build-tools").isDirectory } ?: sdkRoot
        return choose(installed(sdk), requested(projectRoot))
    }

    /**
     * Ob der Nutzer die Property selbst gesetzt hat: `gradle.properties` des Projekts oder von [gradleUserHome]
     * (ohne die von CodeForge gepflegte Zeile, siehe [GradleAapt2Setup]).
     */
    fun userDefined(projectRoot: File, gradleUserHome: File): Boolean =
        readProperties(File(projectRoot, "gradle.properties")).containsKey(PROPERTY) ||
            GradleAapt2Setup.userOwnsProperty(File(gradleUserHome, "gradle.properties").takeIf { it.isFile }?.readText())

    private fun parts(version: String): List<Int> = NUMBER.findAll(version).map { it.value.toIntOrNull() ?: 0 }.toList()

    private fun firstMatch(texts: List<String>, patterns: List<Regex>): String? =
        texts.firstNotNullOfOrNull { t -> patterns.firstNotNullOfOrNull { it.find(t)?.groupValues?.get(1) } }

    private fun stripComments(text: String): String = text.replace(BLOCK_COMMENT, "").replace(LINE_COMMENT, "")

    // Wurzel und Module (eine Ebene) mit build.gradle[.kts], Versionskatalog, build-logic.
    private fun buildFiles(root: File): List<File> {
        val modules = root.listFiles().orEmpty().filter { it.isDirectory && !it.name.startsWith(".") && it.name != "build" }
        val scripts = (listOf(root) + modules).flatMap { listOf(File(it, "build.gradle.kts"), File(it, "build.gradle")) }
        val logicDir = File(root, "build-logic")
        val buildLogic = if (logicDir.isDirectory) {
            logicDir.walkTopDown()
                .maxDepth(BUILD_LOGIC_DEPTH)
                .filter { it.isFile && (it.name.endsWith(".gradle.kts") || it.name.endsWith(".gradle") || it.name.endsWith(".kt")) }
                .toList()
        } else {
            emptyList()
        }
        return (scripts + File(root, "gradle/libs.versions.toml") + buildLogic).filter { it.isFile }
    }

    private fun readProperties(file: File): Properties = Properties().also { p ->
        if (file.isFile) runCatching { file.inputStream().use { p.load(it) } }
    }
}
