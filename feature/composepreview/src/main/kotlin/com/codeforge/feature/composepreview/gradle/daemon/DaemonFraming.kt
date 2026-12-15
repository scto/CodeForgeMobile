// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import java.io.ByteArrayOutputStream
import java.io.InputStream

/** LSP-artige Rahmung des Daemon-Kanals: `Content-Length`-Kopf, Leerzeile, UTF-8-JSON. */
internal object DaemonFraming {

    private const val HEADER = "content-length:"

    /** Rahmt eine JSON-Nachricht. */
    fun encode(json: String): ByteArray {
        val body = json.toByteArray(Charsets.UTF_8)
        return "Content-Length: ${body.size}\r\n\r\n".toByteArray(Charsets.US_ASCII) + body
    }

    /** Liest die nächste Nachricht; `null` am Ende des Stroms. */
    fun read(input: InputStream): String? {
        val length = readContentLength(input) ?: return null
        val body = ByteArray(length)
        var read = 0
        var open = true
        while (open && read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) open = false else read += n
        }
        return if (read == length) String(body, Charsets.UTF_8) else null
    }

    // Kopfzeilen bis zur Leerzeile nach `Content-Length`; `null` am Stromende.
    private fun readContentLength(input: InputStream): Int? {
        var length = -1
        var line = readHeaderLine(input)
        while (line != null && !(line.isEmpty() && length >= 0)) {
            if (line.lowercase().startsWith(HEADER)) length = line.substring(HEADER.length).trim().toIntOrNull() ?: -1
            line = readHeaderLine(input)
        }
        return length.takeIf { line != null }
    }

    // Kopfzeile bis CRLF (oder LF) ohne Zeilenende; `null` am Stromende ohne Inhalt.
    private fun readHeaderLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (buf.size() == 0) null else buf.toString(Charsets.US_ASCII.name())
            if (b == '\n'.code) return buf.toString(Charsets.US_ASCII.name()).trimEnd('\r')
            buf.write(b)
        }
    }
}
