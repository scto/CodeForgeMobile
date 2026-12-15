// Plugin: Mermaid-Vorschau
package com.codeforge.plugin.mermaid

import java.io.File
import java.security.MessageDigest

/** Ein Diagramm aus der Datei: Quelltext und Zeile (0-basiert), an der es beginnt. */
data class MermaidBlock(val line: Int, val source: String)

/** Reine Logik: Diagramme finden, Seite bauen, Bibliothek prüfen. */
object Mermaid {

    /** Version und Prüfsumme der geladenen Bibliothek (npm: mermaid/dist/mermaid.min.js). */
    const val VERSION = "12.4.1"
    const val SHA256 = "9b5293fd4b93ee841010d1089147c585d2a29a7f9605070d2a0d8d3c32f90820"
    const val FILE_NAME = "mermaid-$VERSION.min.js"

    /** Quellen in der Reihenfolge der Versuche. */
    val URLS = listOf(
        "https://cdn.jsdelivr.net/npm/mermaid@$VERSION/dist/mermaid.min.js",
        "https://unpkg.com/mermaid@$VERSION/dist/mermaid.min.js"
    )

    private const val BUFFER = 64 * 1024
    private val FENCE_OPEN = Regex("""^(\s{0,3})(`{3,}|~{3,})\s*mermaid\b.*$""")

    /** Diagramme in [text]: ganze Datei bei `.mmd`/`.mermaid`, sonst ```mermaid-Blöcke (auch ~~~). */
    fun blocks(fileName: String, text: String): List<MermaidBlock> {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "mmd" || ext == "mermaid") return listOf(MermaidBlock(0, text.trim())).filter { it.source.isNotEmpty() }
        val lines = text.lines()
        val result = ArrayList<MermaidBlock>()
        var i = 0
        while (i < lines.size) {
            val open = FENCE_OPEN.matchEntire(lines[i])
            if (open == null) {
                i++
                continue
            }
            val fence = open.groupValues[2]
            val end = (i + 1 until lines.size).firstOrNull { lines[it].trim().startsWith(fence) && lines[it].trim().all { c -> c == fence[0] } }
                ?: lines.size
            result += MermaidBlock(i, lines.subList(i + 1, end).joinToString("\n").trimIndent())
            i = end + 1
        }
        return result.filter { it.source.isNotBlank() }
    }

    /** HTML mit einem `<pre class="mermaid">` je Block; [dark] wählt das Mermaid-Thema. */
    fun page(blocks: List<MermaidBlock>, dark: Boolean, background: String, text: String, muted: String): String {
        val body = blocks.joinToString("\n") { b ->
            "<section><div class=\"line\">Zeile ${b.line + 1}</div><pre class=\"mermaid\">${escape(b.source)}</pre></section>"
        }
        val theme = if (dark) "dark" else "default"
        return """
            <!DOCTYPE html><html><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <style>
              body { background: $background; color: $text; font-family: sans-serif; margin: 8px; }
              section { margin: 0 0 16px 0; overflow-x: auto; }
              .line { color: $muted; font-size: 11px; margin-bottom: 4px; }
              pre.mermaid { background: transparent; margin: 0; }
            </style>
            <script src="$FILE_NAME"></script>
            </head><body>$body
            <script>mermaid.initialize({ startOnLoad: true, theme: "$theme", securityLevel: "strict" });</script>
            </body></html>
        """.trimIndent()
    }

    /** HTML-Sonderzeichen maskieren (Mermaid liest den Text aus dem DOM). */
    fun escape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    /** SHA-256 einer Datei als Hex. */
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(BUFFER)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
