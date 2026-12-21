// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.io.File

/**
 * Gradle-Modul einer Quelldatei für die genaue Vorschau: [root] enthält `settings.gradle(.kts)`, [dir] ist das
 * nächste Verzeichnis mit `build.gradle(.kts)` darüber.
 */
@Immutable
data class GradlePreviewModule(val root: File, val dir: File, val gradlePath: String)

/** Eine gerenderte Vorschau aus `previews.json` des compose-ai-tools-Plugins. */
@Immutable
data class GradlePreviewImage(
    val id: String,
    val functionName: String,
    /** `@Preview(name = …)` bzw. Variante einer Multi-Preview, sonst `null`. */
    val variant: String?,
    /** Absoluter Pfad des PNG; `null`, wenn (noch) nicht gerendert. */
    val image: String?
)

/**
 * Genaue Vorschau über Gradle mit dem Plugin `ee.schimke.composeai.preview` (compose-ai-tools von Yuri Schimke,
 * Apache-2.0): das mitgelieferte Init-Skript hängt es in Android- und Compose-Multiplatform-Module ein,
 * `composePreviewRenderAll` rendert alle `@Preview` (Android über Robolectric) nach
 * `build/compose-previews/renders/` und beschreibt sie in `build/compose-previews/previews.json`.
 */
object GradlePreviews {

    /** Init-Skript relativ zum Projekt (unter `.gradle/`, das ohnehin nicht eingecheckt wird). */
    const val INIT_SCRIPT = ".gradle/codeforge/compose-preview.init.gradle.kts"

    // Das Init-Skript registriert Aufgaben zur Laufzeit; mit `org.gradle.configuration-cache=true` im Projekt
    // scheitert das. Nur die Vorschau-Läufe schalten den Cache ab, normale Builds behalten ihn.
    private const val PREVIEW_FLAGS = "--init-script $INIT_SCRIPT --no-configuration-cache"

    /** Plugin-Version, auf die das mitgelieferte Init-Skript festgelegt ist. */
    const val PLUGIN_VERSION = "2.104.0"

    private const val OUTPUT_DIR = "build/compose-previews"
    private val SETTINGS = listOf("settings.gradle.kts", "settings.gradle")
    private val BUILD = listOf("build.gradle.kts", "build.gradle")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val MULTIPLATFORM = Regex(
        """kotlin\(\s*"multiplatform"\s*\)|org\.jetbrains\.kotlin\.multiplatform|libs\.plugins\.[\w.]*[mM]ultiplatform"""
    )

    /** Modul der Datei [filePath]; `null` außerhalb eines Gradle-Projekts. */
    fun locate(filePath: String): GradlePreviewModule? {
        val dirs = generateSequence(File(filePath).absoluteFile.parentFile) { it.parentFile }.toList()
        val root = dirs.firstOrNull { d -> SETTINGS.any { File(d, it).isFile } } ?: return null
        val dir = dirs.takeWhile { it != root }.firstOrNull { d -> BUILD.any { File(d, it).isFile } } ?: root
        val rel = dir.relativeTo(root).invariantSeparatorsPath
        return GradlePreviewModule(root, dir, if (rel.isEmpty()) ":" else ":" + rel.replace('/', ':'))
    }

    /**
     * Compose-Multiplatform-Modul (Kotlin-Multiplatform-Plugin im Build-Skript)? compose-ai-tools rendert solche Module
     * immer über die Desktop-Pipeline mit Skiko – dessen native Bibliothek (glibc) lädt unter Android/Termux nicht
     * („Cannot find libskiko-linux-arm64.so“). Die genaue Vorschau steht dort deshalb nicht zur Verfügung.
     */
    fun isMultiplatform(module: GradlePreviewModule): Boolean =
        BUILD.map { File(module.dir, it) }.firstOrNull { it.isFile }
            ?.let { runCatching { it.readText() }.getOrNull() }
            ?.let(::isMultiplatformBuildScript)
            ?: false

    /** Build-Skript wendet das Kotlin-Multiplatform-Plugin an (direkt oder per Katalog-Alias). */
    fun isMultiplatformBuildScript(text: String): Boolean =
        MULTIPLATFORM.containsMatchIn(text.lineSequence().filterNot { it.trimStart().startsWith("//") }.joinToString("\n"))

    /** Gradle-Aufruf: alle Vorschauen des Moduls rendern ([full] auch teure Aufnahmen wie GIFs). */
    fun renderCommand(module: GradlePreviewModule, full: Boolean = false): String {
        val tier = if (full) "full" else "fast"
        return "${task(module, "composePreviewRenderAll")} -PcomposePreview.tier=$tier $PREVIEW_FLAGS"
    }

    /**
     * Gradle-Aufruf, der den warmen Renderer vorbereitet: schreibt die Startbeschreibung des Daemons
     * (`composePreviewDaemonStart`) und das Manifest (`composePreviewDiscover`, kompiliert dabei das Modul).
     */
    fun daemonBootstrapCommand(module: GradlePreviewModule): String =
        "${task(module, "composePreviewDaemonStart")} ${task(module, "composePreviewDiscover")} $PREVIEW_FLAGS"

    /** Gradle-Aufruf, der nur das Modul kompiliert (wenn der Daemon nicht selbst kompilieren kann). */
    fun compileCommand(module: GradlePreviewModule): String =
        "${task(module, "composePreviewCompile")} $PREVIEW_FLAGS"

    private fun task(module: GradlePreviewModule, name: String): String =
        if (module.gradlePath == ":") name else "${module.gradlePath}:$name"

    /** `previews.json` des Moduls. */
    fun manifestFile(module: GradlePreviewModule): File = File(module.dir, "$OUTPUT_DIR/previews.json")

    /**
     * Vorschauen der Quelldatei [sourcePath] (Paket [packageName]) aus dem Manifest; leer, wenn es noch keines gibt.
     * Zuordnung über den Dateinamen (`sourceFile`) und das Paket der Klasse.
     */
    fun previewsFor(module: GradlePreviewModule, sourcePath: String, packageName: String): List<GradlePreviewImage> {
        val manifest = manifestFile(module).takeIf { it.isFile } ?: return emptyList()
        val text = runCatching { manifest.readText() }.getOrNull() ?: return emptyList()
        return parse(text, manifest.absoluteFile.parentFile ?: return emptyList(), File(sourcePath).name, packageName)
    }

    /** Liest das Manifest [text]; Bildpfade relativ zu [outputDir]. */
    fun parse(text: String, outputDir: File, fileName: String, packageName: String): List<GradlePreviewImage> {
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyList()
        val previews = root["previews"] as? JsonArray ?: return emptyList()
        return previews.mapNotNull { (it as? JsonObject)?.let { p -> toImage(p, outputDir, fileName, packageName) } }
    }

    private fun toImage(p: JsonObject, outputDir: File, fileName: String, packageName: String): GradlePreviewImage? {
        val id = p.str("id")
        val functionName = p.str("functionName")
        val classPackage = p.str("className")?.substringBeforeLast('.', "")
        val source = p.str("sourceFile")?.substringAfterLast('/')
        val matches = classPackage == packageName && (source == null || source == fileName)
        if (!matches || id == null || functionName == null) return null
        val params = p["params"] as? JsonObject
        val output = (p["captures"] as? JsonArray)?.firstNotNullOfOrNull { (it as? JsonObject)?.str("renderOutput") }
            ?.takeIf { it.isNotBlank() }
        val image = output?.let { File(outputDir, it) }?.takeIf { it.isFile }?.absolutePath
        return GradlePreviewImage(id, functionName, params?.str("name"), image)
    }

    /** Paketname aus dem Quelltext (`package a.b`), sonst leer. */
    fun packageOf(source: String): String =
        Regex("""(?m)^\s*package\s+([\w.]+)""").find(source)?.groupValues?.get(1).orEmpty()

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}

/** Warum ein Gradle-Lauf der genauen Vorschau kein Ergebnis brachte. */
sealed interface GradleRunError {
    /** Nicht gestartet: Im Build-Panel läuft schon ein Build oder Test. */
    data object Busy : GradleRunError
    /**
     * Robolectrics native Laufzeit (`libandroid_runtime.so`, für glibc-Linux gebaut) lädt in der Java-Umgebung des
     * Telefons (Android/bionic) nicht – `libdl.so.2` fehlt. Die genaue Vorschau kann auf dem Gerät nicht rendern.
     */
    data object NativeRuntimeUnavailable : GradleRunError
    /** Vorbereitung lief durch, schrieb aber keine Startbeschreibung des warmen Renderers. */
    data object NoDescriptor : GradleRunError
    /**
     * Robolectric konnte sein `android-all`-JAR nicht laden (offline oder Name nicht auflösbar).
     *
     * @property host nicht auflösbarer Host aus der `UnknownHostException`, sonst `null`
     */
    data class AndroidAllDownload(val host: String?) : GradleRunError
    /** Sonstiger Fehler mit der ersten Meldung. */
    data class Message(val text: String) : GradleRunError

    companion object {
        private const val MAX_MESSAGE = 300
        private const val FETCH_FAILED = "Failed to fetch maven artifact"
        // Gradle-Statuszeilen ohne Aussage über die Ursache.
        private val NOISE = listOf("> Task ", "BUILD FAILED", "FAILURE:", "* What went wrong", "* Try:")
        private val UNKNOWN_HOST = Regex("""UnknownHostException: ([\w.-]+)""")

        /** Ordnet die Fehlermeldungen eines Laufs ein (`null`, wenn es keine gibt). */
        fun classify(messages: List<String>): GradleRunError? = when {
            messages.any(::isNativeRuntimeUnavailable) -> NativeRuntimeUnavailable
            messages.any { FETCH_FAILED in it } -> AndroidAllDownload(unknownHost(messages))
            else -> messages.map { it.lineSequence().first().trim() }
                .firstOrNull { line -> line.isNotEmpty() && NOISE.none { line.startsWith(it) } }
                ?.let { Message(it.take(MAX_MESSAGE)) }
        }

        /** Erster nicht auflösbarer Host in [messages] (`UnknownHostException: <host>`). */
        fun unknownHost(messages: List<String>): String? =
            messages.firstNotNullOfOrNull { UNKNOWN_HOST.find(it)?.groupValues?.get(1) }

        /** Ob [text] das Scheitern von Robolectrics nativer Laufzeit unter Android zeigt. */
        fun isNativeRuntimeUnavailable(text: String): Boolean =
            "libdl.so.2" in text ||
                ("UnsatisfiedLinkError" in text && ("robolectric-native" in text || "libandroid_runtime" in text))
    }
}
