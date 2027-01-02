/**
 * Plugin: Decompiler – Eingabeart erkennen, Engine wählen, dekompilieren (ohne Android-Abhängigkeiten, testbar).
 *
 * Aufbau nach dem Decompile-Modul von ZeroStudio (api + engine-*): ein Register von Engines mit Standard-Engine,
 * eine Anfrage pro Datei, JVM-Bytecode und DEX werden nie stillschweigend an die falsche Engine gegeben.
 */
package com.codeforge.plugin.decompiler

import jadx.api.JadxArgs
import jadx.api.JadxDecompiler
import jadx.api.security.JadxSecurityFlag
import jadx.api.security.impl.JadxSecurity
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import jadx.api.plugins.loader.JadxPluginLoader
import jadx.plugins.input.dex.DexInputPlugin
import jadx.plugins.input.java.JavaInputPlugin
import org.benf.cfr.reader.api.CfrDriver
import java.io.File
import java.util.zip.ZipFile

/** Art der Eingabedatei. */
enum class InputKind(val jvm: Boolean) {
    CLASS(jvm = true),
    JAR(jvm = true),
    DEX(jvm = false),

    /** APK, AAB, APKS, XAPK – Zip mit `classes*.dex`. */
    APK(jvm = false),

    /** Android-Bibliothek: Zip mit `classes.jar`. */
    AAR(jvm = false),
}

/** Fortschritt und Meldungen einer Engine. */
fun interface DecompileListener {
    /** [line] = Meldung; [percent] 0–100 oder `null`, wenn unbekannt. */
    fun onProgress(line: String, percent: Int?)
}

/** Ergebnis: erzeugte Quelldateien (relativ zu [outDir]) und Fehlerzahl der Engine. */
data class DecompileResult(val engine: String, val outDir: File, val files: List<String>, val errors: Int)

/** Eine Decompiler-Engine. */
interface DecompilerEngine {
    /** Kurze ID (`cfr`, `jadx`). */
    val id: String

    /** Anzeigename. */
    val title: String

    /** Ob die Engine [kind] verarbeiten kann. */
    fun supports(kind: InputKind): Boolean

    /** Dekompiliert [input] nach [outDir] (blockierend, auf einem Hintergrund-Thread aufrufen). @return Fehlerzahl. */
    fun decompile(input: File, outDir: File, listener: DecompileListener): Int
}

/** CFR 0.152 (Java 6, läuft auf ART): `.class` und `.jar`. */
class CfrEngine : DecompilerEngine {
    override val id = ID
    override val title = "CFR"

    override fun supports(kind: InputKind) = kind.jvm

    override fun decompile(input: File, outDir: File, listener: DecompileListener): Int {
        listener.onProgress("CFR: ${input.name}", null)
        val options = mapOf("outputdir" to outDir.absolutePath, "silent" to "true", "comments" to "false")
        CfrDriver.Builder().withOptions(options).build().analyse(listOf(input.absolutePath))
        return 0
    }

    /** ID der Engine. */
    companion object {
        const val ID = "cfr"
    }
}

/** JADX 1.5 (DEX/APK/AAR, auch JVM-Bytecode): nur Quellen, ohne Ressourcen. */
class JadxEngine(private val threads: Int = DEFAULT_THREADS) : DecompilerEngine {
    override val id = ID
    override val title = "JADX"

    override fun supports(kind: InputKind) = true

    override fun decompile(input: File, outDir: File, listener: DecompileListener): Int {
        val args = JadxArgs().apply {
            setInputFile(input)
            setOutDirSrc(outDir)
            setOutDir(outDir)
            setSkipResources(true)
            setShowInconsistentCode(true)
            setThreadsCount(threads)
            // Feste Eingabe-Plugins: Im Plugin-Classloader fehlen zusammengeführte META-INF/services-Einträge.
            setPluginLoader(FixedPlugins)
            // Android kennt die Xerces-Schalter der sicheren XML-Fabrik nicht (ExceptionInInitializerError in
            // JadxSecurity$SecureDBFHolder); daher eine Fabrik, die nur unterstützte Schalter setzt.
            setSecurity(AndroidSafeSecurity())
        }
        JadxDecompiler(args).use { jadx ->
            listener.onProgress("JADX: ${input.name} laden", null)
            jadx.load()
            listener.onProgress("JADX: ${jadx.classes.size} Klassen", 0)
            jadx.save(PROGRESS_INTERVAL_MS) { done, total ->
                if (total > 0) listener.onProgress("JADX: $done / $total", (done * PERCENT / total).toInt())
            }
            return jadx.errorsCount
        }
    }

    // Alle Prüfungen von JADX, nur das XML-Parsen mit einer auf Android lauffähigen Fabrik.
    private class AndroidSafeSecurity : JadxSecurity(JadxSecurityFlag.all()) {
        override fun parseXml(input: InputStream): Document = try {
            androidFactory.newDocumentBuilder().parse(input)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            throw IllegalStateException("Failed to parse xml", e)
        }
    }

    private object FixedPlugins : JadxPluginLoader {
        override fun load() = listOf(DexInputPlugin(), JavaInputPlugin())
        override fun close() = Unit
    }

    /** ID und Standardwerte. */
    companion object {
        const val ID = "jadx"
        private const val DEFAULT_THREADS = 2
        private const val PROGRESS_INTERVAL_MS = 500
        private const val PERCENT = 100

        // Sicherheits-Schalter einzeln: Nicht unterstützte werfen auf Android und werden übersprungen.
        private val androidFactory: DocumentBuilderFactory by lazy {
            DocumentBuilderFactory.newInstance().apply {
                listOf(
                    "http://apache.org/xml/features/disallow-doctype-decl" to true,
                    "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
                    "http://xml.org/sax/features/external-general-entities" to false,
                    "http://xml.org/sax/features/external-parameter-entities" to false,
                ).forEach { (feature, value) -> runCatching { setFeature(feature, value) } }
                runCatching { isXIncludeAware = false }
                runCatching { isExpandEntityReferences = false }
            }
        }
    }
}

/** Register der Engines mit automatischer Wahl nach Eingabeart. */
class Decompiler(engines: List<DecompilerEngine> = listOf(CfrEngine(), JadxEngine())) {
    /** Verfügbare Engines in Anzeige-Reihenfolge. */
    val engines: List<DecompilerEngine> = engines.toList()

    /** Standard: CFR für JVM-Bytecode (leicht), sonst JADX. */
    fun defaultFor(kind: InputKind): DecompilerEngine {
        val preferred = if (kind.jvm) CfrEngine.ID else JadxEngine.ID
        return engines.firstOrNull { it.id == preferred && it.supports(kind) } ?: engines.first { it.supports(kind) }
    }

    /** Dekompiliert [input]; [engineId] = `null` wählt automatisch. */
    fun decompile(input: File, outDir: File, engineId: String? = null, listener: DecompileListener = DecompileListener { _, _ -> }): DecompileResult {
        val kind = kindOf(input) ?: throw IllegalArgumentException("Nicht unterstützt: ${input.name}")
        val engine = engineId?.let { id -> engines.firstOrNull { it.id == id } } ?: defaultFor(kind)
        require(engine.supports(kind)) { "${engine.title} kann ${kind.name.lowercase()} nicht verarbeiten" }
        outDir.mkdirs()
        val errors = engine.decompile(input, outDir, listener)
        val files = outDir.walkTopDown().filter { it.isFile }.map { it.relativeTo(outDir).invariantSeparatorsPath }.sorted().toList()
        listener.onProgress("${files.size} Dateien erzeugt" + if (errors > 0) ", $errors Fehler" else "", PERCENT)
        return DecompileResult(engine.id, outDir, files, errors)
    }

    /** Hilfsfunktionen. */
    companion object {
        private const val PERCENT = 100
        private val DEX_MAGIC = "dex\n".toByteArray()
        private const val CLASS_MAGIC = 0xCAFEBABE.toInt()

        /** Erkennt die Eingabeart am Inhalt (Endung nur als Hinweis); `null` = nicht unterstützt. */
        fun kindOf(file: File): InputKind? {
            if (!file.isFile) return null
            val head = file.inputStream().use { s -> ByteArray(4).also { s.read(it) } }
            return when {
                head.contentEquals(DEX_MAGIC) -> InputKind.DEX
                java.nio.ByteBuffer.wrap(head).int == CLASS_MAGIC -> InputKind.CLASS
                head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() -> zipKind(file)
                else -> null
            }
        }

        private fun zipKind(file: File): InputKind? = runCatching {
            ZipFile(file).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toList()
                when {
                    names.any { it.matches(Regex("""(.+/)?classes\d*\.dex""")) || it.endsWith(".apk") } -> InputKind.APK
                    "classes.jar" in names -> InputKind.AAR
                    names.any { it.endsWith(".class") } -> InputKind.JAR
                    else -> null
                }
            }
        }.getOrNull()

        /** Neuer Ausgabeordner neben der Eingabe: `<name>-quellen`, belegt → `<name>-quellen-2` usw. */
        fun outDirFor(input: File): File {
            val base = input.name.substringBeforeLast('.') + "-quellen"
            return generateSequence(1) { it + 1 }
                .map { n -> File(input.parentFile, if (n == 1) base else "$base-$n") }
                .first { !it.exists() }
        }
    }
}
