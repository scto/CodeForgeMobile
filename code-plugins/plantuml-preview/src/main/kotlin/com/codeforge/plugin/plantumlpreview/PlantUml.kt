/**
 * Modul: :code-plugins:plantuml-preview
 *
 * PlantUML-Text kodieren (Deflate + PlantUML-Base64) und Diagramme in Dateien finden (PlantUmlTest).
 */
package com.codeforge.plugin.plantumlpreview

import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

object PlantUml {
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"
    private val BLOCK = Regex("""@start(uml|mindmap|gantt|wbs|json|yaml|salt|ditaa|dot)\b.*?@end\1""", RegexOption.DOT_MATCHES_ALL)
    private val FENCE = Regex("""```(?:plantuml|puml)\s*\n(.*?)```""", RegexOption.DOT_MATCHES_ALL)
    private const val SIX = 0x3F
    private const val BYTE = 0xFF
    private const val BUF = 4096

    /** Kodierung für die Server-URL (`…/svg/<kodiert>`). */
    fun encode(text: String): String {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        deflater.setInput(text.toByteArray(Charsets.UTF_8))
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(BUF)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        deflater.end()
        return base64(out.toByteArray())
    }

    /** Gegenstück zu [encode] (für Tests und zum Prüfen). */
    fun decode(code: String): String {
        val bytes = ByteArrayOutputStream()
        code.chunked(4).forEach { chunk ->
            val v = chunk.map { ALPHABET.indexOf(it) }.let { it + List(4 - it.size) { 0 } }
            val n = (v[0] shl 18) or (v[1] shl 12) or (v[2] shl 6) or v[3]
            val count = chunk.length - 1
            (0 until count).forEach { i -> bytes.write((n shr (16 - 8 * i)) and BYTE) }
        }
        val inflater = Inflater(true)
        inflater.setInput(bytes.toByteArray())
        val out = ByteArrayOutputStream()
        val buf = ByteArray(BUF)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            out.write(buf, 0, n)
        }
        inflater.end()
        return out.toString(Charsets.UTF_8.name())
    }

    private fun base64(data: ByteArray): String {
        val sb = StringBuilder()
        var i = 0
        while (i < data.size) {
            val b1 = data[i].toInt() and BYTE
            val b2 = data.getOrNull(i + 1)?.toInt()?.and(BYTE) ?: 0
            val b3 = data.getOrNull(i + 2)?.toInt()?.and(BYTE) ?: 0
            val chars = minOf(4, (data.size - i) + 1)
            val n = (b1 shl 16) or (b2 shl 8) or b3
            listOf(n shr 18, n shr 12, n shr 6, n).take(chars).forEach { sb.append(ALPHABET[it and SIX]) }
            i += 3
        }
        return sb.toString()
    }

    /** Diagramme: @start…@end-Blöcke, ```plantuml-Blöcke in Markdown, sonst der ganze Text. */
    fun diagrams(text: String, markdown: Boolean): List<String> {
        val blocks = BLOCK.findAll(text).map { it.value }.toList()
        val fenced = if (markdown) FENCE.findAll(text).map { it.groupValues[1].trim() }.filterNot { it.startsWith("@start") }.map { "@startuml\n$it\n@enduml" }.toList() else emptyList()
        return (blocks + fenced).ifEmpty { if (markdown || text.isBlank()) emptyList() else listOf("@startuml\n${text.trim()}\n@enduml") }
    }

    /** URL des SVGs auf [server] (ohne abschließenden Schrägstrich). */
    fun svgUrl(server: String, diagram: String): String = server.trimEnd('/') + "/svg/" + encode(diagram)
}
