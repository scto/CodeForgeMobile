/**
 * Plugin: REST-Client
 *
 * Parser für `.http`-Dateien (Teilmenge von „REST Client“/JetBrains HTTP Client):
 *
 * ```
 * @base = https://api.example.com
 * ### Benutzer holen
 * GET {{base}}/users/1
 * Accept: application/json
 *
 * ### Anlegen
 * POST {{base}}/users
 * Content-Type: application/json
 *
 * {"name": "Ada"}
 * ```
 */
package com.codeforge.plugin.rest

data class HttpRequest(
    val name: String,
    val method: String,
    val url: String,
    val headers: List<Pair<String, String>>,
    val body: String?,
    /** Zeile der Anfrage (ab 0), für die Anzeige. */
    val line: Int
)

object HttpFile {
    private val METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
    private val VARIABLE = Regex("^@([A-Za-z_][A-Za-z0-9_.-]*)\\s*=\\s*(.*)$")
    private val PLACEHOLDER = Regex("\\{\\{\\s*([A-Za-z_][A-Za-z0-9_.-]*)\\s*\\}\\}")
    private val HEADER = Regex("^([A-Za-z0-9-]+)\\s*:\\s*(.*)$")

    /** Anfragen aus [text]; [env] = Variablen der gewählten Umgebung (Dateivariablen haben Vorrang). */
    fun parse(text: String, env: Map<String, String> = emptyMap()): List<HttpRequest> {
        val lines = text.replace("\r\n", "\n").split('\n')
        val vars = HashMap<String, String>(env)
        lines.forEach { l -> VARIABLE.find(l.trim())?.let { vars[it.groupValues[1]] = it.groupValues[2].trim() } }
        // Variablen dürfen auf frühere verweisen.
        repeat(3) { vars.replaceAll { _, v -> substitute(v, vars) } }

        val out = ArrayList<HttpRequest>()
        var i = 0
        var name = ""
        while (i < lines.size) {
            val l = lines[i].trim()
            when {
                l.startsWith("###") -> { name = l.removePrefix("###").trim(); i++ }
                l.isEmpty() || l.startsWith("#") || l.startsWith("//") || VARIABLE.matches(l) -> i++
                else -> {
                    val start = i
                    val first = substitute(l, vars).split(Regex("\\s+"))
                    val method = first[0].uppercase().takeIf { it in METHODS } ?: "GET"
                    val url = if (first[0].uppercase() in METHODS) first.getOrElse(1) { "" } else first[0]
                    i++
                    val headers = ArrayList<Pair<String, String>>()
                    while (i < lines.size && lines[i].isNotBlank() && !lines[i].trim().startsWith("###")) {
                        HEADER.find(lines[i].trim())?.let { headers += it.groupValues[1] to substitute(it.groupValues[2].trim(), vars) }
                        i++
                    }
                    val body = StringBuilder()
                    if (i < lines.size && lines[i].isBlank()) {
                        i++
                        while (i < lines.size && !lines[i].trim().startsWith("###")) body.append(lines[i++]).append('\n')
                    }
                    out += HttpRequest(
                        name = name.ifEmpty { "$method ${url.substringAfter("://").take(60)}" },
                        method = method, url = url, headers = headers,
                        body = substitute(body.toString().trim(), vars).ifEmpty { null }, line = start
                    )
                    name = ""
                }
            }
        }
        return out
    }

    fun substitute(s: String, vars: Map<String, String>): String =
        SYSTEM.replace(PLACEHOLDER.replace(s) { m -> vars[m.groupValues[1]] ?: m.value }) { m -> system(m.groupValues[1], m.groupValues[2]) ?: m.value }

    private val SYSTEM = Regex("""\{\{\s*\$(guid|uuid|timestamp|randomInt|datetime|isoTimestamp)\s*([^}]*)\}\}""")

    // Systemvariablen wie im REST Client: guid, timestamp, randomInt min max, datetime iso8601/rfc1123.
    private fun system(name: String, args: String): String? = when (name) {
        "guid", "uuid" -> java.util.UUID.randomUUID().toString()
        "timestamp" -> (System.currentTimeMillis() / 1000).toString()
        "isoTimestamp" -> java.time.Instant.now().toString()
        "datetime" -> if (args.trim().startsWith("rfc1123")) {
            java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC))
        } else {
            java.time.Instant.now().toString()
        }
        "randomInt" -> args.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull() }.let { r ->
            if (r.size == 2 && r[1] > r[0]) (r[0] until r[1]).random().toString() else null
        }
        else -> null
    }

    /** Umgebungen aus `http-client.env.json` (JetBrains-Format: {"dev": {"host": "…"}}); private Datei ergänzt. */
    fun parseEnvironments(vararg jsons: String): Map<String, Map<String, String>> {
        val out = LinkedHashMap<String, MutableMap<String, String>>()
        jsons.forEach { json ->
            runCatching {
                val root = org.json.JSONObject(json)
                root.keys().forEach { env ->
                    val vars = root.optJSONObject(env) ?: return@forEach
                    val target = out.getOrPut(env) { LinkedHashMap() }
                    vars.keys().forEach { k -> target[k] = vars.opt(k)?.toString().orEmpty() }
                }
            }
        }
        return out
    }

    /** Die Anfrage als cURL-Befehl (zum Kopieren). */
    fun toCurl(r: HttpRequest): String = buildString {
        append("curl -X ").append(r.method).append(' ').append(quote(r.url))
        r.headers.forEach { (k, v) -> append(" \\\n  -H ").append(quote("$k: $v")) }
        r.body?.let { append(" \\\n  --data-raw ").append(quote(it)) }
    }

    private fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    /** JSON lesbar einrücken (ohne Bibliothek); bei ungültigem JSON unverändert. */
    fun prettyJson(s: String): String {
        val t = s.trim()
        if (!(t.startsWith("{") || t.startsWith("["))) return s
        val sb = StringBuilder()
        var indent = 0
        var inString = false
        var i = 0
        while (i < t.length) {
            val c = t[i]
            if (inString) {
                sb.append(c)
                if (c == '\\' && i + 1 < t.length) { sb.append(t[i + 1]); i++ } else if (c == '"') inString = false
            } else when (c) {
                '"' -> { inString = true; sb.append(c) }
                '{', '[' -> { indent++; sb.append(c).append('\n').append("  ".repeat(indent)) }
                '}', ']' -> { indent = (indent - 1).coerceAtLeast(0); sb.append('\n').append("  ".repeat(indent)).append(c) }
                ',' -> sb.append(c).append('\n').append("  ".repeat(indent))
                ':' -> sb.append(": ")
                else -> if (!c.isWhitespace()) sb.append(c)
            }
            i++
        }
        return sb.toString().replace(Regex("\\{\\n\\s*\\}"), "{}").replace(Regex("\\[\\n\\s*]"), "[]")
    }
}
