// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import com.codeforge.feature.composepreview.gradle.GradlePreviewModule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File

/**
 * Startbeschreibung des Vorschau-Daemons (`build/compose-previews/daemon-launch.json`), geschrieben von der
 * Gradle-Aufgabe `composePreviewDaemonStart` des compose-ai-tools-Plugins (Schema 2). Nur Gradle kann Klassenpfad,
 * JVM-Argumente und Systemeigenschaften des Robolectric-Renderers auflösen; danach startet die App die JVM direkt.
 */
data class DaemonLaunchDescriptor(
    val modulePath: String,
    val enabled: Boolean,
    val mainClass: String,
    val javaLauncher: String?,
    val classpath: List<String>,
    val jvmArgs: List<String>,
    val systemProperties: Map<String, String>,
    val workingDirectory: String,
    val manifestPath: String,
    /** Quellverzeichnisse der Variante (für `compileSources`). */
    val sourceDirs: List<String>,
    /** Build-Skripte/Kataloge, deren Änderung den Klassenpfad ändert. */
    val buildFiles: List<String>,
    /** In-Prozess-Kompilierung (Build Tools API) möglich; sonst kompiliert Gradle. */
    val inProcessCompile: Boolean
) {
    companion object {
        /** Unterstützte Schema-Version der Startbeschreibung. */
        const val SCHEMA_VERSION = 2
        /** Relativer Pfad der Startbeschreibung im Modul. */
        const val FILE = "build/compose-previews/daemon-launch.json"

        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
        private val CLASSPATH_OPTIONS = setOf("-cp", "-classpath", "--class-path")

        /** Startbeschreibung des Moduls. */
        fun file(module: GradlePreviewModule): File = File(module.dir, FILE)

        /** Liest die Startbeschreibung; `null` bei fehlender Datei, falschem Schema oder kaputtem JSON. */
        fun read(module: GradlePreviewModule): DaemonLaunchDescriptor? =
            file(module).takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }?.let(::parse)

        /** Wertet den JSON-Text einer Startbeschreibung aus. */
        fun parse(text: String): DaemonLaunchDescriptor? {
            val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
            if ((root["schemaVersion"] as? JsonPrimitive)?.intOrNull != SCHEMA_VERSION) return null
            val mainClass = root.str("mainClass") ?: return null
            val bta = root["btaCompile"] as? JsonObject
            val watch = root["sourceWatch"] as? JsonObject
            return DaemonLaunchDescriptor(
                modulePath = root.str("modulePath").orEmpty(),
                enabled = (root["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
                mainClass = mainClass,
                javaLauncher = root.str("javaLauncher"),
                classpath = root.strings("classpath"),
                jvmArgs = root.strings("jvmArgs"),
                systemProperties = (root["systemProperties"] as? JsonObject)
                    ?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }
                    ?.toMap()
                    .orEmpty(),
                workingDirectory = root.str("workingDirectory").orEmpty(),
                manifestPath = root.str("manifestPath").orEmpty(),
                sourceDirs = watch?.strings("sourceDirs").orEmpty(),
                buildFiles = watch?.strings("buildFiles").orEmpty(),
                inProcessCompile = bta != null && bta.str("ineligibilityReason") == null
            )
        }

        /**
         * Entfernt Klassenpfad-Optionen und `--disable-@files` aus den JVM-Argumenten: Sie würden den Klassenpfad der
         * Argumentdatei überschreiben bzw. deren Auswertung abschalten.
         */
        fun sanitizeJvmArgs(args: List<String>): List<String> {
            val out = mutableListOf<String>()
            var skipNext = false
            for (arg in args) {
                when {
                    skipNext -> skipNext = false
                    arg == "--disable-@files" -> Unit
                    arg in CLASSPATH_OPTIONS -> skipNext = true
                    CLASSPATH_OPTIONS.any { arg.startsWith("$it=") } -> Unit
                    else -> out += arg
                }
            }
            return out
        }

        /**
         * Veraltet, wenn ein Build-Skript oder Katalog nach der Startbeschreibung geändert wurde – dann stimmt der
         * Klassenpfad womöglich nicht mehr und `composePreviewDaemonStart` muss neu laufen.
         */
        fun isStale(descriptorFile: File, descriptor: DaemonLaunchDescriptor, module: GradlePreviewModule): Boolean {
            val stamp = descriptorFile.lastModified()
            val watched = descriptor.buildFiles.map(::File).ifEmpty {
                listOf("build.gradle.kts", "build.gradle").map { File(module.dir, it) } +
                    listOf("settings.gradle.kts", "settings.gradle", "gradle/libs.versions.toml", "gradle.properties")
                        .map { File(module.root, it) }
            }
            return watched.any { it.isFile && it.lastModified() > stamp }
        }

        private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
        private fun JsonObject.strings(key: String): List<String> =
            (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    }
}

/**
 * Argumente für `java`: Klassenpfad über [argfile] (lange Pfadlisten sprengen sonst die Kommandozeile),
 * dann JVM-Argumente ohne eigene Klassenpfad-Optionen, Systemeigenschaften und Hauptklasse.
 */
fun DaemonLaunchDescriptor.javaArguments(argfile: File, extraProperties: Map<String, String> = emptyMap()): List<String> =
    buildList {
        add("@${argfile.absolutePath}")
        addAll(DaemonLaunchDescriptor.sanitizeJvmArgs(jvmArgs))
        (systemProperties + extraProperties).forEach { (k, v) -> add("-D$k=$v") }
        add(mainClass)
    }

/** Inhalt der Argumentdatei mit dem Klassenpfad. */
fun DaemonLaunchDescriptor.argfileContent(): String = buildString {
    append("-cp ")
    append('"')
    append(classpath.joinToString(File.pathSeparator).replace('\\', '/'))
    append('"')
    append('\n')
}

/** Quellen für `compileSources`: alle Kotlin-Dateien der Quellverzeichnisse plus [changed]. */
fun DaemonLaunchDescriptor.compileSources(changed: Collection<String>): List<String> {
    val all = sourceDirs.asSequence()
        .map(::File)
        .filter { it.isDirectory }
        .flatMap { dir -> dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.map { it.absolutePath } }
        .toSortedSet()
    all.addAll(changed)
    return all.toList()
}
