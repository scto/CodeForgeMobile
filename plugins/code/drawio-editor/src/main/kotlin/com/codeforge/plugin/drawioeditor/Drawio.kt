package com.codeforge.plugin.drawioeditor

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.net.URLDecoder
import java.util.Base64
import java.util.zip.Inflater

/**
 * draw.io-Einbettung (JSON-Protokoll von embed.diagrams.net): URL, Nachrichten an den Editor und Ereignisse vom Editor.
 * Siehe https://www.drawio.com/doc/faq/embed-mode.
 *
 * Wie Draw.io Integration (hediet.vscode-drawio) werden neben `.drawio`/`.dio` auch **bearbeitbare Bilder**
 * unterstützt: `.drawio.svg` (Diagramm im `content`-Attribut) und `.drawio.png` (Diagramm im PNG-Textblock `mxfile`).
 */
object Drawio {
    const val HOST = "embed.diagrams.net"

    /** Dateiformat eines Diagramms. */
    enum class Format(val exportFormat: String?, val suffix: String) {
        /** Reines Diagramm-XML. */
        DRAWIO(null, ".drawio"),

        /** SVG mit eingebettetem Diagramm (überall als Bild anzeigbar, trotzdem bearbeitbar). */
        SVG("xmlsvg", ".drawio.svg"),

        /** PNG mit eingebettetem Diagramm. */
        PNG("xmlpng", ".drawio.png"),
    }

    /** Oberflächen-Themen von draw.io (`ui=`); [AUTO] folgt hell/dunkel der App. */
    enum class Theme(val ui: String?) { AUTO(null), KENNEDY("kennedy"), MIN("min"), ATLAS("atlas"), DARK("dark"), SIMPLE("simple"), SKETCH("sketch") }

    /** Ereignis aus dem Editor. */
    sealed interface Event {
        data object Init : Event
        data object Loaded : Event
        data class Save(val xml: String, val exit: Boolean) : Event
        data class Autosave(val xml: String) : Event
        data class Export(val data: String, val format: String, val tag: String?) : Event
        data object Exit : Event
        data class Unknown(val name: String) : Event
    }

    /** Leeres Diagramm (gültige mxfile-Datei). */
    const val EMPTY = "<mxfile><diagram name=\"Seite-1\" id=\"p1\"><mxGraphModel><root><mxCell id=\"0\"/>" +
        "<mxCell id=\"1\" parent=\"0\"/></root></mxGraphModel></diagram></mxfile>"

    /** Einstellungen, die in die Einbettungs-URL eingehen. */
    data class UrlOptions(
        val dark: Boolean,
        val lang: String,
        val autosave: Boolean,
        val theme: Theme = Theme.AUTO,
        val sketch: Boolean = false,
        val grid: Boolean = true,
        val math: Boolean = false,
        val libraries: List<String> = emptyList(),
    )

    fun embedUrl(dark: Boolean, lang: String, autosave: Boolean): String = embedUrl(UrlOptions(dark, lang, autosave))

    fun embedUrl(o: UrlOptions): String = buildString {
        append("https://").append(HOST).append("/?embed=1&proto=json&spin=1&libraries=1&saveAndExit=0&noExitBtn=0")
        val ui = o.theme.ui ?: if (o.dark) "dark" else "kennedy"
        append("&ui=").append(ui)
        append("&dark=").append(if (o.dark || ui == "dark") "1" else "0")
        append("&lang=").append(o.lang.filter { it.isLetter() }.take(LANG_MAX).ifEmpty { "en" })
        if (o.autosave) append("&autosave=1")
        if (o.sketch) append("&sketch=1")
        if (!o.grid) append("&grid=0")
        if (o.math) append("&math=1")
        val libs = o.libraries.map { it.trim() }.filter { it.startsWith("https://") }
        if (libs.isNotEmpty()) append("&clibs=").append(libs.joinToString(";") { "U" + java.net.URLEncoder.encode(it, "UTF-8") })
    }

    /** Nachricht „Diagramm laden“; leerer Inhalt lädt ein leeres Diagramm. */
    fun load(xml: String, title: String, autosave: Boolean): String = JSONObject()
        .put("action", "load")
        .put("xml", xml.ifBlank { EMPTY })
        .put("title", title)
        .put("autosave", if (autosave) 1 else 0)
        .put("saveAndExit", "0")
        .toString()

    /** Nachricht „Gespeichert“ (setzt den Änderungsstatus im Editor zurück). */
    fun saved(): String = JSONObject().put("action", "status").put("modified", false).put("messageKey", "allChangesSaved").toString()

    /**
     * Export anfordern: `xmlsvg`/`xmlpng` (bearbeitbar), `svg`, `png`. [tag] kommt im Ereignis zurück
     * (`message.cfTag`), damit die Antwort ihrem Ziel zugeordnet werden kann.
     */
    fun export(format: String, tag: String): String = JSONObject()
        .put("action", "export")
        .put("format", format)
        .put("spinKey", "saving")
        .put("embedImages", true)
        .put("shadow", false)
        .put("cfTag", tag)
        .toString()

    fun parse(message: String): Event? {
        val json = runCatching { JSONObject(message) }.getOrNull() ?: return null
        return when (val name = json.optString("event")) {
            "init" -> Event.Init
            "load" -> Event.Loaded
            "save" -> Event.Save(json.optString("xml"), json.optBoolean("exit", false))
            "autosave" -> Event.Autosave(json.optString("xml"))
            "export" -> Event.Export(
                data = json.optString("data"),
                format = json.optString("format"),
                tag = json.optJSONObject("message")?.optString("cfTag")?.takeIf { it.isNotEmpty() },
            )
            "exit" -> Event.Exit
            "" -> null
            else -> Event.Unknown(name)
        }
    }

    /** Erlaubte Hosts für Seiten und Ressourcen des Editors. */
    fun allowed(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == HOST || h.endsWith(".diagrams.net") || h == "diagrams.net" || h.endsWith(".draw.io")
    }

    /** Format nach Dateiname; `null` = kein Diagramm. */
    fun formatOf(path: String): Format? = path.lowercase().let {
        when {
            it.endsWith(".drawio") || it.endsWith(".dio") -> Format.DRAWIO
            it.endsWith(".drawio.svg") || it.endsWith(".dio.svg") -> Format.SVG
            it.endsWith(".drawio.png") || it.endsWith(".dio.png") -> Format.PNG
            else -> null
        }
    }

    fun isDiagram(path: String): Boolean = formatOf(path) != null

    /** Diagramm-XML aus einer Datei jedes Formats; leer, wenn (noch) nichts eingebettet ist. */
    fun readDiagram(file: File): String = when (formatOf(file.name)) {
        Format.SVG -> svgContent(file.readText()).orEmpty()
        Format.PNG -> pngContent(file.readBytes()).orEmpty()
        else -> file.readText()
    }

    /** Inhalt des `content`-Attributs eines draw.io-SVG (HTML-Entitäten aufgelöst). */
    fun svgContent(svg: String): String? {
        val m = Regex("""<svg\b[^>]*?\scontent\s*=\s*"([^"]*)"""", RegexOption.DOT_MATCHES_ALL).find(svg) ?: return null
        return unescapeXml(m.groupValues[1]).takeIf { it.isNotBlank() }
    }

    /** Diagramm aus dem PNG-Textblock `mxfile` (tEXt, zTXt oder iTXt; Wert URL-kodiert). */
    fun pngContent(bytes: ByteArray): String? {
        if (bytes.size < PNG_SIG.size || !bytes.copyOfRange(0, PNG_SIG.size).contentEquals(PNG_SIG)) return null
        val input = DataInputStream(bytes.inputStream(PNG_SIG.size, bytes.size - PNG_SIG.size))
        while (input.available() >= CHUNK_HEADER) {
            val len = input.readInt()
            val type = ByteArray(TYPE_LEN).also { input.readFully(it) }.toString(Charsets.ISO_8859_1)
            if (len < 0 || len > input.available()) return null
            val data = ByteArray(len).also { input.readFully(it) }
            input.readInt() // CRC
            textChunk(type, data)?.let { (key, value) -> if (key == "mxfile") return decodePngText(value) }
            if (type == "IEND") break
        }
        return null
    }

    private fun textChunk(type: String, data: ByteArray): Pair<String, String>? {
        val nul = data.indexOf(0).takeIf { it > 0 } ?: return null
        val key = String(data, 0, nul, Charsets.ISO_8859_1)
        return when (type) {
            "tEXt" -> key to String(data, nul + 1, data.size - nul - 1, Charsets.ISO_8859_1)
            "zTXt" -> key to String(inflate(data.copyOfRange(nul + 2, data.size)), Charsets.ISO_8859_1)
            "iTXt" -> {
                val compressed = data.getOrNull(nul + 1) == 1.toByte()
                var p = nul + 3
                repeat(2) { p = data.indexOf(0, p) + 1 } // Sprach-Tag und übersetztes Schlüsselwort überspringen
                val raw = data.copyOfRange(p, data.size)
                key to String(if (compressed) inflate(raw) else raw, Charsets.UTF_8)
            }
            else -> null
        }
    }

    private fun decodePngText(value: String): String =
        if (value.trimStart().startsWith("<")) value else URLDecoder.decode(value, "UTF-8")

    /** Bytes einer data:-URI (Base64 oder URL-kodiert). */
    fun decodeDataUri(uri: String): ByteArray? {
        if (!uri.startsWith("data:")) return null
        val comma = uri.indexOf(',').takeIf { it > 0 } ?: return null
        val meta = uri.substring(DATA_PREFIX, comma)
        val payload = uri.substring(comma + 1)
        return if (meta.endsWith(";base64")) {
            runCatching { Base64.getDecoder().decode(payload) }.getOrNull()
        } else {
            URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
        }
    }

    /** Freier Dateiname `<basis>[-n]<suffix>` in [dir]. */
    fun freeFile(dir: File, base: String, suffix: String): File =
        generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "$base$suffix" else "$base-$it$suffix") }.first { !it.exists() }

    /** Dateiname ohne Diagramm-Endung (`a.drawio.svg` → `a`). */
    fun baseName(name: String): String {
        val lower = name.lowercase()
        val suffix = listOf(".drawio.svg", ".dio.svg", ".drawio.png", ".dio.png", ".drawio", ".dio").firstOrNull { lower.endsWith(it) }
        return if (suffix == null) name.substringBeforeLast('.') else name.dropLast(suffix.length)
    }

    private fun inflate(data: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(data)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(BUF)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            out.write(buf, 0, n)
        }
        inflater.end()
        return out.toByteArray()
    }

    private fun ByteArray.indexOf(b: Int, from: Int = 0): Int {
        for (i in from until size) if (this[i] == b.toByte()) return i
        return -1
    }

    private fun unescapeXml(s: String): String = s
        .replace(Regex("&#(x?)([0-9a-fA-F]+);")) { m ->
            val code = if (m.groupValues[1].isNotEmpty()) m.groupValues[2].toInt(HEX) else m.groupValues[2].toInt()
            String(Character.toChars(code))
        }
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")

    private val PNG_SIG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private const val CHUNK_HEADER = 12
    private const val TYPE_LEN = 4
    private const val DATA_PREFIX = 5
    private const val BUF = 8192
    private const val HEX = 16
    private const val LANG_MAX = 5
}
